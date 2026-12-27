package com.vibeflow.translator.domain

import com.vibeflow.translator.data.local.CacheEntity
import com.vibeflow.translator.data.local.SecurePrefsManager
import com.vibeflow.translator.data.local.TranslationDao
import com.vibeflow.translator.data.local.TranslationEntity
import com.vibeflow.translator.data.remote.DualAiEngine
import com.vibeflow.translator.domain.model.AiOperationResult
import com.vibeflow.translator.domain.model.EngineCooldownState
import com.vibeflow.translator.domain.model.EngineProvider
import com.vibeflow.translator.domain.model.ExplanationLanguage
import com.vibeflow.translator.domain.model.MeaningResult
import com.vibeflow.translator.domain.model.RecordType
import com.vibeflow.translator.domain.model.SmartReply
import com.vibeflow.translator.domain.model.ToneVariants
import com.vibeflow.translator.domain.model.TranslationResult
import com.vibeflow.translator.domain.model.TranslationTone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.security.MessageDigest

/**
 * Single source of truth for outgoing translations & incoming meaning decoding:
 * 1. Local Privacy Shield regex check
 * 2. Smart normalized SHA-256 Room cache lookup (0ms offline, 0 tokens for both translate & meaning)
 * 3. Dual AI Engine (Eco 1-tone or 4-tone mode, Gemini + Groq auto-fallback)
 * 4. Persist to Room history & phrase cache (no DB schema migration required)
 */
class TranslationRepository(
    private val dao: TranslationDao,
    private val prefsManager: SecurePrefsManager,
    private val dualAiEngine: DualAiEngine
) {
    private val cacheJson = Json { ignoreUnknownKeys = true; isLenient = true }
    private val repliesSerializer = ListSerializer(SmartReply.serializer())

    val engineCooldownState: StateFlow<EngineCooldownState> = dualAiEngine.cooldownState

    fun observeCacheCount(): Flow<Int> = dao.observeCacheCount()

    fun observeAverageLatencyMs(): Flow<Double?> = dao.observeAverageLatencyMs()

    fun observeHistory(favoritesOnly: Boolean, query: String): Flow<List<TranslationEntity>> {
        val trimmed = query.trim()
        return when {
            favoritesOnly && trimmed.isNotEmpty() -> dao.searchFavorites(trimmed)
            favoritesOnly -> dao.observeFavorites()
            trimmed.isNotEmpty() -> dao.searchHistory(trimmed)
            else -> dao.observeAllHistory()
        }
    }

    suspend fun toggleFavorite(id: Long, currentFavorite: Boolean) {
        dao.setFavorite(id, !currentFavorite)
    }

    suspend fun deleteHistory(id: Long) {
        dao.deleteHistoryById(id)
    }

    suspend fun clearCache() {
        dao.clearCache()
    }

    suspend fun clearNonFavoriteHistory() {
        dao.clearNonFavoriteHistory()
    }

    suspend fun translateOutgoing(
        rawText: String,
        targetLanguageOverride: String? = null,
        toneOverride: TranslationTone? = null,
        ecoModeOverride: Boolean? = null,
        saveToHistory: Boolean = true
    ): AiOperationResult<TranslationResult> {
        val text = rawText.trim()
        if (text.isEmpty()) {
            return AiOperationResult.Error("Type a message to translate.")
        }

        val prefs = prefsManager.getSnapshot()
        val targetLanguage = targetLanguageOverride ?: prefs.targetLanguage
        val tone = toneOverride ?: prefs.defaultTone
        val ecoMode = ecoModeOverride ?: prefs.ecoModeEnabled

        // Step 1: Local Privacy Shield
        if (prefs.privacyShieldEnabled) {
            val scan = PrivacyShield.scan(text)
            if (scan.isBlocked) {
                prefsManager.incrementPrivacyBlocks()
                return AiOperationResult.PrivacyBlocked(scan.matchedCategories)
            }
        }

        // Step 2: Smart Cache Lookup (a full 4-tone cache entry satisfies BOTH full & eco requests!)
        val fullCacheKey = buildCacheKey(text, targetLanguage)
        val ecoCacheKey = buildEcoCacheKey(text, targetLanguage, tone)

        val fullCached = dao.getCacheByKey(fullCacheKey)
        if (fullCached != null && fullCached.toneWarm != MEANING_CACHE_SENTINEL) {
            dao.incrementCacheHit(fullCacheKey)
            val tones = ToneVariants(
                casual = fullCached.toneCasual,
                polite = fullCached.tonePolite,
                shortSlang = fullCached.toneShortSlang,
                warm = fullCached.toneWarm
            )
            val result = TranslationResult(
                originalText = text,
                targetLanguage = fullCached.targetLanguage,
                detectedLanguage = fullCached.detectedLanguage,
                primaryTranslation = tones.get(tone),
                tones = tones,
                engineUsed = EngineProvider.CACHE,
                latencyMs = 0L,
                fromCache = true,
                isEcoResult = false
            )
            if (saveToHistory) recordTranslateHistory(text, result)
            return AiOperationResult.Success(result)
        }

        if (ecoMode) {
            val ecoCached = dao.getCacheByKey(ecoCacheKey)
            if (ecoCached != null) {
                dao.incrementCacheHit(ecoCacheKey)
                val primary = ecoCached.primaryTranslation
                val result = TranslationResult(
                    originalText = text,
                    targetLanguage = ecoCached.targetLanguage,
                    detectedLanguage = ecoCached.detectedLanguage,
                    primaryTranslation = primary,
                    tones = ToneVariants(primary, primary, primary, primary),
                    engineUsed = EngineProvider.CACHE,
                    latencyMs = 0L,
                    fromCache = true,
                    isEcoResult = true
                )
                if (saveToHistory) recordTranslateHistory(text, result)
                return AiOperationResult.Success(result)
            }
        }

        // Step 3: Dual AI Engine Call (ultra-compact prompt + auto-heals retired models)
        val apiResult = dualAiEngine.translateOutgoing(
            text = text,
            targetLanguage = targetLanguage,
            defaultTone = tone,
            ecoMode = ecoMode,
            prefs = prefs,
            onModelResolved = { provider, model -> persistResolvedModel(provider, model) }
        )
        return apiResult.fold(
            onSuccess = { result ->
                val saveKey = if (ecoMode) ecoCacheKey else fullCacheKey
                dao.upsertCache(
                    CacheEntity(
                        cacheKey = saveKey,
                        originalText = text,
                        targetLanguage = targetLanguage,
                        detectedLanguage = result.detectedLanguage,
                        primaryTranslation = result.primaryTranslation,
                        toneCasual = result.tones.casual,
                        tonePolite = result.tones.polite,
                        toneShortSlang = result.tones.shortSlang,
                        toneWarm = result.tones.warm
                    )
                )
                if (saveToHistory) recordTranslateHistory(text, result)
                AiOperationResult.Success(result)
            },
            onFailure = { ex ->
                AiOperationResult.Error(
                    message = ex.message ?: "Translation failed. Please retry.",
                    missingKeys = ex is DualAiEngine.MissingApiKeyException
                )
            }
        )
    }

    suspend fun decodeMeaning(
        rawText: String,
        explanationLanguageOverride: ExplanationLanguage? = null,
        saveToHistory: Boolean = true
    ): AiOperationResult<MeaningResult> {
        val text = rawText.trim()
        if (text.isEmpty()) {
            return AiOperationResult.Error("No text selected or found on clipboard.")
        }

        val prefs = prefsManager.getSnapshot()
        val explainLang = explanationLanguageOverride ?: prefs.explanationLanguage

        // Step 1: Local Privacy Shield
        if (prefs.privacyShieldEnabled) {
            val scan = PrivacyShield.scan(text)
            if (scan.isBlocked) {
                prefsManager.incrementPrivacyBlocks()
                return AiOperationResult.PrivacyBlocked(scan.matchedCategories)
            }
        }

        // Step 2: Room Cache Lookup for Meaning Decoder (0ms, 0 tokens!)
        val meaningCacheKey = buildMeaningCacheKey(text, explainLang.code)
        val cached = dao.getCacheByKey(meaningCacheKey)
        if (cached != null && cached.toneWarm == MEANING_CACHE_SENTINEL) {
            dao.incrementCacheHit(meaningCacheKey)
            val replies = try {
                cacheJson.decodeFromString(repliesSerializer, cached.toneShortSlang)
            } catch (_: Exception) {
                emptyList()
            }
            val result = MeaningResult(
                originalText = text,
                explanationLanguage = explainLang.label,
                detectedLanguage = cached.detectedLanguage,
                naturalMeaning = cached.primaryTranslation,
                slangNote = cached.toneCasual.takeIf { it.isNotBlank() },
                detectedVibe = cached.tonePolite.takeIf { it.isNotBlank() },
                smartReplies = replies,
                engineUsed = EngineProvider.CACHE,
                latencyMs = 0L
            )
            if (saveToHistory) recordMeaningHistory(text, explainLang.label, result)
            return AiOperationResult.Success(result)
        }

        // Step 3: Dual AI Engine Call (ultra-compact prompt + auto-heals retired models)
        val apiResult = dualAiEngine.decodeMeaning(
            text = text,
            explanationLanguage = explainLang,
            prefs = prefs,
            onModelResolved = { provider, model -> persistResolvedModel(provider, model) }
        )
        return apiResult.fold(
            onSuccess = { result ->
                dao.upsertCache(
                    CacheEntity(
                        cacheKey = meaningCacheKey,
                        originalText = text,
                        targetLanguage = explainLang.label,
                        detectedLanguage = result.detectedLanguage,
                        primaryTranslation = result.naturalMeaning,
                        toneCasual = result.slangNote.orEmpty(),
                        tonePolite = result.detectedVibe.orEmpty(),
                        toneShortSlang = cacheJson.encodeToString(repliesSerializer, result.smartReplies),
                        toneWarm = MEANING_CACHE_SENTINEL
                    )
                )
                if (saveToHistory) recordMeaningHistory(text, explainLang.label, result)
                AiOperationResult.Success(result)
            },
            onFailure = { ex ->
                AiOperationResult.Error(
                    message = ex.message ?: "Couldn't decode this message. Please retry.",
                    missingKeys = ex is DualAiEngine.MissingApiKeyException
                )
            }
        )
    }

    private suspend fun recordTranslateHistory(text: String, result: TranslationResult) {
        dao.insertHistory(
            TranslationEntity(
                recordType = RecordType.TRANSLATE.name,
                sourceText = text,
                detectedLanguage = result.detectedLanguage,
                targetLanguage = result.targetLanguage,
                primaryResult = result.primaryTranslation,
                engineUsed = result.engineUsed.name,
                latencyMs = result.latencyMs
            )
        )
    }

    private suspend fun recordMeaningHistory(text: String, explainLabel: String, result: MeaningResult) {
        dao.insertHistory(
            TranslationEntity(
                recordType = RecordType.MEANING.name,
                sourceText = text,
                detectedLanguage = result.detectedLanguage,
                targetLanguage = explainLabel,
                primaryResult = result.naturalMeaning,
                slangNote = result.slangNote,
                detectedVibe = result.detectedVibe,
                engineUsed = result.engineUsed.name,
                latencyMs = result.latencyMs
            )
        )
    }

    private suspend fun persistResolvedModel(provider: EngineProvider, model: String) {
        when (provider) {
            EngineProvider.GEMINI -> prefsManager.setGeminiModel(model)
            EngineProvider.GROQ -> prefsManager.setGroqModel(model)
            EngineProvider.CACHE -> Unit
        }
    }

    companion object {
        private const val MEANING_CACHE_SENTINEL = "__VIBE_MEANING__"

        /**
         * Smart normalization so "ok.", "okkk", "  OK! " all hit the same 0-token cache entry,
         * while preserving valid double letters like "good", "cool", "all".
         */
        fun normalizeForCache(text: String): String {
            return text.trim()
                .lowercase()
                .replace(Regex("[.!,?~]+$"), "")
                .replace(Regex("\\s+"), " ")
                .replace(Regex("(.)\\1{2,}"), "$1")
                .trim()
        }

        fun buildCacheKey(text: String, targetLanguage: String): String {
            val raw = normalizeForCache(text) + "|" + targetLanguage.trim().lowercase()
            return sha256(raw)
        }

        fun buildEcoCacheKey(text: String, targetLanguage: String, tone: TranslationTone): String {
            val raw = "eco|" + tone.apiKey + "|" + normalizeForCache(text) + "|" + targetLanguage.trim().lowercase()
            return sha256(raw)
        }

        fun buildMeaningCacheKey(text: String, explainCode: String): String {
            val raw = "meaning|" + explainCode.trim().lowercase() + "|" + normalizeForCache(text)
            return sha256(raw)
        }

        private fun sha256(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}

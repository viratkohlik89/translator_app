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
import com.vibeflow.translator.domain.model.ToneVariants
import com.vibeflow.translator.domain.model.TranslationResult
import com.vibeflow.translator.domain.model.TranslationTone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.security.MessageDigest

/**
 * Single source of truth for outgoing translations & incoming meaning decoding:
 * 1. Local Privacy Shield regex check
 * 2. SHA-256 Room phrase cache lookup (0ms offline for outgoing translations)
 * 3. Dual AI Engine (Gemini + Groq with auto-fallback & 60s cooldown)
 * 4. Persist to Room history & phrase cache
 */
class TranslationRepository(
    private val dao: TranslationDao,
    private val prefsManager: SecurePrefsManager,
    private val dualAiEngine: DualAiEngine
) {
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
        saveToHistory: Boolean = true
    ): AiOperationResult<TranslationResult> {
        val text = rawText.trim()
        if (text.isEmpty()) {
            return AiOperationResult.Error("Type a message to translate.")
        }

        val prefs = prefsManager.getSnapshot()
        val targetLanguage = targetLanguageOverride ?: prefs.targetLanguage
        val tone = toneOverride ?: prefs.defaultTone

        // Step 1: Local Privacy Shield
        if (prefs.privacyShieldEnabled) {
            val scan = PrivacyShield.scan(text)
            if (scan.isBlocked) {
                prefsManager.incrementPrivacyBlocks()
                return AiOperationResult.PrivacyBlocked(scan.matchedCategories)
            }
        }

        // Step 2: SHA-256 Offline Cache Lookup
        val cacheKey = buildCacheKey(text, targetLanguage)
        val cached = dao.getCacheByKey(cacheKey)
        if (cached != null) {
            dao.incrementCacheHit(cacheKey)
            val tones = ToneVariants(
                casual = cached.toneCasual,
                polite = cached.tonePolite,
                shortSlang = cached.toneShortSlang,
                warm = cached.toneWarm
            )
            val result = TranslationResult(
                originalText = text,
                targetLanguage = cached.targetLanguage,
                detectedLanguage = cached.detectedLanguage,
                primaryTranslation = tones.get(tone),
                tones = tones,
                engineUsed = EngineProvider.CACHE,
                latencyMs = 0L,
                fromCache = true
            )
            if (saveToHistory) {
                dao.insertHistory(
                    TranslationEntity(
                        recordType = RecordType.TRANSLATE.name,
                        sourceText = text,
                        detectedLanguage = result.detectedLanguage,
                        targetLanguage = result.targetLanguage,
                        primaryResult = result.primaryTranslation,
                        engineUsed = EngineProvider.CACHE.name,
                        latencyMs = 0L
                    )
                )
            }
            return AiOperationResult.Success(result)
        }

        // Step 3: Dual AI Engine Call (auto-heals retired model names)
        val apiResult = dualAiEngine.translateOutgoing(
            text = text,
            targetLanguage = targetLanguage,
            defaultTone = tone,
            prefs = prefs,
            onModelResolved = { provider, model -> persistResolvedModel(provider, model) }
        )
        return apiResult.fold(
            onSuccess = { result ->
                // Step 4: Save to Room Cache & History
                dao.upsertCache(
                    CacheEntity(
                        cacheKey = cacheKey,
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
                if (saveToHistory) {
                    dao.insertHistory(
                        TranslationEntity(
                            recordType = RecordType.TRANSLATE.name,
                            sourceText = text,
                            detectedLanguage = result.detectedLanguage,
                            targetLanguage = result.targetLanguage,
                            primaryResult = result.tones.get(tone),
                            engineUsed = result.engineUsed.name,
                            latencyMs = result.latencyMs
                        )
                    )
                }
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

        // Step 2: Dual AI Engine Call (auto-heals retired model names)
        val apiResult = dualAiEngine.decodeMeaning(
            text = text,
            explanationLanguage = explainLang,
            prefs = prefs,
            onModelResolved = { provider, model -> persistResolvedModel(provider, model) }
        )
        return apiResult.fold(
            onSuccess = { result ->
                if (saveToHistory) {
                    dao.insertHistory(
                        TranslationEntity(
                            recordType = RecordType.MEANING.name,
                            sourceText = text,
                            detectedLanguage = result.detectedLanguage,
                            targetLanguage = explainLang.label,
                            primaryResult = result.naturalMeaning,
                            slangNote = result.slangNote,
                            detectedVibe = result.detectedVibe,
                            engineUsed = result.engineUsed.name,
                            latencyMs = result.latencyMs
                        )
                    )
                }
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

    private suspend fun persistResolvedModel(provider: EngineProvider, model: String) {
        when (provider) {
            EngineProvider.GEMINI -> prefsManager.setGeminiModel(model)
            EngineProvider.GROQ -> prefsManager.setGroqModel(model)
            EngineProvider.CACHE -> Unit
        }
    }

    companion object {
        fun buildCacheKey(text: String, targetLanguage: String): String {
            val normalized = text.trim()
                .lowercase()
                .replace(Regex("\\s+"), " ") + "|" + targetLanguage.trim().lowercase()
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(normalized.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}

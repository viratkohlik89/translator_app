package com.vibeflow.translator.data.remote

import com.vibeflow.translator.domain.model.EngineCooldownState
import com.vibeflow.translator.domain.model.EngineProvider
import com.vibeflow.translator.domain.model.EngineRoutingMode
import com.vibeflow.translator.domain.model.ExplanationLanguage
import com.vibeflow.translator.domain.model.KeyVerifyResult
import com.vibeflow.translator.domain.model.MeaningResult
import com.vibeflow.translator.domain.model.SmartReply
import com.vibeflow.translator.domain.model.ToneVariants
import com.vibeflow.translator.domain.model.TranslationResult
import com.vibeflow.translator.domain.model.TranslationTone
import com.vibeflow.translator.domain.model.UserPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException

/**
 * Dual-API AI engine supporting Gemini + Groq with automatic fallback,
 * 6-second per-attempt timeout, 60-second in-memory cooldown circuit breaker,
 * and resilient markdown-fence stripping JSON parser.
 */
class DualAiEngine(
    private val geminiApi: GeminiApiService,
    private val groqApi: GroqApiService,
    private val json: Json
) {
    private val _cooldownState = MutableStateFlow(EngineCooldownState())
    val cooldownState: StateFlow<EngineCooldownState> = _cooldownState.asStateFlow()

    suspend fun translateOutgoing(
        text: String,
        targetLanguage: String,
        defaultTone: TranslationTone,
        prefs: UserPreferences
    ): Result<TranslationResult> {
        val systemPrompt = PromptTemplates.outgoingTranslateSystemPrompt(targetLanguage, defaultTone)
        return executeWithRouting(prefs) { provider ->
            val start = System.currentTimeMillis()
            val rawJson = callProvider(provider, systemPrompt, text, prefs)
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val parsed = parseTranslation(rawJson, defaultTone)
            TranslationResult(
                originalText = text,
                targetLanguage = targetLanguage,
                detectedLanguage = parsed.detectedLanguage.ifBlank { "Auto" },
                primaryTranslation = parsed.primaryTranslation,
                tones = parsed.tones ?: ToneVariants(
                    casual = parsed.primaryTranslation,
                    polite = parsed.primaryTranslation,
                    shortSlang = parsed.primaryTranslation,
                    warm = parsed.primaryTranslation
                ),
                engineUsed = provider,
                latencyMs = latency,
                fromCache = false
            )
        }
    }

    suspend fun decodeMeaning(
        text: String,
        explanationLanguage: ExplanationLanguage,
        prefs: UserPreferences
    ): Result<MeaningResult> {
        val systemPrompt = PromptTemplates.incomingMeaningSystemPrompt(explanationLanguage)
        return executeWithRouting(prefs) { provider ->
            val start = System.currentTimeMillis()
            val rawJson = callProvider(provider, systemPrompt, text, prefs)
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val parsed = parseMeaning(rawJson)
            MeaningResult(
                originalText = text,
                explanationLanguage = explanationLanguage.label,
                detectedLanguage = parsed.detectedLanguage.ifBlank { "Auto" },
                naturalMeaning = parsed.naturalMeaning,
                slangNote = parsed.slangNote?.takeIf {
                    it.isNotBlank() && !it.equals("null", ignoreCase = true)
                },
                detectedVibe = parsed.detectedVibe?.takeIf {
                    it.isNotBlank() && !it.equals("null", ignoreCase = true)
                },
                smartReplies = parsed.smartReplies
                    .filter { it.label.isNotBlank() && it.text.isNotBlank() }
                    .take(3),
                engineUsed = provider,
                latencyMs = latency
            )
        }
    }

    suspend fun verifyApiKey(
        provider: EngineProvider,
        apiKey: String,
        model: String
    ): KeyVerifyResult {
        val trimmedKey = apiKey.trim()
        if (trimmedKey.isEmpty()) {
            return KeyVerifyResult(provider, false, 0L, "API key is empty")
        }
        val cleanModel = model.trim().removePrefix("models/").ifEmpty {
            if (provider == EngineProvider.GEMINI) UserPreferences.DEFAULT_GEMINI_MODEL
            else UserPreferences.DEFAULT_GROQ_MODEL
        }
        val start = System.currentTimeMillis()
        return try {
            withTimeout(REQUEST_TIMEOUT_MS) {
                when (provider) {
                    EngineProvider.GEMINI -> {
                        val response = geminiApi.generateContent(
                            model = cleanModel,
                            apiKey = trimmedKey,
                            request = GeminiRequest(
                                systemInstruction = GeminiContent(
                                    parts = listOf(GeminiPart(PromptTemplates.verifyPingSystemPrompt))
                                ),
                                contents = listOf(
                                    GeminiContent(role = "user", parts = listOf(GeminiPart("ping")))
                                ),
                                generationConfig = GeminiGenerationConfig(
                                    temperature = 0f,
                                    responseMimeType = "application/json"
                                )
                            )
                        )
                        val text = response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text
                        if (text.isNullOrBlank()) throw IllegalStateException("Empty Gemini response")
                    }

                    EngineProvider.GROQ -> {
                        val response = groqApi.createChatCompletion(
                            authorization = "Bearer $trimmedKey",
                            request = GroqRequest(
                                model = cleanModel,
                                messages = listOf(
                                    GroqMessage("system", PromptTemplates.verifyPingSystemPrompt),
                                    GroqMessage("user", "ping")
                                ),
                                temperature = 0f
                            )
                        )
                        val text = response.choices.firstOrNull()?.message?.content
                        if (text.isNullOrBlank()) throw IllegalStateException("Empty Groq response")
                    }

                    EngineProvider.CACHE -> error("Cannot verify CACHE provider")
                }
            }
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            clearCooldown(provider)
            KeyVerifyResult(provider, true, latency, "Connected (${latency}ms)")
        } catch (ex: Exception) {
            if (ex is CancellationException && ex !is TimeoutCancellationException) throw ex
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            KeyVerifyResult(provider, false, latency, humanReadableError(provider, ex))
        }
    }

    private suspend fun <T> executeWithRouting(
        prefs: UserPreferences,
        block: suspend (EngineProvider) -> T
    ): Result<T> {
        val candidates = buildCandidateOrder(prefs)
        if (candidates.isEmpty()) {
            return Result.failure(MissingApiKeyException("Add a Gemini or Groq API key in Settings to start translating."))
        }

        val now = System.currentTimeMillis()
        val state = _cooldownState.value
        val activeCandidates = candidates.filter { provider ->
            when (provider) {
                EngineProvider.GEMINI -> state.geminiCooldownUntilMs <= now
                EngineProvider.GROQ -> state.groqCooldownUntilMs <= now
                EngineProvider.CACHE -> false
            }
        }.ifEmpty {
            // If all configured providers are cooling down, still try the primary once to avoid hard lockouts.
            listOf(candidates.first())
        }

        var lastError: Throwable? = null
        for (provider in activeCandidates) {
            try {
                val result = withTimeout(REQUEST_TIMEOUT_MS) {
                    block(provider)
                }
                _cooldownState.update {
                    it.copy(
                        lastUsedProvider = provider,
                        lastErrorSummary = null,
                        geminiCooldownUntilMs = if (provider == EngineProvider.GEMINI) 0L else it.geminiCooldownUntilMs,
                        groqCooldownUntilMs = if (provider == EngineProvider.GROQ) 0L else it.groqCooldownUntilMs
                    )
                }
                return Result.success(result)
            } catch (ex: Exception) {
                if (ex is CancellationException && ex !is TimeoutCancellationException) throw ex
                lastError = ex
                val shouldCooldown = shouldTriggerCooldown(ex)
                val summary = humanReadableError(provider, ex)
                if (shouldCooldown) {
                    markCooldown(provider, summary)
                } else {
                    _cooldownState.update { it.copy(lastErrorSummary = summary) }
                }
            }
        }

        val fallbackMsg = lastError?.let {
            if (it is MissingApiKeyException) it.message ?: "Missing API key"
            else "All AI engines failed. ${it.message ?: "Check your connection or API keys."}"
        } ?: "Translation failed."
        return Result.failure(IllegalStateException(fallbackMsg))
    }

    private fun buildCandidateOrder(prefs: UserPreferences): List<EngineProvider> {
        val hasGemini = prefs.geminiApiKey.isNotBlank()
        val hasGroq = prefs.groqApiKey.isNotBlank()
        val ordered = when (prefs.routingMode) {
            EngineRoutingMode.SMART_AUTO -> listOf(EngineProvider.GEMINI, EngineProvider.GROQ)
            EngineRoutingMode.SPEED_FIRST -> listOf(EngineProvider.GROQ, EngineProvider.GEMINI)
            EngineRoutingMode.GEMINI_ONLY -> listOf(EngineProvider.GEMINI)
            EngineRoutingMode.GROQ_ONLY -> listOf(EngineProvider.GROQ)
        }
        return ordered.filter {
            (it == EngineProvider.GEMINI && hasGemini) || (it == EngineProvider.GROQ && hasGroq)
        }
    }

    private suspend fun callProvider(
        provider: EngineProvider,
        systemPrompt: String,
        userText: String,
        prefs: UserPreferences
    ): String {
        return when (provider) {
            EngineProvider.GEMINI -> {
                val response = geminiApi.generateContent(
                    model = prefs.geminiModel.trim().removePrefix("models/").ifEmpty { UserPreferences.DEFAULT_GEMINI_MODEL },
                    apiKey = prefs.geminiApiKey.trim(),
                    request = GeminiRequest(
                        systemInstruction = GeminiContent(parts = listOf(GeminiPart(systemPrompt))),
                        contents = listOf(
                            GeminiContent(role = "user", parts = listOf(GeminiPart(userText)))
                        ),
                        generationConfig = GeminiGenerationConfig(
                            temperature = 0.4f,
                            responseMimeType = "application/json"
                        )
                    )
                )
                response.error?.message?.let { throw IllegalStateException(it) }
                response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text
                    ?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Empty Gemini response")
            }

            EngineProvider.GROQ -> {
                val response = groqApi.createChatCompletion(
                    authorization = "Bearer ${prefs.groqApiKey.trim()}",
                    request = GroqRequest(
                        model = prefs.groqModel.trim().ifEmpty { UserPreferences.DEFAULT_GROQ_MODEL },
                        messages = listOf(
                            GroqMessage(role = "system", content = systemPrompt),
                            GroqMessage(role = "user", content = userText)
                        ),
                        temperature = 0.4f
                    )
                )
                response.error?.message?.let { throw IllegalStateException(it) }
                response.choices.firstOrNull()?.message?.content
                    ?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Empty Groq response")
            }

            EngineProvider.CACHE -> throw IllegalStateException("Cache is not a remote provider")
        }
    }

    private fun parseTranslation(rawText: String, defaultTone: TranslationTone): ParsedTranslationJson {
        val cleaned = extractJsonObject(rawText)
        val parsed = json.decodeFromString(ParsedTranslationJson.serializer(), cleaned)
        val primary = parsed.primaryTranslation.ifBlank {
            parsed.tones?.get(defaultTone).orEmpty()
        }
        if (primary.isBlank()) {
            throw IllegalStateException("AI returned empty translation JSON")
        }
        val safeTones = parsed.tones?.let { t ->
            ToneVariants(
                casual = t.casual.ifBlank { primary },
                polite = t.polite.ifBlank { primary },
                shortSlang = t.shortSlang.ifBlank { primary },
                warm = t.warm.ifBlank { primary }
            )
        } ?: ToneVariants(primary, primary, primary, primary)
        return parsed.copy(primaryTranslation = primary, tones = safeTones)
    }

    private fun parseMeaning(rawText: String): ParsedMeaningJson {
        val cleaned = extractJsonObject(rawText)
        val parsed = json.decodeFromString(ParsedMeaningJson.serializer(), cleaned)
        if (parsed.naturalMeaning.isBlank()) {
            throw IllegalStateException("AI returned empty meaning JSON")
        }
        val safeReplies = parsed.smartReplies
            .filter { it.label.isNotBlank() && it.text.isNotBlank() }
            .ifEmpty {
                listOf(
                    SmartReply("Chill", "Got it, thanks!"),
                    SmartReply("Friendly", "Sounds good bro!"),
                    SmartReply("Short", "Okay!")
                )
            }
        return parsed.copy(smartReplies = safeReplies)
    }

    /**
     * Strips accidental markdown code fences (```json ... ```) and extracts the outer JSON object
     * so minor LLM formatting quirks never crash kotlinx.serialization.
     */
    internal fun extractJsonObject(raw: String): String {
        var text = raw.trim()
        // Remove leading/trailing markdown fences if present.
        if (text.startsWith("```")) {
            text = text.removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .trim()
            val lastFence = text.lastIndexOf("```")
            if (lastFence != -1) {
                text = text.substring(0, lastFence).trim()
            }
        }
        val firstBrace = text.indexOf('{')
        val lastBrace = text.lastIndexOf('}')
        if (firstBrace != -1 && lastBrace > firstBrace) {
            return text.substring(firstBrace, lastBrace + 1)
        }
        return text
    }

    private fun shouldTriggerCooldown(ex: Exception): Boolean = when (ex) {
        is HttpException -> ex.code() == 429 || ex.code() in 500..599
        is TimeoutCancellationException -> true
        is IOException -> true
        is kotlinx.serialization.SerializationException -> true
        else -> true
    }

    private fun markCooldown(provider: EngineProvider, summary: String) {
        val until = System.currentTimeMillis() + COOLDOWN_DURATION_MS
        _cooldownState.update { state ->
            when (provider) {
                EngineProvider.GEMINI -> state.copy(
                    geminiCooldownUntilMs = until,
                    lastErrorSummary = summary
                )
                EngineProvider.GROQ -> state.copy(
                    groqCooldownUntilMs = until,
                    lastErrorSummary = summary
                )
                EngineProvider.CACHE -> state
            }
        }
    }

    private fun clearCooldown(provider: EngineProvider) {
        _cooldownState.update { state ->
            when (provider) {
                EngineProvider.GEMINI -> state.copy(geminiCooldownUntilMs = 0L)
                EngineProvider.GROQ -> state.copy(groqCooldownUntilMs = 0L)
                EngineProvider.CACHE -> state
            }
        }
    }

    private fun humanReadableError(provider: EngineProvider, ex: Exception): String {
        return when (ex) {
            is HttpException -> when (ex.code()) {
                400 -> "${provider.displayName}: Invalid request or model name (HTTP 400)"
                401, 403 -> "${provider.displayName}: Invalid or unauthorized API key (HTTP ${ex.code()})"
                404 -> "${provider.displayName}: Model not found (HTTP 404)"
                429 -> "${provider.displayName}: Rate limit hit (HTTP 429) • 60s cooldown"
                in 500..599 -> "${provider.displayName}: Server error (HTTP ${ex.code()}) • 60s cooldown"
                else -> "${provider.displayName}: HTTP ${ex.code()}"
            }
            is TimeoutCancellationException -> "${provider.displayName}: Timed out after 6s"
            is IOException -> "${provider.displayName}: Network error"
            is kotlinx.serialization.SerializationException -> "${provider.displayName}: Malformed JSON response"
            else -> "${provider.displayName}: ${ex.message ?: "Unexpected error"}"
        }
    }

    class MissingApiKeyException(message: String) : Exception(message)

    companion object {
        const val REQUEST_TIMEOUT_MS = 6_000L
        const val COOLDOWN_DURATION_MS = 60_000L
    }
}

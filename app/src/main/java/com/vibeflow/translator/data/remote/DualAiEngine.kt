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
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/**
 * Dual-API AI engine supporting Gemini + Groq with:
 * - Ultra-compact prompts + Eco 1-tone mode + output token caps
 * - Low reasoning effort on Groq gpt-oss models (with safe retry)
 * - Live /models auto-discovery on HTTP 404/timeout
 * - 60-second in-memory cooldown circuit breaker
 * - Resilient markdown-fence stripping & compact/legacy JSON parser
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
        ecoMode: Boolean,
        prefs: UserPreferences,
        onModelResolved: (suspend (EngineProvider, String) -> Unit)? = null
    ): Result<TranslationResult> {
        val systemPrompt = if (ecoMode) {
            PromptTemplates.ecoTranslateSystemPrompt(targetLanguage, defaultTone)
        } else {
            PromptTemplates.outgoingTranslateSystemPrompt(targetLanguage)
        }
        val maxTokens = if (ecoMode) MAX_TOKENS_ECO else MAX_TOKENS_MULTI_TONE

        return executeWithRouting(prefs) { provider ->
            val start = System.currentTimeMillis()
            val (rawJson, _) = callProviderWithAutoDiscovery(
                provider = provider,
                systemPrompt = systemPrompt,
                userText = text,
                apiKey = if (provider == EngineProvider.GEMINI) prefs.geminiApiKey else prefs.groqApiKey,
                preferredModel = if (provider == EngineProvider.GEMINI) prefs.geminiModel else prefs.groqModel,
                temperature = 0.35f,
                maxTokens = maxTokens,
                onModelResolved = onModelResolved
            )
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val parsed = parseTranslation(rawJson, defaultTone)
            TranslationResult(
                originalText = text,
                targetLanguage = targetLanguage,
                detectedLanguage = parsed.detectedLanguage.ifBlank { "Auto" },
                primaryTranslation = parsed.primaryTranslation,
                tones = parsed.tones,
                engineUsed = provider,
                latencyMs = latency,
                fromCache = false,
                isEcoResult = ecoMode
            )
        }
    }

    suspend fun decodeMeaning(
        text: String,
        explanationLanguage: ExplanationLanguage,
        prefs: UserPreferences,
        onModelResolved: (suspend (EngineProvider, String) -> Unit)? = null
    ): Result<MeaningResult> {
        val systemPrompt = PromptTemplates.incomingMeaningSystemPrompt(explanationLanguage)
        return executeWithRouting(prefs) { provider ->
            val start = System.currentTimeMillis()
            val (rawJson, _) = callProviderWithAutoDiscovery(
                provider = provider,
                systemPrompt = systemPrompt,
                userText = text,
                apiKey = if (provider == EngineProvider.GEMINI) prefs.geminiApiKey else prefs.groqApiKey,
                preferredModel = if (provider == EngineProvider.GEMINI) prefs.geminiModel else prefs.groqModel,
                temperature = 0.35f,
                maxTokens = MAX_TOKENS_MEANING,
                onModelResolved = onModelResolved
            )
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            val parsed = parseMeaning(rawJson)
            MeaningResult(
                originalText = text,
                explanationLanguage = explanationLanguage.label,
                detectedLanguage = parsed.detectedLanguage.ifBlank { "Auto" },
                naturalMeaning = parsed.naturalMeaning,
                slangNote = parsed.slangNote,
                detectedVibe = parsed.detectedVibe,
                smartReplies = parsed.smartReplies,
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
            val (_, resolvedModel) = withTimeout(VERIFY_TIMEOUT_MS) {
                callProviderWithAutoDiscovery(
                    provider = provider,
                    systemPrompt = PromptTemplates.verifyPingSystemPrompt,
                    userText = "JSON:{\"ok\":1}",
                    apiKey = trimmedKey,
                    preferredModel = cleanModel,
                    temperature = 0f,
                    maxTokens = MAX_TOKENS_VERIFY,
                    onModelResolved = null
                )
            }
            val latency = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            clearCooldown(provider)
            val label = resolvedModel.ifBlank { cleanModel }
            KeyVerifyResult(
                provider = provider,
                success = true,
                latencyMs = latency,
                message = "Connected • $label (${latency}ms)",
                resolvedModel = label
            )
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

    private suspend fun callProviderWithAutoDiscovery(
        provider: EngineProvider,
        systemPrompt: String,
        userText: String,
        apiKey: String,
        preferredModel: String,
        temperature: Float,
        maxTokens: Int,
        onModelResolved: (suspend (EngineProvider, String) -> Unit)?
    ): Pair<String, String> {
        val trimmedKey = apiKey.trim()
        val initialModel = preferredModel.trim().removePrefix("models/").ifEmpty {
            if (provider == EngineProvider.GEMINI) UserPreferences.DEFAULT_GEMINI_MODEL
            else UserPreferences.DEFAULT_GROQ_MODEL
        }

        val tried = mutableSetOf<String>()
        var lastError: Exception

        try {
            tried.add(initialModel)
            val text = callSingleModel(provider, trimmedKey, initialModel, systemPrompt, userText, temperature, maxTokens)
            return text to initialModel
        } catch (ex: Exception) {
            if (ex is CancellationException && ex !is TimeoutCancellationException) throw ex
            lastError = ex
            if (!isModelUnavailableError(ex) && ex !is SocketTimeoutException) {
                throw ex
            }
        }

        val discovered = discoverCandidateModels(provider, trimmedKey)
            .filter { it !in tried }
            .take(MAX_FALLBACK_MODELS)

        for (candidate in discovered) {
            tried.add(candidate)
            try {
                val text = callSingleModel(provider, trimmedKey, candidate, systemPrompt, userText, temperature, maxTokens)
                onModelResolved?.invoke(provider, candidate)
                return text to candidate
            } catch (ex: Exception) {
                if (ex is CancellationException && ex !is TimeoutCancellationException) throw ex
                lastError = ex
                if (ex is HttpException && (ex.code() == 401 || ex.code() == 403)) {
                    throw ex
                }
            }
        }

        throw lastError
    }

    private suspend fun callSingleModel(
        provider: EngineProvider,
        apiKey: String,
        model: String,
        systemPrompt: String,
        userText: String,
        temperature: Float,
        maxTokens: Int
    ): String {
        return when (provider) {
            EngineProvider.GEMINI -> {
                val response = geminiApi.generateContent(
                    model = model.removePrefix("models/"),
                    apiKey = apiKey,
                    request = GeminiRequest(
                        systemInstruction = GeminiContent(parts = listOf(GeminiPart(systemPrompt))),
                        contents = listOf(
                            GeminiContent(role = "user", parts = listOf(GeminiPart(userText)))
                        ),
                        generationConfig = GeminiGenerationConfig(
                            temperature = temperature,
                            responseMimeType = "application/json",
                            maxOutputTokens = maxTokens
                        )
                    )
                )
                response.error?.message?.let { throw IllegalStateException(it) }
                response.candidates.firstOrNull()?.content?.parts?.firstOrNull()?.text
                    ?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Empty Gemini response")
            }

            EngineProvider.GROQ -> {
                val auth = "Bearer $apiKey"
                val messages = listOf(
                    GroqMessage(role = "system", content = systemPrompt),
                    GroqMessage(role = "user", content = userText)
                )
                // Minimize hidden reasoning tokens on gpt-oss models to save free-tier quota.
                val initialReasoningEffort = if (model.lowercase().contains("gpt-oss")) "low" else null
                val request = GroqRequest(
                    model = model,
                    messages = messages,
                    temperature = temperature,
                    responseFormat = GroqResponseFormat("json_object"),
                    maxTokens = maxTokens,
                    reasoningEffort = initialReasoningEffort
                )
                val response = try {
                    groqApi.createChatCompletion(authorization = auth, request = request)
                } catch (ex: HttpException) {
                    if (ex.code() == 400) {
                        val bodyText = readErrorBody(ex).lowercase()
                        val dropFormat = bodyText.contains("response_format") || bodyText.contains("json_object") || bodyText.contains("json mode")
                        val dropReasoning = bodyText.contains("reasoning_effort")
                        if (dropFormat || dropReasoning) {
                            groqApi.createChatCompletion(
                                authorization = auth,
                                request = request.copy(
                                    responseFormat = if (dropFormat) null else request.responseFormat,
                                    reasoningEffort = if (dropReasoning) null else request.reasoningEffort
                                )
                            )
                        } else {
                            throw ex
                        }
                    } else {
                        throw ex
                    }
                }
                response.error?.message?.let { throw IllegalStateException(it) }
                response.choices.firstOrNull()?.message?.content
                    ?.takeIf { it.isNotBlank() }
                    ?: throw IllegalStateException("Empty Groq response")
            }

            EngineProvider.CACHE -> throw IllegalStateException("Cache is not a remote provider")
        }
    }

    private suspend fun discoverCandidateModels(provider: EngineProvider, apiKey: String): List<String> {
        val live = try {
            when (provider) {
                EngineProvider.GEMINI -> rankGeminiModels(geminiApi.listModels(apiKey).models)
                EngineProvider.GROQ -> rankGroqModels(groqApi.listModels("Bearer $apiKey").data)
                EngineProvider.CACHE -> emptyList()
            }
        } catch (_: Exception) {
            emptyList()
        }

        val staticFallbacks = when (provider) {
            EngineProvider.GEMINI -> GEMINI_FALLBACK_MODELS
            EngineProvider.GROQ -> GROQ_FALLBACK_MODELS
            EngineProvider.CACHE -> emptyList()
        }

        return (live + staticFallbacks).distinct()
    }

    internal fun rankGeminiModels(models: List<GeminiModelInfo>): List<String> {
        val excludedTokens = listOf(
            "embedding", "imagen", "veo", "tts", "audio", "aqa", "robotics",
            "computer-use", "learnlm", "native-audio", "live", "gemma", "deep-research"
        )
        return models
            .filter { info ->
                val methods = info.supportedGenerationMethods
                val id = info.name.removePrefix("models/").lowercase()
                methods.any { it.equals("generateContent", ignoreCase = true) } &&
                    id.startsWith("gemini") &&
                    excludedTokens.none { id.contains(it) }
            }
            .map { it.name.removePrefix("models/") }
            .distinct()
            .sortedBy { id ->
                val lower = id.lowercase()
                when {
                    lower == "gemini-flash-lite-latest" -> 0
                    lower == "gemini-3.5-flash-lite" -> 1
                    lower.contains("flash-lite") && !lower.contains("exp") -> 2
                    lower == "gemini-flash-latest" -> 3
                    lower.contains("flash") && !lower.contains("exp") && !lower.contains("preview") && !lower.contains("thinking") -> 4
                    lower.contains("flash") && !lower.contains("thinking") -> 5
                    lower.contains("pro") && !lower.contains("exp") -> 6
                    else -> 7
                }
            }
    }

    internal fun rankGroqModels(models: List<GroqModelInfo>): List<String> {
        val excludedTokens = listOf(
            "whisper", "tts", "orpheus", "guard", "safeguard", "embed",
            "rerank", "playai", "compound", "vision-preview", "distil-whisper"
        )
        return models
            .filter { info ->
                val id = info.id.lowercase()
                info.active && id.isNotBlank() && excludedTokens.none { id.contains(it) }
            }
            .map { it.id }
            .distinct()
            .sortedBy { id ->
                val lower = id.lowercase()
                when {
                    lower == "openai/gpt-oss-20b" -> 0
                    lower == "openai/gpt-oss-120b" -> 1
                    lower == "llama-3.1-8b-instant" -> 2
                    lower == "llama-3.3-70b-versatile" -> 3
                    lower.startsWith("qwen/") -> 4
                    lower.contains("instant") || lower.contains("20b") || lower.contains("8b") -> 5
                    else -> 6
                }
            }
    }

    private fun isModelUnavailableError(ex: Exception): Boolean {
        if (ex is HttpException) {
            if (ex.code() == 404) return true
            if (ex.code() == 400) {
                val body = readErrorBody(ex).lowercase()
                return body.contains("model") && (
                    body.contains("not found") ||
                        body.contains("does not exist") ||
                        body.contains("decommission") ||
                        body.contains("deprecated") ||
                        body.contains("not supported") ||
                        body.contains("no longer available")
                    )
            }
        }
        return false
    }

    internal data class NormalizedTranslation(
        val detectedLanguage: String,
        val primaryTranslation: String,
        val tones: ToneVariants
    )

    internal data class NormalizedMeaning(
        val detectedLanguage: String,
        val naturalMeaning: String,
        val slangNote: String?,
        val detectedVibe: String?,
        val smartReplies: List<SmartReply>
    )

    internal fun parseTranslation(rawText: String, defaultTone: TranslationTone): NormalizedTranslation {
        val cleaned = extractJsonObject(rawText)
        val parsed = json.decodeFromString(ParsedTranslationJson.serializer(), cleaned)
        val lang = parsed.d?.takeIf { it.isNotBlank() }
            ?: parsed.detectedLanguage.ifBlank { "Auto" }

        val single = parsed.t?.takeIf { it.isNotBlank() }
            ?: parsed.primaryTranslation.takeIf { it.isNotBlank() }

        val c = parsed.c?.takeIf { it.isNotBlank() } ?: parsed.tones?.casual?.takeIf { it.isNotBlank() }
        val p = parsed.p?.takeIf { it.isNotBlank() } ?: parsed.tones?.polite?.takeIf { it.isNotBlank() }
        val s = parsed.s?.takeIf { it.isNotBlank() } ?: parsed.tones?.shortSlang?.takeIf { it.isNotBlank() }
        val w = parsed.w?.takeIf { it.isNotBlank() } ?: parsed.tones?.warm?.takeIf { it.isNotBlank() }

        val fallback = single ?: listOfNotNull(c, p, s, w).firstOrNull()
            ?: throw IllegalStateException("AI returned empty translation JSON")

        val safeTones = ToneVariants(
            casual = c ?: fallback,
            polite = p ?: fallback,
            shortSlang = s ?: fallback,
            warm = w ?: fallback
        )
        val primary = if (single != null && c == null && p == null && s == null && w == null) {
            single
        } else {
            safeTones.get(defaultTone)
        }
        return NormalizedTranslation(
            detectedLanguage = lang,
            primaryTranslation = primary,
            tones = safeTones
        )
    }

    internal fun parseMeaning(rawText: String): NormalizedMeaning {
        val cleaned = extractJsonObject(rawText)
        val parsed = json.decodeFromString(ParsedMeaningJson.serializer(), cleaned)
        val lang = parsed.d?.takeIf { it.isNotBlank() }
            ?: parsed.detectedLanguage.ifBlank { "Auto" }
        val meaning = parsed.m?.takeIf { it.isNotBlank() }
            ?: parsed.naturalMeaning.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("AI returned empty meaning JSON")
        val slang = (parsed.s ?: parsed.slangNote)?.takeIf {
            it.isNotBlank() && !it.equals("null", ignoreCase = true)
        }
        val vibe = (parsed.v ?: parsed.detectedVibe)?.takeIf {
            it.isNotBlank() && !it.equals("null", ignoreCase = true)
        }
        val compactReplies = parsed.r?.map { SmartReply(it.l.trim(), it.t.trim()) }
        val replies = (compactReplies ?: parsed.smartReplies)
            .filter { it.label.isNotBlank() && it.text.isNotBlank() }
            .take(3)
            .ifEmpty {
                listOf(
                    SmartReply("Chill", "Got it, thanks!"),
                    SmartReply("Friendly", "Sounds good bro!"),
                    SmartReply("Short", "Okay!")
                )
            }
        return NormalizedMeaning(
            detectedLanguage = lang,
            naturalMeaning = meaning,
            slangNote = slang,
            detectedVibe = vibe,
            smartReplies = replies
        )
    }

    internal fun extractJsonObject(raw: String): String {
        var text = raw.trim()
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

    private fun readErrorBody(ex: HttpException): String {
        return try {
            ex.response()?.errorBody()?.string().orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun extractServerErrorMessage(ex: HttpException): String? {
        val raw = readErrorBody(ex).trim()
        if (raw.isEmpty()) return null
        return try {
            val obj = json.parseToJsonElement(raw).jsonObject
            obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
                ?.takeIf { it.isNotBlank() }
                ?.take(120)
        } catch (_: Exception) {
            null
        }
    }

    private fun humanReadableError(provider: EngineProvider, ex: Exception): String {
        return when (ex) {
            is HttpException -> {
                val detail = extractServerErrorMessage(ex)
                when (ex.code()) {
                    400 -> "${provider.displayName}: ${detail ?: "Invalid request or model name (HTTP 400)"}"
                    401, 403 -> "${provider.displayName}: ${detail ?: "Invalid or unauthorized API key (HTTP ${ex.code()})"}"
                    404 -> "${provider.displayName}: ${detail ?: "No compatible free model found (HTTP 404)"}"
                    429 -> "${provider.displayName}: Rate limit hit (HTTP 429) • 60s cooldown"
                    in 500..599 -> "${provider.displayName}: Server error (HTTP ${ex.code()}) • 60s cooldown"
                    else -> "${provider.displayName}: ${detail ?: "HTTP ${ex.code()}"}"
                }
            }
            is TimeoutCancellationException, is SocketTimeoutException -> "${provider.displayName}: Timed out (slow response or connection)"
            is UnknownHostException -> "${provider.displayName}: No internet / DNS error"
            is SSLException -> "${provider.displayName}: SSL error (${ex.message?.take(60) ?: "handshake failed"})"
            is IOException -> "${provider.displayName}: Network error (${ex.message?.take(60) ?: ex.javaClass.simpleName})"
            is kotlinx.serialization.SerializationException -> "${provider.displayName}: Malformed JSON response"
            else -> "${provider.displayName}: ${ex.message ?: "Unexpected error"}"
        }
    }

    class MissingApiKeyException(message: String) : Exception(message)

    companion object {
        const val REQUEST_TIMEOUT_MS = 10_000L
        const val VERIFY_TIMEOUT_MS = 25_000L
        const val COOLDOWN_DURATION_MS = 60_000L
        private const val MAX_FALLBACK_MODELS = 4

        // Token caps protect free-tier daily quotas while leaving brief headroom for OSS reasoning.
        const val MAX_TOKENS_ECO = 160
        const val MAX_TOKENS_MULTI_TONE = 320
        const val MAX_TOKENS_MEANING = 380
        const val MAX_TOKENS_VERIFY = 64

        val GEMINI_FALLBACK_MODELS = listOf(
            "gemini-flash-lite-latest",
            "gemini-3.5-flash-lite",
            "gemini-flash-latest",
            "gemini-3.6-flash",
            "gemini-2.5-flash"
        )

        val GROQ_FALLBACK_MODELS = listOf(
            "openai/gpt-oss-20b",
            "openai/gpt-oss-120b",
            "qwen/qwen3.8-27b",
            "llama-3.1-8b-instant",
            "llama-3.3-70b-versatile"
        )
    }
}

package com.vibeflow.translator.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class EngineProvider(val displayName: String) {
    GEMINI("Gemini"),
    GROQ("Groq"),
    CACHE("Cache")
}

@Serializable
enum class EngineRoutingMode(val label: String, val subtitle: String) {
    SMART_AUTO("Smart Auto", "Gemini primary → Groq fallback"),
    SPEED_FIRST("Speed First", "Groq ultra-fast → Gemini fallback"),
    GEMINI_ONLY("Gemini Only", "Always use Google Gemini"),
    GROQ_ONLY("Groq Only", "Always use Groq Cloud")
}

@Serializable
enum class TranslationTone(val apiKey: String, val label: String) {
    CASUAL("casual", "Casual"),
    POLITE("polite", "Polite"),
    SHORT_SLANG("short_slang", "Short"),
    WARM("warm", "Warm")
}

@Serializable
enum class ThemePreference(val label: String) {
    DARK("Obsidian Dark"),
    LIGHT("Clean Light"),
    SYSTEM("System Default")
}

@Serializable
enum class BubbleSizePreset(val label: String, val sizeDp: Int) {
    SMALL("Small", 42),
    MEDIUM("Medium", 48),
    LARGE("Large", 56)
}

@Serializable
enum class ExplanationLanguage(val code: String, val label: String, val promptInstruction: String) {
    HINGLISH(
        code = "hinglish",
        label = "Hinglish",
        promptInstruction = "natural conversational Hinglish written in the Roman/Latin alphabet (how young Indians text friends)"
    ),
    HINDI(
        code = "hindi",
        label = "Hindi",
        promptInstruction = "natural, everyday Hindi written in Devanagari script (not overly formal Sanskritized Hindi)"
    ),
    ENGLISH(
        code = "english",
        label = "English",
        promptInstruction = "clear, simple, conversational English"
    )
}

@Serializable
enum class RecordType {
    TRANSLATE,
    MEANING
}

@Serializable
data class ToneVariants(
    val casual: String,
    val polite: String,
    @SerialName("short_slang")
    val shortSlang: String,
    val warm: String
) {
    fun get(tone: TranslationTone): String = when (tone) {
        TranslationTone.CASUAL -> casual
        TranslationTone.POLITE -> polite
        TranslationTone.SHORT_SLANG -> shortSlang
        TranslationTone.WARM -> warm
    }
}

@Serializable
data class SmartReply(
    val label: String,
    val text: String
)

data class TranslationResult(
    val originalText: String,
    val targetLanguage: String,
    val detectedLanguage: String,
    val primaryTranslation: String,
    val tones: ToneVariants,
    val engineUsed: EngineProvider,
    val latencyMs: Long,
    val fromCache: Boolean,
    val isEcoResult: Boolean = false
)

data class MeaningResult(
    val originalText: String,
    val explanationLanguage: String,
    val detectedLanguage: String,
    val naturalMeaning: String,
    val slangNote: String?,
    val detectedVibe: String?,
    val smartReplies: List<SmartReply>,
    val engineUsed: EngineProvider,
    val latencyMs: Long
)

sealed class AiOperationResult<out T> {
    data class Success<T>(val data: T) : AiOperationResult<T>()
    data class PrivacyBlocked(val reasons: List<String>) : AiOperationResult<Nothing>()
    data class Error(val message: String, val missingKeys: Boolean = false) : AiOperationResult<Nothing>()
}

data class EngineCooldownState(
    val geminiCooldownUntilMs: Long = 0L,
    val groqCooldownUntilMs: Long = 0L,
    val lastUsedProvider: EngineProvider? = null,
    val lastErrorSummary: String? = null
) {
    fun geminiCooldownRemainingSec(nowMs: Long = System.currentTimeMillis()): Int =
        ((geminiCooldownUntilMs - nowMs).coerceAtLeast(0L) / 1000L).toInt()

    fun groqCooldownRemainingSec(nowMs: Long = System.currentTimeMillis()): Int =
        ((groqCooldownUntilMs - nowMs).coerceAtLeast(0L) / 1000L).toInt()
}

data class KeyVerifyResult(
    val provider: EngineProvider,
    val success: Boolean,
    val latencyMs: Long,
    val message: String,
    val resolvedModel: String? = null
)

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val geminiApiKey: String = "",
    val groqApiKey: String = "",
    val geminiModel: String = DEFAULT_GEMINI_MODEL,
    val groqModel: String = DEFAULT_GROQ_MODEL,
    val routingMode: EngineRoutingMode = EngineRoutingMode.SMART_AUTO,
    val defaultTone: TranslationTone = TranslationTone.CASUAL,
    val targetLanguage: String = "English",
    val explanationLanguage: ExplanationLanguage = ExplanationLanguage.HINGLISH,
    val privacyShieldEnabled: Boolean = true,
    val ecoModeEnabled: Boolean = true,
    val bubbleEnabled: Boolean = false,
    val bubbleSize: BubbleSizePreset = BubbleSizePreset.MEDIUM,
    val bubbleIdleOpacity: Float = 0.45f,
    val bubbleAutoHideDelaySec: Int = 4,
    val themePreference: ThemePreference = ThemePreference.DARK,
    val whitelistedPackages: Set<String> = DEFAULT_CHAT_PACKAGES,
    val privacyBlocksCount: Int = 0
) {
    val hasAnyApiKey: Boolean get() = geminiApiKey.isNotBlank() || groqApiKey.isNotBlank()

    companion object {
        const val DEFAULT_GEMINI_MODEL = "gemini-flash-lite-latest"
        const val DEFAULT_GROQ_MODEL = "openai/gpt-oss-20b"
        const val GROQ_FAST_MODEL = "openai/gpt-oss-120b"

        val DEFAULT_CHAT_PACKAGES = setOf(
            "com.whatsapp",
            "com.whatsapp.w4b",
            "com.instagram.android",
            "org.telegram.messenger",
            "org.thunderdog.challegram",
            "com.snapchat.android",
            "com.discord",
            "com.twitter.android",
            "com.facebook.orca",
            "com.google.android.apps.messaging"
        )
    }
}

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val isChatAppPreset: Boolean,
    val isWhitelisted: Boolean
)

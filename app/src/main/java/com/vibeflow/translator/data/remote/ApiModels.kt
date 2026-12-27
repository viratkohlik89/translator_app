package com.vibeflow.translator.data.remote

import com.vibeflow.translator.domain.model.SmartReply
import com.vibeflow.translator.domain.model.ToneVariants
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// --- Gemini API DTOs ---

@Serializable
data class GeminiRequest(
    @SerialName("system_instruction")
    val systemInstruction: GeminiContent? = null,
    val contents: List<GeminiContent>,
    val generationConfig: GeminiGenerationConfig
)

@Serializable
data class GeminiContent(
    val role: String? = null,
    val parts: List<GeminiPart>
)

@Serializable
data class GeminiPart(
    val text: String
)

@Serializable
data class GeminiGenerationConfig(
    val temperature: Float = 0.4f,
    val responseMimeType: String = "application/json",
    val maxOutputTokens: Int? = null
)

@Serializable
data class GeminiResponse(
    val candidates: List<GeminiCandidate> = emptyList(),
    val error: GeminiError? = null
)

@Serializable
data class GeminiCandidate(
    val content: GeminiContent? = null
)

@Serializable
data class GeminiError(
    val code: Int? = null,
    val message: String? = null
)

@Serializable
data class GeminiModelsListResponse(
    val models: List<GeminiModelInfo> = emptyList()
)

@Serializable
data class GeminiModelInfo(
    val name: String = "",
    val supportedGenerationMethods: List<String> = emptyList()
)

// --- Groq (OpenAI-compatible) API DTOs ---

@Serializable
data class GroqRequest(
    val model: String,
    val messages: List<GroqMessage>,
    val temperature: Float = 0.4f,
    @SerialName("response_format")
    val responseFormat: GroqResponseFormat? = GroqResponseFormat("json_object"),
    @SerialName("max_tokens")
    val maxTokens: Int? = null,
    @SerialName("reasoning_effort")
    val reasoningEffort: String? = null
)

@Serializable
data class GroqMessage(
    val role: String,
    val content: String
)

@Serializable
data class GroqResponseFormat(
    val type: String
)

@Serializable
data class GroqResponse(
    val choices: List<GroqChoice> = emptyList(),
    val error: GroqError? = null
)

@Serializable
data class GroqChoice(
    val message: GroqMessage? = null
)

@Serializable
data class GroqError(
    val message: String? = null,
    val type: String? = null
)

@Serializable
data class GroqModelsListResponse(
    val data: List<GroqModelInfo> = emptyList()
)

@Serializable
data class GroqModelInfo(
    val id: String = "",
    val active: Boolean = true
)

// --- Compact & Legacy-Compatible Parsed AI Output DTOs ---

@Serializable
data class ParsedTranslationJson(
    // Compact single-tone / multi-tone keys
    val d: String? = null,
    val t: String? = null,
    val c: String? = null,
    val p: String? = null,
    val s: String? = null,
    val w: String? = null,
    // Legacy full-key fallback
    @SerialName("detected_language")
    val detectedLanguage: String = "Auto",
    @SerialName("primary_translation")
    val primaryTranslation: String = "",
    val tones: ToneVariants? = null
)

@Serializable
data class CompactSmartReply(
    val l: String = "",
    val t: String = ""
)

@Serializable
data class ParsedMeaningJson(
    // Compact keys
    val d: String? = null,
    val m: String? = null,
    val s: String? = null,
    val v: String? = null,
    val r: List<CompactSmartReply>? = null,
    // Legacy full-key fallback
    @SerialName("detected_language")
    val detectedLanguage: String = "Auto",
    @SerialName("natural_meaning")
    val naturalMeaning: String = "",
    @SerialName("slang_note")
    val slangNote: String? = null,
    @SerialName("detected_vibe")
    val detectedVibe: String? = null,
    @SerialName("smart_replies")
    val smartReplies: List<SmartReply> = emptyList()
)

package com.vibeflow.translator.data.remote

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class DualAiEngineTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private fun engine(): DualAiEngine = DualAiEngine(
        geminiApi = object : GeminiApiService {
            override suspend fun listModels(apiKey: String): GeminiModelsListResponse =
                GeminiModelsListResponse()

            override suspend fun generateContent(
                model: String,
                apiKey: String,
                request: GeminiRequest
            ): GeminiResponse = error("Not used in parsing test")
        },
        groqApi = object : GroqApiService {
            override suspend fun listModels(authorization: String): GroqModelsListResponse =
                GroqModelsListResponse()

            override suspend fun createChatCompletion(
                authorization: String,
                request: GroqRequest
            ): GroqResponse = error("Not used in parsing test")
        },
        json = json
    )

    @Test
    fun stripsMarkdownCodeFencesBeforeJsonParsing() {
        val raw = """
            ```json
            {
              "detected_language": "Hinglish",
              "primary_translation": "Yo bro, what's up?",
              "tones": {
                "casual": "Yo bro, what's up?",
                "polite": "Hey, how are you doing?",
                "short_slang": "Wyd bro?",
                "warm": "Hey man! How have you been?"
              }
            }
            ```
        """.trimIndent()

        val extracted = engine().extractJsonObject(raw)
        val parsed = json.decodeFromString(ParsedTranslationJson.serializer(), extracted)

        assertEquals("Hinglish", parsed.detectedLanguage)
        assertEquals("Yo bro, what's up?", parsed.primaryTranslation)
        assertNotNull(parsed.tones)
        assertEquals("Wyd bro?", parsed.tones?.shortSlang)
    }

    @Test
    fun extractsJsonWrappedInExtraCommentary() {
        val raw = """Sure, here is the JSON: {"detected_language":"English","natural_meaning":"Pakka sach hai","slang_note":"No cap = no lie","detected_vibe":"Hyped","smart_replies":[{"label":"Chill","text":"Thanks bro!"}]} Hope that helps!"""
        val extracted = engine().extractJsonObject(raw)
        val parsed = json.decodeFromString(ParsedMeaningJson.serializer(), extracted)

        assertEquals("English", parsed.detectedLanguage)
        assertEquals("Pakka sach hai", parsed.naturalMeaning)
        assertEquals(1, parsed.smartReplies.size)
        assertEquals("Chill", parsed.smartReplies.first().label)
    }

    @Test
    fun ranksGeminiModelsPreferringFreeFlashVariants() {
        val models = listOf(
            GeminiModelInfo("models/text-embedding-004", listOf("embedContent")),
            GeminiModelInfo("models/gemini-3.6-flash", listOf("generateContent")),
            GeminiModelInfo("models/gemini-3.5-flash-lite", listOf("generateContent")),
            GeminiModelInfo("models/gemini-flash-latest", listOf("generateContent")),
            GeminiModelInfo("models/gemini-2.5-flash-tts", listOf("generateContent"))
        )
        val ranked = engine().rankGeminiModels(models)
        assertEquals(
            listOf("gemini-3.5-flash-lite", "gemini-flash-latest", "gemini-3.6-flash"),
            ranked
        )
    }

    @Test
    fun ranksGroqModelsExcludingAudioAndGuardModels() {
        val models = listOf(
            GroqModelInfo("whisper-large-v3-turbo", active = true),
            GroqModelInfo("openai/gpt-oss-safeguard-20b", active = true),
            GroqModelInfo("openai/gpt-oss-120b", active = true),
            GroqModelInfo("openai/gpt-oss-20b", active = true),
            GroqModelInfo("qwen/qwen3.8-27b", active = true),
            GroqModelInfo("inactive-model", active = false)
        )
        val ranked = engine().rankGroqModels(models)
        assertEquals(
            listOf("openai/gpt-oss-20b", "openai/gpt-oss-120b", "qwen/qwen3.8-27b"),
            ranked
        )
    }
}

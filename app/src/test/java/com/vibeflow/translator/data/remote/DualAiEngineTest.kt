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
            override suspend fun generateContent(
                model: String,
                apiKey: String,
                request: GeminiRequest
            ): GeminiResponse = error("Not used in parsing test")
        },
        groqApi = object : GroqApiService {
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
}

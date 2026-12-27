package com.vibeflow.translator.data.remote

import com.vibeflow.translator.domain.model.ExplanationLanguage
import com.vibeflow.translator.domain.model.TranslationTone

/**
 * Ultra-compact system prompts engineered to minimize free-tier input/output token usage
 * while preserving natural chat tone, slang decoding, and strict JSON output.
 */
object PromptTemplates {

    /**
     * Eco Mode (1-tone): ~40 input tokens, ~20 output tokens (~75% token reduction).
     */
    fun ecoTranslateSystemPrompt(
        targetLanguage: String,
        tone: TranslationTone
    ): String {
        val toneDesc = when (tone) {
            TranslationTone.CASUAL -> "casual chat"
            TranslationTone.POLITE -> "polite"
            TranslationTone.SHORT_SLANG -> "short slang"
            TranslationTone.WARM -> "warm friendly"
        }
        return "Translate chat (incl. Hinglish/slang) naturally into $targetLanguage ($toneDesc tone). Keep emojis. Strict JSON only: {\"d\":\"src lang\",\"t\":\"translation\"}"
    }

    /**
     * Full 4-tone Mode (no duplicate primary_translation field): ~65 input tokens.
     */
    fun outgoingTranslateSystemPrompt(
        targetLanguage: String
    ): String =
        "Translate chat (incl. Hinglish/slang) naturally into $targetLanguage. Keep emojis. Strict JSON only: {\"d\":\"src lang\",\"c\":\"casual\",\"p\":\"polite\",\"s\":\"short slang\",\"w\":\"warm\"}"

    /**
     * Incoming Meaning & Slang Decoder: ~75 input tokens.
     */
    fun incomingMeaningSystemPrompt(
        explanationLanguage: ExplanationLanguage
    ): String {
        val lang = when (explanationLanguage) {
            ExplanationLanguage.HINGLISH -> "Roman Hinglish"
            ExplanationLanguage.HINDI -> "simple Hindi"
            ExplanationLanguage.ENGLISH -> "simple English"
        }
        return "Decode chat/slang meaning in $lang. Strict JSON only: {\"d\":\"src lang\",\"m\":\"natural meaning\",\"s\":\"slang note or null\",\"v\":\"2-word vibe\",\"r\":[{\"l\":\"Chill\",\"t\":\"reply\"},{\"l\":\"Witty\",\"t\":\"reply\"},{\"l\":\"Short\",\"t\":\"reply\"}]}. Replies in sender's language."
    }

    val verifyPingSystemPrompt: String =
        "Return JSON only:{\"ok\":1}"
}

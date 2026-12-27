package com.vibeflow.translator.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CacheKeyTest {

    @Test
    fun normalizesCasePunctuationAndRepeatedLetters() {
        val k1 = TranslationRepository.buildCacheKey("  Kya   Kar Raha Hai!! ", "English")
        val k2 = TranslationRepository.buildCacheKey("kya kar raha hai", "english")
        assertEquals(k1, k2)

        val ok1 = TranslationRepository.buildCacheKey("okkkk.", "English")
        val ok2 = TranslationRepository.buildCacheKey("ok", "English")
        assertEquals(ok1, ok2)
    }

    @Test
    fun differentiatesTargetLanguagesAndModes() {
        val enKey = TranslationRepository.buildCacheKey("thik hu bhai", "English")
        val esKey = TranslationRepository.buildCacheKey("thik hu bhai", "Spanish")
        val meaningKey = TranslationRepository.buildMeaningCacheKey("no cap", "hinglish")
        assertNotEquals(enKey, esKey)
        assertNotEquals(enKey, meaningKey)
    }
}

package com.vibeflow.translator.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CacheKeyTest {

    @Test
    fun normalizesCaseAndExtraWhitespace() {
        val k1 = TranslationRepository.buildCacheKey("  Kya   Kar Raha Hai ", "English")
        val k2 = TranslationRepository.buildCacheKey("kya kar raha hai", "english")
        assertEquals(k1, k2)
    }

    @Test
    fun differentiatesTargetLanguages() {
        val enKey = TranslationRepository.buildCacheKey("thik hu bhai", "English")
        val esKey = TranslationRepository.buildCacheKey("thik hu bhai", "Spanish")
        assertNotEquals(enKey, esKey)
    }
}

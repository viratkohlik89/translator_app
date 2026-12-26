package com.vibeflow.translator.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "phrase_cache")
data class CacheEntity(
    @PrimaryKey
    @ColumnInfo(name = "cache_key")
    val cacheKey: String,
    @ColumnInfo(name = "original_text")
    val originalText: String,
    @ColumnInfo(name = "target_language")
    val targetLanguage: String,
    @ColumnInfo(name = "detected_language")
    val detectedLanguage: String,
    @ColumnInfo(name = "primary_translation")
    val primaryTranslation: String,
    @ColumnInfo(name = "tone_casual")
    val toneCasual: String,
    @ColumnInfo(name = "tone_polite")
    val tonePolite: String,
    @ColumnInfo(name = "tone_short_slang")
    val toneShortSlang: String,
    @ColumnInfo(name = "tone_warm")
    val toneWarm: String,
    @ColumnInfo(name = "hit_count")
    val hitCount: Int = 1,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
)

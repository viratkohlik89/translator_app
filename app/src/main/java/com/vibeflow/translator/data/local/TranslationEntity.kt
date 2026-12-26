package com.vibeflow.translator.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.vibeflow.translator.domain.model.RecordType

@Entity(
    tableName = "translation_history",
    indices = [
        Index(value = ["created_at"]),
        Index(value = ["is_favorite"])
    ]
)
data class TranslationEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "record_type")
    val recordType: String = RecordType.TRANSLATE.name,
    @ColumnInfo(name = "source_text")
    val sourceText: String,
    @ColumnInfo(name = "detected_language")
    val detectedLanguage: String,
    @ColumnInfo(name = "target_language")
    val targetLanguage: String,
    @ColumnInfo(name = "primary_result")
    val primaryResult: String,
    @ColumnInfo(name = "slang_note")
    val slangNote: String? = null,
    @ColumnInfo(name = "detected_vibe")
    val detectedVibe: String? = null,
    @ColumnInfo(name = "engine_used")
    val engineUsed: String,
    @ColumnInfo(name = "latency_ms")
    val latencyMs: Long,
    @ColumnInfo(name = "is_favorite")
    val isFavorite: Boolean = false,
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)

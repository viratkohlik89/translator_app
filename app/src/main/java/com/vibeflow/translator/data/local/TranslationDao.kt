package com.vibeflow.translator.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TranslationDao {

    // --- History ---
    @Query("SELECT * FROM translation_history ORDER BY created_at DESC")
    fun observeAllHistory(): Flow<List<TranslationEntity>>

    @Query("SELECT * FROM translation_history WHERE is_favorite = 1 ORDER BY created_at DESC")
    fun observeFavorites(): Flow<List<TranslationEntity>>

    @Query(
        """
        SELECT * FROM translation_history
        WHERE source_text LIKE '%' || :query || '%'
           OR primary_result LIKE '%' || :query || '%'
           OR detected_language LIKE '%' || :query || '%'
        ORDER BY created_at DESC
        """
    )
    fun searchHistory(query: String): Flow<List<TranslationEntity>>

    @Query(
        """
        SELECT * FROM translation_history
        WHERE is_favorite = 1 AND (
              source_text LIKE '%' || :query || '%'
           OR primary_result LIKE '%' || :query || '%'
           OR detected_language LIKE '%' || :query || '%'
        )
        ORDER BY created_at DESC
        """
    )
    fun searchFavorites(query: String): Flow<List<TranslationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entity: TranslationEntity): Long

    @Query("UPDATE translation_history SET is_favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM translation_history WHERE id = :id")
    suspend fun deleteHistoryById(id: Long)

    @Query("DELETE FROM translation_history WHERE is_favorite = 0")
    suspend fun clearNonFavoriteHistory()

    @Query("SELECT AVG(latency_ms) FROM translation_history WHERE latency_ms > 0 AND engine_used != 'CACHE'")
    fun observeAverageLatencyMs(): Flow<Double?>

    // --- Phrase Cache ---
    @Query("SELECT * FROM phrase_cache WHERE cache_key = :key LIMIT 1")
    suspend fun getCacheByKey(key: String): CacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCache(entity: CacheEntity)

    @Query("UPDATE phrase_cache SET hit_count = hit_count + 1, updated_at = :timestamp WHERE cache_key = :key")
    suspend fun incrementCacheHit(key: String, timestamp: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM phrase_cache")
    fun observeCacheCount(): Flow<Int>

    @Query("DELETE FROM phrase_cache")
    suspend fun clearCache()
}

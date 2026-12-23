package com.app.expense.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.app.expense.data.local.entity.KeywordLearningEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface KeywordLearningDao {

    @Query("SELECT * FROM keyword_learning ORDER BY hit_count DESC, last_used_at DESC")
    fun observeAll(): Flow<List<KeywordLearningEntity>>

    @Query("SELECT * FROM keyword_learning WHERE keyword = :normalizedKeyword LIMIT 1")
    suspend fun getByKeyword(normalizedKeyword: String): KeywordLearningEntity?

    @Query(
        """
        SELECT * FROM keyword_learning
        WHERE keyword IN (:keywords)
        ORDER BY hit_count DESC, last_used_at DESC
        LIMIT 1
        """,
    )
    suspend fun findBestMatch(keywords: List<String>): KeywordLearningEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: KeywordLearningEntity)

    @Transaction
    suspend fun recordSelection(
        normalizedKeyword: String,
        categoryId: Long,
        timestampMillis: Long,
    ) {
        val existing = getByKeyword(normalizedKeyword)
        val updated = if (existing != null && existing.categoryId == categoryId) {
            existing.copy(
                hitCount = existing.hitCount + 1,
                lastUsedAt = timestampMillis,
            )
        } else {
            KeywordLearningEntity(
                keyword = normalizedKeyword,
                categoryId = categoryId,
                hitCount = 1,
                lastUsedAt = timestampMillis,
            )
        }
        upsert(updated)
    }

    @Query("DELETE FROM keyword_learning WHERE keyword = :normalizedKeyword")
    suspend fun deleteByKeyword(normalizedKeyword: String)
}

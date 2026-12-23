package com.app.expense.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.app.expense.data.local.entity.CategoryEntity
import com.app.expense.domain.model.CategoryType
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    @Query("SELECT * FROM categories WHERE is_archived = 0 ORDER BY sort_order ASC, id ASC")
    fun observeActiveCategories(): Flow<List<CategoryEntity>>

    @Query(
        """
        SELECT * FROM categories
        WHERE is_archived = 0 AND type = :type
        ORDER BY sort_order ASC, id ASC
        """,
    )
    fun observeActiveByType(type: CategoryType): Flow<List<CategoryEntity>>

    @Query(
        """
        SELECT c.*
        FROM categories c
        LEFT JOIN transactions t ON t.category_id = c.id
        WHERE c.is_archived = 0 AND c.type = :type
        GROUP BY c.id
        ORDER BY COUNT(t.id) DESC, COALESCE(MAX(t.timestamp), 0) DESC, c.sort_order ASC, c.id ASC
        """,
    )
    fun observeActiveByTypeOrderedByUsage(type: CategoryType): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): CategoryEntity?

    @Query("SELECT * FROM categories WHERE name_key = :nameKey LIMIT 1")
    suspend fun getByNameKey(nameKey: String): CategoryEntity?

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun getCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(categories: List<CategoryEntity>): List<Long>

    @Update
    suspend fun update(category: CategoryEntity)

    @Query("UPDATE categories SET is_archived = 1 WHERE id = :categoryId")
    suspend fun archive(categoryId: Long)
}

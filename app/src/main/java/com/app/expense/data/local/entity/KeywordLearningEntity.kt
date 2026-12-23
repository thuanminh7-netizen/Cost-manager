package com.app.expense.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.app.expense.domain.model.KeywordLearning

@Entity(
    tableName = "keyword_learning",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["category_id"]),
        Index(value = ["hit_count"]),
    ],
)
data class KeywordLearningEntity(
    @PrimaryKey
    @ColumnInfo(name = "keyword")
    val keyword: String,
    @ColumnInfo(name = "category_id")
    val categoryId: Long,
    @ColumnInfo(name = "hit_count")
    val hitCount: Int,
    @ColumnInfo(name = "last_used_at")
    val lastUsedAt: Long,
)

fun KeywordLearningEntity.toDomain(): KeywordLearning = KeywordLearning(
    keyword = keyword,
    categoryId = categoryId,
    hitCount = hitCount,
    lastUsedAt = lastUsedAt,
)

fun KeywordLearning.toEntity(): KeywordLearningEntity = KeywordLearningEntity(
    keyword = keyword,
    categoryId = categoryId,
    hitCount = hitCount,
    lastUsedAt = lastUsedAt,
)

package com.app.expense.domain.repository

import com.app.expense.domain.model.KeywordLearning
import kotlinx.coroutines.flow.Flow

interface KeywordLearningRepository {
    fun observeAllLearnedKeywords(): Flow<List<KeywordLearning>>
    suspend fun findBestMatch(keywords: List<String>): KeywordLearning?
    suspend fun recordKeywordSelection(keyword: String, categoryId: Long, timestampMillis: Long)
    suspend fun deleteKeyword(keyword: String)
}

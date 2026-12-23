package com.app.expense.data.repository

import com.app.expense.data.local.dao.KeywordLearningDao
import com.app.expense.data.local.entity.toDomain
import com.app.expense.domain.model.KeywordLearning
import com.app.expense.domain.repository.KeywordLearningRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class KeywordLearningRepositoryImpl @Inject constructor(
    private val keywordLearningDao: KeywordLearningDao,
) : KeywordLearningRepository {

    override fun observeAllLearnedKeywords(): Flow<List<KeywordLearning>> =
        keywordLearningDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun findBestMatch(keywords: List<String>): KeywordLearning? {
        val normalized = keywords
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()
        if (normalized.isEmpty()) return null
        return keywordLearningDao.findBestMatch(normalized)?.toDomain()
    }

    override suspend fun recordKeywordSelection(
        keyword: String,
        categoryId: Long,
        timestampMillis: Long,
    ) {
        val normalized = keyword.trim().lowercase()
        if (normalized.isEmpty()) return
        keywordLearningDao.recordSelection(
            normalizedKeyword = normalized,
            categoryId = categoryId,
            timestampMillis = timestampMillis,
        )
    }

    override suspend fun deleteKeyword(keyword: String) {
        val normalized = keyword.trim().lowercase()
        if (normalized.isEmpty()) return
        keywordLearningDao.deleteByKeyword(normalized)
    }
}

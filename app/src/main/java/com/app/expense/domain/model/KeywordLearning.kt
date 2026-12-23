package com.app.expense.domain.model

data class KeywordLearning(
    val keyword: String,
    val categoryId: Long,
    val hitCount: Int = 1,
    val lastUsedAt: Long = System.currentTimeMillis(),
)

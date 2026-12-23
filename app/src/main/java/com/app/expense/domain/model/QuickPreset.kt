package com.app.expense.domain.model

data class QuickPreset(
    val id: Long = 0L,
    val label: String,
    val type: CategoryType,
    val amount: Long,
    val walletId: Long,
    val categoryId: Long,
    val sortOrder: Int = 0,
)

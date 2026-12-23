package com.app.expense.domain.model

data class Budget(
    val id: Long = 0L,
    val categoryId: Long?,
    val amountLimit: Long,
    val periodKey: String,
    val autoRenew: Boolean = true,
)

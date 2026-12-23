package com.app.expense.domain.model

enum class TransactionType {
    EXPENSE,
    INCOME,
    TRANSFER,
}

data class Transaction(
    val id: Long = 0L,
    val type: TransactionType,
    val amount: Long,
    val walletId: Long,
    val toWalletId: Long? = null,
    val categoryId: Long? = null,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val recurringRuleId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class PeriodSummary(
    val totalIncome: Long = 0L,
    val totalExpense: Long = 0L,
)

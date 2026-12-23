package com.app.expense.domain.model

enum class RecurrenceFrequency {
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY,
}

data class RecurringRule(
    val id: Long = 0L,
    val title: String,
    val type: CategoryType,
    val amount: Long,
    val walletId: Long,
    val categoryId: Long,
    val frequency: RecurrenceFrequency,
    val dayOfPeriod: Int,
    val nextRunAt: Long,
    val autoCreate: Boolean = false,
    val isActive: Boolean = true,
)

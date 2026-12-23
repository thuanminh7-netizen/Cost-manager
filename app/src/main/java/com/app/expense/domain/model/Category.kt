package com.app.expense.domain.model

enum class CategoryType {
    EXPENSE,
    INCOME,
}

enum class BudgetBucket {
    NEED,
    WANT,
    SAVING,
    NONE,
}

data class Category(
    val id: Long = 0L,
    val nameKey: String,
    val isCustom: Boolean = false,
    val type: CategoryType,
    val bucket: BudgetBucket,
    val iconName: String,
    val colorHex: String,
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
)

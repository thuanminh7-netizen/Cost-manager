package com.app.expense.data.local

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.app.expense.data.local.entity.CategoryEntity
import com.app.expense.domain.model.BudgetBucket
import com.app.expense.domain.model.CategoryType

/**
 * Default seed categories loaded automatically on first install (SPEC.md Section 4.2).
 * Uses localization name keys resolved via strings.xml (EN & VI).
 */
object SeedData {

    val defaultCategories: List<CategoryEntity> = listOf(
        // Expense - NEED (50%)
        CategoryEntity(
            nameKey = "cat_food_dining",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.NEED,
            iconName = "restaurant",
            colorHex = "#EA580C",
            sortOrder = 1,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_groceries",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.NEED,
            iconName = "shopping_cart",
            colorHex = "#16A34A",
            sortOrder = 2,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_transport",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.NEED,
            iconName = "directions_car",
            colorHex = "#2563EB",
            sortOrder = 3,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_housing",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.NEED,
            iconName = "home",
            colorHex = "#7C3AED",
            sortOrder = 4,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_bills",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.NEED,
            iconName = "receipt_long",
            colorHex = "#0284C7",
            sortOrder = 5,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_health",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.NEED,
            iconName = "medical_services",
            colorHex = "#DC2626",
            sortOrder = 6,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_education",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.NEED,
            iconName = "school",
            colorHex = "#4F46E5",
            sortOrder = 7,
            isArchived = false,
        ),

        // Expense - WANT (30%)
        CategoryEntity(
            nameKey = "cat_coffee_drinks",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.WANT,
            iconName = "local_cafe",
            colorHex = "#92400E",
            sortOrder = 8,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_dining_out",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.WANT,
            iconName = "celebration",
            colorHex = "#DB2777",
            sortOrder = 9,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_shopping",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.WANT,
            iconName = "shopping_bag",
            colorHex = "#9333EA",
            sortOrder = 10,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_entertainment",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.WANT,
            iconName = "movie",
            colorHex = "#E11D48",
            sortOrder = 11,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_travel",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.WANT,
            iconName = "flight",
            colorHex = "#0891B2",
            sortOrder = 12,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_gifts",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.WANT,
            iconName = "card_giftcard",
            colorHex = "#EC4899",
            sortOrder = 13,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_expense_other",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.WANT,
            iconName = "more_horiz",
            colorHex = "#64748B",
            sortOrder = 14,
            isArchived = false,
        ),

        // Expense - SAVING (20%)
        CategoryEntity(
            nameKey = "cat_savings",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.SAVING,
            iconName = "savings",
            colorHex = "#0F766E",
            sortOrder = 15,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_investment",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.SAVING,
            iconName = "trending_up",
            colorHex = "#059669",
            sortOrder = 16,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_emergency_fund",
            isCustom = false,
            type = CategoryType.EXPENSE,
            bucket = BudgetBucket.SAVING,
            iconName = "shield",
            colorHex = "#0D9488",
            sortOrder = 17,
            isArchived = false,
        ),

        // Income - NONE
        CategoryEntity(
            nameKey = "cat_salary",
            isCustom = false,
            type = CategoryType.INCOME,
            bucket = BudgetBucket.NONE,
            iconName = "work",
            colorHex = "#16A34A",
            sortOrder = 18,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_bonus",
            isCustom = false,
            type = CategoryType.INCOME,
            bucket = BudgetBucket.NONE,
            iconName = "emoji_events",
            colorHex = "#D97706",
            sortOrder = 19,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_side_income",
            isCustom = false,
            type = CategoryType.INCOME,
            bucket = BudgetBucket.NONE,
            iconName = "laptop",
            colorHex = "#0284C7",
            sortOrder = 20,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_refund",
            isCustom = false,
            type = CategoryType.INCOME,
            bucket = BudgetBucket.NONE,
            iconName = "replay",
            colorHex = "#0F766E",
            sortOrder = 21,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_selling",
            isCustom = false,
            type = CategoryType.INCOME,
            bucket = BudgetBucket.NONE,
            iconName = "storefront",
            colorHex = "#7C3AED",
            sortOrder = 22,
            isArchived = false,
        ),
        CategoryEntity(
            nameKey = "cat_income_other",
            isCustom = false,
            type = CategoryType.INCOME,
            bucket = BudgetBucket.NONE,
            iconName = "attach_money",
            colorHex = "#64748B",
            sortOrder = 23,
            isArchived = false,
        ),
    )

    fun createSeedCallback(): RoomDatabase.Callback = object : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            seedCategories(db)
        }
    }

    fun seedCategories(db: SupportSQLiteDatabase) {
        db.beginTransaction()
        try {
            defaultCategories.forEach { category ->
                val values = ContentValues().apply {
                    put("name_key", category.nameKey)
                    put("is_custom", if (category.isCustom) 1 else 0)
                    put("type", category.type.name)
                    put("bucket", category.bucket.name)
                    put("icon_name", category.iconName)
                    put("color_hex", category.colorHex)
                    put("sort_order", category.sortOrder)
                    put("is_archived", if (category.isArchived) 1 else 0)
                }
                db.insert("categories", SQLiteDatabase.CONFLICT_IGNORE, values)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}

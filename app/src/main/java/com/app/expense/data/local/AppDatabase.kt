package com.app.expense.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.app.expense.data.local.dao.BackupDao
import com.app.expense.data.local.dao.BudgetDao
import com.app.expense.data.local.dao.CategoryDao
import com.app.expense.data.local.dao.KeywordLearningDao
import com.app.expense.data.local.dao.QuickPresetDao
import com.app.expense.data.local.dao.RecurringRuleDao
import com.app.expense.data.local.dao.TransactionDao
import com.app.expense.data.local.dao.WalletDao
import com.app.expense.data.local.entity.BudgetEntity
import com.app.expense.data.local.entity.CategoryEntity
import com.app.expense.data.local.entity.KeywordLearningEntity
import com.app.expense.data.local.entity.QuickPresetEntity
import com.app.expense.data.local.entity.RecurringRuleEntity
import com.app.expense.data.local.entity.TransactionEntity
import com.app.expense.data.local.entity.WalletEntity

@Database(
    entities = [
        WalletEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        RecurringRuleEntity::class,
        QuickPresetEntity::class,
        KeywordLearningEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun recurringRuleDao(): RecurringRuleDao
    abstract fun quickPresetDao(): QuickPresetDao
    abstract fun keywordLearningDao(): KeywordLearningDao
    abstract fun backupDao(): BackupDao

    companion object {
        const val DATABASE_NAME = "cost_manager.db"
    }
}

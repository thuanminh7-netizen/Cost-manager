package com.app.expense.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.app.expense.data.local.entity.BudgetEntity
import com.app.expense.data.local.entity.CategoryEntity
import com.app.expense.data.local.entity.KeywordLearningEntity
import com.app.expense.data.local.entity.QuickPresetEntity
import com.app.expense.data.local.entity.RecurringRuleEntity
import com.app.expense.data.local.entity.TransactionEntity
import com.app.expense.data.local.entity.WalletEntity

/**
 * Bulk export & atomic restore queries across all 7 Room tables (SPEC.md Section 7).
 */
@Dao
interface BackupDao {
    @Query("SELECT * FROM wallets")
    suspend fun getAllWallets(): List<WalletEntity>

    @Query("SELECT * FROM categories")
    suspend fun getAllCategories(): List<CategoryEntity>

    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactions(): List<TransactionEntity>

    @Query("SELECT * FROM budgets")
    suspend fun getAllBudgets(): List<BudgetEntity>

    @Query("SELECT * FROM recurring_rules")
    suspend fun getAllRecurringRules(): List<RecurringRuleEntity>

    @Query("SELECT * FROM quick_presets")
    suspend fun getAllQuickPresets(): List<QuickPresetEntity>

    @Query("SELECT * FROM keyword_learning")
    suspend fun getAllKeywordLearnings(): List<KeywordLearningEntity>

    @Query("DELETE FROM keyword_learning")
    suspend fun clearKeywordLearnings()

    @Query("DELETE FROM quick_presets")
    suspend fun clearQuickPresets()

    @Query("DELETE FROM recurring_rules")
    suspend fun clearRecurringRules()

    @Query("DELETE FROM budgets")
    suspend fun clearBudgets()

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("DELETE FROM categories")
    suspend fun clearCategories()

    @Query("DELETE FROM wallets")
    suspend fun clearWallets()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWallets(items: List<WalletEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(items: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(items: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudgets(items: List<BudgetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecurringRules(items: List<RecurringRuleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuickPresets(items: List<QuickPresetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertKeywordLearnings(items: List<KeywordLearningEntity>)
}

package com.app.expense.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.app.expense.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {

    @Query("SELECT * FROM budgets WHERE period_key = :periodKey ORDER BY category_id ASC")
    fun observeForPeriod(periodKey: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE period_key = :periodKey AND category_id IS NULL LIMIT 1")
    suspend fun getTotalBudgetForPeriod(periodKey: String): BudgetEntity?

    @Query("SELECT * FROM budgets WHERE period_key = :periodKey AND category_id = :categoryId LIMIT 1")
    suspend fun getCategoryBudgetForPeriod(periodKey: String, categoryId: Long): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(budget: BudgetEntity): Long

    @Transaction
    suspend fun upsertBudget(budget: BudgetEntity): Long {
        val existing = if (budget.categoryId == null) {
            getTotalBudgetForPeriod(budget.periodKey)
        } else {
            getCategoryBudgetForPeriod(budget.periodKey, budget.categoryId)
        }
        return if (existing != null) {
            insert(budget.copy(id = existing.id))
        } else {
            insert(budget)
        }
    }

    @Query("DELETE FROM budgets WHERE id = :budgetId")
    suspend fun deleteById(budgetId: Long)
}

package com.app.expense.domain.repository

import com.app.expense.domain.model.Budget
import kotlinx.coroutines.flow.Flow

interface BudgetRepository {
    fun observeBudgetsForPeriod(periodKey: String): Flow<List<Budget>>
    suspend fun getTotalBudgetForPeriod(periodKey: String): Budget?
    suspend fun getCategoryBudgetForPeriod(periodKey: String, categoryId: Long): Budget?
    suspend fun upsertBudget(budget: Budget): Long
    suspend fun deleteBudget(budgetId: Long)
}

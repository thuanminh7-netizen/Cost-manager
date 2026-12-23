package com.app.expense.data.repository

import com.app.expense.data.local.dao.BudgetDao
import com.app.expense.data.local.entity.toDomain
import com.app.expense.data.local.entity.toEntity
import com.app.expense.domain.model.Budget
import com.app.expense.domain.repository.BudgetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BudgetRepositoryImpl @Inject constructor(
    private val budgetDao: BudgetDao,
) : BudgetRepository {

    override fun observeBudgetsForPeriod(periodKey: String): Flow<List<Budget>> =
        budgetDao.observeForPeriod(periodKey).map { list -> list.map { it.toDomain() } }

    override suspend fun getTotalBudgetForPeriod(periodKey: String): Budget? =
        budgetDao.getTotalBudgetForPeriod(periodKey)?.toDomain()

    override suspend fun getCategoryBudgetForPeriod(periodKey: String, categoryId: Long): Budget? =
        budgetDao.getCategoryBudgetForPeriod(periodKey, categoryId)?.toDomain()

    override suspend fun upsertBudget(budget: Budget): Long =
        budgetDao.upsertBudget(budget.toEntity())

    override suspend fun deleteBudget(budgetId: Long) {
        budgetDao.deleteById(budgetId)
    }
}

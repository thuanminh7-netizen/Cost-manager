package com.app.expense.data.repository

import com.app.expense.data.local.dao.RecurringRuleDao
import com.app.expense.data.local.entity.toDomain
import com.app.expense.data.local.entity.toEntity
import com.app.expense.domain.model.RecurringRule
import com.app.expense.domain.repository.RecurringRuleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecurringRuleRepositoryImpl @Inject constructor(
    private val recurringRuleDao: RecurringRuleDao,
) : RecurringRuleRepository {

    override fun observeActiveRules(): Flow<List<RecurringRule>> =
        recurringRuleDao.observeActive().map { list -> list.map { it.toDomain() } }

    override fun observeUpcomingRules(untilMillis: Long): Flow<List<RecurringRule>> =
        recurringRuleDao.observeUpcoming(untilMillis).map { list -> list.map { it.toDomain() } }

    override suspend fun getDueAutoCreateRules(nowMillis: Long): List<RecurringRule> =
        recurringRuleDao.getDueAutoCreate(nowMillis).map { it.toDomain() }

    override suspend fun getRuleById(id: Long): RecurringRule? =
        recurringRuleDao.getById(id)?.toDomain()

    override suspend fun upsertRule(rule: RecurringRule): Long =
        recurringRuleDao.upsert(rule.toEntity())

    override suspend fun updateNextRunAt(ruleId: Long, nextRunAt: Long) {
        recurringRuleDao.updateNextRunAt(ruleId, nextRunAt)
    }

    override suspend fun setRuleActive(ruleId: Long, isActive: Boolean) {
        recurringRuleDao.setActive(ruleId, isActive)
    }

    override suspend fun deleteRule(ruleId: Long) {
        recurringRuleDao.deleteById(ruleId)
    }
}

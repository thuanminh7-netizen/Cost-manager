package com.app.expense.domain.repository

import com.app.expense.domain.model.RecurringRule
import kotlinx.coroutines.flow.Flow

interface RecurringRuleRepository {
    fun observeActiveRules(): Flow<List<RecurringRule>>
    fun observeUpcomingRules(untilMillis: Long): Flow<List<RecurringRule>>
    suspend fun getDueAutoCreateRules(nowMillis: Long): List<RecurringRule>
    suspend fun getRuleById(id: Long): RecurringRule?
    suspend fun upsertRule(rule: RecurringRule): Long
    suspend fun updateNextRunAt(ruleId: Long, nextRunAt: Long)
    suspend fun setRuleActive(ruleId: Long, isActive: Boolean)
    suspend fun deleteRule(ruleId: Long)
}

package com.app.expense.domain.usecase

import com.app.expense.domain.repository.RecurringRuleRepository
import javax.inject.Inject

/**
 * Processes all due active recurring rules where `autoCreate == true` (called by WorkManager).
 */
class ProcessAutoRecurringRulesUseCase @Inject constructor(
    private val recurringRuleRepository: RecurringRuleRepository,
    private val recordRecurringBillUseCase: RecordRecurringBillUseCase,
) {
    suspend operator fun invoke(nowMillis: Long = System.currentTimeMillis()): Int {
        val dueRules = recurringRuleRepository.getDueAutoCreateRules(nowMillis)
        for (rule in dueRules) {
            recordRecurringBillUseCase(rule = rule, nowMillis = nowMillis)
        }
        return dueRules.size
    }
}

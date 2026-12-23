package com.app.expense.domain.usecase

import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.RecurringRule
import com.app.expense.domain.model.RecurringScheduleCalculator
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.repository.RecurringRuleRepository
import com.app.expense.domain.repository.TransactionRepository
import javax.inject.Inject

/**
 * Records a recurring bill into transactions (1-tap from Home banner or auto-worker)
 * and advances its `next_run_at` to the next scheduled occurrence.
 */
class RecordRecurringBillUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val recurringRuleRepository: RecurringRuleRepository,
) {
    suspend operator fun invoke(
        rule: RecurringRule,
        nowMillis: Long = System.currentTimeMillis(),
    ): Transaction {
        val tx = Transaction(
            type = when (rule.type) {
                CategoryType.EXPENSE -> TransactionType.EXPENSE
                CategoryType.INCOME -> TransactionType.INCOME
            },
            amount = rule.amount,
            walletId = rule.walletId,
            categoryId = rule.categoryId,
            note = rule.title,
            timestamp = nowMillis,
            recurringRuleId = rule.id,
            createdAt = nowMillis,
            updatedAt = nowMillis,
        )
        val insertedId = transactionRepository.insertTransaction(tx)

        var nextRun = RecurringScheduleCalculator.computeNextRunAfter(
            currentRunAtMillis = rule.nextRunAt,
            frequency = rule.frequency,
            dayOfPeriod = rule.dayOfPeriod,
        )
        while (nextRun <= nowMillis) {
            nextRun = RecurringScheduleCalculator.computeNextRunAfter(
                currentRunAtMillis = nextRun,
                frequency = rule.frequency,
                dayOfPeriod = rule.dayOfPeriod,
            )
        }
        recurringRuleRepository.updateNextRunAt(rule.id, nextRun)
        return tx.copy(id = insertedId)
    }
}

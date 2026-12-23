package com.app.expense.domain.usecase

import com.app.expense.domain.model.BillingCycleCalculator
import com.app.expense.domain.repository.BudgetRepository
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject

/**
 * Auto-renews budgets from the previous billing cycle into the current cycle when `autoRenew == true`.
 */
class EnsureCycleBudgetsUseCase @Inject constructor(
    private val budgetRepository: BudgetRepository,
) {
    suspend operator fun invoke(
        cycleStartDay: Int,
        today: LocalDate = LocalDate.now(),
    ) {
        val currentCycle = BillingCycleCalculator.forDate(today, cycleStartDay, periodOffset = 0)
        val previousCycle = BillingCycleCalculator.forDate(today, cycleStartDay, periodOffset = -1)

        val currentBudgets = budgetRepository.observeBudgetsForPeriod(currentCycle.periodKey).first()
        if (currentBudgets.isNotEmpty()) return

        val previousBudgets = budgetRepository.observeBudgetsForPeriod(previousCycle.periodKey).first()
        previousBudgets
            .filter { it.autoRenew }
            .forEach { oldBudget ->
                budgetRepository.upsertBudget(
                    oldBudget.copy(
                        id = 0L,
                        periodKey = currentCycle.periodKey,
                    ),
                )
            }
    }
}

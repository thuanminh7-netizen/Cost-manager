package com.app.expense.domain.analytics

import com.app.expense.domain.model.BillingCycleRange
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

data class SafeToSpendResult(
    val totalBudget: Long,
    val totalSpent: Long,
    val remainingBudget: Long,
    val remainingDays: Int,
    val safeToSpendPerDay: Long,
)

/**
 * Computes daily Safe-to-Spend allowance within the active billing cycle (SPEC.md Section 5.2).
 * Uses strictly Long integer math for all monetary values.
 */
@Singleton
class SafeToSpendCalculator @Inject constructor() {

    fun calculate(
        totalMonthlyBudget: Long,
        totalExpenseInCycle: Long,
        cycle: BillingCycleRange,
        today: LocalDate = LocalDate.now(),
    ): SafeToSpendResult? {
        if (totalMonthlyBudget <= 0L) return null

        val remainingBudget = maxOf(0L, totalMonthlyBudget - totalExpenseInCycle)
        val clampedToday = when {
            today.isBefore(cycle.startDate) -> cycle.startDate
            today.isAfter(cycle.endDate) -> cycle.endDate
            else -> today
        }
        val remainingDays = maxOf(1, (ChronoUnit.DAYS.between(clampedToday, cycle.endDate) + 1L).toInt())
        val safeToSpendPerDay = remainingBudget / remainingDays.toLong()

        return SafeToSpendResult(
            totalBudget = totalMonthlyBudget,
            totalSpent = totalExpenseInCycle,
            remainingBudget = remainingBudget,
            remainingDays = remainingDays,
            safeToSpendPerDay = safeToSpendPerDay,
        )
    }
}

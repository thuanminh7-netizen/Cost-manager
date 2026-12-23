package com.app.expense.domain.analytics

import com.app.expense.domain.model.BillingCycleRange
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionType
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

enum class BurnRateStatus {
    SAFE,
    WARNING,
    DANGER,
}

data class BurnRateResult(
    val status: BurnRateStatus,
    val burnRatio: Double,
    val budgetSpentPercent: Double,
    val daysElapsedPercent: Double,
    val topBurningCategoryId: Long?,
    val topBurningCategoryAmount: Long,
)

/**
 * Evaluates spending speed relative to elapsed cycle time (SPEC.md Section 5.2).
 * Thresholds:
 * - burnRatio < 1.15 -> SAFE
 * - 1.15 <= burnRatio <= 1.30 -> WARNING
 * - burnRatio > 1.30 -> DANGER (identifies top spending category)
 */
@Singleton
class BurnRateAnalyzer @Inject constructor() {

    fun analyze(
        totalMonthlyBudget: Long,
        cycleTransactions: List<Transaction>,
        cycle: BillingCycleRange,
        today: LocalDate = LocalDate.now(),
    ): BurnRateResult? {
        if (totalMonthlyBudget <= 0L) return null

        val expenses = cycleTransactions.filter { it.type == TransactionType.EXPENSE }
        val totalExpenseInCycle = expenses.fold(0L) { acc, tx -> acc + tx.amount }

        val totalDaysInCycle = cycle.totalDays
        val daysElapsedInCycle = when {
            today.isBefore(cycle.startDate) -> 1
            today.isAfter(cycle.endDate) -> totalDaysInCycle
            else -> (ChronoUnit.DAYS.between(cycle.startDate, today) + 1L)
                .toInt()
                .coerceIn(1, totalDaysInCycle)
        }

        val budgetSpentPercent = totalExpenseInCycle.toDouble() / totalMonthlyBudget.toDouble()
        val daysElapsedPercent = daysElapsedInCycle.toDouble() / totalDaysInCycle.toDouble()
        val burnRatio = if (daysElapsedPercent > 0.0) budgetSpentPercent / daysElapsedPercent else 0.0

        val status = when {
            burnRatio < 1.15 -> BurnRateStatus.SAFE
            burnRatio <= 1.30 -> BurnRateStatus.WARNING
            else -> BurnRateStatus.DANGER
        }

        val topCategoryEntry = expenses
            .filter { it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapValues { (_, txs) -> txs.fold(0L) { acc, tx -> acc + tx.amount } }
            .maxByOrNull { it.value }

        return BurnRateResult(
            status = status,
            burnRatio = burnRatio,
            budgetSpentPercent = budgetSpentPercent,
            daysElapsedPercent = daysElapsedPercent,
            topBurningCategoryId = topCategoryEntry?.key,
            topBurningCategoryAmount = topCategoryEntry?.value ?: 0L,
        )
    }
}

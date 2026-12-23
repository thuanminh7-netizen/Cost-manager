package com.app.expense.domain.analytics

import com.app.expense.domain.model.Budget
import com.app.expense.domain.model.BudgetBucket
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.roundToInt

sealed interface HealthInsight {
    data object NoIncomeData : HealthInsight
    data class StrongSavings(val savingsPercent: Int) : HealthInsight
    data class ModerateSavings(val savingsPercent: Int) : HealthInsight
    data object OverspendingIncome : HealthInsight
    data object SuggestCreatingBudget : HealthInsight
    data object StrongBudgetDiscipline : HealthInsight
    data class OverBudgetWarning(val exceededCount: Int) : HealthInsight
    data class WantBucketHigh(val wantPercent: Int) : HealthInsight
    data object BalancedRule503020 : HealthInsight
}

data class HealthScoreResult(
    val totalScore: Int,
    val savingsScore: Int,
    val budgetScore: Int,
    val balanceScore: Int,
    val hasIncomeData: Boolean,
    val hasBudgetData: Boolean,
    val savingsRatePercent: Int,
    val needPercent: Int,
    val wantPercent: Int,
    val savingPercent: Int,
    val needAmount: Long,
    val wantAmount: Long,
    val savingAmount: Long,
    val insights: List<HealthInsight>,
)

/**
 * 100-point Financial Health Score Engine & Offline Insight Generator (SPEC.md Section 5.4).
 * - Savings Rate: max 40 pts
 * - Budget Discipline: max 35 pts
 * - 50/30/20 Balance: max 25 pts
 */
@Singleton
class HealthScoreEngine @Inject constructor() {

    fun evaluate(
        cycleTransactions: List<Transaction>,
        categoriesById: Map<Long, Category>,
        budgets: List<Budget>,
    ): HealthScoreResult {
        var totalIncome = 0L
        var totalExpense = 0L
        var needAmount = 0L
        var wantAmount = 0L
        var savingAmount = 0L
        val spentByCategory = mutableMapOf<Long, Long>()

        for (tx in cycleTransactions) {
            when (tx.type) {
                TransactionType.INCOME -> totalIncome += tx.amount
                TransactionType.EXPENSE -> {
                    totalExpense += tx.amount
                    tx.categoryId?.let { catId ->
                        spentByCategory[catId] = (spentByCategory[catId] ?: 0L) + tx.amount
                        when (categoriesById[catId]?.bucket) {
                            BudgetBucket.NEED -> needAmount += tx.amount
                            BudgetBucket.WANT -> wantAmount += tx.amount
                            BudgetBucket.SAVING -> savingAmount += tx.amount
                            else -> wantAmount += tx.amount
                        }
                    }
                }
                TransactionType.TRANSFER -> Unit
            }
        }

        val insights = mutableListOf<HealthInsight>()

        // 1. Savings Rate (max 40 points)
        val hasIncomeData = totalIncome > 0L
        val savingsRate: Double
        val savingsScore: Int
        if (!hasIncomeData) {
            savingsRate = 0.0
            savingsScore = 0
            insights.add(HealthInsight.NoIncomeData)
        } else {
            // Note: SAVING bucket outflows represent money saved/invested rather than consumed!
            val netConsumed = (totalExpense - savingAmount).coerceAtLeast(0L)
            savingsRate = (totalIncome - netConsumed).toDouble() / totalIncome.toDouble()
            savingsScore = when {
                savingsRate >= 0.20 -> 40
                savingsRate <= 0.0 -> 0
                else -> ((savingsRate / 0.20) * 40.0).roundToInt().coerceIn(0, 40)
            }
            val pct = (savingsRate * 100.0).roundToInt()
            when {
                savingsRate >= 0.20 -> insights.add(HealthInsight.StrongSavings(pct))
                savingsRate > 0.0 -> insights.add(HealthInsight.ModerateSavings(pct))
                else -> insights.add(HealthInsight.OverspendingIncome)
            }
        }

        // 2. Budget Discipline (max 35 points)
        val activeBudgets = budgets.filter { it.amountLimit > 0L }
        val hasBudgetData = activeBudgets.isNotEmpty()
        var exceededCount = 0
        val budgetScore: Int = if (!hasBudgetData) {
            insights.add(HealthInsight.SuggestCreatingBudget)
            20
        } else {
            val compliances = activeBudgets.map { budget ->
                val spent = if (budget.categoryId == null) {
                    totalExpense
                } else {
                    spentByCategory[budget.categoryId] ?: 0L
                }
                if (spent <= budget.amountLimit) {
                    1.0
                } else {
                    exceededCount++
                    val excessRatio = (spent - budget.amountLimit).toDouble() / budget.amountLimit.toDouble()
                    (1.0 - excessRatio).coerceAtLeast(0.0)
                }
            }
            val avgCompliance = compliances.average()
            if (exceededCount == 0) {
                insights.add(HealthInsight.StrongBudgetDiscipline)
            } else {
                insights.add(HealthInsight.OverBudgetWarning(exceededCount))
            }
            (avgCompliance * 35.0).roundToInt().coerceIn(0, 35)
        }

        // 3. 50/30/20 Balance (max 25 points)
        // Base is totalIncome if available; otherwise totalExpense (per SPEC.md Section 5.4)
        val effectiveSavingForRatio = if (hasIncomeData) {
            maxOf(savingAmount, (totalIncome - totalExpense + savingAmount).coerceAtLeast(0L))
        } else {
            savingAmount
        }
        val baseTotal = if (hasIncomeData) totalIncome else totalExpense

        val needPct: Double
        val wantPct: Double
        val savingPct: Double
        val balanceScore: Int

        if (baseTotal <= 0L) {
            needPct = 0.0
            wantPct = 0.0
            savingPct = 0.0
            balanceScore = 0
        } else {
            needPct = (needAmount.toDouble() / baseTotal.toDouble()) * 100.0
            wantPct = (wantAmount.toDouble() / baseTotal.toDouble()) * 100.0
            savingPct = (effectiveSavingForRatio.toDouble() / baseTotal.toDouble()) * 100.0

            val totalDeviation = abs(needPct - 50.0) + abs(wantPct - 30.0) + abs(savingPct - 20.0)
            balanceScore = (25.0 - totalDeviation * 0.5).roundToInt().coerceIn(0, 25)

            if (wantPct > 35.0) {
                insights.add(HealthInsight.WantBucketHigh(wantPct.roundToInt()))
            } else if (balanceScore >= 20) {
                insights.add(HealthInsight.BalancedRule503020)
            }
        }

        val totalScore = (savingsScore + budgetScore + balanceScore).coerceIn(0, 100)

        return HealthScoreResult(
            totalScore = totalScore,
            savingsScore = savingsScore,
            budgetScore = budgetScore,
            balanceScore = balanceScore,
            hasIncomeData = hasIncomeData,
            hasBudgetData = hasBudgetData,
            savingsRatePercent = (savingsRate * 100.0).roundToInt(),
            needPercent = needPct.roundToInt(),
            wantPercent = wantPct.roundToInt(),
            savingPercent = savingPct.roundToInt(),
            needAmount = needAmount,
            wantAmount = wantAmount,
            savingAmount = effectiveSavingForRatio,
            insights = insights.take(3),
        )
    }
}

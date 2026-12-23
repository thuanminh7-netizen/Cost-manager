package com.app.expense.domain.analytics

import com.app.expense.domain.model.BillingCycleCalculator
import com.app.expense.domain.model.Budget
import com.app.expense.domain.model.BudgetBucket
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.RecurrenceFrequency
import com.app.expense.domain.model.RecurringScheduleCalculator
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class AnalyticsEngineTest {

    private val needCat = Category(1L, "cat_food_dining", false, CategoryType.EXPENSE, BudgetBucket.NEED, "restaurant", "#EA580C")
    private val wantCat = Category(2L, "cat_coffee_drinks", false, CategoryType.EXPENSE, BudgetBucket.WANT, "local_cafe", "#92400E")
    private val savingCat = Category(3L, "cat_savings", false, CategoryType.EXPENSE, BudgetBucket.SAVING, "savings", "#0F766E")
    private val incomeCat = Category(4L, "cat_salary", false, CategoryType.INCOME, BudgetBucket.NONE, "work", "#16A34A")
    private val categoriesById = listOf(needCat, wantCat, savingCat, incomeCat).associateBy { it.id }

    @Test
    fun `SafeToSpendCalculator computes exact daily Long allowance and clamps overspend to 0`() {
        val calc = SafeToSpendCalculator()
        val cycle = BillingCycleCalculator.forDate(LocalDate.of(2026, 12, 1), 1, 0, ZoneOffset.UTC)

        // Day 22 of Dec -> 10 remaining days (Dec 22..Dec 31 inclusive)
        val res = calc.calculate(
            totalMonthlyBudget = 10_000_000L,
            totalExpenseInCycle = 4_000_000L,
            cycle = cycle,
            today = LocalDate.of(2026, 12, 22),
        )
        assertNotNull(res)
        assertEquals(6_000_000L, res!!.remainingBudget)
        assertEquals(10, res.remainingDays)
        assertEquals(600_000L, res.safeToSpendPerDay)

        // Overspent -> safe to spend = 0
        val over = calc.calculate(
            totalMonthlyBudget = 5_000_000L,
            totalExpenseInCycle = 6_500_000L,
            cycle = cycle,
            today = LocalDate.of(2026, 12, 22),
        )
        assertEquals(0L, over!!.remainingBudget)
        assertEquals(0L, over.safeToSpendPerDay)
    }

    @Test
    fun `BurnRateAnalyzer classifies SAFE, WARNING, and DANGER with top burning category`() {
        val analyzer = BurnRateAnalyzer()
        val cycle = BillingCycleCalculator.forDate(LocalDate.of(2026, 11, 1), 1, 0, ZoneOffset.UTC) // 30 days
        val today = LocalDate.of(2026, 11, 15) // 15/30 = 50% days elapsed

        val safeTxs = listOf(
            Transaction(1L, TransactionType.EXPENSE, 5_000_000L, 1L, categoryId = 1L),
        )
        val safeRes = analyzer.analyze(10_000_000L, safeTxs, cycle, today)!!
        assertEquals(BurnRateStatus.SAFE, safeRes.status) // 50% / 50% = 1.00

        val warnTxs = listOf(
            Transaction(2L, TransactionType.EXPENSE, 6_000_000L, 1L, categoryId = 1L),
        )
        val warnRes = analyzer.analyze(10_000_000L, warnTxs, cycle, today)!!
        assertEquals(BurnRateStatus.WARNING, warnRes.status) // 60% / 50% = 1.20

        val dangerTxs = listOf(
            Transaction(3L, TransactionType.EXPENSE, 2_000_000L, 1L, categoryId = 1L),
            Transaction(4L, TransactionType.EXPENSE, 5_500_000L, 1L, categoryId = 2L),
        )
        val dangerRes = analyzer.analyze(10_000_000L, dangerTxs, cycle, today)!!
        assertEquals(BurnRateStatus.DANGER, dangerRes.status) // 75% / 50% = 1.50
        assertEquals(2L, dangerRes.topBurningCategoryId)
        assertEquals(5_500_000L, dangerRes.topBurningCategoryAmount)
    }

    @Test
    fun `AnomalyDetector flags categories exceeding 25 percent and minimum absolute spike`() {
        val detector = AnomalyDetector()
        val decCycle = BillingCycleCalculator.forDate(LocalDate.of(2026, 12, 10), 1, 0, ZoneOffset.UTC)
        val novCycle = BillingCycleCalculator.forDate(LocalDate.of(2026, 12, 10), 1, -1, ZoneOffset.UTC)
        val octCycle = BillingCycleCalculator.forDate(LocalDate.of(2026, 12, 10), 1, -2, ZoneOffset.UTC)

        fun ts(y: Int, m: Int, d: Int): Long =
            LocalDate.of(y, m, d).atTime(12, 0).atZone(ZoneOffset.UTC).toInstant().toEpochMilli()

        // Current Dec MTD (day 1..10): cat 1 = 1_500_000 (+50% over avg 1_000_000 -> ALERT!)
        // cat 2 = 250_000 (+25% over 200_000 -> +50_000 <= 100_000 min threshold -> NO ALERT)
        val decTxs = listOf(
            Transaction(1L, TransactionType.EXPENSE, 1_500_000L, 1L, categoryId = 1L, timestamp = ts(2026, 12, 5)),
            Transaction(2L, TransactionType.EXPENSE, 250_000L, 1L, categoryId = 2L, timestamp = ts(2026, 12, 6)),
        )
        val novTxs = listOf(
            Transaction(3L, TransactionType.EXPENSE, 1_000_000L, 1L, categoryId = 1L, timestamp = ts(2026, 11, 5)),
            Transaction(4L, TransactionType.EXPENSE, 200_000L, 1L, categoryId = 2L, timestamp = ts(2026, 11, 5)),
            // Late-month spend on Nov 25 should NOT pollute day-10 MTD baseline!
            Transaction(5L, TransactionType.EXPENSE, 5_000_000L, 1L, categoryId = 1L, timestamp = ts(2026, 11, 25)),
        )
        val octTxs = listOf(
            Transaction(6L, TransactionType.EXPENSE, 1_000_000L, 1L, categoryId = 1L, timestamp = ts(2026, 10, 4)),
            Transaction(7L, TransactionType.EXPENSE, 200_000L, 1L, categoryId = 2L, timestamp = ts(2026, 10, 4)),
        )

        val anomalies = detector.detect(
            currentCycle = decCycle,
            currentCycleTransactions = decTxs,
            previousCyclesWithTransactions = listOf(novCycle to novTxs, octCycle to octTxs),
            minAbsoluteIncrease = 100_000L,
            today = LocalDate.of(2026, 12, 10),
            zoneId = ZoneOffset.UTC,
        )

        assertEquals(1, anomalies.size)
        assertEquals(1L, anomalies.first().categoryId)
        assertEquals(50, anomalies.first().percentIncrease)
        assertEquals(500_000L, anomalies.first().absoluteIncrease)
    }

    @Test
    fun `LatteFactorDetector triggers only when 10 or more small WANT expenses occur`() {
        val detector = LatteFactorDetector()

        val nineSmallWants = (1..9).map { idx ->
            Transaction(idx.toLong(), TransactionType.EXPENSE, 35_000L, 1L, categoryId = wantCat.id)
        }
        assertNull(detector.detect(nineSmallWants, categoriesById, smallExpenseThreshold = 100_000L))

        val tenSmallWantsPlusNeed = nineSmallWants + listOf(
            Transaction(10L, TransactionType.EXPENSE, 45_000L, 1L, categoryId = wantCat.id),
            // NEED bucket should be ignored
            Transaction(11L, TransactionType.EXPENSE, 30_000L, 1L, categoryId = needCat.id),
            // Large WANT above threshold should be ignored
            Transaction(12L, TransactionType.EXPENSE, 500_000L, 1L, categoryId = wantCat.id),
        )
        val alert = detector.detect(tenSmallWantsPlusNeed, categoriesById, smallExpenseThreshold = 100_000L)
        assertNotNull(alert)
        assertEquals(10, alert!!.transactionCount)
        assertEquals(360_000L, alert.totalAmount)
    }

    @Test
    fun `HealthScoreEngine computes 100-point score for ideal 50-30-20 profile and handles missing income`() {
        val engine = HealthScoreEngine()

        // Ideal profile: Income 20M, Need 10M (50%), Want 6M (30%), Saving 4M (20%), within budget 20M
        val idealTxs = listOf(
            Transaction(1L, TransactionType.INCOME, 20_000_000L, 1L, categoryId = incomeCat.id),
            Transaction(2L, TransactionType.EXPENSE, 10_000_000L, 1L, categoryId = needCat.id),
            Transaction(3L, TransactionType.EXPENSE, 6_000_000L, 1L, categoryId = wantCat.id),
            Transaction(4L, TransactionType.EXPENSE, 4_000_000L, 1L, categoryId = savingCat.id),
        )
        val idealBudgets = listOf(
            Budget(1L, categoryId = null, amountLimit = 20_000_000L, periodKey = "2026-12"),
        )

        val idealRes = engine.evaluate(idealTxs, categoriesById, idealBudgets)
        assertEquals(40, idealRes.savingsScore)
        assertEquals(35, idealRes.budgetScore)
        assertEquals(25, idealRes.balanceScore)
        assertEquals(100, idealRes.totalScore)
        assertTrue(idealRes.hasIncomeData)

        // No income & no budget -> neutral 20 budget score + NoIncomeData insight
        val noIncomeRes = engine.evaluate(
            cycleTransactions = listOf(
                Transaction(1L, TransactionType.EXPENSE, 1_000_000L, 1L, categoryId = wantCat.id),
            ),
            categoriesById = categoriesById,
            budgets = emptyList(),
        )
        assertFalse(noIncomeRes.hasIncomeData)
        assertFalse(noIncomeRes.hasBudgetData)
        assertEquals(0, noIncomeRes.savingsScore)
        assertEquals(20, noIncomeRes.budgetScore)
        assertTrue(noIncomeRes.insights.contains(HealthInsight.NoIncomeData))
        assertTrue(noIncomeRes.insights.contains(HealthInsight.SuggestCreatingBudget))
    }

    @Test
    fun `RecurringScheduleCalculator clamps monthly day 31 safely for February`() {
        val jan31 = LocalDate.of(2026, 1, 31).atTime(9, 0).atZone(ZoneOffset.UTC).toInstant().toEpochMilli()
        val next = RecurringScheduleCalculator.computeNextRunAfter(
            currentRunAtMillis = jan31,
            frequency = RecurrenceFrequency.MONTHLY,
            dayOfPeriod = 31,
            zoneId = ZoneOffset.UTC,
        )
        val nextDate = Instant.ofEpochMilli(next).atZone(ZoneOffset.UTC).toLocalDate()
        assertEquals(LocalDate.of(2026, 2, 28), nextDate)
    }
}

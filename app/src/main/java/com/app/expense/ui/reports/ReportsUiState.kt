package com.app.expense.ui.reports

import androidx.compose.runtime.Immutable
import com.app.expense.domain.analytics.BurnRateResult
import com.app.expense.domain.analytics.CategoryAnomaly
import com.app.expense.domain.analytics.HealthScoreResult
import com.app.expense.domain.analytics.LatteFactorAlert
import com.app.expense.domain.model.BillingCycleCalculator
import com.app.expense.domain.model.BillingCycleRange
import com.app.expense.domain.model.Budget
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.TransactionWithDetails
import com.app.expense.ui.components.DailyBarData
import com.app.expense.ui.components.MonthlyBarData

@Immutable
data class CategoryBreakdownItem(
    val category: Category,
    val amount: Long,
    val percentage: Float,
    val transactionCount: Int,
)

@Immutable
data class BudgetProgressItem(
    val budget: Budget,
    val category: Category?,
    val spent: Long,
    val progressPercent: Int,
)

@Immutable
data class ReportsUiState(
    val periodOffset: Int = 0,
    val cycleStartDay: Int = 1,
    val activeCycle: BillingCycleRange = BillingCycleCalculator.forDate(),
    val selectedCategoryType: CategoryType = CategoryType.EXPENSE,
    val currencyCode: String = CurrencyCatalog.VND.code,
    val isPrivacyModeEnabled: Boolean = false,
    val healthScore: HealthScoreResult? = null,
    val burnRate: BurnRateResult? = null,
    val burnRateTopCategory: Category? = null,
    val anomalies: List<Pair<CategoryAnomaly, Category>> = emptyList(),
    val latteFactor: LatteFactorAlert? = null,
    val breakdownTotal: Long = 0L,
    val categoryBreakdowns: List<CategoryBreakdownItem> = emptyList(),
    val selectedSliceCategoryId: Long? = null,
    val sevenDayBars: List<DailyBarData> = emptyList(),
    val sevenDayAverage: Long = 0L,
    val selectedDailyBarIndex: Int = 6,
    val sixMonthBars: List<MonthlyBarData> = emptyList(),
    val selectedBarIndex: Int = 5,
    val budgetProgressList: List<BudgetProgressItem> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val transactionsByCategory: Map<Long, List<TransactionWithDetails>> = emptyMap(),
)

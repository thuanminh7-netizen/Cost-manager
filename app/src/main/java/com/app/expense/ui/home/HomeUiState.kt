package com.app.expense.ui.home

import androidx.compose.runtime.Immutable
import com.app.expense.domain.analytics.BurnRateResult
import com.app.expense.domain.analytics.SafeToSpendResult
import com.app.expense.domain.model.BillingCycleCalculator
import com.app.expense.domain.model.BillingCycleRange
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.QuickPresetWithDetails
import com.app.expense.domain.model.RecurringRule
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionWithDetails
import com.app.expense.domain.model.WalletWithBalance
import com.app.expense.ui.components.DailyBarData

@Immutable
data class UpcomingBillItem(
    val rule: RecurringRule,
    val category: Category?,
    val daysUntilDue: Int,
)

@Immutable
data class HomeUiState(
    val totalBalance: Long = 0L,
    val totalPositiveWalletBalance: Long = 0L,
    val periodIncome: Long = 0L,
    val periodExpense: Long = 0L,
    val periodNetFlow: Long = 0L,
    val todayExpense: Long = 0L,
    val todayIncome: Long = 0L,
    val todayTransactionCount: Int = 0,
    val dailyAverageExpense: Long = 0L,
    val lastSevenDaysBars: List<DailyBarData> = emptyList(),
    val totalMonthlyBudget: Long = 0L,
    val budgetProgressPercent: Int = 0,
    val cycleDaysRemaining: Int = 1,
    val currencyCode: String = CurrencyCatalog.VND.code,
    val cycleStartDay: Int = 1,
    val currentCycle: BillingCycleRange = BillingCycleCalculator.forDate(),
    val isPrivacyModeEnabled: Boolean = false,
    val showDriveBackupBanner: Boolean = false,
    val safeToSpend: SafeToSpendResult? = null,
    val burnRate: BurnRateResult? = null,
    val upcomingBills: List<UpcomingBillItem> = emptyList(),
    val wallets: List<WalletWithBalance> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val presets: List<QuickPresetWithDetails> = emptyList(),
    val recentTransactions: List<TransactionWithDetails> = emptyList(),
)

sealed interface HomeEvent {
    data class PresetRecorded(
        val label: String,
        val amountMinorUnits: Long,
        val currencyCode: String,
        val transaction: Transaction,
    ) : HomeEvent

    data class BillRecorded(
        val title: String,
        val transaction: Transaction,
    ) : HomeEvent

    data object BudgetSaved : HomeEvent
}

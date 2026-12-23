package com.app.expense.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.expense.di.DefaultDispatcher
import com.app.expense.domain.analytics.AnomalyDetector
import com.app.expense.domain.analytics.BurnRateAnalyzer
import com.app.expense.domain.analytics.HealthScoreEngine
import com.app.expense.domain.analytics.LatteFactorDetector
import com.app.expense.domain.model.BillingCycleCalculator
import com.app.expense.domain.model.Budget
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.model.TransactionWithDetails
import com.app.expense.domain.repository.BudgetRepository
import com.app.expense.domain.repository.CategoryRepository
import com.app.expense.domain.repository.TransactionRepository
import com.app.expense.domain.repository.UserPreferencesRepository
import com.app.expense.domain.repository.WalletRepository
import com.app.expense.ui.components.MonthlyBarData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportsViewModel @Inject constructor(
    walletRepository: WalletRepository,
    categoryRepository: CategoryRepository,
    transactionRepository: TransactionRepository,
    private val budgetRepository: BudgetRepository,
    userPreferencesRepository: UserPreferencesRepository,
    private val burnRateAnalyzer: BurnRateAnalyzer,
    private val anomalyDetector: AnomalyDetector,
    private val latteFactorDetector: LatteFactorDetector,
    private val healthScoreEngine: HealthScoreEngine,
    @DefaultDispatcher defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private data class SelectionState(
        val periodOffset: Int = 0,
        val categoryType: CategoryType = CategoryType.EXPENSE,
        val selectedSliceCategoryId: Long? = null,
        val selectedDailyBarIndex: Int = 6,
        val selectedBarIndex: Int = 5,
    )

    private val selectionState = MutableStateFlow(SelectionState())

    private val sixCyclesFlow = combine(
        userPreferencesRepository.userPreferences.map { it.cycleStartDay }.distinctUntilChanged(),
        selectionState.map { it.periodOffset }.distinctUntilChanged(),
    ) { startDay, offset ->
        val today = LocalDate.now()
        // Oldest -> newest (6 cycles ending at periodOffset)
        (-5..0).map { delta ->
            BillingCycleCalculator.forDate(
                referenceDate = today,
                cycleStartDay = startDay,
                periodOffset = offset + delta,
            )
        }
    }

    private val windowDataFlow = sixCyclesFlow.flatMapLatest { cycles ->
        val earliestStart = cycles.first().startMillis
        val latestEnd = cycles.last().endMillis
        val activeCycle = cycles.last()
        combine(
            transactionRepository.observeTransactionsInRange(earliestStart, latestEnd),
            budgetRepository.observeBudgetsForPeriod(activeCycle.periodKey),
        ) { windowTxs, activeBudgets ->
            Triple(cycles, windowTxs, activeBudgets)
        }
    }

    val uiState: StateFlow<ReportsUiState> = combine(
        windowDataFlow,
        categoryRepository.observeActiveCategories(),
        walletRepository.observeAllWallets(),
        userPreferencesRepository.userPreferences,
        selectionState,
    ) { (cycles, windowTxs, activeBudgets), categories, wallets, prefs, sel ->
        val activeCycle = cycles.last()
        val categoryById = categories.associateBy { it.id }
        val walletById = wallets.associateBy { it.id }
        val today = LocalDate.now()

        val txsByCycle = cycles.map { cycle ->
            cycle to windowTxs.filter { it.timestamp in cycle.startMillis..cycle.endMillis }
        }
        val activeTxs = txsByCycle.last().second
        val priorCyclesWithTxs = txsByCycle.dropLast(1).takeLast(3).reversed()

        // 1. Health Score (100 pts)
        val healthScore = healthScoreEngine.evaluate(
            cycleTransactions = activeTxs,
            categoriesById = categoryById,
            budgets = activeBudgets,
        )

        // 2. Burn Rate
        val totalCycleBudget = activeBudgets
            .firstOrNull { it.categoryId == null }
            ?.amountLimit
            ?: activeBudgets.fold(0L) { acc, b -> acc + b.amountLimit }

        val burnRate = burnRateAnalyzer.analyze(
            totalMonthlyBudget = totalCycleBudget,
            cycleTransactions = activeTxs,
            cycle = activeCycle,
            today = today,
        )
        val burnTopCat = burnRate?.topBurningCategoryId?.let { categoryById[it] }

        // 3. Rolling Baseline Anomalies (>25%)
        val minAbsoluteSpike = CurrencyCatalog.byCode(prefs.currencyCode).defaultSmallExpenseThreshold
        val rawAnomalies = anomalyDetector.detect(
            currentCycle = activeCycle,
            currentCycleTransactions = activeTxs,
            previousCyclesWithTransactions = priorCyclesWithTxs,
            minAbsoluteIncrease = minAbsoluteSpike,
            today = today,
        )
        val anomaliesWithCategory = rawAnomalies.mapNotNull { anomaly ->
            categoryById[anomaly.categoryId]?.let { cat -> anomaly to cat }
        }

        // 4. Latte Factor
        val latteAlert = latteFactorDetector.detect(
            cycleTransactions = activeTxs,
            categoriesById = categoryById,
            smallExpenseThreshold = prefs.smallExpenseThreshold,
        )

        // 5. Category Breakdown Donut Data
        val targetTxType = when (sel.categoryType) {
            CategoryType.EXPENSE -> TransactionType.EXPENSE
            CategoryType.INCOME -> TransactionType.INCOME
        }
        val filteredForDonut = activeTxs.filter { it.type == targetTxType && it.categoryId != null }
        val breakdownTotal = filteredForDonut.fold(0L) { acc, tx -> acc + tx.amount }

        val txDetailsByCategory = filteredForDonut
            .groupBy { it.categoryId!! }
            .mapValues { (_, list) ->
                list.sortedByDescending { it.timestamp }.map { tx ->
                    TransactionWithDetails(
                        transaction = tx,
                        wallet = walletById[tx.walletId],
                        toWallet = tx.toWalletId?.let { walletById[it] },
                        category = tx.categoryId?.let { categoryById[it] },
                    )
                }
            }

        val breakdowns = txDetailsByCategory.entries
            .mapNotNull { (catId, detailsList) ->
                val cat = categoryById[catId] ?: return@mapNotNull null
                val sum = detailsList.fold(0L) { acc, d -> acc + d.transaction.amount }
                val pct = if (breakdownTotal > 0L) sum.toFloat() / breakdownTotal.toFloat() else 0f
                CategoryBreakdownItem(
                    category = cat,
                    amount = sum,
                    percentage = pct,
                    transactionCount = detailsList.size,
                )
            }
            .sortedByDescending { it.amount }

        // 5b. Daily Spending (Last 7 Days up to cycle end or today)
        val anchorEndDate = if (today.isBefore(activeCycle.endDate)) today else activeCycle.endDate
        val expenseByDay = windowTxs
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { BillingCycleCalculator.toLocalDate(it.timestamp) }
            .mapValues { (_, list) -> list.fold(0L) { acc, tx -> acc + tx.amount } }
        val dayFmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM")
        val fullDayFmt = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")
        val sevenDayBars = (6 downTo 0).map { daysAgo ->
            val d = anchorEndDate.minusDays(daysAgo.toLong())
            com.app.expense.ui.components.DailyBarData(
                dateIso = d.toString(),
                shortLabel = d.format(dayFmt),
                fullDateLabel = d.format(fullDayFmt),
                expense = expenseByDay[d] ?: 0L,
            )
        }
        val sevenDayAverage = sevenDayBars.fold(0L) { acc, b -> acc + b.expense } / 7L

        // 6. 6-Cycle Income vs Expense Bar Chart
        val locale = Locale.getDefault()
        val isVi = locale.language.equals("vi", ignoreCase = true)
        val sixMonthBars = txsByCycle.map { (cycle, txs) ->
            var inc = 0L
            var exp = 0L
            for (tx in txs) {
                when (tx.type) {
                    TransactionType.INCOME -> inc += tx.amount
                    TransactionType.EXPENSE -> exp += tx.amount
                    TransactionType.TRANSFER -> Unit
                }
            }
            val label = if (isVi) {
                "T${cycle.anchorMonth.monthValue}"
            } else {
                cycle.anchorMonth.month.getDisplayName(TextStyle.SHORT, locale)
            }
            MonthlyBarData(
                periodKey = cycle.periodKey,
                label = label,
                income = inc,
                expense = exp,
            )
        }

        // 7. Budget Progress List
        val expenseTxs = activeTxs.filter { it.type == TransactionType.EXPENSE }
        val totalExpense = expenseTxs.fold(0L) { acc, tx -> acc + tx.amount }
        val expenseByCat = expenseTxs
            .filter { it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapValues { (_, list) -> list.fold(0L) { acc, tx -> acc + tx.amount } }

        val budgetProgressList = activeBudgets
            .sortedBy { it.categoryId ?: -1L }
            .map { budget ->
                val spent = if (budget.categoryId == null) {
                    totalExpense
                } else {
                    expenseByCat[budget.categoryId] ?: 0L
                }
                val pct = if (budget.amountLimit > 0L) {
                    ((spent.toDouble() / budget.amountLimit.toDouble()) * 100.0).roundToInt()
                } else {
                    0
                }
                BudgetProgressItem(
                    budget = budget,
                    category = budget.categoryId?.let { categoryById[it] },
                    spent = spent,
                    progressPercent = pct,
                )
            }

        ReportsUiState(
            periodOffset = sel.periodOffset,
            cycleStartDay = prefs.cycleStartDay,
            activeCycle = activeCycle,
            selectedCategoryType = sel.categoryType,
            currencyCode = prefs.currencyCode,
            isPrivacyModeEnabled = prefs.isPrivacyModeEnabled,
            healthScore = healthScore,
            burnRate = burnRate,
            burnRateTopCategory = burnTopCat,
            anomalies = anomaliesWithCategory,
            latteFactor = latteAlert,
            breakdownTotal = breakdownTotal,
            categoryBreakdowns = breakdowns,
            selectedSliceCategoryId = sel.selectedSliceCategoryId
                ?.takeIf { id -> breakdowns.any { it.category.id == id } },
            sevenDayBars = sevenDayBars,
            sevenDayAverage = sevenDayAverage,
            selectedDailyBarIndex = sel.selectedDailyBarIndex.coerceIn(0, (sevenDayBars.size - 1).coerceAtLeast(0)),
            sixMonthBars = sixMonthBars,
            selectedBarIndex = sel.selectedBarIndex.coerceIn(0, (sixMonthBars.size - 1).coerceAtLeast(0)),
            budgetProgressList = budgetProgressList,
            expenseCategories = categories.filter { it.type == CategoryType.EXPENSE },
            transactionsByCategory = txDetailsByCategory,
        )
    }
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = ReportsUiState(),
        )

    fun previousPeriod() {
        selectionState.update {
            it.copy(periodOffset = it.periodOffset - 1, selectedSliceCategoryId = null)
        }
    }

    fun nextPeriod() {
        selectionState.update {
            it.copy(periodOffset = it.periodOffset + 1, selectedSliceCategoryId = null)
        }
    }

    fun selectCategoryType(type: CategoryType) {
        selectionState.update {
            it.copy(categoryType = type, selectedSliceCategoryId = null)
        }
    }

    fun selectDonutCategory(categoryId: Long?) {
        selectionState.update { state ->
            val toggled = if (state.selectedSliceCategoryId == categoryId) null else categoryId
            state.copy(selectedSliceCategoryId = toggled)
        }
    }

    fun selectDailyBarIndex(index: Int) {
        selectionState.update { it.copy(selectedDailyBarIndex = index) }
    }

    fun selectBarIndex(index: Int) {
        selectionState.update { it.copy(selectedBarIndex = index) }
    }

    fun upsertBudget(
        categoryId: Long?,
        amountLimit: Long,
        autoRenew: Boolean,
    ) {
        if (amountLimit <= 0L) return
        val periodKey = uiState.value.activeCycle.periodKey
        viewModelScope.launch {
            budgetRepository.upsertBudget(
                Budget(
                    categoryId = categoryId,
                    amountLimit = amountLimit,
                    periodKey = periodKey,
                    autoRenew = autoRenew,
                ),
            )
        }
    }

    fun deleteBudget(budgetId: Long) {
        viewModelScope.launch {
            budgetRepository.deleteBudget(budgetId)
        }
    }
}

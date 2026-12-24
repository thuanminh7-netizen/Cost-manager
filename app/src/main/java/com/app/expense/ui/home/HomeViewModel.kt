package com.app.expense.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.expense.di.DefaultDispatcher
import com.app.expense.domain.analytics.BurnRateAnalyzer
import com.app.expense.domain.analytics.SafeToSpendCalculator
import com.app.expense.domain.model.BillingCycleCalculator
import com.app.expense.domain.model.Budget
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.RecurringRule
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.model.TransactionWithDetails
import com.app.expense.domain.model.WalletWithBalance
import com.app.expense.domain.repository.BudgetRepository
import com.app.expense.domain.repository.CategoryRepository
import com.app.expense.domain.repository.RecurringRuleRepository
import com.app.expense.domain.repository.TransactionRepository
import com.app.expense.domain.repository.UserPreferencesRepository
import com.app.expense.domain.repository.WalletRepository
import com.app.expense.domain.usecase.DeleteTransactionUseCase
import com.app.expense.domain.usecase.EnsureCycleBudgetsUseCase
import com.app.expense.domain.usecase.RecordRecurringBillUseCase
import com.app.expense.ui.components.DailyBarData
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlin.math.roundToInt

private val SparklineShortDayFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
private val SparklineFullDayFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private const val AGGREGATED_OTHER_SLICE_ID = -1L

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    walletRepository: WalletRepository,
    categoryRepository: CategoryRepository,
    transactionRepository: TransactionRepository,
    private val budgetRepository: BudgetRepository,
    recurringRuleRepository: RecurringRuleRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val deleteTransactionUseCase: DeleteTransactionUseCase,
    private val recordRecurringBillUseCase: RecordRecurringBillUseCase,
    private val ensureCycleBudgetsUseCase: EnsureCycleBudgetsUseCase,
    private val safeToSpendCalculator: SafeToSpendCalculator,
    private val burnRateAnalyzer: BurnRateAnalyzer,
    @DefaultDispatcher defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val _events = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            val prefs = userPreferencesRepository.userPreferences.first()
            ensureCycleBudgetsUseCase(prefs.cycleStartDay)
        }
    }

    private val currentCycleFlow = userPreferencesRepository.userPreferences
        .map { it.cycleStartDay }
        .distinctUntilChanged()
        .map { startDay ->
            BillingCycleCalculator.forDate(
                referenceDate = LocalDate.now(),
                cycleStartDay = startDay,
                periodOffset = 0,
            )
        }

    private val cycleContextFlow = currentCycleFlow.flatMapLatest { cycle ->
        val today = LocalDate.now()
        val zone = ZoneId.systemDefault()
        val sevenDaysStartMillis = today.minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()
        val queryStartMillis = minOf(cycle.startMillis, sevenDaysStartMillis)
        val queryEndMillis = maxOf(
            cycle.endMillis,
            today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L,
        )
        combine(
            transactionRepository.observePeriodSummary(cycle.startMillis, cycle.endMillis),
            transactionRepository.observeTransactionsInRange(queryStartMillis, queryEndMillis),
            budgetRepository.observeBudgetsForPeriod(cycle.periodKey),
        ) { summary, windowTxs, budgets ->
            CycleAnalyticsBundle(
                cycle = cycle,
                totalIncome = summary.totalIncome,
                totalExpense = summary.totalExpense,
                cycleTransactions = windowTxs.filter { it.timestamp in cycle.startMillis..cycle.endMillis },
                sevenDayWindowTransactions = windowTxs,
                budgets = budgets,
            )
        }
    }

    private val threeDaysAheadMillis: Long
        get() = LocalDate.now().plusDays(4).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1L

    private val coreDataFlow = combine(
        walletRepository.observeActiveWalletsWithBalance(),
        categoryRepository.observeActiveCategories(),
        transactionRepository.observeRecentTransactions(limit = 5),
        transactionRepository.observeTransactionCount(),
    ) { wallets, categories, recentTxs, txCount ->
        HomeCoreBundle(
            wallets = wallets,
            categories = categories,
            recentTxs = recentTxs,
            txCount = txCount,
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        coreDataFlow,
        userPreferencesRepository.userPreferences,
        cycleContextFlow,
        recurringRuleRepository.observeUpcomingRules(threeDaysAheadMillis),
    ) { bundle, prefs, cycleCtx, upcomingRules ->
        val walletById = bundle.wallets.associate { it.wallet.id to it.wallet }
        val categoryById = bundle.categories.associateBy { it.id }

        val totalBalance = bundle.wallets
            .filter { it.wallet.includeInTotal }
            .fold(0L) { acc, item -> acc + item.currentBalance }

        val totalPositiveWalletBalance = bundle.wallets
            .filter { it.currentBalance > 0L }
            .fold(0L) { acc, item -> acc + item.currentBalance }

        val recentDetails = bundle.recentTxs.map { tx ->
            TransactionWithDetails(
                transaction = tx,
                wallet = walletById[tx.walletId],
                toWallet = tx.toWalletId?.let { walletById[it] },
                category = tx.categoryId?.let { categoryById[it] },
            )
        }

        val totalMonthlyBudget = cycleCtx.budgets
            .firstOrNull { it.categoryId == null }
            ?.amountLimit
            ?: cycleCtx.budgets.fold(0L) { acc, b -> acc + b.amountLimit }

        val budgetProgressPercent = if (totalMonthlyBudget > 0L) {
            ((cycleCtx.totalExpense.toDouble() / totalMonthlyBudget.toDouble()) * 100.0)
                .roundToInt()
                .coerceAtLeast(0)
        } else {
            0
        }

        val today = LocalDate.now()
        val safeToSpend = safeToSpendCalculator.calculate(
            totalMonthlyBudget = totalMonthlyBudget,
            totalExpenseInCycle = cycleCtx.totalExpense,
            cycle = cycleCtx.cycle,
            today = today,
        )
        val burnRate = burnRateAnalyzer.analyze(
            totalMonthlyBudget = totalMonthlyBudget,
            cycleTransactions = cycleCtx.cycleTransactions,
            cycle = cycleCtx.cycle,
            today = today,
        )

        val zone = ZoneId.systemDefault()
        val todayStartMillis = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val todayEndMillis = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        var todayExpense = 0L
        var todayIncome = 0L
        var todayTxCount = 0
        for (tx in cycleCtx.cycleTransactions) {
            if (tx.timestamp in todayStartMillis..todayEndMillis) {
                todayTxCount++
                when (tx.type) {
                    TransactionType.EXPENSE -> todayExpense += tx.amount
                    TransactionType.INCOME -> todayIncome += tx.amount
                    TransactionType.TRANSFER -> Unit
                }
            }
        }
        val elapsedDays = (ChronoUnit.DAYS.between(cycleCtx.cycle.startDate, today) + 1L)
            .coerceIn(1L, cycleCtx.cycle.totalDays.toLong())
        val dailyAverageExpense = cycleCtx.totalExpense / elapsedDays
        val cycleDaysRemaining = (ChronoUnit.DAYS.between(today, cycleCtx.cycle.endDate) + 1L)
            .toInt()
            .coerceAtLeast(1)

        // Last 7 days daily spending sparkline bars
        val expenseByDay = cycleCtx.sevenDayWindowTransactions
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { BillingCycleCalculator.toLocalDate(it.timestamp) }
            .mapValues { (_, list) -> list.fold(0L) { acc, tx -> acc + tx.amount } }

        val lastSevenDaysBars = (6 downTo 0).map { daysAgo ->
            val date = today.minusDays(daysAgo.toLong())
            DailyBarData(
                dateIso = date.toString(),
                shortLabel = date.format(SparklineShortDayFmt),
                fullDateLabel = date.format(SparklineFullDayFmt),
                expense = expenseByDay[date] ?: 0L,
            )
        }

        // Cycle expense breakdown by category for the interactive Home Donut Chart
        val expenseTxsWithCategory = cycleCtx.cycleTransactions
            .filter { it.type == TransactionType.EXPENSE && it.categoryId != null }
        val categorizedExpenseTotal = expenseTxsWithCategory.fold(0L) { acc, tx -> acc + tx.amount }

        val rawSortedSlices = expenseTxsWithCategory
            .groupBy { it.categoryId!! }
            .entries
            .mapNotNull { (catId, txs) ->
                val cat = categoryById[catId] ?: return@mapNotNull null
                val sum = txs.fold(0L) { acc, tx -> acc + tx.amount }
                if (sum <= 0L) return@mapNotNull null
                val pct = if (categorizedExpenseTotal > 0L) {
                    sum.toFloat() / categorizedExpenseTotal.toFloat()
                } else {
                    0f
                }
                HomeCategorySlice(
                    id = cat.id,
                    category = cat,
                    amount = sum,
                    percentage = pct,
                    transactionCount = txs.size,
                    colorHex = cat.colorHex,
                    iconName = cat.iconName,
                )
            }
            .sortedByDescending { it.amount }

        val totalCategoryCount = rawSortedSlices.size
        val displaySlices = if (rawSortedSlices.size <= 5) {
            rawSortedSlices
        } else {
            val topFour = rawSortedSlices.take(4)
            val rest = rawSortedSlices.drop(4)
            val otherSum = rest.fold(0L) { acc, item -> acc + item.amount }
            val otherCount = rest.fold(0) { acc, item -> acc + item.transactionCount }
            val otherPct = if (categorizedExpenseTotal > 0L) {
                otherSum.toFloat() / categorizedExpenseTotal.toFloat()
            } else {
                0f
            }
            topFour + HomeCategorySlice(
                id = AGGREGATED_OTHER_SLICE_ID,
                category = null,
                amount = otherSum,
                percentage = otherPct,
                transactionCount = otherCount,
                colorHex = "#64748B",
                iconName = "more_horiz",
            )
        }

        val upcomingBillItems = upcomingRules
            .filter { !it.autoCreate }
            .map { rule ->
                val dueDate = Instant.ofEpochMilli(rule.nextRunAt).atZone(zone).toLocalDate()
                val daysUntil = ChronoUnit.DAYS.between(today, dueDate).toInt()
                UpcomingBillItem(
                    rule = rule,
                    category = categoryById[rule.categoryId],
                    daysUntilDue = daysUntil,
                )
            }

        HomeUiState(
            totalBalance = totalBalance,
            totalPositiveWalletBalance = totalPositiveWalletBalance,
            periodIncome = cycleCtx.totalIncome,
            periodExpense = cycleCtx.totalExpense,
            periodNetFlow = cycleCtx.totalIncome - cycleCtx.totalExpense,
            todayExpense = todayExpense,
            todayIncome = todayIncome,
            todayTransactionCount = todayTxCount,
            dailyAverageExpense = dailyAverageExpense,
            lastSevenDaysBars = lastSevenDaysBars,
            categorySlices = displaySlices,
            totalCategoryCount = totalCategoryCount,
            totalMonthlyBudget = totalMonthlyBudget,
            budgetProgressPercent = budgetProgressPercent,
            cycleDaysRemaining = cycleDaysRemaining,
            currencyCode = prefs.currencyCode,
            cycleStartDay = prefs.cycleStartDay,
            currentCycle = cycleCtx.cycle,
            isPrivacyModeEnabled = prefs.isPrivacyModeEnabled,
            showDriveBackupBanner = bundle.txCount >= 3 && !prefs.isDriveBannerDismissed && !prefs.isAutoBackupEnabled,
            safeToSpend = safeToSpend,
            burnRate = burnRate,
            upcomingBills = upcomingBillItems,
            wallets = bundle.wallets,
            expenseCategories = bundle.categories.filter { it.type == CategoryType.EXPENSE },
            recentTransactions = recentDetails,
        )
    }
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = HomeUiState(),
        )

    fun togglePrivacyMode() {
        val current = uiState.value.isPrivacyModeEnabled
        viewModelScope.launch {
            userPreferencesRepository.setPrivacyModeEnabled(!current)
        }
    }

    fun dismissDriveBackupBanner() {
        viewModelScope.launch {
            userPreferencesRepository.setDriveBannerDismissed(true)
        }
    }

    fun recordUpcomingBill(rule: RecurringRule) {
        viewModelScope.launch {
            val savedTx = recordRecurringBillUseCase(rule)
            _events.emit(
                HomeEvent.BillRecorded(
                    title = rule.title,
                    transaction = savedTx,
                ),
            )
        }
    }

    fun saveBudget(
        categoryId: Long?,
        amountLimit: Long,
        autoRenew: Boolean,
    ) {
        if (amountLimit <= 0L) return
        val periodKey = uiState.value.currentCycle.periodKey
        viewModelScope.launch {
            budgetRepository.upsertBudget(
                Budget(
                    categoryId = categoryId,
                    amountLimit = amountLimit,
                    periodKey = periodKey,
                    autoRenew = autoRenew,
                ),
            )
            _events.emit(HomeEvent.BudgetSaved)
        }
    }

    fun undoTransaction(transactionId: Long) {
        viewModelScope.launch {
            deleteTransactionUseCase.delete(transactionId)
        }
    }

    private data class HomeCoreBundle(
        val wallets: List<WalletWithBalance>,
        val categories: List<Category>,
        val recentTxs: List<Transaction>,
        val txCount: Int,
    )

    private data class CycleAnalyticsBundle(
        val cycle: com.app.expense.domain.model.BillingCycleRange,
        val totalIncome: Long,
        val totalExpense: Long,
        val cycleTransactions: List<Transaction>,
        val sevenDayWindowTransactions: List<Transaction>,
        val budgets: List<Budget>,
    )
}

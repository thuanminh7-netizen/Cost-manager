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
import com.app.expense.domain.model.QuickPreset
import com.app.expense.domain.model.QuickPresetWithDetails
import com.app.expense.domain.model.RecurringRule
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionWithDetails
import com.app.expense.domain.model.WalletWithBalance
import com.app.expense.domain.repository.BudgetRepository
import com.app.expense.domain.repository.CategoryRepository
import com.app.expense.domain.repository.QuickPresetRepository
import com.app.expense.domain.repository.RecurringRuleRepository
import com.app.expense.domain.repository.TransactionRepository
import com.app.expense.domain.repository.UserPreferencesRepository
import com.app.expense.domain.repository.WalletRepository
import com.app.expense.domain.usecase.ApplyQuickPresetUseCase
import com.app.expense.domain.usecase.DeleteTransactionUseCase
import com.app.expense.domain.usecase.EnsureCycleBudgetsUseCase
import com.app.expense.domain.usecase.RecordRecurringBillUseCase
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
import java.time.temporal.ChronoUnit
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    walletRepository: WalletRepository,
    categoryRepository: CategoryRepository,
    transactionRepository: TransactionRepository,
    budgetRepository: BudgetRepository,
    recurringRuleRepository: RecurringRuleRepository,
    private val quickPresetRepository: QuickPresetRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val applyQuickPresetUseCase: ApplyQuickPresetUseCase,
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
        combine(
            transactionRepository.observePeriodSummary(cycle.startMillis, cycle.endMillis),
            transactionRepository.observeTransactionsInRange(cycle.startMillis, cycle.endMillis),
            budgetRepository.observeBudgetsForPeriod(cycle.periodKey),
        ) { summary, cycleTxs, budgets ->
            CycleAnalyticsBundle(
                cycle = cycle,
                totalIncome = summary.totalIncome,
                totalExpense = summary.totalExpense,
                cycleTransactions = cycleTxs,
                budgets = budgets,
            )
        }
    }

    private val threeDaysAheadMillis: Long
        get() = LocalDate.now().plusDays(4).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1L

    private val coreDataFlow = combine(
        walletRepository.observeActiveWalletsWithBalance(),
        categoryRepository.observeActiveCategories(),
        quickPresetRepository.observePresets(),
        transactionRepository.observeRecentTransactions(limit = 5),
        transactionRepository.observeTransactionCount(),
    ) { wallets, categories, presets, recentTxs, txCount ->
        HomeCoreBundle(
            wallets = wallets,
            categories = categories,
            presets = presets,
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

        val presetsWithDetails = bundle.presets.map { preset ->
            QuickPresetWithDetails(
                preset = preset,
                wallet = walletById[preset.walletId],
                category = categoryById[preset.categoryId],
            )
        }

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
                    com.app.expense.domain.model.TransactionType.EXPENSE -> todayExpense += tx.amount
                    com.app.expense.domain.model.TransactionType.INCOME -> todayIncome += tx.amount
                    com.app.expense.domain.model.TransactionType.TRANSFER -> Unit
                }
            }
        }
        val elapsedDays = (ChronoUnit.DAYS.between(cycleCtx.cycle.startDate, today) + 1L)
            .coerceIn(1L, cycleCtx.cycle.totalDays.toLong())
        val dailyAverageExpense = cycleCtx.totalExpense / elapsedDays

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
            periodIncome = cycleCtx.totalIncome,
            periodExpense = cycleCtx.totalExpense,
            todayExpense = todayExpense,
            todayIncome = todayIncome,
            todayTransactionCount = todayTxCount,
            dailyAverageExpense = dailyAverageExpense,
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
            presets = presetsWithDetails,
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

    fun triggerPreset(preset: QuickPreset) {
        viewModelScope.launch {
            val savedTx = applyQuickPresetUseCase(preset)
            _events.emit(
                HomeEvent.PresetRecorded(
                    label = preset.label,
                    amountMinorUnits = preset.amount,
                    currencyCode = uiState.value.currencyCode,
                    transaction = savedTx,
                ),
            )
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

    fun undoTransaction(transactionId: Long) {
        viewModelScope.launch {
            deleteTransactionUseCase.delete(transactionId)
        }
    }

    fun createQuickPreset(
        label: String,
        amountMinorUnits: Long,
        categoryId: Long,
    ) {
        val cleanLabel = label.trim()
        val walletId = uiState.value.wallets.firstOrNull()?.wallet?.id ?: return
        if (cleanLabel.isEmpty() || amountMinorUnits <= 0L) return

        viewModelScope.launch {
            val nextSort = (uiState.value.presets.maxOfOrNull { it.preset.sortOrder } ?: -1) + 1
            quickPresetRepository.upsertPreset(
                QuickPreset(
                    label = cleanLabel,
                    type = CategoryType.EXPENSE,
                    amount = amountMinorUnits,
                    walletId = walletId,
                    categoryId = categoryId,
                    sortOrder = nextSort,
                ),
            )
        }
    }

    private data class HomeCoreBundle(
        val wallets: List<WalletWithBalance>,
        val categories: List<Category>,
        val presets: List<QuickPreset>,
        val recentTxs: List<Transaction>,
        val txCount: Int,
    )

    private data class CycleAnalyticsBundle(
        val cycle: com.app.expense.domain.model.BillingCycleRange,
        val totalIncome: Long,
        val totalExpense: Long,
        val cycleTransactions: List<Transaction>,
        val budgets: List<Budget>,
    )
}

package com.app.expense.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.expense.di.DefaultDispatcher
import com.app.expense.domain.model.BillingCycleCalculator
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.QuickPreset
import com.app.expense.domain.model.QuickPresetWithDetails
import com.app.expense.domain.model.TransactionWithDetails
import com.app.expense.domain.repository.CategoryRepository
import com.app.expense.domain.repository.QuickPresetRepository
import com.app.expense.domain.repository.TransactionRepository
import com.app.expense.domain.repository.UserPreferencesRepository
import com.app.expense.domain.repository.WalletRepository
import com.app.expense.domain.usecase.ApplyQuickPresetUseCase
import com.app.expense.domain.usecase.DeleteTransactionUseCase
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    walletRepository: WalletRepository,
    categoryRepository: CategoryRepository,
    transactionRepository: TransactionRepository,
    private val quickPresetRepository: QuickPresetRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val applyQuickPresetUseCase: ApplyQuickPresetUseCase,
    private val deleteTransactionUseCase: DeleteTransactionUseCase,
    @DefaultDispatcher defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val _events = MutableSharedFlow<HomeEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<HomeEvent> = _events.asSharedFlow()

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

    private val periodSummaryFlow = currentCycleFlow.flatMapLatest { cycle ->
        transactionRepository.observePeriodSummary(cycle.startMillis, cycle.endMillis)
            .map { summary -> cycle to summary }
    }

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
        periodSummaryFlow,
    ) { bundle, prefs, (cycle, summary) ->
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

        HomeUiState(
            totalBalance = totalBalance,
            periodIncome = summary.totalIncome,
            periodExpense = summary.totalExpense,
            currencyCode = prefs.currencyCode,
            cycleStartDay = prefs.cycleStartDay,
            currentCycle = cycle,
            isPrivacyModeEnabled = prefs.isPrivacyModeEnabled,
            showDriveBackupBanner = bundle.txCount >= 3 && !prefs.isDriveBannerDismissed && !prefs.isAutoBackupEnabled,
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

    fun undoPresetTransaction(transactionId: Long) {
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
        val wallets: List<com.app.expense.domain.model.WalletWithBalance>,
        val categories: List<com.app.expense.domain.model.Category>,
        val presets: List<QuickPreset>,
        val recentTxs: List<com.app.expense.domain.model.Transaction>,
        val txCount: Int,
    )
}

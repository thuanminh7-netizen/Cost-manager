package com.app.expense.ui.history

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.expense.di.DefaultDispatcher
import com.app.expense.domain.model.BillingCycleCalculator
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.model.TransactionWithDetails
import com.app.expense.domain.parser.TextNormalizer
import com.app.expense.domain.repository.CategoryRepository
import com.app.expense.domain.repository.TransactionRepository
import com.app.expense.domain.repository.UserPreferencesRepository
import com.app.expense.domain.repository.WalletRepository
import com.app.expense.domain.usecase.DeleteTransactionUseCase
import com.app.expense.ui.components.categoryStringRes
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HistoryViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    walletRepository: WalletRepository,
    categoryRepository: CategoryRepository,
    transactionRepository: TransactionRepository,
    userPreferencesRepository: UserPreferencesRepository,
    private val deleteTransactionUseCase: DeleteTransactionUseCase,
    @DefaultDispatcher defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private data class FilterState(
        val periodOffset: Int = 0,
        val searchQuery: String = "",
        val selectedType: TransactionType? = null,
        val selectedWalletId: Long? = null,
        val selectedCategoryId: Long? = null,
    )

    private val filterState = MutableStateFlow(FilterState())

    private val _events = MutableSharedFlow<HistoryEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<HistoryEvent> = _events.asSharedFlow()

    private val activeCycleFlow = combine(
        userPreferencesRepository.userPreferences.map { it.cycleStartDay }.distinctUntilChanged(),
        filterState.map { it.periodOffset }.distinctUntilChanged(),
    ) { startDay, offset ->
        BillingCycleCalculator.forDate(
            referenceDate = LocalDate.now(),
            cycleStartDay = startDay,
            periodOffset = offset,
        )
    }

    private val periodTransactionsFlow = activeCycleFlow.flatMapLatest { cycle ->
        transactionRepository.observeTransactionsInRange(cycle.startMillis, cycle.endMillis)
            .map { txs -> cycle to txs }
    }

    val uiState: StateFlow<HistoryUiState> = combine(
        periodTransactionsFlow,
        walletRepository.observeAllWallets(),
        categoryRepository.observeActiveCategories(),
        userPreferencesRepository.userPreferences,
        filterState,
    ) { (cycle, transactions), allWallets, categories, prefs, filter ->
        val walletById = allWallets.associateBy { it.id }
        val categoryById = categories.associateBy { it.id }

        val normalizedQuery = TextNormalizer.normalizeUnaccented(filter.searchQuery)
        val rawDigitsQuery = filter.searchQuery.filter { it.isDigit() }

        val detailed = transactions.map { tx ->
            TransactionWithDetails(
                transaction = tx,
                wallet = walletById[tx.walletId],
                toWallet = tx.toWalletId?.let { walletById[it] },
                category = tx.categoryId?.let { categoryById[it] },
            )
        }

        val filtered = detailed.filter { item ->
            val tx = item.transaction
            val matchesType = filter.selectedType == null || tx.type == filter.selectedType
            val matchesWallet = filter.selectedWalletId == null ||
                tx.walletId == filter.selectedWalletId ||
                tx.toWalletId == filter.selectedWalletId
            val matchesCategory = filter.selectedCategoryId == null ||
                tx.categoryId == filter.selectedCategoryId

            val matchesSearch = if (filter.searchQuery.isBlank()) {
                true
            } else {
                val noteMatch = normalizedQuery.isNotEmpty() &&
                    TextNormalizer.normalizeUnaccented(tx.note).contains(normalizedQuery)
                val catName = item.category?.let { cat ->
                    if (cat.isCustom) cat.nameKey
                    else categoryStringRes(cat.nameKey)?.let { appContext.getString(it) } ?: cat.nameKey
                }.orEmpty()
                val categoryMatch = normalizedQuery.isNotEmpty() &&
                    TextNormalizer.normalizeUnaccented(catName).contains(normalizedQuery)
                val walletMatch = normalizedQuery.isNotEmpty() && (
                    TextNormalizer.normalizeUnaccented(item.wallet?.name.orEmpty()).contains(normalizedQuery) ||
                        TextNormalizer.normalizeUnaccented(item.toWallet?.name.orEmpty()).contains(normalizedQuery)
                    )
                val amountMatch = rawDigitsQuery.isNotEmpty() &&
                    tx.amount.toString().contains(rawDigitsQuery)

                noteMatch || categoryMatch || walletMatch || amountMatch
            }

            matchesType && matchesWallet && matchesCategory && matchesSearch
        }

        var periodIncome = 0L
        var periodExpense = 0L
        for (item in filtered) {
            when (item.transaction.type) {
                TransactionType.INCOME -> periodIncome += item.transaction.amount
                TransactionType.EXPENSE -> periodExpense += item.transaction.amount
                TransactionType.TRANSFER -> Unit
            }
        }

        val grouped = filtered
            .groupBy { BillingCycleCalculator.toLocalDate(it.transaction.timestamp) }
            .entries
            .sortedByDescending { it.key }
            .map { (date, dayItems) ->
                var dayIncome = 0L
                var dayExpense = 0L
                for (entry in dayItems) {
                    when (entry.transaction.type) {
                        TransactionType.INCOME -> dayIncome += entry.transaction.amount
                        TransactionType.EXPENSE -> dayExpense += entry.transaction.amount
                        TransactionType.TRANSFER -> Unit
                    }
                }
                DailyTransactionGroup(
                    date = date,
                    dayIncome = dayIncome,
                    dayExpense = dayExpense,
                    transactions = dayItems,
                )
            }

        HistoryUiState(
            periodOffset = filter.periodOffset,
            cycleStartDay = prefs.cycleStartDay,
            activeCycle = cycle,
            currencyCode = prefs.currencyCode,
            isPrivacyModeEnabled = prefs.isPrivacyModeEnabled,
            searchQuery = filter.searchQuery,
            selectedType = filter.selectedType,
            selectedWalletId = filter.selectedWalletId,
            selectedCategoryId = filter.selectedCategoryId,
            wallets = allWallets.filter { !it.isArchived },
            categories = categories,
            periodIncome = periodIncome,
            periodExpense = periodExpense,
            dailyGroups = grouped,
            totalInPeriodCount = transactions.size,
        )
    }
        .flowOn(defaultDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = HistoryUiState(),
        )

    fun previousPeriod() {
        filterState.update { it.copy(periodOffset = it.periodOffset - 1) }
    }

    fun nextPeriod() {
        filterState.update { it.copy(periodOffset = it.periodOffset + 1) }
    }

    fun onSearchQueryChange(query: String) {
        filterState.update { it.copy(searchQuery = query) }
    }

    fun onSelectType(type: TransactionType?) {
        filterState.update { it.copy(selectedType = type) }
    }

    fun onSelectWallet(walletId: Long?) {
        filterState.update { it.copy(selectedWalletId = walletId) }
    }

    fun onSelectCategory(categoryId: Long?) {
        filterState.update { it.copy(selectedCategoryId = categoryId) }
    }

    fun clearFilters() {
        filterState.update {
            it.copy(
                searchQuery = "",
                selectedType = null,
                selectedWalletId = null,
                selectedCategoryId = null,
            )
        }
    }

    fun deleteTransaction(transaction: Transaction) {
        viewModelScope.launch {
            deleteTransactionUseCase.delete(transaction.id)
            _events.emit(HistoryEvent.TransactionDeleted(transaction))
        }
    }

    fun restoreTransaction(transaction: Transaction) {
        viewModelScope.launch {
            deleteTransactionUseCase.restore(transaction)
        }
    }
}

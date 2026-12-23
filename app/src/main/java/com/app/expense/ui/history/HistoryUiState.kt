package com.app.expense.ui.history

import androidx.compose.runtime.Immutable
import com.app.expense.domain.model.BillingCycleCalculator
import com.app.expense.domain.model.BillingCycleRange
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.model.TransactionWithDetails
import com.app.expense.domain.model.Wallet
import java.time.LocalDate

@Immutable
data class DailyTransactionGroup(
    val date: LocalDate,
    val dayIncome: Long,
    val dayExpense: Long,
    val transactions: List<TransactionWithDetails>,
)

@Immutable
data class HistoryUiState(
    val periodOffset: Int = 0,
    val cycleStartDay: Int = 1,
    val activeCycle: BillingCycleRange = BillingCycleCalculator.forDate(),
    val currencyCode: String = CurrencyCatalog.VND.code,
    val isPrivacyModeEnabled: Boolean = false,
    val searchQuery: String = "",
    val selectedType: TransactionType? = null,
    val selectedWalletId: Long? = null,
    val selectedCategoryId: Long? = null,
    val wallets: List<Wallet> = emptyList(),
    val categories: List<Category> = emptyList(),
    val periodIncome: Long = 0L,
    val periodExpense: Long = 0L,
    val dailyGroups: List<DailyTransactionGroup> = emptyList(),
    val totalInPeriodCount: Int = 0,
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            selectedType != null ||
            selectedWalletId != null ||
            selectedCategoryId != null

    val selectedWallet: Wallet?
        get() = wallets.firstOrNull { it.id == selectedWalletId }

    val selectedCategory: Category?
        get() = categories.firstOrNull { it.id == selectedCategoryId }
}

sealed interface HistoryEvent {
    data class TransactionDeleted(val deleted: Transaction) : HistoryEvent
}

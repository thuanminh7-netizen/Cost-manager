package com.app.expense.ui.home

import androidx.compose.runtime.Immutable
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.WalletWithBalance

@Immutable
data class HomeUiState(
    val totalBalance: Long = 0L,
    val periodIncome: Long = 0L,
    val periodExpense: Long = 0L,
    val currencyCode: String = CurrencyCatalog.VND.code,
    val cycleStartDay: Int = 1,
    val isPrivacyModeEnabled: Boolean = false,
    val wallets: List<WalletWithBalance> = emptyList(),
)

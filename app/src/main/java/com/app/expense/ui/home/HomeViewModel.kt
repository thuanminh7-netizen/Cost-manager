package com.app.expense.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.expense.di.DefaultDispatcher
import com.app.expense.domain.repository.TransactionRepository
import com.app.expense.domain.repository.UserPreferencesRepository
import com.app.expense.domain.repository.WalletRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    walletRepository: WalletRepository,
    transactionRepository: TransactionRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    @DefaultDispatcher defaultDispatcher: CoroutineDispatcher,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        walletRepository.observeActiveWalletsWithBalance(),
        userPreferencesRepository.userPreferences,
        transactionRepository.observePeriodSummary(0L, Long.MAX_VALUE),
    ) { wallets, prefs, summary ->
        val totalBalance = wallets
            .filter { it.wallet.includeInTotal }
            .fold(0L) { acc, item -> acc + item.currentBalance }

        HomeUiState(
            totalBalance = totalBalance,
            periodIncome = summary.totalIncome,
            periodExpense = summary.totalExpense,
            currencyCode = prefs.currencyCode,
            cycleStartDay = prefs.cycleStartDay,
            isPrivacyModeEnabled = prefs.isPrivacyModeEnabled,
            wallets = wallets,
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
}

package com.app.expense.ui.onboarding

import androidx.compose.runtime.Immutable
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.CurrencyOption

@Immutable
data class OnboardingUiState(
    val step: Int = 1,
    val suggestedCurrencyCode: String = CurrencyCatalog.VND.code,
    val selectedCurrencyCode: String = CurrencyCatalog.VND.code,
    val supportedCurrencies: List<CurrencyOption> = CurrencyCatalog.supported,
    val cycleStartDay: Int = 1,
    val cashBalanceInput: String = "",
    val bankBalanceInput: String = "",
    val isSubmitting: Boolean = false,
) {
    val selectedCurrency: CurrencyOption
        get() = CurrencyCatalog.byCode(selectedCurrencyCode)
}

sealed interface OnboardingEvent {
    data object Completed : OnboardingEvent
}

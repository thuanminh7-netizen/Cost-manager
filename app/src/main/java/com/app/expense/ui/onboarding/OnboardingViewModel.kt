package com.app.expense.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.MoneyFormatter
import com.app.expense.domain.usecase.CompleteOnboardingUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val completeOnboardingUseCase: CompleteOnboardingUseCase,
) : ViewModel() {

    private val suggestedCurrency = Locale.getDefault().let { locale ->
        CurrencyCatalog.suggestForLocale(
            countryCode = locale.country,
            languageCode = locale.language,
        )
    }

    private val _uiState = MutableStateFlow(
        OnboardingUiState(
            suggestedCurrencyCode = suggestedCurrency.code,
            selectedCurrencyCode = suggestedCurrency.code,
        ),
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<OnboardingEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<OnboardingEvent> = _events.asSharedFlow()

    fun selectCurrency(currencyCode: String) {
        _uiState.update { it.copy(selectedCurrencyCode = currencyCode) }
    }

    fun setCycleStartDay(day: Int) {
        _uiState.update { it.copy(cycleStartDay = day.coerceIn(1, 28)) }
    }

    fun incrementCycleStartDay() {
        _uiState.update { state ->
            val next = if (state.cycleStartDay >= 28) 1 else state.cycleStartDay + 1
            state.copy(cycleStartDay = next)
        }
    }

    fun decrementCycleStartDay() {
        _uiState.update { state ->
            val prev = if (state.cycleStartDay <= 1) 28 else state.cycleStartDay - 1
            state.copy(cycleStartDay = prev)
        }
    }

    fun nextStep() {
        _uiState.update { it.copy(step = 2) }
    }

    fun previousStep() {
        _uiState.update { it.copy(step = 1) }
    }

    fun onCashBalanceInputChange(value: String) {
        val sanitized = sanitizeNumericInput(value, _uiState.value.selectedCurrency.fractionDigits)
        _uiState.update { it.copy(cashBalanceInput = sanitized) }
    }

    fun onBankBalanceInputChange(value: String) {
        val sanitized = sanitizeNumericInput(value, _uiState.value.selectedCurrency.fractionDigits)
        _uiState.update { it.copy(bankBalanceInput = sanitized) }
    }

    fun skipInitialBalances(
        cashWalletName: String,
        bankWalletName: String,
        starterPresetLabels: com.app.expense.domain.usecase.StarterPresetLabels? = null,
    ) {
        submit(
            cashWalletName = cashWalletName,
            cashBalance = 0L,
            bankWalletName = bankWalletName,
            bankBalance = 0L,
            starterPresetLabels = starterPresetLabels,
        )
    }

    fun finishOnboarding(
        cashWalletName: String,
        bankWalletName: String,
        starterPresetLabels: com.app.expense.domain.usecase.StarterPresetLabels? = null,
    ) {
        val state = _uiState.value
        val cashMinor = MoneyFormatter.parseToMinorUnits(
            rawInput = state.cashBalanceInput,
            currencyCode = state.selectedCurrencyCode,
        )
        val bankMinor = MoneyFormatter.parseToMinorUnits(
            rawInput = state.bankBalanceInput,
            currencyCode = state.selectedCurrencyCode,
        )
        submit(
            cashWalletName = cashWalletName,
            cashBalance = cashMinor,
            bankWalletName = bankWalletName,
            bankBalance = bankMinor,
            starterPresetLabels = starterPresetLabels,
        )
    }

    private fun submit(
        cashWalletName: String,
        cashBalance: Long,
        bankWalletName: String,
        bankBalance: Long,
        starterPresetLabels: com.app.expense.domain.usecase.StarterPresetLabels?,
    ) {
        val state = _uiState.value
        if (state.isSubmitting) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            try {
                completeOnboardingUseCase(
                    currencyCode = state.selectedCurrencyCode,
                    cycleStartDay = state.cycleStartDay,
                    cashWalletName = cashWalletName,
                    cashInitialBalance = cashBalance,
                    bankWalletName = bankWalletName,
                    bankInitialBalance = bankBalance,
                    starterPresetLabels = starterPresetLabels,
                )
                _events.emit(OnboardingEvent.Completed)
            } finally {
                _uiState.update { it.copy(isSubmitting = false) }
            }
        }
    }

    private fun sanitizeNumericInput(input: String, fractionDigits: Int): String {
        if (fractionDigits == 0) {
            return input.filter { it.isDigit() }.take(15)
        }
        var separatorUsed = false
        val sb = StringBuilder()
        var decimalCount = 0
        for (ch in input) {
            when {
                ch.isDigit() -> {
                    if (separatorUsed) {
                        if (decimalCount < fractionDigits) {
                            sb.append(ch)
                            decimalCount++
                        }
                    } else if (sb.length < 12) {
                        sb.append(ch)
                    }
                }
                (ch == '.' || ch == ',') && !separatorUsed -> {
                    if (sb.isEmpty()) sb.append('0')
                    sb.append(ch)
                    separatorUsed = true
                }
            }
        }
        return sb.toString()
    }
}

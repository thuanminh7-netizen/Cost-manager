package com.app.expense.domain.usecase

import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.Wallet
import com.app.expense.domain.model.WalletType
import com.app.expense.domain.repository.UserPreferencesRepository
import com.app.expense.domain.repository.WalletRepository
import javax.inject.Inject

/**
 * Completes the zero-friction onboarding flow by persisting user currency/cycle preferences,
 * creating the two default wallets (Cash & Bank) with initial balances if none exist yet,
 * and marking onboarding completed.
 */
class CompleteOnboardingUseCase @Inject constructor(
    private val walletRepository: WalletRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) {
    suspend operator fun invoke(
        currencyCode: String,
        cycleStartDay: Int,
        cashWalletName: String,
        cashInitialBalance: Long,
        bankWalletName: String,
        bankInitialBalance: Long,
    ) {
        val currency = CurrencyCatalog.byCode(currencyCode)
        val clampedDay = cycleStartDay.coerceIn(1, 28)

        userPreferencesRepository.setCurrencyCode(currency.code)
        userPreferencesRepository.setCycleStartDay(clampedDay)
        userPreferencesRepository.setSmallExpenseThreshold(currency.defaultSmallExpenseThreshold)

        if (walletRepository.getActiveWalletCount() == 0) {
            val now = System.currentTimeMillis()
            val defaultWallets = listOf(
                Wallet(
                    name = cashWalletName,
                    type = WalletType.CASH,
                    initialBalance = maxOf(0L, cashInitialBalance),
                    currencyCode = currency.code,
                    iconName = "payments",
                    colorHex = "#0F766E",
                    includeInTotal = true,
                    sortOrder = 0,
                    isArchived = false,
                    createdAt = now,
                ),
                Wallet(
                    name = bankWalletName,
                    type = WalletType.BANK,
                    initialBalance = maxOf(0L, bankInitialBalance),
                    currencyCode = currency.code,
                    iconName = "account_balance",
                    colorHex = "#2563EB",
                    includeInTotal = true,
                    sortOrder = 1,
                    isArchived = false,
                    createdAt = now,
                ),
            )
            val ids = walletRepository.insertWallets(defaultWallets)
            ids.firstOrNull()?.let { firstWalletId ->
                userPreferencesRepository.setLastSelectedWalletId(firstWalletId)
            }
        }

        userPreferencesRepository.setOnboardingCompleted(true)
    }
}

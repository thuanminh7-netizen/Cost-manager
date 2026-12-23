package com.app.expense.domain.usecase

import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.QuickPreset
import com.app.expense.domain.model.Wallet
import com.app.expense.domain.model.WalletType
import com.app.expense.domain.repository.CategoryRepository
import com.app.expense.domain.repository.QuickPresetRepository
import com.app.expense.domain.repository.UserPreferencesRepository
import com.app.expense.domain.repository.WalletRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

data class StarterPresetLabels(
    val coffeeLabel: String,
    val breakfastLabel: String,
    val fuelLabel: String,
)

/**
 * Completes the zero-friction onboarding flow by persisting user currency/cycle preferences,
 * creating the two default wallets (Cash & Bank) with initial balances if none exist yet,
 * seeding 3 starter 1-tap quick presets, and marking onboarding completed.
 */
class CompleteOnboardingUseCase @Inject constructor(
    private val walletRepository: WalletRepository,
    private val categoryRepository: CategoryRepository,
    private val quickPresetRepository: QuickPresetRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) {
    suspend operator fun invoke(
        currencyCode: String,
        cycleStartDay: Int,
        cashWalletName: String,
        cashInitialBalance: Long,
        bankWalletName: String,
        bankInitialBalance: Long,
        starterPresetLabels: StarterPresetLabels? = null,
    ) {
        val currency = CurrencyCatalog.byCode(currencyCode)
        val clampedDay = cycleStartDay.coerceIn(1, 28)

        userPreferencesRepository.setCurrencyCode(currency.code)
        userPreferencesRepository.setCycleStartDay(clampedDay)
        userPreferencesRepository.setSmallExpenseThreshold(currency.defaultSmallExpenseThreshold)

        var primaryWalletId: Long? = null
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
            primaryWalletId = ids.firstOrNull()
            primaryWalletId?.let { userPreferencesRepository.setLastSelectedWalletId(it) }
        }

        if (starterPresetLabels != null && primaryWalletId != null) {
            val existingPresets = quickPresetRepository.observePresets().first()
            if (existingPresets.isEmpty()) {
                seedStarterPresets(
                    walletId = primaryWalletId,
                    currencyCode = currency.code,
                    labels = starterPresetLabels,
                )
            }
        }

        userPreferencesRepository.setOnboardingCompleted(true)
    }

    private suspend fun seedStarterPresets(
        walletId: Long,
        currencyCode: String,
        labels: StarterPresetLabels,
    ) {
        val (coffeeAmount, breakfastAmount, fuelAmount) = when (currencyCode.uppercase()) {
            "VND" -> Triple(35_000L, 40_000L, 50_000L)
            "JPY" -> Triple(500L, 700L, 2_000L)
            "KRW" -> Triple(4_500L, 8_000L, 20_000L)
            else -> Triple(500L, 800L, 2_500L) // minor units ($5, $8, $25)
        }

        val specs = listOf(
            Triple(labels.coffeeLabel, "cat_coffee_drinks", coffeeAmount),
            Triple(labels.breakfastLabel, "cat_food_dining", breakfastAmount),
            Triple(labels.fuelLabel, "cat_transport", fuelAmount),
        )

        specs.forEachIndexed { index, (label, categoryKey, amount) ->
            val category = categoryRepository.getCategoryByNameKey(categoryKey) ?: return@forEachIndexed
            quickPresetRepository.upsertPreset(
                QuickPreset(
                    label = label,
                    type = CategoryType.EXPENSE,
                    amount = amount,
                    walletId = walletId,
                    categoryId = category.id,
                    sortOrder = index,
                ),
            )
        }
    }
}

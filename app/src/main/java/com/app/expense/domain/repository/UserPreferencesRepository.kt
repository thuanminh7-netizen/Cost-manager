package com.app.expense.domain.repository

import com.app.expense.domain.model.ThemeMode
import com.app.expense.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

interface UserPreferencesRepository {
    val userPreferences: Flow<UserPreferences>

    suspend fun setThemeMode(themeMode: ThemeMode)
    suspend fun setCurrencyCode(currencyCode: String)
    suspend fun setCycleStartDay(day: Int)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setPrivacyModeEnabled(enabled: Boolean)
    suspend fun setAppLockEnabled(enabled: Boolean)
    suspend fun setBiometricEnabled(enabled: Boolean)
    suspend fun setLanguageTag(languageTag: String)
    suspend fun setSmallExpenseThreshold(thresholdMinorUnits: Long)
    suspend fun setAutoBackupEnabled(enabled: Boolean)
    suspend fun setLastBackupTimestamp(timestampMillis: Long)
    suspend fun setDriveBannerDismissed(dismissed: Boolean)
    suspend fun setLastSelectedWalletId(walletId: Long?)
}

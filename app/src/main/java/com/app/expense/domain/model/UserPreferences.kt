package com.app.expense.domain.model

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val currencyCode: String = CurrencyCatalog.VND.code,
    val cycleStartDay: Int = 1,
    val isOnboardingCompleted: Boolean = false,
    val isPrivacyModeEnabled: Boolean = false,
    val isAppLockEnabled: Boolean = false,
    val isBiometricEnabled: Boolean = false,
    val languageTag: String = "",
    val smallExpenseThreshold: Long = 100_000L,
    val isAutoBackupEnabled: Boolean = false,
    val lastBackupTimestamp: Long = 0L,
    val isDriveBannerDismissed: Boolean = false,
    val lastSelectedWalletId: Long? = null,
)

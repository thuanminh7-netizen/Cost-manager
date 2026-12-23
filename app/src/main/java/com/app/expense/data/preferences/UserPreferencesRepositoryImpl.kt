package com.app.expense.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.ThemeMode
import com.app.expense.domain.model.UserPreferences
import com.app.expense.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UserPreferencesRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : UserPreferencesRepository {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val CYCLE_START_DAY = intPreferencesKey("cycle_start_day")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val PRIVACY_MODE_ENABLED = booleanPreferencesKey("privacy_mode_enabled")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val LANGUAGE_TAG = stringPreferencesKey("language_tag")
        val SMALL_EXPENSE_THRESHOLD = longPreferencesKey("small_expense_threshold")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val LAST_BACKUP_TIMESTAMP = longPreferencesKey("last_backup_timestamp")
        val DRIVE_BANNER_DISMISSED = booleanPreferencesKey("drive_banner_dismissed")
        val LAST_SELECTED_WALLET_ID = longPreferencesKey("last_selected_wallet_id")
    }

    override val userPreferences: Flow<UserPreferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val locale = Locale.getDefault()
            val suggestedCurrency = CurrencyCatalog.suggestForLocale(
                countryCode = locale.country,
                languageCode = locale.language,
            )
            val storedCurrencyCode = prefs[Keys.CURRENCY_CODE] ?: suggestedCurrency.code
            val resolvedCurrency = CurrencyCatalog.byCode(storedCurrencyCode)

            val themeMode = prefs[Keys.THEME_MODE]
                ?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
                ?: ThemeMode.SYSTEM

            UserPreferences(
                themeMode = themeMode,
                currencyCode = resolvedCurrency.code,
                cycleStartDay = (prefs[Keys.CYCLE_START_DAY] ?: 1).coerceIn(1, 28),
                isOnboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                isPrivacyModeEnabled = prefs[Keys.PRIVACY_MODE_ENABLED] ?: false,
                isAppLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
                isBiometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: false,
                languageTag = prefs[Keys.LANGUAGE_TAG] ?: "",
                smallExpenseThreshold = prefs[Keys.SMALL_EXPENSE_THRESHOLD]
                    ?: resolvedCurrency.defaultSmallExpenseThreshold,
                isAutoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: false,
                lastBackupTimestamp = prefs[Keys.LAST_BACKUP_TIMESTAMP] ?: 0L,
                isDriveBannerDismissed = prefs[Keys.DRIVE_BANNER_DISMISSED] ?: false,
                lastSelectedWalletId = prefs[Keys.LAST_SELECTED_WALLET_ID],
            )
        }

    override suspend fun setThemeMode(themeMode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = themeMode.name }
    }

    override suspend fun setCurrencyCode(currencyCode: String) {
        dataStore.edit { it[Keys.CURRENCY_CODE] = currencyCode }
    }

    override suspend fun setCycleStartDay(day: Int) {
        dataStore.edit { it[Keys.CYCLE_START_DAY] = day.coerceIn(1, 28) }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    override suspend fun setPrivacyModeEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.PRIVACY_MODE_ENABLED] = enabled }
    }

    override suspend fun setAppLockEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    override suspend fun setBiometricEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.BIOMETRIC_ENABLED] = enabled }
    }

    override suspend fun setLanguageTag(languageTag: String) {
        dataStore.edit { it[Keys.LANGUAGE_TAG] = languageTag }
    }

    override suspend fun setSmallExpenseThreshold(thresholdMinorUnits: Long) {
        dataStore.edit { it[Keys.SMALL_EXPENSE_THRESHOLD] = maxOf(0L, thresholdMinorUnits) }
    }

    override suspend fun setAutoBackupEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_BACKUP_ENABLED] = enabled }
    }

    override suspend fun setLastBackupTimestamp(timestampMillis: Long) {
        dataStore.edit { it[Keys.LAST_BACKUP_TIMESTAMP] = timestampMillis }
    }

    override suspend fun setDriveBannerDismissed(dismissed: Boolean) {
        dataStore.edit { it[Keys.DRIVE_BANNER_DISMISSED] = dismissed }
    }

    override suspend fun setLastSelectedWalletId(walletId: Long?) {
        dataStore.edit { prefs ->
            if (walletId == null) {
                prefs.remove(Keys.LAST_SELECTED_WALLET_ID)
            } else {
                prefs[Keys.LAST_SELECTED_WALLET_ID] = walletId
            }
        }
    }
}

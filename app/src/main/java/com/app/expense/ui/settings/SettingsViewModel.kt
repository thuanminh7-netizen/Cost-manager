package com.app.expense.ui.settings

import android.content.Context
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.Immutable
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.expense.R
import com.app.expense.data.remote.BackupOperationResult
import com.app.expense.data.remote.GoogleDriveBackupManager
import com.app.expense.data.security.AppLockManager
import com.app.expense.di.IoDispatcher
import com.app.expense.domain.model.BillingCycleCalculator
import com.app.expense.domain.model.Budget
import com.app.expense.domain.model.BudgetBucket
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.QuickPreset
import com.app.expense.domain.model.RecurrenceFrequency
import com.app.expense.domain.model.RecurringRule
import com.app.expense.domain.model.RecurringScheduleCalculator
import com.app.expense.domain.model.ThemeMode
import com.app.expense.domain.model.Wallet
import com.app.expense.domain.model.WalletType
import com.app.expense.domain.model.WalletWithBalance
import com.app.expense.domain.repository.BudgetRepository
import com.app.expense.domain.repository.CategoryRepository
import com.app.expense.domain.repository.QuickPresetRepository
import com.app.expense.domain.repository.RecurringRuleRepository
import com.app.expense.domain.repository.UserPreferencesRepository
import com.app.expense.domain.repository.WalletRepository
import com.app.expense.worker.WorkScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

@Immutable
data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val languageTag: String = "",
    val currencyCode: String = CurrencyCatalog.VND.code,
    val cycleStartDay: Int = 1,
    val smallExpenseThreshold: Long = 100_000L,
    val isAppLockEnabled: Boolean = false,
    val isBiometricEnabled: Boolean = false,
    val canUseBiometrics: Boolean = false,
    val isAutoBackupEnabled: Boolean = false,
    val lastBackupTimestamp: Long = 0L,
    val isDriveOAuthConfigured: Boolean = false,
    val currentPeriodKey: String = "",
    val wallets: List<WalletWithBalance> = emptyList(),
    val categories: List<Category> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val recurringRules: List<RecurringRule> = emptyList(),
    val quickPresets: List<QuickPreset> = emptyList(),
)

sealed interface SettingsEvent {
    data class ShowMessage(val message: String) : SettingsEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val walletRepository: WalletRepository,
    private val categoryRepository: CategoryRepository,
    private val budgetRepository: BudgetRepository,
    private val recurringRuleRepository: RecurringRuleRepository,
    private val quickPresetRepository: QuickPresetRepository,
    private val driveBackupManager: GoogleDriveBackupManager,
    private val appLockManager: AppLockManager,
    private val workScheduler: WorkScheduler,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : ViewModel() {

    private val _events = MutableSharedFlow<SettingsEvent>(extraBufferCapacity = 3)
    val events: SharedFlow<SettingsEvent> = _events.asSharedFlow()

    private val currentPeriodKeyFlow = userPreferencesRepository.userPreferences
        .map { prefs -> BillingCycleCalculator.forDate(LocalDate.now(), prefs.cycleStartDay).periodKey }
        .distinctUntilChanged()

    private val currentBudgetsFlow = currentPeriodKeyFlow.flatMapLatest { key ->
        budgetRepository.observeBudgetsForPeriod(key).map { list -> key to list }
    }

    private val entitiesBundleFlow = combine(
        walletRepository.observeActiveWalletsWithBalance(),
        categoryRepository.observeActiveCategories(),
        recurringRuleRepository.observeActiveRules(),
        quickPresetRepository.observePresets(),
    ) { wallets, categories, rules, presets ->
        EntitiesBundle(wallets, categories, rules, presets)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        userPreferencesRepository.userPreferences,
        entitiesBundleFlow,
        currentBudgetsFlow,
    ) { prefs, bundle, (periodKey, budgets) ->
        SettingsUiState(
            themeMode = prefs.themeMode,
            languageTag = prefs.languageTag,
            currencyCode = prefs.currencyCode,
            cycleStartDay = prefs.cycleStartDay,
            smallExpenseThreshold = prefs.smallExpenseThreshold,
            isAppLockEnabled = prefs.isAppLockEnabled && appLockManager.hasPinConfigured(),
            isBiometricEnabled = prefs.isBiometricEnabled,
            canUseBiometrics = appLockManager.canUseBiometrics(),
            isAutoBackupEnabled = prefs.isAutoBackupEnabled,
            lastBackupTimestamp = prefs.lastBackupTimestamp,
            isDriveOAuthConfigured = driveBackupManager.isOAuthConfigured(),
            currentPeriodKey = periodKey,
            wallets = bundle.wallets,
            categories = bundle.categories,
            budgets = budgets,
            recurringRules = bundle.rules,
            quickPresets = bundle.presets,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
    )

    // Personalization
    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch { userPreferencesRepository.setThemeMode(themeMode) }
    }

    fun setLanguageTag(tag: String) {
        viewModelScope.launch {
            userPreferencesRepository.setLanguageTag(tag)
            val locales = if (tag.isBlank()) {
                LocaleListCompat.getEmptyLocaleList()
            } else {
                LocaleListCompat.forLanguageTags(tag)
            }
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

    fun setCurrencyCode(code: String) {
        val currency = CurrencyCatalog.byCode(code)
        viewModelScope.launch {
            userPreferencesRepository.setCurrencyCode(currency.code)
            userPreferencesRepository.setSmallExpenseThreshold(currency.defaultSmallExpenseThreshold)
        }
    }

    fun setCycleStartDay(day: Int) {
        viewModelScope.launch { userPreferencesRepository.setCycleStartDay(day.coerceIn(1, 28)) }
    }

    fun setSmallExpenseThreshold(thresholdMinorUnits: Long) {
        if (thresholdMinorUnits <= 0L) return
        viewModelScope.launch { userPreferencesRepository.setSmallExpenseThreshold(thresholdMinorUnits) }
    }

    // Security (PIN + Biometric)
    fun enablePinLock(pin: String) {
        viewModelScope.launch {
            appLockManager.savePin(pin)
            userPreferencesRepository.setAppLockEnabled(true)
        }
    }

    fun disableAppLock() {
        viewModelScope.launch {
            appLockManager.clearPin()
            userPreferencesRepository.setAppLockEnabled(false)
            userPreferencesRepository.setBiometricEnabled(false)
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.setBiometricEnabled(enabled) }
    }

    // Wallets CRUD
    fun saveWallet(
        existing: Wallet?,
        name: String,
        type: WalletType,
        initialBalance: Long,
        includeInTotal: Boolean,
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val currency = uiState.value.currencyCode
        val (icon, color) = defaultWalletAppearance(type)
        viewModelScope.launch {
            if (existing == null) {
                val nextSort = (uiState.value.wallets.maxOfOrNull { it.wallet.sortOrder } ?: -1) + 1
                walletRepository.insertWallet(
                    Wallet(
                        name = cleanName,
                        type = type,
                        initialBalance = initialBalance,
                        currencyCode = currency,
                        iconName = icon,
                        colorHex = color,
                        includeInTotal = includeInTotal,
                        sortOrder = nextSort,
                    ),
                )
            } else {
                walletRepository.updateWallet(
                    existing.copy(
                        name = cleanName,
                        type = type,
                        initialBalance = initialBalance,
                        iconName = icon,
                        colorHex = color,
                        includeInTotal = includeInTotal,
                    ),
                )
            }
        }
    }

    fun archiveWallet(walletId: Long) {
        if (uiState.value.wallets.size <= 1) return
        viewModelScope.launch { walletRepository.archiveWallet(walletId) }
    }

    // Categories CRUD & 50/30/20 Bucket Update
    fun createCustomCategory(
        name: String,
        type: CategoryType,
        bucket: BudgetBucket,
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        viewModelScope.launch {
            val nextSort = (uiState.value.categories.maxOfOrNull { it.sortOrder } ?: 0) + 1
            val resolvedBucket = if (type == CategoryType.INCOME) BudgetBucket.NONE else bucket
            val color = when (resolvedBucket) {
                BudgetBucket.NEED -> "#0F766E"
                BudgetBucket.WANT -> "#D97706"
                BudgetBucket.SAVING -> "#16A34A"
                BudgetBucket.NONE -> "#16A34A"
            }
            categoryRepository.insertCategory(
                Category(
                    nameKey = cleanName,
                    isCustom = true,
                    type = type,
                    bucket = resolvedBucket,
                    iconName = if (type == CategoryType.INCOME) "attach_money" else "category",
                    colorHex = color,
                    sortOrder = nextSort,
                ),
            )
        }
    }

    fun updateCategoryBucket(category: Category, nextBucket: BudgetBucket) {
        if (category.type == CategoryType.INCOME) return
        viewModelScope.launch {
            categoryRepository.updateCategory(category.copy(bucket = nextBucket))
        }
    }

    fun archiveCategory(categoryId: Long) {
        viewModelScope.launch { categoryRepository.archiveCategory(categoryId) }
    }

    // Budgets CRUD
    fun upsertBudget(categoryId: Long?, amountLimit: Long, autoRenew: Boolean) {
        if (amountLimit <= 0L) return
        val periodKey = uiState.value.currentPeriodKey.ifEmpty {
            BillingCycleCalculator.forDate(LocalDate.now(), uiState.value.cycleStartDay).periodKey
        }
        viewModelScope.launch {
            budgetRepository.upsertBudget(
                Budget(
                    categoryId = categoryId,
                    amountLimit = amountLimit,
                    periodKey = periodKey,
                    autoRenew = autoRenew,
                ),
            )
        }
    }

    fun deleteBudget(budgetId: Long) {
        viewModelScope.launch { budgetRepository.deleteBudget(budgetId) }
    }

    // Recurring Rules CRUD
    fun saveRecurringRule(
        title: String,
        type: CategoryType,
        amount: Long,
        walletId: Long,
        categoryId: Long,
        frequency: RecurrenceFrequency,
        dayOfPeriod: Int,
        autoCreate: Boolean,
    ) {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || amount <= 0L) return
        val nextRunAt = RecurringScheduleCalculator.computeInitialNextRunAt(frequency, dayOfPeriod)
        viewModelScope.launch {
            recurringRuleRepository.upsertRule(
                RecurringRule(
                    title = cleanTitle,
                    type = type,
                    amount = amount,
                    walletId = walletId,
                    categoryId = categoryId,
                    frequency = frequency,
                    dayOfPeriod = dayOfPeriod.coerceIn(1, 31),
                    nextRunAt = nextRunAt,
                    autoCreate = autoCreate,
                    isActive = true,
                ),
            )
        }
    }

    fun deleteRecurringRule(ruleId: Long) {
        viewModelScope.launch { recurringRuleRepository.deleteRule(ruleId) }
    }

    // Quick Presets CRUD
    fun savePreset(label: String, amount: Long, categoryId: Long) {
        val cleanLabel = label.trim()
        val walletId = uiState.value.wallets.firstOrNull()?.wallet?.id ?: return
        if (cleanLabel.isEmpty() || amount <= 0L) return
        viewModelScope.launch {
            val nextSort = (uiState.value.quickPresets.maxOfOrNull { it.sortOrder } ?: -1) + 1
            quickPresetRepository.upsertPreset(
                QuickPreset(
                    label = cleanLabel,
                    type = CategoryType.EXPENSE,
                    amount = amount,
                    walletId = walletId,
                    categoryId = categoryId,
                    sortOrder = nextSort,
                ),
            )
        }
    }

    fun deletePreset(presetId: Long) {
        viewModelScope.launch { quickPresetRepository.deletePreset(presetId) }
    }

    // Backup, Drive & CSV Export/Import
    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setAutoBackupEnabled(enabled)
            workScheduler.setAutoBackupEnabled(enabled)
        }
    }

    fun triggerDriveBackupNow() {
        viewModelScope.launch {
            if (!driveBackupManager.isOAuthConfigured()) {
                _events.emit(
                    SettingsEvent.ShowMessage(
                        appContext.getString(R.string.settings_drive_status_setup_required),
                    ),
                )
                return@launch
            }
            when (val res = driveBackupManager.uploadBackupToDriveAppData(accessToken = null)) {
                is BackupOperationResult.Success -> _events.emit(
                    SettingsEvent.ShowMessage(appContext.getString(R.string.settings_drive_status_saved)),
                )
                BackupOperationResult.OAuthNotConfigured -> _events.emit(
                    SettingsEvent.ShowMessage(appContext.getString(R.string.settings_drive_status_setup_required)),
                )
                is BackupOperationResult.Failure -> _events.emit(
                    SettingsEvent.ShowMessage(appContext.getString(R.string.settings_import_failed, res.reason)),
                )
            }
        }
    }

    fun triggerDriveRestore() {
        viewModelScope.launch {
            when (val res = driveBackupManager.restoreBackupFromDriveAppData(accessToken = null)) {
                is BackupOperationResult.Success -> _events.emit(
                    SettingsEvent.ShowMessage(
                        appContext.getString(R.string.settings_import_success, res.recordCount),
                    ),
                )
                BackupOperationResult.OAuthNotConfigured -> _events.emit(
                    SettingsEvent.ShowMessage(appContext.getString(R.string.settings_drive_status_setup_required)),
                )
                is BackupOperationResult.Failure -> _events.emit(
                    SettingsEvent.ShowMessage(appContext.getString(R.string.settings_import_failed, res.reason)),
                )
            }
        }
    }

    fun exportCsvToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val bytes = driveBackupManager.exportCsvBytes()
                withContext(ioDispatcher) {
                    appContext.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }
                _events.emit(
                    SettingsEvent.ShowMessage(appContext.getString(R.string.settings_export_success)),
                )
            } catch (e: Exception) {
                _events.emit(
                    SettingsEvent.ShowMessage(
                        appContext.getString(R.string.settings_import_failed, e.message ?: "IO error"),
                    ),
                )
            }
        }
    }

    fun exportLocalBackupToUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val bytes = driveBackupManager.createSnapshotBytes()
                withContext(ioDispatcher) {
                    appContext.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                }
                userPreferencesRepository.setLastBackupTimestamp(System.currentTimeMillis())
                _events.emit(
                    SettingsEvent.ShowMessage(appContext.getString(R.string.settings_export_success)),
                )
            } catch (e: Exception) {
                _events.emit(
                    SettingsEvent.ShowMessage(
                        appContext.getString(R.string.settings_import_failed, e.message ?: "IO error"),
                    ),
                )
            }
        }
    }

    fun importFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val bytes = withContext(ioDispatcher) {
                    appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                } ?: throw IllegalStateException("Empty file")

                val mime = appContext.contentResolver.getType(uri).orEmpty()
                val pathHint = uri.lastPathSegment.orEmpty()
                val isCsv = mime.contains("csv", ignoreCase = true) ||
                    pathHint.endsWith(".csv", ignoreCase = true)

                when (val res = driveBackupManager.importCsvOrBackupBytes(bytes, isCsv = isCsv)) {
                    is BackupOperationResult.Success -> _events.emit(
                        SettingsEvent.ShowMessage(
                            appContext.getString(R.string.settings_import_success, res.recordCount),
                        ),
                    )
                    BackupOperationResult.OAuthNotConfigured -> Unit
                    is BackupOperationResult.Failure -> _events.emit(
                        SettingsEvent.ShowMessage(
                            appContext.getString(R.string.settings_import_failed, res.reason),
                        ),
                    )
                }
            } catch (e: Exception) {
                _events.emit(
                    SettingsEvent.ShowMessage(
                        appContext.getString(R.string.settings_import_failed, e.message ?: "Invalid file"),
                    ),
                )
            }
        }
    }

    private fun defaultWalletAppearance(type: WalletType): Pair<String, String> = when (type) {
        WalletType.CASH -> "payments" to "#0F766E"
        WalletType.BANK -> "account_balance" to "#2563EB"
        WalletType.E_WALLET -> "account_balance_wallet" to "#9333EA"
        WalletType.CREDIT_CARD -> "credit_card" to "#E11D48"
        WalletType.SAVINGS -> "savings" to "#16A34A"
    }

    private data class EntitiesBundle(
        val wallets: List<WalletWithBalance>,
        val categories: List<Category>,
        val rules: List<RecurringRule>,
        val presets: List<QuickPreset>,
    )
}

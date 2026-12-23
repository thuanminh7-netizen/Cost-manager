package com.app.expense.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.expense.BuildConfig
import com.app.expense.R
import com.app.expense.data.remote.BackupSerializer
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.MoneyFormatter
import com.app.expense.domain.model.ThemeMode
import com.app.expense.ui.reports.SetBudgetDialog
import com.app.expense.ui.theme.AppSpacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val BackupDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    onShowMessage: (String) -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    var showWalletsSheet by remember { mutableStateOf(false) }
    var showCategoriesSheet by remember { mutableStateOf(false) }
    var showBudgetsSheet by remember { mutableStateOf(false) }
    var showSetBudgetDialog by remember { mutableStateOf(false) }
    var showRecurringSheet by remember { mutableStateOf(false) }
    var showPresetsSheet by remember { mutableStateOf(false) }
    var showCurrencyDialog by remember { mutableStateOf(false) }
    var showCycleDayDialog by remember { mutableStateOf(false) }
    var showLatteThresholdDialog by remember { mutableStateOf(false) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri -> if (uri != null) viewModel.exportCsvToUri(uri) }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/gzip"),
    ) { uri -> if (uri != null) viewModel.exportLocalBackupToUri(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.importFromUri(uri) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SettingsEvent.ShowMessage -> onShowMessage(event.message)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = AppSpacing.ScreenHorizontal,
                end = AppSpacing.ScreenHorizontal,
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 28.dp,
            ),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardSpacing),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
        )

        // SECTION 1: Finance Management
        SectionHeader(stringResource(R.string.settings_section_management))
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SettingsActionRow(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    title = stringResource(R.string.settings_manage_wallets),
                    subtitle = stringResource(R.string.settings_manage_wallets_sub, uiState.wallets.size),
                    onClick = { showWalletsSheet = true },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsActionRow(
                    icon = Icons.Rounded.Category,
                    title = stringResource(R.string.settings_manage_categories),
                    subtitle = stringResource(R.string.settings_manage_categories_sub, uiState.categories.size),
                    onClick = { showCategoriesSheet = true },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsActionRow(
                    icon = Icons.Rounded.PieChart,
                    title = stringResource(R.string.settings_manage_budgets),
                    subtitle = stringResource(R.string.settings_manage_budgets_sub, uiState.budgets.size),
                    onClick = { showBudgetsSheet = true },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsActionRow(
                    icon = Icons.Rounded.EventRepeat,
                    title = stringResource(R.string.settings_manage_recurring),
                    subtitle = stringResource(R.string.settings_manage_recurring_sub, uiState.recurringRules.size),
                    onClick = { showRecurringSheet = true },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsActionRow(
                    icon = Icons.Rounded.Bolt,
                    title = stringResource(R.string.settings_manage_presets),
                    subtitle = stringResource(R.string.settings_manage_presets_sub, uiState.quickPresets.size),
                    onClick = { showPresetsSheet = true },
                )
            }
        }

        // SECTION 2: Backup & Data (Google Drive + CSV UTF-8 BOM + Local GZIP)
        SectionHeader(stringResource(R.string.settings_section_backup))
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.CardPadding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudUpload,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_drive_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        val lastTimeText = if (uiState.lastBackupTimestamp > 0L) {
                            Instant.ofEpochMilli(uiState.lastBackupTimestamp)
                                .atZone(ZoneId.systemDefault())
                                .format(BackupDateFormatter)
                        } else {
                            stringResource(R.string.settings_drive_never)
                        }
                        Text(
                            text = stringResource(R.string.settings_drive_last_backup, lastTimeText),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                if (!uiState.isDriveOAuthConfigured) {
                    Text(
                        text = stringResource(R.string.settings_drive_not_configured),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.triggerDriveBackupNow()
                        },
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(stringResource(R.string.settings_drive_backup_now))
                    }
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.triggerDriveRestore()
                        },
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(stringResource(R.string.settings_drive_restore))
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_drive_auto_backup),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(R.string.settings_drive_auto_backup_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = uiState.isAutoBackupEnabled,
                        onCheckedChange = viewModel::setAutoBackupEnabled,
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            SettingsActionRow(
                icon = Icons.Rounded.Description,
                title = stringResource(R.string.settings_export_csv),
                subtitle = stringResource(R.string.settings_export_csv_sub),
                onClick = { csvExportLauncher.launch("cost_manager_export.csv") },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsActionRow(
                icon = Icons.Rounded.FileUpload,
                title = stringResource(R.string.settings_export_backup),
                subtitle = stringResource(R.string.settings_export_backup_sub),
                onClick = { backupExportLauncher.launch(BackupSerializer.BACKUP_FILE_NAME) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingsActionRow(
                icon = Icons.Rounded.FileDownload,
                title = stringResource(R.string.settings_import_backup),
                subtitle = stringResource(R.string.settings_import_backup_sub),
                onClick = {
                    importLauncher.launch(
                        arrayOf(
                            "application/gzip",
                            "application/octet-stream",
                            "application/json",
                            "text/csv",
                            "text/comma-separated-values",
                            "*/*",
                        ),
                    )
                },
            )
        }

        // SECTION 3: Personalization & Security
        SectionHeader(stringResource(R.string.settings_section_personalization))
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Theme selector
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AppSpacing.CardPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_appearance_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    val themeOptions = listOf(
                        ThemeMode.SYSTEM to R.string.settings_theme_system,
                        ThemeMode.LIGHT to R.string.settings_theme_light,
                        ThemeMode.DARK to R.string.settings_theme_dark,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        themeOptions.forEachIndexed { index, (mode, labelRes) ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(index, themeOptions.size),
                                selected = uiState.themeMode == mode,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.setThemeMode(mode)
                                },
                                label = { Text(stringResource(labelRes), maxLines = 1) },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Language selector
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.settings_language_label),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    val langOptions = listOf(
                        "" to R.string.settings_language_system,
                        "vi" to R.string.settings_language_vi,
                        "en" to R.string.settings_language_en,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        langOptions.forEachIndexed { index, (tag, labelRes) ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(index, langOptions.size),
                                selected = uiState.languageTag == tag,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    viewModel.setLanguageTag(tag)
                                },
                                label = { Text(stringResource(labelRes), maxLines = 1) },
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                SettingsActionRow(
                    icon = Icons.Rounded.CurrencyExchange,
                    title = stringResource(R.string.settings_currency_label),
                    subtitle = uiState.currencyCode,
                    onClick = { showCurrencyDialog = true },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsActionRow(
                    icon = Icons.Rounded.CalendarMonth,
                    title = stringResource(R.string.settings_cycle_day_label),
                    subtitle = stringResource(R.string.onboarding_cycle_day_chip, uiState.cycleStartDay),
                    onClick = { showCycleDayDialog = true },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsActionRow(
                    icon = Icons.Rounded.LocalCafe,
                    title = stringResource(R.string.settings_latte_threshold_label),
                    subtitle = MoneyFormatter.format(uiState.smallExpenseThreshold, uiState.currencyCode),
                    onClick = { showLatteThresholdDialog = true },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // App Lock PIN switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_app_lock_title),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = stringResource(
                                if (uiState.isAppLockEnabled) R.string.settings_app_lock_enabled
                                else R.string.settings_app_lock_disabled,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = uiState.isAppLockEnabled,
                        onCheckedChange = { wantEnable ->
                            if (wantEnable) {
                                showPinSetupDialog = true
                            } else {
                                viewModel.disableAppLock()
                            }
                        },
                    )
                }

                if (uiState.isAppLockEnabled && uiState.canUseBiometrics) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.settings_biometric_title),
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(
                            checked = uiState.isBiometricEnabled,
                            onCheckedChange = viewModel::setBiometricEnabled,
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SettingsActionRow(
                    icon = Icons.Rounded.Policy,
                    title = stringResource(R.string.settings_privacy_policy),
                    subtitle = stringResource(R.string.settings_version_label, BuildConfig.VERSION_NAME),
                    onClick = { showPrivacyDialog = true },
                )
            }
        }
    }

    // Management Sheets
    if (showWalletsSheet) {
        WalletsManagerSheet(
            wallets = uiState.wallets,
            currencyCode = uiState.currencyCode,
            onSaveWallet = viewModel::saveWallet,
            onArchiveWallet = viewModel::archiveWallet,
            onDismiss = { showWalletsSheet = false },
        )
    }

    if (showCategoriesSheet) {
        CategoriesManagerSheet(
            categories = uiState.categories,
            onUpdateBucket = viewModel::updateCategoryBucket,
            onCreateCategory = viewModel::createCustomCategory,
            onArchiveCategory = viewModel::archiveCategory,
            onDismiss = { showCategoriesSheet = false },
        )
    }

    if (showBudgetsSheet) {
        BudgetsManagerSheet(
            budgets = uiState.budgets,
            categories = uiState.categories,
            currencyCode = uiState.currencyCode,
            onAddClick = {
                showBudgetsSheet = false
                showSetBudgetDialog = true
            },
            onDeleteBudget = viewModel::deleteBudget,
            onDismiss = { showBudgetsSheet = false },
        )
    }

    if (showSetBudgetDialog) {
        SetBudgetDialog(
            currencyCode = uiState.currencyCode,
            expenseCategories = uiState.categories.filter { it.type == CategoryType.EXPENSE },
            onDismiss = { showSetBudgetDialog = false },
            onSave = { catId, limit, autoRenew ->
                viewModel.upsertBudget(catId, limit, autoRenew)
                showSetBudgetDialog = false
            },
        )
    }

    if (showRecurringSheet) {
        RecurringBillsManagerSheet(
            rules = uiState.recurringRules,
            wallets = uiState.wallets,
            categories = uiState.categories,
            currencyCode = uiState.currencyCode,
            onCreateRule = viewModel::saveRecurringRule,
            onDeleteRule = viewModel::deleteRecurringRule,
            onDismiss = { showRecurringSheet = false },
        )
    }

    if (showPresetsSheet) {
        PresetsManagerSheet(
            presets = uiState.quickPresets,
            categories = uiState.categories,
            currencyCode = uiState.currencyCode,
            onCreatePreset = viewModel::savePreset,
            onDeletePreset = viewModel::deletePreset,
            onDismiss = { showPresetsSheet = false },
        )
    }

    // Personalization Dialogs
    if (showCurrencyDialog) {
        AlertDialog(
            onDismissRequest = { showCurrencyDialog = false },
            title = { Text(stringResource(R.string.settings_currency_label)) },
            text = {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(CurrencyCatalog.supported, key = { it.code }) { currency ->
                        FilterChip(
                            selected = currency.code == uiState.currencyCode,
                            onClick = {
                                viewModel.setCurrencyCode(currency.code)
                                showCurrencyDialog = false
                            },
                            label = { Text("${currency.symbol} ${currency.code}") },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCurrencyDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    if (showCycleDayDialog) {
        var dayText by remember(uiState.cycleStartDay) { mutableStateOf(uiState.cycleStartDay.toString()) }
        AlertDialog(
            onDismissRequest = { showCycleDayDialog = false },
            title = { Text(stringResource(R.string.settings_cycle_day_label)) },
            text = {
                OutlinedTextField(
                    value = dayText,
                    onValueChange = { dayText = it.filter { c -> c.isDigit() }.take(2) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val day = (dayText.toIntOrNull() ?: 1).coerceIn(1, 28)
                        viewModel.setCycleStartDay(day)
                        showCycleDayDialog = false
                    },
                ) { Text(stringResource(R.string.dialog_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showCycleDayDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (showLatteThresholdDialog) {
        val currency = CurrencyCatalog.byCode(uiState.currencyCode)
        var thresholdInput by remember(uiState.smallExpenseThreshold) {
            mutableStateOf(
                if (currency.fractionDigits == 0) uiState.smallExpenseThreshold.toString()
                else "${uiState.smallExpenseThreshold / currency.minorUnitFactor}",
            )
        }
        AlertDialog(
            onDismissRequest = { showLatteThresholdDialog = false },
            title = { Text(stringResource(R.string.settings_latte_threshold_label)) },
            text = {
                OutlinedTextField(
                    value = thresholdInput,
                    onValueChange = { raw -> thresholdInput = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(15) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (currency.fractionDigits == 0) KeyboardType.Number else KeyboardType.Decimal,
                    ),
                )
            },
            confirmButton = {
                val minor = MoneyFormatter.parseToMinorUnits(thresholdInput, uiState.currencyCode)
                TextButton(
                    enabled = minor > 0L,
                    onClick = {
                        viewModel.setSmallExpenseThreshold(minor)
                        showLatteThresholdDialog = false
                    },
                ) { Text(stringResource(R.string.dialog_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showLatteThresholdDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (showPinSetupDialog) {
        Dialog(
            onDismissRequest = { showPinSetupDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            PinSetupDialogScreen(
                onCancel = { showPinSetupDialog = false },
                onPinConfirmed = { pin ->
                    viewModel.enablePinLock(pin)
                    showPinSetupDialog = false
                },
            )
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text(stringResource(R.string.settings_privacy_policy)) },
            text = {
                Text(
                    text = stringResource(R.string.settings_privacy_policy_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

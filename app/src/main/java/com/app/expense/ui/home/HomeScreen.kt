package com.app.expense.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.expense.R
import com.app.expense.domain.analytics.BurnRateResult
import com.app.expense.domain.analytics.BurnRateStatus
import com.app.expense.domain.analytics.SafeToSpendResult
import com.app.expense.domain.model.BillingCycleRange
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.MoneyFormatter
import com.app.expense.domain.model.QuickPresetWithDetails
import com.app.expense.domain.model.WalletWithBalance
import com.app.expense.ui.components.AppIconMapper
import com.app.expense.ui.components.EmptyState
import com.app.expense.ui.components.MoneyText
import com.app.expense.ui.components.TransactionRowItem
import com.app.expense.ui.components.localizedName
import com.app.expense.ui.theme.AppSpacing
import com.app.expense.ui.theme.AppTheme
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ShortDayMonthFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")

@Composable
fun HomeScreen(
    contentPadding: PaddingValues,
    onSeeAllTransactions: () -> Unit,
    onEditTransaction: (Long) -> Unit,
    onScanReceiptClick: () -> Unit,
    onShowUndoSnackbar: (message: String, onUndo: () -> Unit) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    var showAddPresetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeEvent.PresetRecorded -> {
                    val formatted = MoneyFormatter.format(event.amountMinorUnits, event.currencyCode)
                    val msg = context.getString(R.string.home_preset_recorded, event.label, formatted)
                    onShowUndoSnackbar(msg) {
                        viewModel.undoTransaction(event.transaction.id)
                    }
                }
                is HomeEvent.BillRecorded -> {
                    val msg = context.getString(R.string.home_upcoming_bill_recorded, event.title)
                    onShowUndoSnackbar(msg) {
                        viewModel.undoTransaction(event.transaction.id)
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = AppSpacing.ScreenHorizontal,
            end = AppSpacing.ScreenHorizontal,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 28.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardSpacing),
    ) {
        item(key = "home_header", contentType = "header") {
            HomeHeader(
                cycle = uiState.currentCycle,
                cycleStartDay = uiState.cycleStartDay,
                isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                onTogglePrivacy = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.togglePrivacyMode()
                },
            )
        }

        item(key = "balance_hero_card", contentType = "hero_card") {
            TotalBalanceCard(
                totalBalance = uiState.totalBalance,
                periodIncome = uiState.periodIncome,
                periodExpense = uiState.periodExpense,
                currencyCode = uiState.currencyCode,
                isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
            )
        }

        // Daily Spending Summary Card (always visible: today's total + daily average + Scan Receipt CTA)
        item(key = "today_spending_card", contentType = "today_spending") {
            TodaySpendingCard(
                todayExpense = uiState.todayExpense,
                todayIncome = uiState.todayIncome,
                todayTransactionCount = uiState.todayTransactionCount,
                dailyAverageExpense = uiState.dailyAverageExpense,
                currencyCode = uiState.currencyCode,
                isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                onScanReceiptClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onScanReceiptClick()
                },
            )
        }

        // Safe-to-Spend Card (only shown when budget exists, per SPEC.md Section 6.2)
        if (uiState.safeToSpend != null) {
            item(key = "safe_to_spend_card", contentType = "safe_to_spend") {
                SafeToSpendCard(
                    safeToSpend = uiState.safeToSpend!!,
                    burnRate = uiState.burnRate,
                    currencyCode = uiState.currencyCode,
                    isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                )
            }
        }

        // Upcoming Recurring Bills Banner (only when bills due within 3 days, per SPEC.md Section 6.2)
        if (uiState.upcomingBills.isNotEmpty()) {
            item(key = "upcoming_bills_banner", contentType = "upcoming_bills") {
                UpcomingBillsBanner(
                    bills = uiState.upcomingBills,
                    currencyCode = uiState.currencyCode,
                    isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                    onRecordBill = { item ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.recordUpcomingBill(item.rule)
                    },
                )
            }
        }

        if (uiState.showDriveBackupBanner) {
            item(key = "drive_backup_banner", contentType = "banner") {
                DriveBackupInviteBanner(
                    onDismiss = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.dismissDriveBackupBanner()
                    },
                )
            }
        }

        // Quick Presets Row (1-tap recording + 4-second Undo)
        item(key = "quick_presets_section", contentType = "presets_row") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.home_presets_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = uiState.presets,
                        key = { "preset_${it.preset.id}" },
                        contentType = { "preset_chip" },
                    ) { presetItem ->
                        QuickPresetChipCard(
                            item = presetItem,
                            currencyCode = uiState.currencyCode,
                            isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.triggerPreset(presetItem.preset)
                            },
                        )
                    }

                    item(key = "preset_add_chip", contentType = "add_preset_chip") {
                        Surface(
                            onClick = { showAddPresetDialog = true },
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.home_preset_add),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Compact Wallets Row
        if (uiState.wallets.isNotEmpty()) {
            item(key = "wallets_strip_section", contentType = "wallets_strip") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.home_wallets_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = uiState.wallets,
                            key = { "wallet_${it.wallet.id}" },
                            contentType = { "wallet_chip" },
                        ) { walletItem ->
                            CompactWalletCard(
                                item = walletItem,
                                isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                            )
                        }
                    }
                }
            }
        }

        // Recent Transactions Header + "See all"
        item(key = "recent_section_header", contentType = "section_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_recent_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (uiState.recentTransactions.isNotEmpty()) {
                    TextButton(onClick = onSeeAllTransactions) {
                        Text(text = stringResource(R.string.home_see_all))
                    }
                }
            }
        }

        if (uiState.recentTransactions.isEmpty()) {
            item(key = "recent_empty_state", contentType = "empty_state") {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    EmptyState(
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        title = stringResource(R.string.home_empty_transactions_title),
                        subtitle = stringResource(R.string.home_empty_transactions_subtitle),
                    )
                }
            }
        } else {
            items(
                items = uiState.recentTransactions,
                key = { "recent_tx_${it.transaction.id}" },
                contentType = { "recent_transaction" },
            ) { details ->
                TransactionRowItem(
                    details = details,
                    currencyCode = uiState.currencyCode,
                    isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                    showDateInSubtitle = true,
                    onClick = { onEditTransaction(details.transaction.id) },
                )
            }
        }
    }

    if (showAddPresetDialog && uiState.expenseCategories.isNotEmpty()) {
        AddQuickPresetDialog(
            currencyCode = uiState.currencyCode,
            categories = uiState.expenseCategories,
            onDismiss = { showAddPresetDialog = false },
            onSave = { label, amountMinor, categoryId ->
                viewModel.createQuickPreset(label, amountMinor, categoryId)
                showAddPresetDialog = false
            },
        )
    }
}

@Composable
private fun TodaySpendingCard(
    todayExpense: Long,
    todayIncome: Long,
    todayTransactionCount: Int,
    dailyAverageExpense: Long,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
    onScanReceiptClick: () -> Unit,
) {
    val extendedColors = AppTheme.extendedColors
    val avgFormatted = if (isPrivacyModeEnabled) {
        stringResource(R.string.common_masked_amount)
    } else {
        MoneyFormatter.format(dailyAverageExpense, currencyCode)
    }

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
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(extendedColors.expenseContainer.copy(alpha = 0.65f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Today,
                        contentDescription = null,
                        tint = extendedColors.expenseRed,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_today_spending_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    MoneyText(
                        amountMinorUnits = todayExpense,
                        currencyCode = currencyCode,
                        isHidden = isPrivacyModeEnabled,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (todayExpense > 0L) {
                            extendedColors.expenseRed
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }

                FilledTonalButton(
                    onClick = onScanReceiptClick,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DocumentScanner,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = " ${stringResource(R.string.home_scan_receipt_button)}",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (todayTransactionCount > 0) {
                        stringResource(R.string.home_today_tx_count, todayTransactionCount)
                    } else {
                        stringResource(R.string.home_today_no_tx)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (todayIncome > 0L) {
                        val incText = if (isPrivacyModeEnabled) {
                            stringResource(R.string.common_masked_amount)
                        } else {
                            MoneyFormatter.format(todayIncome, currencyCode)
                        }
                        Text(
                            text = stringResource(R.string.home_today_income_chip, incText),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = extendedColors.incomeGreen,
                        )
                    }
                    Text(
                        text = stringResource(R.string.home_daily_average_label, avgFormatted),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SafeToSpendCard(
    safeToSpend: SafeToSpendResult,
    burnRate: BurnRateResult?,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
) {
    val extendedColors = AppTheme.extendedColors
    val (statusLabelRes, statusColor, statusBg) = when (burnRate?.status ?: BurnRateStatus.SAFE) {
        BurnRateStatus.SAFE -> Triple(
            R.string.home_burn_status_safe,
            extendedColors.incomeGreen,
            extendedColors.incomeContainer,
        )
        BurnRateStatus.WARNING -> Triple(
            R.string.home_burn_status_warning,
            extendedColors.warningAmber,
            extendedColors.warningContainer,
        )
        BurnRateStatus.DANGER -> Triple(
            R.string.home_burn_status_danger,
            extendedColors.expenseRed,
            extendedColors.expenseContainer,
        )
    }

    val remainingText = if (isPrivacyModeEnabled) {
        stringResource(R.string.common_masked_amount)
    } else {
        MoneyFormatter.format(safeToSpend.remainingBudget, currencyCode)
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(statusBg.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.home_safe_to_spend_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        color = statusBg.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = stringResource(statusLabelRes),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }

                MoneyText(
                    amountMinorUnits = safeToSpend.safeToSpendPerDay,
                    currencyCode = currencyCode,
                    isHidden = isPrivacyModeEnabled,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Text(
                    text = stringResource(
                        R.string.home_safe_to_spend_remaining,
                        remainingText,
                        safeToSpend.remainingDays,
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun UpcomingBillsBanner(
    bills: List<UpcomingBillItem>,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
    onRecordBill: (UpcomingBillItem) -> Unit,
) {
    val extendedColors = AppTheme.extendedColors
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = extendedColors.warningContainer.copy(alpha = 0.45f),
        ),
        border = BorderStroke(1.dp, extendedColors.warningAmber.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EventRepeat,
                    contentDescription = null,
                    tint = extendedColors.warningAmber,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.home_upcoming_bills_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            bills.forEach { bill ->
                val dueLabel = when {
                    bill.daysUntilDue < 0 -> stringResource(R.string.home_upcoming_bill_overdue)
                    bill.daysUntilDue == 0 -> stringResource(R.string.home_upcoming_bill_due_today)
                    else -> stringResource(R.string.home_upcoming_bill_due_in_days, bill.daysUntilDue)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = bill.rule.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = dueLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            MoneyText(
                                amountMinorUnits = bill.rule.amount,
                                currencyCode = currencyCode,
                                isHidden = isPrivacyModeEnabled,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = { onRecordBill(bill) },
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.home_upcoming_bill_record),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    cycle: BillingCycleRange,
    cycleStartDay: Int,
    isPrivacyModeEnabled: Boolean,
    onTogglePrivacy: () -> Unit,
) {
    val locale = Locale.getDefault()
    val cycleTitle = if (cycleStartDay == 1) {
        val monthDisplay = if (locale.language.equals("vi", ignoreCase = true)) {
            cycle.anchorMonth.monthValue.toString()
        } else {
            cycle.anchorMonth.month.getDisplayName(TextStyle.FULL, locale)
        }
        stringResource(R.string.home_cycle_month_label, monthDisplay, cycle.anchorMonth.year)
    } else {
        stringResource(
            R.string.home_cycle_range_label,
            cycle.startDate.format(ShortDayMonthFormatter),
            cycle.endDate.format(ShortDayMonthFormatter),
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = cycleTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.home_cycle_subtitle, cycleStartDay),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        IconButton(onClick = onTogglePrivacy) {
            Icon(
                imageVector = if (isPrivacyModeEnabled) {
                    Icons.Rounded.VisibilityOff
                } else {
                    Icons.Rounded.Visibility
                },
                contentDescription = stringResource(R.string.home_privacy_toggle_cd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TotalBalanceCard(
    totalBalance: Long,
    periodIncome: Long,
    periodExpense: Long,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
) {
    val extendedColors = AppTheme.extendedColors

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.home_total_balance),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                )
                MoneyText(
                    amountMinorUnits = totalBalance,
                    currencyCode = currencyCode,
                    isHidden = isPrivacyModeEnabled,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummaryMiniTile(
                    label = stringResource(R.string.home_income_label),
                    amountMinorUnits = periodIncome,
                    currencyCode = currencyCode,
                    isPrivacyModeEnabled = isPrivacyModeEnabled,
                    icon = Icons.Rounded.ArrowDownward,
                    accentColor = extendedColors.incomeGreen,
                    modifier = Modifier.weight(1f),
                )
                SummaryMiniTile(
                    label = stringResource(R.string.home_expense_label),
                    amountMinorUnits = periodExpense,
                    currencyCode = currencyCode,
                    isPrivacyModeEnabled = isPrivacyModeEnabled,
                    icon = Icons.Rounded.ArrowUpward,
                    accentColor = extendedColors.expenseRed,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SummaryMiniTile(
    label: String,
    amountMinorUnits: Long,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MoneyText(
                    amountMinorUnits = amountMinorUnits,
                    currencyCode = currencyCode,
                    isHidden = isPrivacyModeEnabled,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun DriveBackupInviteBanner(
    onDismiss: () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudUpload,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_drive_banner_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = stringResource(R.string.home_drive_banner_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.home_drive_banner_dismiss_cd),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickPresetChipCard(
    item: QuickPresetWithDetails,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
    onClick: () -> Unit,
) {
    val accent = AppIconMapper.parseHexColor(
        hex = item.category?.colorHex ?: "#0F766E",
        fallback = MaterialTheme.colorScheme.primary,
    )

    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIconMapper.iconFor(item.category?.iconName ?: "category"),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
            }
            Column {
                Text(
                    text = item.preset.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                MoneyText(
                    amountMinorUnits = item.preset.amount,
                    currencyCode = item.wallet?.currencyCode ?: currencyCode,
                    isHidden = isPrivacyModeEnabled,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CompactWalletCard(
    item: WalletWithBalance,
    isPrivacyModeEnabled: Boolean,
) {
    val accent = AppIconMapper.parseHexColor(item.wallet.colorHex)

    Card(
        modifier = Modifier.widthIn(min = 156.dp),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIconMapper.iconFor(item.wallet.iconName),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column {
                Text(
                    text = item.wallet.name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                MoneyText(
                    amountMinorUnits = item.currentBalance,
                    currencyCode = item.wallet.currencyCode,
                    isHidden = isPrivacyModeEnabled,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun AddQuickPresetDialog(
    currencyCode: String,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onSave: (label: String, amountMinorUnits: Long, categoryId: Long) -> Unit,
) {
    val currency = CurrencyCatalog.byCode(currencyCode)
    var label by remember { mutableStateOf("") }
    var amountInput by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf(categories.first().id) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.preset_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    label = { Text(stringResource(R.string.preset_dialog_label)) },
                    placeholder = { Text(stringResource(R.string.preset_dialog_label_hint)) },
                )

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { raw ->
                        amountInput = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(15)
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    label = { Text(stringResource(R.string.preset_dialog_amount, currency.code)) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (currency.fractionDigits == 0) {
                            KeyboardType.Number
                        } else {
                            KeyboardType.Decimal
                        },
                    ),
                )

                Text(
                    text = stringResource(R.string.preset_dialog_category),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(
                        items = categories,
                        key = { "dlg_cat_${it.id}" },
                        contentType = { "dlg_cat" },
                    ) { category ->
                        FilterChip(
                            selected = category.id == selectedCategoryId,
                            onClick = { selectedCategoryId = category.id },
                            shape = MaterialTheme.shapes.small,
                            label = { Text(category.localizedName(), maxLines = 1) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            val parsedAmount = MoneyFormatter.parseToMinorUnits(amountInput, currencyCode)
            TextButton(
                enabled = label.trim().isNotEmpty() && parsedAmount > 0L,
                onClick = { onSave(label.trim(), parsedAmount, selectedCategoryId) },
            ) {
                Text(stringResource(R.string.preset_dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

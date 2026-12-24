package com.app.expense.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.model.WalletWithBalance
import com.app.expense.ui.components.AppIconMapper
import com.app.expense.ui.components.DailyBarData
import com.app.expense.ui.components.EmptyState
import com.app.expense.ui.components.MiniSevenDaySparkline
import com.app.expense.ui.components.MoneyText
import com.app.expense.ui.components.TransactionRowItem
import com.app.expense.ui.components.localizedName
import com.app.expense.ui.reports.SetBudgetDialog
import com.app.expense.ui.theme.AppSpacing
import com.app.expense.ui.theme.AppTheme
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ShortDayMonthFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
private val HeroIncomeTint = Color(0xFF86EFAC)
private val HeroExpenseTint = Color(0xFFFDA4AF)

@Composable
fun HomeScreen(
    contentPadding: PaddingValues,
    onSeeAllTransactions: () -> Unit,
    onOpenReports: () -> Unit,
    onWalletClick: (Long) -> Unit,
    onQuickAddWithType: (TransactionType) -> Unit,
    onEditTransaction: (Long) -> Unit,
    onScanReceiptClick: () -> Unit,
    onShowUndoSnackbar: (message: String, onUndo: () -> Unit) -> Unit,
    onShowInfoSnackbar: (message: String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    var showAddPresetDialog by remember { mutableStateOf(false) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var presetPendingDelete by remember { mutableStateOf<QuickPresetWithDetails?>(null) }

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
                HomeEvent.BudgetSaved -> {
                    onShowInfoSnackbar(context.getString(R.string.home_budget_saved_snackbar))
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
            bottom = contentPadding.calculateBottomPadding() + 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "home_header", contentType = "header") {
            HomeHeader(
                cycle = uiState.currentCycle,
                cycleStartDay = uiState.cycleStartDay,
                daysRemaining = uiState.cycleDaysRemaining,
                isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                onSearchClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSeeAllTransactions()
                },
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
                periodNetFlow = uiState.periodNetFlow,
                currencyCode = uiState.currencyCode,
                isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
            )
        }

        // Dedicated 4-Action Quick Shortcuts Strip (Scan Receipt, Income, Transfer, Budget)
        item(key = "quick_actions_strip", contentType = "quick_actions") {
            QuickActionsCard(
                onScanReceiptClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onScanReceiptClick()
                },
                onAddIncomeClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onQuickAddWithType(TransactionType.INCOME)
                },
                onTransferClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onQuickAddWithType(TransactionType.TRANSFER)
                },
                onBudgetClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    showBudgetDialog = true
                },
            )
        }

        // Today's Spending Card with Live Mini 7-Day Sparkline (tap to open Reports)
        item(key = "today_spending_card", contentType = "today_spending") {
            TodaySpendingCard(
                todayExpense = uiState.todayExpense,
                todayIncome = uiState.todayIncome,
                todayTransactionCount = uiState.todayTransactionCount,
                dailyAverageExpense = uiState.dailyAverageExpense,
                lastSevenDaysBars = uiState.lastSevenDaysBars,
                currencyCode = uiState.currencyCode,
                isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenReports()
                },
            )
        }

        // Safe-to-Spend Card with Progress Bar (or compact 1-tap Budget Setup Prompt when no budget yet)
        if (uiState.safeToSpend != null) {
            item(key = "safe_to_spend_card", contentType = "safe_to_spend") {
                SafeToSpendCard(
                    safeToSpend = uiState.safeToSpend!!,
                    burnRate = uiState.burnRate,
                    periodExpense = uiState.periodExpense,
                    totalMonthlyBudget = uiState.totalMonthlyBudget,
                    budgetProgressPercent = uiState.budgetProgressPercent,
                    currencyCode = uiState.currencyCode,
                    isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showBudgetDialog = true
                    },
                )
            }
        } else {
            item(key = "budget_prompt_card", contentType = "budget_prompt") {
                BudgetSetupPromptCard(
                    onSetupClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        showBudgetDialog = true
                    },
                )
            }
        }

        // Upcoming Recurring Bills Banner (only when bills due within 3 days)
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

        // Quick Presets Row (uniform 58dp height, 1-tap record + long-press to delete)
        item(key = "quick_presets_section", contentType = "presets_row") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.home_presets_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    if (uiState.presets.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.home_presets_hint_long_press),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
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
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                presetPendingDelete = presetItem
                            },
                        )
                    }

                    item(key = "preset_add_chip", contentType = "add_preset_chip") {
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showAddPresetDialog = true
                            },
                            modifier = Modifier.height(58.dp),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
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

        // Responsive Wallets Section (edge-to-edge 2-col row for <=2 wallets, scrollable row for 3+)
        if (uiState.wallets.isNotEmpty()) {
            item(key = "wallets_strip_section", contentType = "wallets_strip") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.home_wallets_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = stringResource(R.string.home_wallets_tap_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (uiState.wallets.size <= 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            uiState.wallets.forEach { walletItem ->
                                CompactWalletCard(
                                    item = walletItem,
                                    totalPositiveBalance = uiState.totalPositiveWalletBalance,
                                    isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onWalletClick(walletItem.wallet.id)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    } else {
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
                                    totalPositiveBalance = uiState.totalPositiveWalletBalance,
                                    isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onWalletClick(walletItem.wallet.id)
                                    },
                                    modifier = Modifier.widthIn(min = 164.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions (grouped clean card with inset dividers and compact section header)
        item(key = "recent_transactions_section", contentType = "recent_group") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onSeeAllTransactions)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.home_see_all),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                if (uiState.recentTransactions.isEmpty()) {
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
                } else {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            uiState.recentTransactions.forEachIndexed { index, details ->
                                TransactionRowItem(
                                    details = details,
                                    currencyCode = uiState.currencyCode,
                                    isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                                    showDateInSubtitle = true,
                                    showCardContainer = false,
                                    onClick = { onEditTransaction(details.transaction.id) },
                                )
                                if (index < uiState.recentTransactions.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 68.dp, end = 14.dp),
                                        thickness = 0.6.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )
                                }
                            }
                        }
                    }
                }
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

    if (showBudgetDialog) {
        SetBudgetDialog(
            currencyCode = uiState.currencyCode,
            expenseCategories = uiState.expenseCategories,
            onDismiss = { showBudgetDialog = false },
            onSave = { categoryId, amountLimit, autoRenew ->
                viewModel.saveBudget(categoryId, amountLimit, autoRenew)
                showBudgetDialog = false
            },
        )
    }

    presetPendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { presetPendingDelete = null },
            title = { Text(stringResource(R.string.home_preset_delete_title)) },
            text = {
                Text(stringResource(R.string.home_preset_delete_message, item.preset.label))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteQuickPreset(item.preset.id)
                        presetPendingDelete = null
                    },
                ) {
                    Text(
                        text = stringResource(R.string.dialog_delete),
                        color = AppTheme.extendedColors.expenseRed,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { presetPendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun HomeHeader(
    cycle: BillingCycleRange,
    cycleStartDay: Int,
    daysRemaining: Int,
    isPrivacyModeEnabled: Boolean,
    onSearchClick: () -> Unit,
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

    val cycleCountdown = stringResource(
        R.string.home_cycle_countdown,
        cycle.startDate.format(ShortDayMonthFormatter),
        cycle.endDate.format(ShortDayMonthFormatter),
        daysRemaining,
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = cycleTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = cycleCountdown,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HeaderCircleIconButton(
                icon = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.home_search_cd),
                onClick = onSearchClick,
            )
            HeaderCircleIconButton(
                icon = if (isPrivacyModeEnabled) {
                    Icons.Rounded.VisibilityOff
                } else {
                    Icons.Rounded.Visibility
                },
                contentDescription = stringResource(R.string.home_privacy_toggle_cd),
                onClick = onTogglePrivacy,
            )
        }
    }
}

@Composable
private fun HeaderCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(40.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun TotalBalanceCard(
    totalBalance: Long,
    periodIncome: Long,
    periodExpense: Long,
    periodNetFlow: Long,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
) {
    val extendedColors = AppTheme.extendedColors
    val heroGradient = Brush.linearGradient(
        colors = listOf(
            extendedColors.heroGradientStart,
            extendedColors.heroGradientEnd,
        ),
    )
    val netFormatted = if (isPrivacyModeEnabled) {
        stringResource(R.string.common_masked_amount)
    } else {
        MoneyFormatter.format(
            amountMinorUnits = periodNetFlow,
            currencyCode = currencyCode,
            showPlusSign = periodNetFlow > 0L,
        )
    }
    val netDotColor = if (periodNetFlow >= 0L) HeroIncomeTint else HeroExpenseTint

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        shadowElevation = 2.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroGradient),
        ) {
            // Subtle translucent decorative arcs for premium depth
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = size.height * 0.72f,
                    center = Offset(size.width * 0.94f, size.height * 0.08f),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.04f),
                    radius = size.height * 0.48f,
                    center = Offset(size.width * 0.72f, size.height * 0.96f),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.home_total_balance),
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.82f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )

                        // Net cashflow badge for current billing cycle
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.18f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(netDotColor),
                                )
                                Text(
                                    text = stringResource(R.string.home_net_flow_label, netFormatted),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFeatureSettings = "tnum",
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    MoneyText(
                        amountMinorUnits = totalBalance,
                        currencyCode = currencyCode,
                        isHidden = isPrivacyModeEnabled,
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HeroSummaryTile(
                        label = stringResource(R.string.home_income_label),
                        amountMinorUnits = periodIncome,
                        currencyCode = currencyCode,
                        isPrivacyModeEnabled = isPrivacyModeEnabled,
                        icon = Icons.Rounded.ArrowDownward,
                        iconTint = HeroIncomeTint,
                        modifier = Modifier.weight(1f),
                    )
                    HeroSummaryTile(
                        label = stringResource(R.string.home_expense_label),
                        amountMinorUnits = periodExpense,
                        currencyCode = currencyCode,
                        isPrivacyModeEnabled = isPrivacyModeEnabled,
                        icon = Icons.Rounded.ArrowUpward,
                        iconTint = HeroExpenseTint,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSummaryTile(
    label: String,
    amountMinorUnits: Long,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
    icon: ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.16f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                )
                MoneyText(
                    amountMinorUnits = amountMinorUnits,
                    currencyCode = currencyCode,
                    isHidden = isPrivacyModeEnabled,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
            }
        }
    }
}

@Composable
private fun QuickActionsCard(
    onScanReceiptClick: () -> Unit,
    onAddIncomeClick: () -> Unit,
    onTransferClick: () -> Unit,
    onBudgetClick: () -> Unit,
) {
    val extendedColors = AppTheme.extendedColors

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Top,
        ) {
            QuickActionButton(
                icon = Icons.Rounded.DocumentScanner,
                label = stringResource(R.string.home_action_scan_receipt),
                iconTint = MaterialTheme.colorScheme.primary,
                iconBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                onClick = onScanReceiptClick,
                modifier = Modifier.weight(1f),
            )
            QuickActionButton(
                icon = Icons.Rounded.ArrowDownward,
                label = stringResource(R.string.home_action_add_income),
                iconTint = extendedColors.incomeGreen,
                iconBg = extendedColors.incomeContainer.copy(alpha = 0.72f),
                onClick = onAddIncomeClick,
                modifier = Modifier.weight(1f),
            )
            QuickActionButton(
                icon = Icons.Rounded.SwapHoriz,
                label = stringResource(R.string.home_action_transfer),
                iconTint = extendedColors.transferBlue,
                iconBg = extendedColors.transferContainer.copy(alpha = 0.72f),
                onClick = onTransferClick,
                modifier = Modifier.weight(1f),
            )
            QuickActionButton(
                icon = Icons.Rounded.PieChart,
                label = stringResource(R.string.home_action_budget),
                iconTint = extendedColors.warningAmber,
                iconBg = extendedColors.warningContainer.copy(alpha = 0.72f),
                onClick = onBudgetClick,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    iconBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(21.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TodaySpendingCard(
    todayExpense: Long,
    todayIncome: Long,
    todayTransactionCount: Int,
    dailyAverageExpense: Long,
    lastSevenDaysBars: List<DailyBarData>,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
    onClick: () -> Unit,
) {
    val extendedColors = AppTheme.extendedColors
    val avgFormatted = if (isPrivacyModeEnabled) {
        stringResource(R.string.common_masked_amount)
    } else {
        MoneyFormatter.format(dailyAverageExpense, currencyCode)
    }

    val (badgeLabelRes, badgeTint, badgeBg) = when {
        todayExpense == 0L -> Triple(
            R.string.home_today_status_zero,
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceVariant,
        )
        dailyAverageExpense > 0L && todayExpense > dailyAverageExpense -> Triple(
            R.string.home_today_status_high,
            extendedColors.expenseRed,
            extendedColors.expenseContainer.copy(alpha = 0.72f),
        )
        else -> Triple(
            R.string.home_today_status_normal,
            extendedColors.incomeGreen,
            extendedColors.incomeContainer.copy(alpha = 0.72f),
        )
    }

    Card(
        onClick = onClick,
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
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Today,
                        contentDescription = null,
                        tint = extendedColors.expenseRed,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.home_today_spending_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Surface(
                        color = badgeBg,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = stringResource(badgeLabelRes),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = badgeTint,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            maxLines = 1,
                        )
                    }
                }

                MoneyText(
                    amountMinorUnits = todayExpense,
                    currencyCode = currencyCode,
                    isHidden = isPrivacyModeEnabled,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (todayExpense > 0L) {
                        extendedColors.expenseRed
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )

                Text(
                    text = if (todayTransactionCount > 0) {
                        stringResource(R.string.home_today_tx_count, todayTransactionCount)
                    } else {
                        stringResource(R.string.home_today_no_tx)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_daily_average_label, avgFormatted),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (todayIncome > 0L) {
                        val incText = if (isPrivacyModeEnabled) {
                            stringResource(R.string.common_masked_amount)
                        } else {
                            MoneyFormatter.format(todayIncome, currencyCode)
                        }
                        Text(
                            text = stringResource(R.string.home_today_income_chip, incText),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = extendedColors.incomeGreen,
                            maxLines = 1,
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_sparkline_caption),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }

                MiniSevenDaySparkline(
                    bars = lastSevenDaysBars,
                    averageExpense = dailyAverageExpense,
                    modifier = Modifier
                        .width(96.dp)
                        .height(48.dp),
                )
            }
        }
    }
}

@Composable
private fun BudgetSetupPromptCard(
    onSetupClick: () -> Unit,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_budget_prompt_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.home_budget_prompt_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            FilledTonalButton(
                onClick = onSetupClick,
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_budget_prompt_action),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun SafeToSpendCard(
    safeToSpend: SafeToSpendResult,
    burnRate: BurnRateResult?,
    periodExpense: Long,
    totalMonthlyBudget: Long,
    budgetProgressPercent: Int,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
    onClick: () -> Unit,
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

    val barColor = when {
        budgetProgressPercent < 75 -> extendedColors.incomeGreen
        budgetProgressPercent <= 95 -> extendedColors.warningAmber
        else -> extendedColors.expenseRed
    }

    val spentText = if (isPrivacyModeEnabled) {
        stringResource(R.string.common_masked_amount)
    } else {
        MoneyFormatter.format(periodExpense, currencyCode)
    }
    val budgetText = if (isPrivacyModeEnabled) {
        stringResource(R.string.common_masked_amount)
    } else {
        MoneyFormatter.format(totalMonthlyBudget, currencyCode)
    }

    Card(
        onClick = onClick,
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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(statusBg.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(20.dp),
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

                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        MoneyText(
                            amountMinorUnits = safeToSpend.safeToSpendPerDay,
                            currencyCode = currencyCode,
                            isHidden = isPrivacyModeEnabled,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.home_safe_per_day_suffix),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 2.dp),
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { (budgetProgressPercent / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = barColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        R.string.home_budget_spent_ratio,
                        spentText,
                        budgetText,
                        budgetProgressPercent,
                    ),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.home_budget_days_left, safeToSpend.remainingDays),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = barColor,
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QuickPresetChipCard(
    item: QuickPresetWithDetails,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val accent = AppIconMapper.parseHexColor(
        hex = item.category?.colorHex ?: "#0F766E",
        fallback = MaterialTheme.colorScheme.primary,
    )

    Surface(
        modifier = Modifier
            .height(58.dp)
            .clip(MaterialTheme.shapes.small)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIconMapper.iconFor(item.category?.iconName ?: "category"),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(17.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = item.preset.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
    totalPositiveBalance: Long,
    isPrivacyModeEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = AppIconMapper.parseHexColor(item.wallet.colorHex)
    val shareFraction = if (totalPositiveBalance > 0L && item.currentBalance > 0L) {
        (item.currentBalance.toDouble() / totalPositiveBalance.toDouble()).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

    Card(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIconMapper.iconFor(item.wallet.iconName),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(19.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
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
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            // Subtle balance share indicator bar
            LinearProgressIndicator(
                progress = { if (isPrivacyModeEnabled) 0f else shareFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = accent,
                trackColor = accent.copy(alpha = 0.14f),
                strokeCap = StrokeCap.Round,
            )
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

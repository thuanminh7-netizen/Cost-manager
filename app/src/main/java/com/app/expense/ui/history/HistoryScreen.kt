package com.app.expense.ui.history

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.expense.R
import com.app.expense.domain.model.BillingCycleRange
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.model.Wallet
import com.app.expense.ui.components.AppIconMapper
import com.app.expense.ui.components.EmptyState
import com.app.expense.ui.components.MoneyText
import com.app.expense.ui.components.TransactionRowItem
import com.app.expense.ui.components.localizedName
import com.app.expense.ui.theme.AppSpacing
import com.app.expense.ui.theme.AppTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val ShortDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
private val FullDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    contentPadding: PaddingValues,
    initialWalletFilterId: Long? = null,
    onInitialWalletFilterConsumed: () -> Unit = {},
    onEditTransaction: (Long) -> Unit,
    onShowUndoSnackbar: (message: String, onUndo: () -> Unit) -> Unit,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    var showWalletFilterDialog by remember { mutableStateOf(false) }
    var showCategoryFilterDialog by remember { mutableStateOf(false) }

    LaunchedEffect(initialWalletFilterId) {
        if (initialWalletFilterId != null) {
            viewModel.onSelectWallet(initialWalletFilterId)
            onInitialWalletFilterConsumed()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is HistoryEvent.TransactionDeleted -> {
                    val msg = context.getString(R.string.history_deleted_snackbar)
                    onShowUndoSnackbar(msg) {
                        viewModel.restoreTransaction(event.deleted)
                    }
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding() + 8.dp),
    ) {
        // Period Selector Header: < Tháng 12/2026 >
        PeriodSelectorHeader(
            cycle = uiState.activeCycle,
            cycleStartDay = uiState.cycleStartDay,
            onPrevClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.previousPeriod()
            },
            onNextClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.nextPeriod()
            },
        )

        // Instant Search Bar
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = viewModel::onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 6.dp),
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            placeholder = {
                Text(
                    text = stringResource(R.string.history_search_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            trailingIcon = {
                if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.history_search_clear_cd),
                        )
                    }
                }
            },
        )

        // Filter Chips Row: Type, Wallet, Category, Reset
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = AppSpacing.ScreenHorizontal),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "filter_all_type", contentType = "filter_chip") {
                FilterChip(
                    selected = uiState.selectedType == null,
                    onClick = { viewModel.onSelectType(null) },
                    shape = MaterialTheme.shapes.small,
                    label = { Text(stringResource(R.string.history_filter_all)) },
                )
            }
            item(key = "filter_expense", contentType = "filter_chip") {
                FilterChip(
                    selected = uiState.selectedType == TransactionType.EXPENSE,
                    onClick = {
                        viewModel.onSelectType(
                            if (uiState.selectedType == TransactionType.EXPENSE) null else TransactionType.EXPENSE,
                        )
                    },
                    shape = MaterialTheme.shapes.small,
                    label = { Text(stringResource(R.string.quick_add_type_expense)) },
                )
            }
            item(key = "filter_income", contentType = "filter_chip") {
                FilterChip(
                    selected = uiState.selectedType == TransactionType.INCOME,
                    onClick = {
                        viewModel.onSelectType(
                            if (uiState.selectedType == TransactionType.INCOME) null else TransactionType.INCOME,
                        )
                    },
                    shape = MaterialTheme.shapes.small,
                    label = { Text(stringResource(R.string.quick_add_type_income)) },
                )
            }
            item(key = "filter_transfer", contentType = "filter_chip") {
                FilterChip(
                    selected = uiState.selectedType == TransactionType.TRANSFER,
                    onClick = {
                        viewModel.onSelectType(
                            if (uiState.selectedType == TransactionType.TRANSFER) null else TransactionType.TRANSFER,
                        )
                    },
                    shape = MaterialTheme.shapes.small,
                    label = { Text(stringResource(R.string.quick_add_type_transfer)) },
                )
            }
            item(key = "filter_wallet", contentType = "filter_chip") {
                FilterChip(
                    selected = uiState.selectedWalletId != null,
                    onClick = { showWalletFilterDialog = true },
                    shape = MaterialTheme.shapes.small,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(
                            text = uiState.selectedWallet?.name
                                ?: stringResource(R.string.history_filter_wallet),
                            maxLines = 1,
                        )
                    },
                )
            }
            item(key = "filter_category", contentType = "filter_chip") {
                FilterChip(
                    selected = uiState.selectedCategoryId != null,
                    onClick = { showCategoryFilterDialog = true },
                    shape = MaterialTheme.shapes.small,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Category,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = {
                        Text(
                            text = uiState.selectedCategory?.localizedName()
                                ?: stringResource(R.string.history_filter_category),
                            maxLines = 1,
                        )
                    },
                )
            }
            if (uiState.hasActiveFilters) {
                item(key = "filter_reset", contentType = "filter_chip") {
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.clearFilters() },
                        shape = MaterialTheme.shapes.small,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(stringResource(R.string.history_filter_clear)) },
                    )
                }
            }
        }

        // Period Income / Expense Quick Strip
        PeriodSummaryStrip(
            income = uiState.periodIncome,
            expense = uiState.periodExpense,
            currencyCode = uiState.currencyCode,
            isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
        )

        // Daily Grouped Transaction List
        if (uiState.dailyGroups.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 16.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    EmptyState(
                        icon = if (uiState.hasActiveFilters) {
                            Icons.Rounded.SearchOff
                        } else {
                            Icons.AutoMirrored.Rounded.ReceiptLong
                        },
                        title = stringResource(
                            if (uiState.hasActiveFilters) R.string.history_empty_filtered_title
                            else R.string.history_empty_title,
                        ),
                        subtitle = stringResource(
                            if (uiState.hasActiveFilters) R.string.history_empty_filtered_subtitle
                            else R.string.history_empty_subtitle,
                        ),
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = AppSpacing.ScreenHorizontal,
                    end = AppSpacing.ScreenHorizontal,
                    top = 4.dp,
                    bottom = contentPadding.calculateBottomPadding() + 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                uiState.dailyGroups.forEach { group ->
                    stickyHeader(
                        key = "day_header_${group.date}",
                        contentType = "day_header",
                    ) {
                        DailySectionHeader(
                            group = group,
                            currencyCode = uiState.currencyCode,
                            isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                        )
                    }

                    items(
                        items = group.transactions,
                        key = { "history_tx_${it.transaction.id}" },
                        contentType = { "history_transaction" },
                    ) { details ->
                        SwipeableTransactionItem(
                            details = details,
                            currencyCode = uiState.currencyCode,
                            isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                            onEdit = { onEditTransaction(details.transaction.id) },
                            onDelete = { tx ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.deleteTransaction(tx)
                            },
                        )
                    }
                }
            }
        }
    }

    if (showWalletFilterDialog) {
        WalletFilterDialog(
            wallets = uiState.wallets,
            selectedWalletId = uiState.selectedWalletId,
            onSelect = { id ->
                viewModel.onSelectWallet(id)
                showWalletFilterDialog = false
            },
            onDismiss = { showWalletFilterDialog = false },
        )
    }

    if (showCategoryFilterDialog) {
        CategoryFilterDialog(
            categories = uiState.categories,
            selectedCategoryId = uiState.selectedCategoryId,
            onSelect = { id ->
                viewModel.onSelectCategory(id)
                showCategoryFilterDialog = false
            },
            onDismiss = { showCategoryFilterDialog = false },
        )
    }
}

@Composable
private fun PeriodSelectorHeader(
    cycle: BillingCycleRange,
    cycleStartDay: Int,
    onPrevClick: () -> Unit,
    onNextClick: () -> Unit,
) {
    val locale = Locale.getDefault()
    val periodLabel = if (cycleStartDay == 1) {
        val monthDisplay = if (locale.language.equals("vi", ignoreCase = true)) {
            cycle.anchorMonth.monthValue.toString()
        } else {
            cycle.anchorMonth.month.getDisplayName(TextStyle.FULL, locale)
        }
        stringResource(R.string.home_cycle_month_label, monthDisplay, cycle.anchorMonth.year)
    } else {
        stringResource(
            R.string.home_cycle_range_label,
            cycle.startDate.format(ShortDateFormatter),
            cycle.endDate.format(ShortDateFormatter),
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = onPrevClick) {
            Icon(
                imageVector = Icons.Rounded.ChevronLeft,
                contentDescription = stringResource(R.string.history_prev_period_cd),
            )
        }

        Text(
            text = periodLabel,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )

        IconButton(onClick = onNextClick) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = stringResource(R.string.history_next_period_cd),
            )
        }
    }
}

@Composable
private fun PeriodSummaryStrip(
    income: Long,
    expense: Long,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
) {
    val extendedColors = AppTheme.extendedColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            modifier = Modifier.weight(1f),
            shape = MaterialTheme.shapes.small,
            color = extendedColors.incomeContainer.copy(alpha = 0.45f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_income_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MoneyText(
                    amountMinorUnits = income,
                    currencyCode = currencyCode,
                    isHidden = isPrivacyModeEnabled,
                    showPlusSign = true,
                    style = MaterialTheme.typography.titleSmall,
                    color = extendedColors.incomeGreen,
                )
            }
        }

        Surface(
            modifier = Modifier.weight(1f),
            shape = MaterialTheme.shapes.small,
            color = extendedColors.expenseContainer.copy(alpha = 0.45f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_expense_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MoneyText(
                    amountMinorUnits = -expense,
                    currencyCode = currencyCode,
                    isHidden = isPrivacyModeEnabled,
                    style = MaterialTheme.typography.titleSmall,
                    color = extendedColors.expenseRed,
                )
            }
        }
    }
}

@Composable
private fun DailySectionHeader(
    group: DailyTransactionGroup,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
) {
    val extendedColors = AppTheme.extendedColors
    val today = LocalDate.now()
    val dateLabel = when (group.date) {
        today -> stringResource(R.string.quick_add_today)
        today.minusDays(1) -> stringResource(R.string.quick_add_yesterday)
        else -> group.date.format(FullDateFormatter)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = dateLabel,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (group.dayIncome > 0L) {
                MoneyText(
                    amountMinorUnits = group.dayIncome,
                    currencyCode = currencyCode,
                    isHidden = isPrivacyModeEnabled,
                    showPlusSign = true,
                    style = MaterialTheme.typography.labelMedium,
                    color = extendedColors.incomeGreen,
                )
            }
            if (group.dayExpense > 0L) {
                MoneyText(
                    amountMinorUnits = -group.dayExpense,
                    currencyCode = currencyCode,
                    isHidden = isPrivacyModeEnabled,
                    style = MaterialTheme.typography.labelMedium,
                    color = extendedColors.expenseRed,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableTransactionItem(
    details: com.app.expense.domain.model.TransactionWithDetails,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
    onEdit: () -> Unit,
    onDelete: (Transaction) -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete(details.transaction)
                true
            } else {
                false
            }
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            val bgColor by animateColorAsState(
                targetValue = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                    AppTheme.extendedColors.expenseRed
                } else {
                    AppTheme.extendedColors.expenseRed.copy(alpha = 0.7f)
                },
                label = "swipe_delete_bg",
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.medium)
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.history_swipe_delete_cd),
                    tint = Color.White,
                )
            }
        },
    ) {
        TransactionRowItem(
            details = details,
            currencyCode = currencyCode,
            isPrivacyModeEnabled = isPrivacyModeEnabled,
            showDateInSubtitle = false,
            onClick = onEdit,
        )
    }
}

@Composable
private fun WalletFilterDialog(
    wallets: List<Wallet>,
    selectedWalletId: Long?,
    onSelect: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.history_filter_wallet)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterOptionRow(
                    title = stringResource(R.string.action_all),
                    isSelected = selectedWalletId == null,
                    onClick = { onSelect(null) },
                )
                wallets.forEach { wallet ->
                    FilterOptionRow(
                        title = wallet.name,
                        isSelected = wallet.id == selectedWalletId,
                        onClick = { onSelect(wallet.id) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
private fun CategoryFilterDialog(
    categories: List<Category>,
    selectedCategoryId: Long?,
    onSelect: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.history_filter_category)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterOptionRow(
                    title = stringResource(R.string.action_all),
                    isSelected = selectedCategoryId == null,
                    onClick = { onSelect(null) },
                )
                categories.forEach { category ->
                    val accent = AppIconMapper.parseHexColor(category.colorHex)
                    Surface(
                        onClick = { onSelect(category.id) },
                        shape = MaterialTheme.shapes.small,
                        color = if (category.id == selectedCategoryId) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (category.id == selectedCategoryId) 1.5.dp else 1.dp,
                            color = if (category.id == selectedCategoryId) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = AppIconMapper.iconFor(category.iconName),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = category.localizedName(),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
private fun FilterOptionRow(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

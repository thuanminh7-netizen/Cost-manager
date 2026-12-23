package com.app.expense.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.app.expense.R
import com.app.expense.domain.model.Budget
import com.app.expense.domain.model.BudgetBucket
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.MoneyFormatter
import com.app.expense.domain.model.QuickPreset
import com.app.expense.domain.model.RecurrenceFrequency
import com.app.expense.domain.model.RecurringRule
import com.app.expense.domain.model.Wallet
import com.app.expense.domain.model.WalletType
import com.app.expense.domain.model.WalletWithBalance
import com.app.expense.ui.components.AppIconMapper
import com.app.expense.ui.components.MoneyText
import com.app.expense.ui.components.localizedName
import com.app.expense.ui.theme.AppSpacing
import com.app.expense.ui.theme.AppTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletsManagerSheet(
    wallets: List<WalletWithBalance>,
    currencyCode: String,
    onSaveWallet: (Wallet?, String, WalletType, Long, Boolean) -> Unit,
    onArchiveWallet: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editingWallet by remember { mutableStateOf<Wallet?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = AppSpacing.BottomSheetTopCorner,
            topEnd = AppSpacing.BottomSheetTopCorner,
        ),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_manage_wallets),
                    style = MaterialTheme.typography.titleLarge,
                )
                TextButton(
                    onClick = {
                        editingWallet = null
                        showEditor = true
                    },
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.dialog_add_wallet))
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = wallets,
                    key = { "mgr_w_${it.wallet.id}" },
                    contentType = { "mgr_wallet" },
                ) { item ->
                    val accent = AppIconMapper.parseHexColor(item.wallet.colorHex)
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.wallet.name, style = MaterialTheme.typography.titleSmall)
                                MoneyText(
                                    amountMinorUnits = item.currentBalance,
                                    currencyCode = item.wallet.currencyCode,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    editingWallet = item.wallet
                                    showEditor = true
                                },
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            if (wallets.size > 1) {
                                IconButton(onClick = { onArchiveWallet(item.wallet.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.dialog_wallet_archive),
                                        tint = AppTheme.extendedColors.expenseRed,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showEditor) {
        WalletEditorDialog(
            existing = editingWallet,
            currencyCode = currencyCode,
            onDismiss = { showEditor = false },
            onSave = { name, type, initBalance, includeInTotal ->
                onSaveWallet(editingWallet, name, type, initBalance, includeInTotal)
                showEditor = false
            },
        )
    }
}

@Composable
private fun WalletEditorDialog(
    existing: Wallet?,
    currencyCode: String,
    onDismiss: () -> Unit,
    onSave: (String, WalletType, Long, Boolean) -> Unit,
) {
    val currency = CurrencyCatalog.byCode(currencyCode)
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var type by remember(existing) { mutableStateOf(existing?.type ?: WalletType.CASH) }
    var initialText by remember(existing) {
        mutableStateOf(
            if (existing != null && existing.initialBalance > 0L) {
                if (currency.fractionDigits == 0) existing.initialBalance.toString()
                else "${existing.initialBalance / currency.minorUnitFactor}.${(existing.initialBalance % currency.minorUnitFactor).toString().padStart(currency.fractionDigits, '0')}"
            } else {
                ""
            },
        )
    }
    var includeInTotal by remember(existing) { mutableStateOf(existing?.includeInTotal ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (existing == null) R.string.dialog_add_wallet else R.string.dialog_edit_wallet))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    label = { Text(stringResource(R.string.dialog_wallet_name)) },
                )

                Text(
                    text = stringResource(R.string.dialog_wallet_type),
                    style = MaterialTheme.typography.labelMedium,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(WalletType.entries, key = { it.name }) { wt ->
                        val labelRes = when (wt) {
                            WalletType.CASH -> R.string.wallet_type_cash
                            WalletType.BANK -> R.string.wallet_type_bank
                            WalletType.E_WALLET -> R.string.wallet_type_e_wallet
                            WalletType.CREDIT_CARD -> R.string.wallet_type_credit_card
                            WalletType.SAVINGS -> R.string.wallet_type_savings
                        }
                        FilterChip(
                            selected = type == wt,
                            onClick = { type = wt },
                            shape = MaterialTheme.shapes.small,
                            label = { Text(stringResource(labelRes)) },
                        )
                    }
                }

                OutlinedTextField(
                    value = initialText,
                    onValueChange = { raw ->
                        initialText = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(15)
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    label = { Text(stringResource(R.string.dialog_wallet_initial, currency.code)) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (currency.fractionDigits == 0) KeyboardType.Number else KeyboardType.Decimal,
                    ),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.dialog_wallet_include_total), style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = includeInTotal, onCheckedChange = { includeInTotal = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    val minor = MoneyFormatter.parseToMinorUnits(initialText, currencyCode)
                    onSave(name.trim(), type, minor, includeInTotal)
                },
            ) {
                Text(stringResource(R.string.dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesManagerSheet(
    categories: List<Category>,
    onUpdateBucket: (Category, BudgetBucket) -> Unit,
    onCreateCategory: (String, CategoryType, BudgetBucket) -> Unit,
    onArchiveCategory: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAddDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = AppSpacing.BottomSheetTopCorner,
            topEnd = AppSpacing.BottomSheetTopCorner,
        ),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_manage_categories),
                    style = MaterialTheme.typography.titleLarge,
                )
                TextButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.dialog_add_category))
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = categories,
                    key = { "mgr_cat_${it.id}" },
                    contentType = { "mgr_cat" },
                ) { cat ->
                    val accent = AppIconMapper.parseHexColor(cat.colorHex)
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = AppIconMapper.iconFor(cat.iconName),
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Text(
                                    text = cat.localizedName(),
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (cat.isCustom) {
                                    IconButton(
                                        onClick = { onArchiveCategory(cat.id) },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.dialog_delete),
                                            tint = AppTheme.extendedColors.expenseRed,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }

                            if (cat.type == CategoryType.EXPENSE) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        BudgetBucket.NEED to R.string.bucket_need,
                                        BudgetBucket.WANT to R.string.bucket_want,
                                        BudgetBucket.SAVING to R.string.bucket_saving,
                                    ).forEach { (bucket, labelRes) ->
                                        FilterChip(
                                            selected = cat.bucket == bucket,
                                            onClick = { onUpdateBucket(cat, bucket) },
                                            shape = MaterialTheme.shapes.small,
                                            label = {
                                                Text(
                                                    text = stringResource(labelRes),
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(CategoryType.EXPENSE) }
        var bucket by remember { mutableStateOf(BudgetBucket.WANT) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(stringResource(R.string.dialog_add_category)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        label = { Text(stringResource(R.string.dialog_category_name)) },
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = type == CategoryType.EXPENSE,
                            onClick = { type = CategoryType.EXPENSE },
                            label = { Text(stringResource(R.string.quick_add_type_expense)) },
                        )
                        FilterChip(
                            selected = type == CategoryType.INCOME,
                            onClick = { type = CategoryType.INCOME },
                            label = { Text(stringResource(R.string.quick_add_type_income)) },
                        )
                    }
                    if (type == CategoryType.EXPENSE) {
                        Text(stringResource(R.string.dialog_category_bucket), style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(
                                listOf(
                                    BudgetBucket.NEED to R.string.bucket_need,
                                    BudgetBucket.WANT to R.string.bucket_want,
                                    BudgetBucket.SAVING to R.string.bucket_saving,
                                ),
                                key = { it.first.name },
                            ) { (b, res) ->
                                FilterChip(
                                    selected = bucket == b,
                                    onClick = { bucket = b },
                                    label = { Text(stringResource(res)) },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.trim().isNotEmpty(),
                    onClick = {
                        onCreateCategory(name.trim(), type, bucket)
                        showAddDialog = false
                    },
                ) { Text(stringResource(R.string.dialog_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringBillsManagerSheet(
    rules: List<RecurringRule>,
    wallets: List<WalletWithBalance>,
    categories: List<Category>,
    currencyCode: String,
    onCreateRule: (String, CategoryType, Long, Long, Long, RecurrenceFrequency, Int, Boolean) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAddDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = AppSpacing.BottomSheetTopCorner,
            topEnd = AppSpacing.BottomSheetTopCorner,
        ),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.settings_manage_recurring), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.dialog_add_recurring))
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = rules,
                    key = { "rec_${it.id}" },
                    contentType = { "rec_rule" },
                ) { rule ->
                    val freqRes = when (rule.frequency) {
                        RecurrenceFrequency.DAILY -> R.string.freq_daily
                        RecurrenceFrequency.WEEKLY -> R.string.freq_weekly
                        RecurrenceFrequency.MONTHLY -> R.string.freq_monthly
                        RecurrenceFrequency.YEARLY -> R.string.freq_yearly
                    }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rule.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${stringResource(freqRes)} • ${stringResource(R.string.onboarding_cycle_day_chip, rule.dayOfPeriod)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            MoneyText(
                                amountMinorUnits = rule.amount,
                                currencyCode = currencyCode,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            IconButton(onClick = { onDeleteRule(rule.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.dialog_delete),
                                    tint = AppTheme.extendedColors.expenseRed,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showAddDialog && wallets.isNotEmpty() && categories.isNotEmpty()) {
        val expenseCategories = categories.filter { it.type == CategoryType.EXPENSE }.ifEmpty { categories }
        val currency = CurrencyCatalog.byCode(currencyCode)
        var title by remember { mutableStateOf("") }
        var amountInput by remember { mutableStateOf("") }
        var selectedWalletId by remember { mutableStateOf(wallets.first().wallet.id) }
        var selectedCatId by remember { mutableStateOf(expenseCategories.first().id) }
        var frequency by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
        var dayInput by remember { mutableStateOf("1") }
        var autoCreate by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(stringResource(R.string.dialog_add_recurring)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        label = { Text(stringResource(R.string.dialog_recurring_title)) },
                    )
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { raw -> amountInput = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(15) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        label = { Text(stringResource(R.string.preset_dialog_amount, currency.code)) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (currency.fractionDigits == 0) KeyboardType.Number else KeyboardType.Decimal,
                        ),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(RecurrenceFrequency.entries, key = { it.name }) { f ->
                            val res = when (f) {
                                RecurrenceFrequency.DAILY -> R.string.freq_daily
                                RecurrenceFrequency.WEEKLY -> R.string.freq_weekly
                                RecurrenceFrequency.MONTHLY -> R.string.freq_monthly
                                RecurrenceFrequency.YEARLY -> R.string.freq_yearly
                            }
                            FilterChip(
                                selected = frequency == f,
                                onClick = { frequency = f },
                                label = { Text(stringResource(res)) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = dayInput,
                        onValueChange = { dayInput = it.filter { ch -> ch.isDigit() }.take(2) },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        label = { Text(stringResource(R.string.dialog_recurring_day)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(expenseCategories, key = { "rec_c_${it.id}" }) { cat ->
                            FilterChip(
                                selected = selectedCatId == cat.id,
                                onClick = { selectedCatId = cat.id },
                                label = { Text(cat.localizedName(), maxLines = 1) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.dialog_recurring_auto_create),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = autoCreate, onCheckedChange = { autoCreate = it })
                    }
                }
            },
            confirmButton = {
                val minor = MoneyFormatter.parseToMinorUnits(amountInput, currencyCode)
                TextButton(
                    enabled = title.trim().isNotEmpty() && minor > 0L,
                    onClick = {
                        val day = (dayInput.toIntOrNull() ?: 1).coerceIn(1, 31)
                        onCreateRule(
                            title.trim(),
                            CategoryType.EXPENSE,
                            minor,
                            selectedWalletId,
                            selectedCatId,
                            frequency,
                            day,
                            autoCreate,
                        )
                        showAddDialog = false
                    },
                ) { Text(stringResource(R.string.dialog_save)) }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetsManagerSheet(
    presets: List<QuickPreset>,
    categories: List<Category>,
    currencyCode: String,
    onCreatePreset: (String, Long, Long) -> Unit,
    onDeletePreset: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showAddDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = AppSpacing.BottomSheetTopCorner,
            topEnd = AppSpacing.BottomSheetTopCorner,
        ),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.settings_manage_presets), style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.home_preset_add))
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = presets,
                    key = { "mgr_p_${it.id}" },
                    contentType = { "mgr_preset" },
                ) { preset ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f),
                            )
                            MoneyText(
                                amountMinorUnits = preset.amount,
                                currencyCode = currencyCode,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            IconButton(onClick = { onDeletePreset(preset.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.dialog_delete),
                                    tint = AppTheme.extendedColors.expenseRed,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showAddDialog) {
        val expenseCategories = categories.filter { it.type == CategoryType.EXPENSE }.ifEmpty { categories }
        if (expenseCategories.isNotEmpty()) {
            val currency = CurrencyCatalog.byCode(currencyCode)
            var label by remember { mutableStateOf("") }
            var amountInput by remember { mutableStateOf("") }
            var catId by remember { mutableStateOf(expenseCategories.first().id) }
            AlertDialog(
                onDismissRequest = { showAddDialog = false },
                title = { Text(stringResource(R.string.preset_dialog_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it },
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            label = { Text(stringResource(R.string.preset_dialog_label)) },
                        )
                        OutlinedTextField(
                            value = amountInput,
                            onValueChange = { raw -> amountInput = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(15) },
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            label = { Text(stringResource(R.string.preset_dialog_amount, currency.code)) },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (currency.fractionDigits == 0) KeyboardType.Number else KeyboardType.Decimal,
                            ),
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(expenseCategories, key = { "pm_c_${it.id}" }) { cat ->
                                FilterChip(
                                    selected = catId == cat.id,
                                    onClick = { catId = cat.id },
                                    label = { Text(cat.localizedName(), maxLines = 1) },
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    val minor = MoneyFormatter.parseToMinorUnits(amountInput, currencyCode)
                    TextButton(
                        enabled = label.trim().isNotEmpty() && minor > 0L,
                        onClick = {
                            onCreatePreset(label.trim(), minor, catId)
                            showAddDialog = false
                        },
                    ) { Text(stringResource(R.string.preset_dialog_save)) }
                },
                dismissButton = {
                    TextButton(onClick = { showAddDialog = false }) { Text(stringResource(R.string.action_cancel)) }
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsManagerSheet(
    budgets: List<Budget>,
    categories: List<Category>,
    currencyCode: String,
    onAddClick: () -> Unit,
    onDeleteBudget: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val categoryById = remember(categories) { categories.associateBy { it.id } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(
            topStart = AppSpacing.BottomSheetTopCorner,
            topEnd = AppSpacing.BottomSheetTopCorner,
        ),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.settings_manage_budgets), style = MaterialTheme.typography.titleLarge)
                Button(onClick = onAddClick, shape = MaterialTheme.shapes.small) {
                    Text(stringResource(R.string.reports_budget_add))
                }
            }

            if (budgets.isEmpty()) {
                Text(
                    text = stringResource(R.string.reports_budget_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(budgets, key = { "mgr_b_${it.id}" }, contentType = { "mgr_budget" }) { budget ->
                        val title = budget.categoryId?.let { categoryById[it]?.localizedName() }
                            ?: stringResource(R.string.reports_budget_total_label)
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                MoneyText(
                                    amountMinorUnits = budget.amountLimit,
                                    currencyCode = currencyCode,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                IconButton(onClick = { onDeleteBudget(budget.id) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.dialog_delete),
                                        tint = AppTheme.extendedColors.expenseRed,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

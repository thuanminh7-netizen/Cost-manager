package com.app.expense.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.expense.R
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.MoneyFormatter
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.model.Wallet
import com.app.expense.ui.theme.AppSpacing
import com.app.expense.ui.theme.AppTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ChipDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/**
 * Under-3-second Quick-Add ModalBottomSheet (SPEC.md Section 6.2).
 * Supports 1-line smart input, Voice input, on-device Receipt Image OCR,
 * usage-sorted Category Grid, and the built-in Calculator Numpad.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddBottomSheet(
    editingTransactionId: Long?,
    initialType: TransactionType = TransactionType.EXPENSE,
    autoLaunchReceiptPicker: Boolean = false,
    onDismiss: () -> Unit,
    onSaved: (isEdit: Boolean) -> Unit,
    onDeleted: (Transaction) -> Unit,
    onVoiceUnavailable: () -> Unit,
    viewModel: QuickAddViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current

    var showWalletPicker by remember { mutableStateOf(false) }
    var showToWalletPicker by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showNoteDialog by remember { mutableStateOf(false) }

    val receiptPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.scanReceiptImage(uri)
        }
    }

    LaunchedEffect(editingTransactionId, initialType) {
        if (editingTransactionId != null) {
            viewModel.prepareForEdit(editingTransactionId)
        } else {
            viewModel.prepareForCreate(initialType)
        }
    }

    LaunchedEffect(autoLaunchReceiptPicker) {
        if (autoLaunchReceiptPicker && editingTransactionId == null) {
            receiptPhotoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is QuickAddEvent.Saved -> onSaved(event.isEdit)
                is QuickAddEvent.Deleted -> onDeleted(event.deletedTransaction)
            }
        }
    }

    val voicePrompt = stringResource(R.string.quick_add_voice_prompt)
    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = matches?.firstOrNull()?.trim()
            if (!spokenText.isNullOrEmpty()) {
                viewModel.onSmartInputChange(spokenText)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        shape = RoundedCornerShape(
            topStart = AppSpacing.BottomSheetTopCorner,
            topEnd = AppSpacing.BottomSheetTopCorner,
        ),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .navigationBarsPadding()
                .padding(horizontal = AppSpacing.ScreenHorizontal, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header row + optional delete button in Edit mode
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(
                        if (uiState.isEditMode) R.string.quick_add_edit_title else R.string.quick_add_title,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.isEditMode) {
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.deleteCurrentTransaction()
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.quick_add_delete),
                                tint = AppTheme.extendedColors.expenseRed,
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                        )
                    }
                }
            }

            // Top Segmented Toggle: Expense | Income | Transfer
            val typeOptions = listOf(
                TransactionType.EXPENSE to R.string.quick_add_type_expense,
                TransactionType.INCOME to R.string.quick_add_type_income,
                TransactionType.TRANSFER to R.string.quick_add_type_transfer,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                typeOptions.forEachIndexed { index, (type, labelRes) ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = typeOptions.size,
                        ),
                        selected = uiState.type == type,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.onTypeSelected(type)
                        },
                        label = {
                            Text(
                                text = stringResource(labelRes),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }

            // Smart 1-Line Input Bar + Receipt Image OCR Button + Voice Mic Button
            OutlinedTextField(
                value = uiState.smartInput,
                onValueChange = viewModel::onSmartInputChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                placeholder = {
                    Text(
                        text = stringResource(R.string.quick_add_smart_hint),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (uiState.smartInput.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.onSmartInputChange("") },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_clear),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                receiptPhotoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            enabled = !uiState.isScanningReceipt,
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DocumentScanner,
                                contentDescription = stringResource(R.string.quick_add_scan_receipt_cd),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(
                                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                                    )
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, voicePrompt)
                                }
                                try {
                                    voiceLauncher.launch(intent)
                                } catch (_: ActivityNotFoundException) {
                                    onVoiceUnavailable()
                                }
                            },
                            modifier = Modifier.size(38.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = stringResource(R.string.quick_add_voice_cd),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                },
            )

            // On-device Receipt OCR Progress / Result Banner
            AnimatedVisibility(visible = uiState.isScanningReceipt || uiState.receiptScanStatus != ReceiptScanStatus.NONE) {
                val extendedColors = AppTheme.extendedColors
                val (bgColor, textColor, statusText) = when {
                    uiState.isScanningReceipt -> Triple(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.onPrimaryContainer,
                        stringResource(R.string.quick_add_scanning_receipt),
                    )
                    uiState.receiptScanStatus == ReceiptScanStatus.SUCCESS -> Triple(
                        extendedColors.incomeContainer.copy(alpha = 0.55f),
                        extendedColors.incomeGreen,
                        stringResource(R.string.quick_add_receipt_parsed),
                    )
                    uiState.receiptScanStatus == ReceiptScanStatus.PARTIAL_NO_AMOUNT -> Triple(
                        extendedColors.warningContainer.copy(alpha = 0.55f),
                        extendedColors.warningAmber,
                        stringResource(R.string.quick_add_receipt_partial),
                    )
                    else -> Triple(
                        extendedColors.expenseContainer.copy(alpha = 0.55f),
                        extendedColors.expenseRed,
                        stringResource(R.string.quick_add_receipt_error),
                    )
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = bgColor,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (uiState.isScanningReceipt) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor,
                        )
                    }
                }
            }

            // Prominent Amount Display + x1.000 Hint Chip + Validation Error
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (uiState.expressionLabel.isNotEmpty()) {
                        Text(
                            text = uiState.expressionLabel,
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val amountColor = when (uiState.type) {
                        TransactionType.INCOME -> AppTheme.extendedColors.incomeGreen
                        TransactionType.EXPENSE -> AppTheme.extendedColors.expenseRed
                        TransactionType.TRANSFER -> MaterialTheme.colorScheme.primary
                    }
                    MoneyText(
                        amountMinorUnits = uiState.amountMinorUnits,
                        currencyCode = uiState.currencyCode,
                        style = MaterialTheme.typography.headlineMedium,
                        color = amountColor,
                    )
                }

                AnimatedVisibility(visible = uiState.suggestMultiply1000) {
                    val multipliedPreview = MoneyFormatter.format(
                        amountMinorUnits = uiState.amountMinorUnits * 1_000L,
                        currencyCode = uiState.currencyCode,
                    )
                    AssistChip(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.applyMultiply1000Hint()
                        },
                        shape = MaterialTheme.shapes.small,
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        label = {
                            Text(
                                text = stringResource(
                                    R.string.quick_add_multiply_1000_chip,
                                    multipliedPreview,
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        },
                    )
                }
            }

            if (uiState.validationError != null) {
                val errorRes = when (uiState.validationError) {
                    QuickAddValidationError.INVALID_AMOUNT -> R.string.quick_add_error_amount
                    QuickAddValidationError.MISSING_CATEGORY -> R.string.quick_add_error_category
                    QuickAddValidationError.INVALID_TRANSFER_WALLETS -> R.string.quick_add_error_transfer_wallet
                    null -> R.string.quick_add_error_amount
                }
                Text(
                    text = stringResource(errorRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = AppTheme.extendedColors.expenseRed,
                )
            }

            // Middle section: Category Grid (Expense/Income) OR Transfer Destination Selector
            Box(modifier = Modifier.weight(1f)) {
                if (uiState.type == TransactionType.TRANSFER) {
                    TransferWalletSection(
                        fromWallet = uiState.selectedWallet,
                        toWallet = uiState.selectedToWallet,
                        onSelectFrom = { showWalletPicker = true },
                        onSelectTo = { showToWalletPicker = true },
                    )
                } else {
                    CategorySelectionGrid(
                        categories = uiState.visibleCategories,
                        selectedCategoryId = uiState.selectedCategoryId,
                        onSelectCategory = { id ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.onCategorySelected(id)
                        },
                    )
                }
            }

            // Compact Controls Row: Wallet | Date | Note
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (uiState.type != TransactionType.TRANSFER) {
                    item(key = "ctrl_wallet", contentType = "control_chip") {
                        AssistChip(
                            onClick = { showWalletPicker = true },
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
                                        ?: stringResource(R.string.quick_add_select_wallet),
                                    maxLines = 1,
                                )
                            },
                        )
                    }
                }

                item(key = "ctrl_date", contentType = "control_chip") {
                    AssistChip(
                        onClick = { showDatePicker = true },
                        shape = MaterialTheme.shapes.small,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.CalendarToday,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = {
                            Text(
                                text = formatCompactDateLabel(uiState.timestampMillis),
                                maxLines = 1,
                            )
                        },
                    )
                }

                item(key = "ctrl_note", contentType = "control_chip") {
                    AssistChip(
                        onClick = { showNoteDialog = true },
                        shape = MaterialTheme.shapes.small,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.EditNote,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = {
                            Text(
                                text = uiState.note.ifBlank {
                                    stringResource(R.string.quick_add_note_placeholder)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }

            // Built-in Calculator Numpad
            CalculatorPad(
                showTripleZero = uiState.showTripleZero,
                hasPendingOperation = uiState.calculatorState.hasPendingOperation,
                saveButtonLabel = stringResource(
                    if (uiState.isEditMode) R.string.quick_add_update else R.string.quick_add_save,
                ),
                isSaveEnabled = !uiState.isSaving,
                onDigitClick = viewModel::onCalcDigit,
                onOperatorClick = viewModel::onCalcOperator,
                onBackspaceClick = viewModel::onCalcBackspace,
                onClearClick = viewModel::onCalcClear,
                onEqualsClick = viewModel::onCalcEquals,
                onSaveClick = viewModel::save,
            )
        }
    }

    if (showWalletPicker) {
        WalletPickerDialog(
            title = stringResource(
                if (uiState.type == TransactionType.TRANSFER) R.string.quick_add_from_wallet
                else R.string.quick_add_select_wallet,
            ),
            wallets = uiState.wallets,
            selectedWalletId = uiState.selectedWalletId,
            onSelect = { id ->
                viewModel.onWalletSelected(id)
                showWalletPicker = false
            },
            onDismiss = { showWalletPicker = false },
        )
    }

    if (showToWalletPicker) {
        WalletPickerDialog(
            title = stringResource(R.string.quick_add_to_wallet),
            wallets = uiState.wallets.filter { it.id != uiState.selectedWalletId },
            selectedWalletId = uiState.selectedToWalletId,
            onSelect = { id ->
                viewModel.onToWalletSelected(id)
                showToWalletPicker = false
            },
            onDismiss = { showToWalletPicker = false },
        )
    }

    if (showDatePicker) {
        val initialLocalDate = Instant.ofEpochMilli(uiState.timestampMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        val initialUtcMillis = initialLocalDate
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            val pickedDate = Instant.ofEpochMilli(utcMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            val currentTime = Instant.ofEpochMilli(uiState.timestampMillis)
                                .atZone(ZoneId.systemDefault())
                                .toLocalTime()
                            val combinedMillis = pickedDate
                                .atTime(currentTime)
                                .atZone(ZoneId.systemDefault())
                                .toInstant()
                                .toEpochMilli()
                            viewModel.onDateSelected(combinedMillis)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showNoteDialog) {
        var draftNote by remember(uiState.note) { mutableStateOf(uiState.note) }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text(stringResource(R.string.quick_add_note_placeholder)) },
            text = {
                OutlinedTextField(
                    value = draftNote,
                    onValueChange = { draftNote = it },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    placeholder = { Text(stringResource(R.string.quick_add_note_placeholder)) },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.onNoteChange(draftNote)
                        showNoteDialog = false
                    },
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNoteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun CategorySelectionGrid(
    categories: List<Category>,
    selectedCategoryId: Long?,
    onSelectCategory: (Long) -> Unit,
) {
    LazyHorizontalGrid(
        rows = GridCells.Fixed(2),
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 2.dp),
    ) {
        items(
            items = categories,
            key = { it.id },
            contentType = { "category_tile" },
        ) { category ->
            val isSelected = category.id == selectedCategoryId
            val accent = AppIconMapper.parseHexColor(category.colorHex)

            Column(
                modifier = Modifier
                    .width(74.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(
                        if (isSelected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                    )
                    .border(
                        width = if (isSelected) 1.5.dp else 0.5.dp,
                        color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant,
                        shape = MaterialTheme.shapes.small,
                    )
                    .clickable { onSelectCategory(category.id) }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) accent else accent.copy(alpha = 0.14f),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIconMapper.iconFor(category.iconName),
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else accent,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = category.localizedName(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSelected) accent else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TransferWalletSection(
    fromWallet: Wallet?,
    toWallet: Wallet?,
    onSelectFrom: () -> Unit,
    onSelectTo: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TransferWalletCard(
            label = stringResource(R.string.quick_add_from_wallet),
            wallet = fromWallet,
            onClick = onSelectFrom,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.Rounded.SwapHoriz,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp),
        )
        TransferWalletCard(
            label = stringResource(R.string.quick_add_to_wallet),
            wallet = toWallet,
            onClick = onSelectTo,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TransferWalletCard(
    label: String,
    wallet: Wallet?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = wallet?.name ?: stringResource(R.string.quick_add_select_wallet),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun WalletPickerDialog(
    title: String,
    wallets: List<Wallet>,
    selectedWalletId: Long?,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                wallets.forEach { wallet ->
                    val isSelected = wallet.id == selectedWalletId
                    val accent = AppIconMapper.parseHexColor(wallet.colorHex)
                    Surface(
                        onClick = { onSelect(wallet.id) },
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = AppIconMapper.iconFor(wallet.iconName),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = wallet.name,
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
private fun formatCompactDateLabel(timestampMillis: Long): String {
    val date = Instant.ofEpochMilli(timestampMillis).atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    return when (date) {
        today -> stringResource(R.string.quick_add_today)
        today.minusDays(1) -> stringResource(R.string.quick_add_yesterday)
        else -> date.format(ChipDateFormatter)
    }
}

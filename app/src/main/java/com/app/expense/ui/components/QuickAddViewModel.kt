package com.app.expense.ui.components

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.expense.data.ocr.ReceiptOcrExtractor
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.KeywordLearning
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.model.Wallet
import com.app.expense.domain.parser.CalcOperator
import com.app.expense.domain.parser.CalculatorEngine
import com.app.expense.domain.parser.CalculatorState
import com.app.expense.domain.parser.QuickAddParser
import com.app.expense.domain.parser.ReceiptTextParser
import com.app.expense.domain.repository.CategoryRepository
import com.app.expense.domain.repository.KeywordLearningRepository
import com.app.expense.domain.repository.TransactionRepository
import com.app.expense.domain.repository.UserPreferencesRepository
import com.app.expense.domain.repository.WalletRepository
import com.app.expense.domain.usecase.DeleteTransactionUseCase
import com.app.expense.domain.usecase.SaveTransactionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class QuickAddValidationError {
    INVALID_AMOUNT,
    MISSING_CATEGORY,
    INVALID_TRANSFER_WALLETS,
}

enum class ReceiptScanStatus {
    NONE,
    SUCCESS,
    PARTIAL_NO_AMOUNT,
    ERROR,
}

@Immutable
data class QuickAddUiState(
    val editingTransactionId: Long? = null,
    val originalCreatedAt: Long = 0L,
    val type: TransactionType = TransactionType.EXPENSE,
    val smartInput: String = "",
    val note: String = "",
    val currencyCode: String = CurrencyCatalog.VND.code,
    val calculatorState: CalculatorState = CalculatorState(),
    val amountMinorUnits: Long = 0L,
    val expressionLabel: String = "",
    val suggestMultiply1000: Boolean = false,
    val wallets: List<Wallet> = emptyList(),
    val selectedWalletId: Long? = null,
    val selectedToWalletId: Long? = null,
    val expenseCategories: List<Category> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
    val selectedCategoryId: Long? = null,
    val parserSuggestedCategoryId: Long? = null,
    val userManuallySelectedCategory: Boolean = false,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isScanningReceipt: Boolean = false,
    val receiptScanStatus: ReceiptScanStatus = ReceiptScanStatus.NONE,
    val isSaving: Boolean = false,
    val validationError: QuickAddValidationError? = null,
) {
    val isEditMode: Boolean get() = editingTransactionId != null

    val visibleCategories: List<Category>
        get() = when (type) {
            TransactionType.EXPENSE -> expenseCategories
            TransactionType.INCOME -> incomeCategories
            TransactionType.TRANSFER -> emptyList()
        }

    val selectedWallet: Wallet?
        get() = wallets.firstOrNull { it.id == selectedWalletId }

    val selectedToWallet: Wallet?
        get() = wallets.firstOrNull { it.id == selectedToWalletId }

    val showTripleZero: Boolean
        get() = CurrencyCatalog.byCode(currencyCode).fractionDigits == 0
}

sealed interface QuickAddEvent {
    data class Saved(val isEdit: Boolean) : QuickAddEvent
    data class Deleted(val deletedTransaction: Transaction) : QuickAddEvent
}

@HiltViewModel
class QuickAddViewModel @Inject constructor(
    private val quickAddParser: QuickAddParser,
    private val receiptOcrExtractor: ReceiptOcrExtractor,
    private val receiptTextParser: ReceiptTextParser,
    private val saveTransactionUseCase: SaveTransactionUseCase,
    private val deleteTransactionUseCase: DeleteTransactionUseCase,
    private val walletRepository: WalletRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val keywordLearningRepository: KeywordLearningRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuickAddUiState())
    val uiState: StateFlow<QuickAddUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<QuickAddEvent>(extraBufferCapacity = 2)
    val events: SharedFlow<QuickAddEvent> = _events.asSharedFlow()

    private var learnedKeywordsCache: List<KeywordLearning> = emptyList()
    private var lastPreferredWalletId: Long? = null

    init {
        viewModelScope.launch {
            combine(
                walletRepository.observeActiveWalletsWithBalance(),
                categoryRepository.observeActiveCategoriesByUsage(CategoryType.EXPENSE),
                categoryRepository.observeActiveCategoriesByUsage(CategoryType.INCOME),
                userPreferencesRepository.userPreferences,
                keywordLearningRepository.observeAllLearnedKeywords(),
            ) { walletsWithBalance, expenseCats, incomeCats, prefs, learned ->
                learnedKeywordsCache = learned
                lastPreferredWalletId = prefs.lastSelectedWalletId
                val wallets = walletsWithBalance.map { it.wallet }

                _uiState.update { state ->
                    val defaultWalletId = state.selectedWalletId
                        ?: prefs.lastSelectedWalletId?.takeIf { id -> wallets.any { it.id == id } }
                        ?: wallets.firstOrNull()?.id

                    val defaultToWalletId = state.selectedToWalletId
                        ?.takeIf { id -> id != defaultWalletId && wallets.any { it.id == id } }
                        ?: wallets.firstOrNull { it.id != defaultWalletId }?.id

                    val activeCats = when (state.type) {
                        TransactionType.EXPENSE -> expenseCats
                        TransactionType.INCOME -> incomeCats
                        TransactionType.TRANSFER -> emptyList()
                    }
                    val resolvedCategoryId = state.selectedCategoryId
                        ?.takeIf { id -> activeCats.any { it.id == id } }
                        ?: activeCats.firstOrNull()?.id

                    state.copy(
                        currencyCode = prefs.currencyCode,
                        wallets = wallets,
                        selectedWalletId = defaultWalletId,
                        selectedToWalletId = defaultToWalletId,
                        expenseCategories = expenseCats,
                        incomeCategories = incomeCats,
                        selectedCategoryId = resolvedCategoryId,
                    )
                }
            }.collect {}
        }
    }

    fun prepareForCreate(initialType: TransactionType = TransactionType.EXPENSE) {
        _uiState.update { state ->
            val preferredWalletId = lastPreferredWalletId
                ?.takeIf { id -> state.wallets.any { it.id == id } }
                ?: state.wallets.firstOrNull()?.id
            val toWalletId = state.wallets.firstOrNull { it.id != preferredWalletId }?.id
            val initialCategoryId = when (initialType) {
                TransactionType.EXPENSE -> state.expenseCategories.firstOrNull()?.id
                TransactionType.INCOME -> state.incomeCategories.firstOrNull()?.id
                TransactionType.TRANSFER -> null
            }

            state.copy(
                editingTransactionId = null,
                originalCreatedAt = 0L,
                type = initialType,
                smartInput = "",
                note = "",
                calculatorState = CalculatorEngine.clear(),
                amountMinorUnits = 0L,
                expressionLabel = "",
                suggestMultiply1000 = false,
                selectedWalletId = preferredWalletId,
                selectedToWalletId = toWalletId,
                selectedCategoryId = initialCategoryId,
                parserSuggestedCategoryId = null,
                userManuallySelectedCategory = false,
                timestampMillis = System.currentTimeMillis(),
                isScanningReceipt = false,
                receiptScanStatus = ReceiptScanStatus.NONE,
                validationError = null,
            )
        }
    }

    fun prepareForEdit(transactionId: Long) {
        viewModelScope.launch {
            val tx = transactionRepository.getTransactionById(transactionId) ?: return@launch
            _uiState.update { state ->
                val calcState = CalculatorEngine.fromMinorUnits(tx.amount, state.currencyCode)
                state.copy(
                    editingTransactionId = tx.id,
                    originalCreatedAt = tx.createdAt,
                    type = tx.type,
                    smartInput = "",
                    note = tx.note,
                    calculatorState = calcState,
                    amountMinorUnits = tx.amount,
                    expressionLabel = "",
                    suggestMultiply1000 = false,
                    selectedWalletId = tx.walletId,
                    selectedToWalletId = tx.toWalletId
                        ?: state.wallets.firstOrNull { it.id != tx.walletId }?.id,
                    selectedCategoryId = tx.categoryId,
                    parserSuggestedCategoryId = tx.categoryId,
                    userManuallySelectedCategory = true,
                    timestampMillis = tx.timestamp,
                    isScanningReceipt = false,
                    receiptScanStatus = ReceiptScanStatus.NONE,
                    validationError = null,
                )
            }
        }
    }

    fun scanReceiptImage(imageUri: Uri) {
        if (_uiState.value.isScanningReceipt) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isScanningReceipt = true,
                    receiptScanStatus = ReceiptScanStatus.NONE,
                    validationError = null,
                )
            }
            try {
                val rawText = receiptOcrExtractor.extractText(imageUri)
                val state = _uiState.value
                val allCategories = state.expenseCategories + state.incomeCategories
                val parsed = receiptTextParser.parse(
                    rawText = rawText,
                    currencyCode = state.currencyCode,
                    categories = allCategories,
                    learnedKeywords = learnedKeywordsCache,
                )

                _uiState.update { current ->
                    val nextCalc = if (parsed.amount != null && parsed.amount > 0L) {
                        CalculatorEngine.fromMinorUnits(parsed.amount, current.currencyCode)
                    } else {
                        current.calculatorState
                    }
                    val nextAmount = CalculatorEngine.previewAmount(nextCalc, current.currencyCode)
                    val defaultCat = when (parsed.type) {
                        TransactionType.EXPENSE -> current.expenseCategories.firstOrNull()?.id
                        TransactionType.INCOME -> current.incomeCategories.firstOrNull()?.id
                        TransactionType.TRANSFER -> null
                    }
                    val nextNote = parsed.note.ifBlank { current.note }

                    current.copy(
                        type = parsed.type,
                        smartInput = nextNote,
                        note = nextNote,
                        calculatorState = nextCalc,
                        amountMinorUnits = nextAmount,
                        expressionLabel = "",
                        suggestMultiply1000 = false,
                        parserSuggestedCategoryId = parsed.suggestedCategoryId,
                        selectedCategoryId = parsed.suggestedCategoryId ?: current.selectedCategoryId ?: defaultCat,
                        userManuallySelectedCategory = false,
                        timestampMillis = parsed.detectedDateMillis ?: current.timestampMillis,
                        isScanningReceipt = false,
                        receiptScanStatus = if (parsed.amount != null && parsed.amount > 0L) {
                            ReceiptScanStatus.SUCCESS
                        } else {
                            ReceiptScanStatus.PARTIAL_NO_AMOUNT
                        },
                        validationError = null,
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isScanningReceipt = false,
                        receiptScanStatus = ReceiptScanStatus.ERROR,
                    )
                }
            }
        }
    }

    fun onTypeSelected(type: TransactionType) {
        _uiState.update { state ->
            val nextCategory = when (type) {
                TransactionType.EXPENSE -> state.expenseCategories.firstOrNull()?.id
                TransactionType.INCOME -> state.incomeCategories.firstOrNull()?.id
                TransactionType.TRANSFER -> null
            }
            val nextToWallet = if (type == TransactionType.TRANSFER) {
                state.selectedToWalletId?.takeIf { it != state.selectedWalletId }
                    ?: state.wallets.firstOrNull { it.id != state.selectedWalletId }?.id
            } else {
                state.selectedToWalletId
            }
            state.copy(
                type = type,
                selectedCategoryId = nextCategory,
                selectedToWalletId = nextToWallet,
                validationError = null,
            )
        }
    }

    fun onSmartInputChange(rawText: String) {
        _uiState.update { state ->
            val allCategories = state.expenseCategories + state.incomeCategories
            val forcedType = if (state.type == TransactionType.TRANSFER) TransactionType.TRANSFER else null
            val parsed = quickAddParser.parse(
                input = rawText,
                currencyCode = state.currencyCode,
                categories = allCategories,
                learnedKeywords = learnedKeywordsCache,
                forcedType = forcedType,
            )

            val resolvedType = if (state.type == TransactionType.TRANSFER) {
                TransactionType.TRANSFER
            } else {
                parsed.type
            }

            val nextCalc = if (parsed.amount != null) {
                CalculatorEngine.fromMinorUnits(parsed.amount, state.currencyCode)
            } else if (rawText.isBlank()) {
                CalculatorEngine.clear()
            } else {
                state.calculatorState
            }

            val nextAmount = CalculatorEngine.previewAmount(nextCalc, state.currencyCode)

            val defaultCategoryForType = when (resolvedType) {
                TransactionType.EXPENSE -> state.expenseCategories.firstOrNull()?.id
                TransactionType.INCOME -> state.incomeCategories.firstOrNull()?.id
                TransactionType.TRANSFER -> null
            }

            val nextSelectedCategory = when {
                resolvedType == TransactionType.TRANSFER -> null
                parsed.suggestedCategoryId != null && !state.userManuallySelectedCategory -> parsed.suggestedCategoryId
                resolvedType != state.type -> parsed.suggestedCategoryId ?: defaultCategoryForType
                else -> state.selectedCategoryId ?: defaultCategoryForType
            }

            state.copy(
                smartInput = rawText,
                note = parsed.cleanNote,
                type = resolvedType,
                calculatorState = nextCalc,
                amountMinorUnits = nextAmount,
                expressionLabel = CalculatorEngine.expressionLabel(nextCalc, state.currencyCode),
                suggestMultiply1000 = parsed.suggestMultiply1000,
                parserSuggestedCategoryId = parsed.suggestedCategoryId,
                selectedCategoryId = nextSelectedCategory,
                validationError = null,
            )
        }
    }

    fun applyMultiply1000Hint() {
        _uiState.update { state ->
            val nextCalc = CalculatorEngine.multiplyBy1000(state.calculatorState, state.currencyCode)
            val nextAmount = CalculatorEngine.previewAmount(nextCalc, state.currencyCode)
            state.copy(
                calculatorState = nextCalc,
                amountMinorUnits = nextAmount,
                expressionLabel = CalculatorEngine.expressionLabel(nextCalc, state.currencyCode),
                suggestMultiply1000 = false,
                validationError = null,
            )
        }
    }

    fun onNoteChange(note: String) {
        _uiState.update { it.copy(note = note) }
    }

    fun onCategorySelected(categoryId: Long) {
        _uiState.update {
            it.copy(
                selectedCategoryId = categoryId,
                userManuallySelectedCategory = true,
                validationError = null,
            )
        }
    }

    fun onWalletSelected(walletId: Long) {
        _uiState.update { state ->
            val adjustedToWallet = if (state.selectedToWalletId == walletId) {
                state.wallets.firstOrNull { it.id != walletId }?.id
            } else {
                state.selectedToWalletId
            }
            state.copy(
                selectedWalletId = walletId,
                selectedToWalletId = adjustedToWallet,
                validationError = null,
            )
        }
    }

    fun onToWalletSelected(walletId: Long) {
        _uiState.update { it.copy(selectedToWalletId = walletId, validationError = null) }
    }

    fun onDateSelected(timestampMillis: Long) {
        _uiState.update { it.copy(timestampMillis = timestampMillis) }
    }

    fun onCalcDigit(digit: String) {
        _uiState.update { state ->
            val nextCalc = CalculatorEngine.appendDigit(state.calculatorState, digit, state.currencyCode)
            syncCalculator(state, nextCalc)
        }
    }

    fun onCalcOperator(operator: CalcOperator) {
        _uiState.update { state ->
            val nextCalc = CalculatorEngine.applyOperator(state.calculatorState, operator, state.currencyCode)
            syncCalculator(state, nextCalc)
        }
    }

    fun onCalcBackspace() {
        _uiState.update { state ->
            val nextCalc = CalculatorEngine.backspace(state.calculatorState, state.currencyCode)
            syncCalculator(state, nextCalc)
        }
    }

    fun onCalcClear() {
        _uiState.update { state ->
            syncCalculator(state, CalculatorEngine.clear())
        }
    }

    fun onCalcEquals() {
        _uiState.update { state ->
            val nextCalc = CalculatorEngine.evaluate(state.calculatorState, state.currencyCode)
            syncCalculator(state, nextCalc)
        }
    }

    private fun syncCalculator(state: QuickAddUiState, nextCalc: CalculatorState): QuickAddUiState {
        val nextAmount = CalculatorEngine.previewAmount(nextCalc, state.currencyCode)
        return state.copy(
            calculatorState = nextCalc,
            amountMinorUnits = nextAmount,
            expressionLabel = CalculatorEngine.expressionLabel(nextCalc, state.currencyCode),
            suggestMultiply1000 = false,
            validationError = null,
        )
    }

    fun save() {
        val state = _uiState.value
        if (state.isSaving) return

        val finalAmount = CalculatorEngine.previewAmount(state.calculatorState, state.currencyCode)
        if (finalAmount <= 0L) {
            _uiState.update { it.copy(validationError = QuickAddValidationError.INVALID_AMOUNT) }
            return
        }

        val walletId = state.selectedWalletId ?: state.wallets.firstOrNull()?.id ?: return

        if (state.type == TransactionType.TRANSFER) {
            val toId = state.selectedToWalletId
            if (toId == null || toId == walletId) {
                _uiState.update {
                    it.copy(validationError = QuickAddValidationError.INVALID_TRANSFER_WALLETS)
                }
                return
            }
        } else if (state.selectedCategoryId == null) {
            _uiState.update { it.copy(validationError = QuickAddValidationError.MISSING_CATEGORY) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, validationError = null) }
            try {
                val tx = Transaction(
                    id = state.editingTransactionId ?: 0L,
                    type = state.type,
                    amount = finalAmount,
                    walletId = walletId,
                    toWalletId = if (state.type == TransactionType.TRANSFER) state.selectedToWalletId else null,
                    categoryId = if (state.type == TransactionType.TRANSFER) null else state.selectedCategoryId,
                    note = state.note.trim(),
                    timestamp = state.timestampMillis,
                    createdAt = state.originalCreatedAt,
                )
                saveTransactionUseCase(
                    transaction = tx,
                    suggestedCategoryId = state.parserSuggestedCategoryId,
                    learnFromSelection = true,
                )
                _events.emit(QuickAddEvent.Saved(isEdit = state.isEditMode))
            } finally {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    fun deleteCurrentTransaction() {
        val editId = _uiState.value.editingTransactionId ?: return
        viewModelScope.launch {
            val existing = transactionRepository.getTransactionById(editId) ?: return@launch
            deleteTransactionUseCase.delete(editId)
            _events.emit(QuickAddEvent.Deleted(existing))
        }
    }
}

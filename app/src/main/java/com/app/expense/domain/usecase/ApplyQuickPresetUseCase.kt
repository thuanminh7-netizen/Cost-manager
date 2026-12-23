package com.app.expense.domain.usecase

import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.QuickPreset
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.repository.TransactionRepository
import com.app.expense.domain.repository.UserPreferencesRepository
import javax.inject.Inject

/**
 * Executes a 1-tap Quick Preset immediately into Room DB and returns the saved [Transaction]
 * so the UI can support a 4-second Undo snackbar.
 */
class ApplyQuickPresetUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) {
    suspend operator fun invoke(preset: QuickPreset): Transaction {
        val now = System.currentTimeMillis()
        val transaction = Transaction(
            type = when (preset.type) {
                CategoryType.EXPENSE -> TransactionType.EXPENSE
                CategoryType.INCOME -> TransactionType.INCOME
            },
            amount = preset.amount,
            walletId = preset.walletId,
            categoryId = preset.categoryId,
            note = preset.label,
            timestamp = now,
            createdAt = now,
            updatedAt = now,
        )
        val insertedId = transactionRepository.insertTransaction(transaction)
        userPreferencesRepository.setLastSelectedWalletId(preset.walletId)
        return transaction.copy(id = insertedId)
    }
}

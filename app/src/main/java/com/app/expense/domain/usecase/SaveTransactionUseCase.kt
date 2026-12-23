package com.app.expense.domain.usecase

import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.parser.TextNormalizer
import com.app.expense.domain.repository.KeywordLearningRepository
import com.app.expense.domain.repository.TransactionRepository
import com.app.expense.domain.repository.UserPreferencesRepository
import javax.inject.Inject

/**
 * Persists a new or edited transaction, updates last selected wallet, and runs the offline
 * `keyword_learning` feedback loop when the user overrides or teaches a category for a note.
 */
class SaveTransactionUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val keywordLearningRepository: KeywordLearningRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) {
    suspend operator fun invoke(
        transaction: Transaction,
        suggestedCategoryId: Long? = null,
        learnFromSelection: Boolean = true,
    ): Long {
        require(transaction.amount > 0L) { "Transaction amount must be positive" }
        if (transaction.type == TransactionType.TRANSFER) {
            require(transaction.toWalletId != null && transaction.toWalletId != transaction.walletId) {
                "Transfer requires a distinct destination wallet"
            }
        }

        val now = System.currentTimeMillis()
        val normalizedTransaction = transaction.copy(
            categoryId = if (transaction.type == TransactionType.TRANSFER) null else transaction.categoryId,
            toWalletId = if (transaction.type == TransactionType.TRANSFER) transaction.toWalletId else null,
            note = transaction.note.trim(),
            createdAt = if (transaction.id == 0L) now else transaction.createdAt,
            updatedAt = now,
        )

        val savedId = if (normalizedTransaction.id == 0L) {
            transactionRepository.insertTransaction(normalizedTransaction)
        } else {
            transactionRepository.updateTransaction(normalizedTransaction)
            normalizedTransaction.id
        }

        userPreferencesRepository.setLastSelectedWalletId(normalizedTransaction.walletId)

        // Keyword learning mechanism (SPEC.md Section 5.1)
        val chosenCategoryId = normalizedTransaction.categoryId
        if (
            learnFromSelection &&
            normalizedTransaction.type != TransactionType.TRANSFER &&
            chosenCategoryId != null &&
            normalizedTransaction.note.isNotBlank() &&
            chosenCategoryId != suggestedCategoryId
        ) {
            val keywords = TextNormalizer.extractLearningKeywords(normalizedTransaction.note)
            for (keyword in keywords) {
                keywordLearningRepository.recordKeywordSelection(
                    keyword = keyword,
                    categoryId = chosenCategoryId,
                    timestampMillis = now,
                )
            }
        }

        return savedId
    }
}

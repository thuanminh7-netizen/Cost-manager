package com.app.expense.domain.usecase

import com.app.expense.domain.model.Transaction
import com.app.expense.domain.repository.TransactionRepository
import javax.inject.Inject

class DeleteTransactionUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
) {
    suspend fun delete(transactionId: Long) {
        transactionRepository.deleteTransaction(transactionId)
    }

    suspend fun restore(transaction: Transaction): Long {
        return transactionRepository.insertTransaction(transaction)
    }
}

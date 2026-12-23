package com.app.expense.domain.repository

import com.app.expense.domain.model.PeriodSummary
import com.app.expense.domain.model.Transaction
import kotlinx.coroutines.flow.Flow

interface TransactionRepository {
    fun observeRecentTransactions(limit: Int = 5): Flow<List<Transaction>>
    fun observeTransactionsInRange(startMillis: Long, endMillis: Long): Flow<List<Transaction>>
    fun observePeriodSummary(startMillis: Long, endMillis: Long): Flow<PeriodSummary>
    fun observeTransactionCount(): Flow<Int>
    suspend fun getTransactionById(id: Long): Transaction?
    suspend fun insertTransaction(transaction: Transaction): Long
    suspend fun updateTransaction(transaction: Transaction)
    suspend fun deleteTransaction(transactionId: Long)
}

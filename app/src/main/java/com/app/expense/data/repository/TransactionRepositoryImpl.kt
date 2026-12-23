package com.app.expense.data.repository

import com.app.expense.data.local.dao.TransactionDao
import com.app.expense.data.local.entity.toDomain
import com.app.expense.data.local.entity.toEntity
import com.app.expense.domain.model.PeriodSummary
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val transactionDao: TransactionDao,
) : TransactionRepository {

    override fun observeRecentTransactions(limit: Int): Flow<List<Transaction>> =
        transactionDao.observeRecent(limit).map { list -> list.map { it.toDomain() } }

    override fun observeTransactionsInRange(startMillis: Long, endMillis: Long): Flow<List<Transaction>> =
        transactionDao.observeInRange(startMillis, endMillis).map { list -> list.map { it.toDomain() } }

    override fun observePeriodSummary(startMillis: Long, endMillis: Long): Flow<PeriodSummary> =
        transactionDao.observePeriodSummary(startMillis, endMillis).map { tuple ->
            PeriodSummary(
                totalIncome = tuple.totalIncome,
                totalExpense = tuple.totalExpense,
            )
        }

    override fun observeTransactionCount(): Flow<Int> =
        transactionDao.observeCount()

    override suspend fun getTransactionById(id: Long): Transaction? =
        transactionDao.getById(id)?.toDomain()

    override suspend fun insertTransaction(transaction: Transaction): Long =
        transactionDao.insert(transaction.toEntity())

    override suspend fun updateTransaction(transaction: Transaction) {
        transactionDao.update(transaction.toEntity())
    }

    override suspend fun deleteTransaction(transactionId: Long) {
        transactionDao.deleteById(transactionId)
    }
}

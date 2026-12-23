package com.app.expense.data.repository

import com.app.expense.data.local.dao.WalletDao
import com.app.expense.data.local.entity.toDomain
import com.app.expense.data.local.entity.toEntity
import com.app.expense.domain.model.Wallet
import com.app.expense.domain.model.WalletWithBalance
import com.app.expense.domain.repository.WalletRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WalletRepositoryImpl @Inject constructor(
    private val walletDao: WalletDao,
) : WalletRepository {

    override fun observeActiveWalletsWithBalance(): Flow<List<WalletWithBalance>> =
        walletDao.observeActiveWalletsWithBalance().map { list ->
            list.map { tuple ->
                WalletWithBalance(
                    wallet = tuple.wallet.toDomain(),
                    currentBalance = tuple.currentBalance,
                )
            }
        }

    override fun observeAllWallets(): Flow<List<Wallet>> =
        walletDao.observeAllWallets().map { list -> list.map { it.toDomain() } }

    override suspend fun getWalletById(id: Long): Wallet? =
        walletDao.getById(id)?.toDomain()

    override suspend fun getActiveWalletCount(): Int =
        walletDao.getActiveCount()

    override suspend fun insertWallet(wallet: Wallet): Long =
        walletDao.insert(wallet.toEntity())

    override suspend fun insertWallets(wallets: List<Wallet>): List<Long> =
        walletDao.insertAll(wallets.map { it.toEntity() })

    override suspend fun updateWallet(wallet: Wallet) {
        walletDao.update(wallet.toEntity())
    }

    override suspend fun archiveWallet(walletId: Long) {
        walletDao.archive(walletId)
    }
}

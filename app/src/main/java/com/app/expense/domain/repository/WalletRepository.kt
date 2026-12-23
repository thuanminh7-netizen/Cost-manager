package com.app.expense.domain.repository

import com.app.expense.domain.model.Wallet
import com.app.expense.domain.model.WalletWithBalance
import kotlinx.coroutines.flow.Flow

interface WalletRepository {
    fun observeActiveWalletsWithBalance(): Flow<List<WalletWithBalance>>
    fun observeAllWallets(): Flow<List<Wallet>>
    suspend fun getWalletById(id: Long): Wallet?
    suspend fun getActiveWalletCount(): Int
    suspend fun insertWallet(wallet: Wallet): Long
    suspend fun insertWallets(wallets: List<Wallet>): List<Long>
    suspend fun updateWallet(wallet: Wallet)
    suspend fun archiveWallet(walletId: Long)
}

package com.app.expense.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.app.expense.data.local.entity.WalletEntity
import kotlinx.coroutines.flow.Flow

data class WalletWithBalanceTuple(
    @Embedded val wallet: WalletEntity,
    @ColumnInfo(name = "current_balance") val currentBalance: Long,
)

@Dao
interface WalletDao {

    @Query(
        """
        SELECT
            w.*,
            w.initial_balance
                + COALESCE((SELECT SUM(t.amount) FROM transactions t WHERE t.wallet_id = w.id AND t.type = 'INCOME'), 0)
                - COALESCE((SELECT SUM(t.amount) FROM transactions t WHERE t.wallet_id = w.id AND t.type = 'EXPENSE'), 0)
                + COALESCE((SELECT SUM(t.amount) FROM transactions t WHERE t.to_wallet_id = w.id AND t.type = 'TRANSFER'), 0)
                - COALESCE((SELECT SUM(t.amount) FROM transactions t WHERE t.wallet_id = w.id AND t.type = 'TRANSFER'), 0)
                AS current_balance
        FROM wallets w
        WHERE w.is_archived = 0
        ORDER BY w.sort_order ASC, w.id ASC
        """,
    )
    fun observeActiveWalletsWithBalance(): Flow<List<WalletWithBalanceTuple>>

    @Query("SELECT * FROM wallets ORDER BY sort_order ASC, id ASC")
    fun observeAllWallets(): Flow<List<WalletEntity>>

    @Query("SELECT * FROM wallets WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WalletEntity?

    @Query("SELECT COUNT(*) FROM wallets WHERE is_archived = 0")
    suspend fun getActiveCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(wallet: WalletEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(wallets: List<WalletEntity>): List<Long>

    @Update
    suspend fun update(wallet: WalletEntity)

    @Query("UPDATE wallets SET is_archived = 1 WHERE id = :walletId")
    suspend fun archive(walletId: Long)
}

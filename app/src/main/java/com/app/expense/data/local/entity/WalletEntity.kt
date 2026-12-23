package com.app.expense.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.app.expense.domain.model.Wallet
import com.app.expense.domain.model.WalletType

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "type")
    val type: WalletType,
    @ColumnInfo(name = "initial_balance")
    val initialBalance: Long,
    @ColumnInfo(name = "currency_code")
    val currencyCode: String,
    @ColumnInfo(name = "icon_name")
    val iconName: String,
    @ColumnInfo(name = "color_hex")
    val colorHex: String,
    @ColumnInfo(name = "include_in_total")
    val includeInTotal: Boolean,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    @ColumnInfo(name = "is_archived")
    val isArchived: Boolean,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

fun WalletEntity.toDomain(): Wallet = Wallet(
    id = id,
    name = name,
    type = type,
    initialBalance = initialBalance,
    currencyCode = currencyCode,
    iconName = iconName,
    colorHex = colorHex,
    includeInTotal = includeInTotal,
    sortOrder = sortOrder,
    isArchived = isArchived,
    createdAt = createdAt,
)

fun Wallet.toEntity(): WalletEntity = WalletEntity(
    id = id,
    name = name,
    type = type,
    initialBalance = initialBalance,
    currencyCode = currencyCode,
    iconName = iconName,
    colorHex = colorHex,
    includeInTotal = includeInTotal,
    sortOrder = sortOrder,
    isArchived = isArchived,
    createdAt = createdAt,
)

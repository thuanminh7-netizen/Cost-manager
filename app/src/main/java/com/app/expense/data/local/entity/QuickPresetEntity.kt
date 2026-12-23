package com.app.expense.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.QuickPreset

@Entity(
    tableName = "quick_presets",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["wallet_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["wallet_id"]),
        Index(value = ["category_id"]),
    ],
)
data class QuickPresetEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "label")
    val label: String,
    @ColumnInfo(name = "type")
    val type: CategoryType,
    @ColumnInfo(name = "amount")
    val amount: Long,
    @ColumnInfo(name = "wallet_id")
    val walletId: Long,
    @ColumnInfo(name = "category_id")
    val categoryId: Long,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
)

fun QuickPresetEntity.toDomain(): QuickPreset = QuickPreset(
    id = id,
    label = label,
    type = type,
    amount = amount,
    walletId = walletId,
    categoryId = categoryId,
    sortOrder = sortOrder,
)

fun QuickPreset.toEntity(): QuickPresetEntity = QuickPresetEntity(
    id = id,
    label = label,
    type = type,
    amount = amount,
    walletId = walletId,
    categoryId = categoryId,
    sortOrder = sortOrder,
)

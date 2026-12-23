package com.app.expense.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.app.expense.domain.model.Budget

@Entity(
    tableName = "budgets",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["category_id"]),
        Index(value = ["period_key"]),
        Index(value = ["period_key", "category_id"], unique = true),
    ],
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "category_id")
    val categoryId: Long?,
    @ColumnInfo(name = "amount_limit")
    val amountLimit: Long,
    @ColumnInfo(name = "period_key")
    val periodKey: String,
    @ColumnInfo(name = "auto_renew")
    val autoRenew: Boolean,
)

fun BudgetEntity.toDomain(): Budget = Budget(
    id = id,
    categoryId = categoryId,
    amountLimit = amountLimit,
    periodKey = periodKey,
    autoRenew = autoRenew,
)

fun Budget.toEntity(): BudgetEntity = BudgetEntity(
    id = id,
    categoryId = categoryId,
    amountLimit = amountLimit,
    periodKey = periodKey,
    autoRenew = autoRenew,
)

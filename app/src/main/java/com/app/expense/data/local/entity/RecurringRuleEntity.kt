package com.app.expense.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.RecurrenceFrequency
import com.app.expense.domain.model.RecurringRule

@Entity(
    tableName = "recurring_rules",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["wallet_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["wallet_id"]),
        Index(value = ["category_id"]),
        Index(value = ["next_run_at"]),
    ],
)
data class RecurringRuleEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "type")
    val type: CategoryType,
    @ColumnInfo(name = "amount")
    val amount: Long,
    @ColumnInfo(name = "wallet_id")
    val walletId: Long,
    @ColumnInfo(name = "category_id")
    val categoryId: Long,
    @ColumnInfo(name = "frequency")
    val frequency: RecurrenceFrequency,
    @ColumnInfo(name = "day_of_period")
    val dayOfPeriod: Int,
    @ColumnInfo(name = "next_run_at")
    val nextRunAt: Long,
    @ColumnInfo(name = "auto_create")
    val autoCreate: Boolean,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean,
)

fun RecurringRuleEntity.toDomain(): RecurringRule = RecurringRule(
    id = id,
    title = title,
    type = type,
    amount = amount,
    walletId = walletId,
    categoryId = categoryId,
    frequency = frequency,
    dayOfPeriod = dayOfPeriod,
    nextRunAt = nextRunAt,
    autoCreate = autoCreate,
    isActive = isActive,
)

fun RecurringRule.toEntity(): RecurringRuleEntity = RecurringRuleEntity(
    id = id,
    title = title,
    type = type,
    amount = amount,
    walletId = walletId,
    categoryId = categoryId,
    frequency = frequency,
    dayOfPeriod = dayOfPeriod,
    nextRunAt = nextRunAt,
    autoCreate = autoCreate,
    isActive = isActive,
)

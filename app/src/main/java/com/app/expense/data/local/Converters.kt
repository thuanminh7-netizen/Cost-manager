package com.app.expense.data.local

import androidx.room.TypeConverter
import com.app.expense.domain.model.BudgetBucket
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.RecurrenceFrequency
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.model.WalletType

class Converters {
    @TypeConverter
    fun fromWalletType(value: WalletType): String = value.name

    @TypeConverter
    fun toWalletType(value: String): WalletType =
        WalletType.entries.firstOrNull { it.name == value } ?: WalletType.CASH

    @TypeConverter
    fun fromCategoryType(value: CategoryType): String = value.name

    @TypeConverter
    fun toCategoryType(value: String): CategoryType =
        CategoryType.entries.firstOrNull { it.name == value } ?: CategoryType.EXPENSE

    @TypeConverter
    fun fromBudgetBucket(value: BudgetBucket): String = value.name

    @TypeConverter
    fun toBudgetBucket(value: String): BudgetBucket =
        BudgetBucket.entries.firstOrNull { it.name == value } ?: BudgetBucket.NONE

    @TypeConverter
    fun fromTransactionType(value: TransactionType): String = value.name

    @TypeConverter
    fun toTransactionType(value: String): TransactionType =
        TransactionType.entries.firstOrNull { it.name == value } ?: TransactionType.EXPENSE

    @TypeConverter
    fun fromRecurrenceFrequency(value: RecurrenceFrequency): String = value.name

    @TypeConverter
    fun toRecurrenceFrequency(value: String): RecurrenceFrequency =
        RecurrenceFrequency.entries.firstOrNull { it.name == value } ?: RecurrenceFrequency.MONTHLY
}

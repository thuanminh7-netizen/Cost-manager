package com.app.expense.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.app.expense.domain.model.BudgetBucket
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.CategoryType

@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["type"]),
        Index(value = ["name_key"]),
    ],
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    val id: Long = 0L,
    @ColumnInfo(name = "name_key")
    val nameKey: String,
    @ColumnInfo(name = "is_custom")
    val isCustom: Boolean,
    @ColumnInfo(name = "type")
    val type: CategoryType,
    @ColumnInfo(name = "bucket")
    val bucket: BudgetBucket,
    @ColumnInfo(name = "icon_name")
    val iconName: String,
    @ColumnInfo(name = "color_hex")
    val colorHex: String,
    @ColumnInfo(name = "sort_order")
    val sortOrder: Int,
    @ColumnInfo(name = "is_archived")
    val isArchived: Boolean,
)

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    nameKey = nameKey,
    isCustom = isCustom,
    type = type,
    bucket = bucket,
    iconName = iconName,
    colorHex = colorHex,
    sortOrder = sortOrder,
    isArchived = isArchived,
)

fun Category.toEntity(): CategoryEntity = CategoryEntity(
    id = id,
    nameKey = nameKey,
    isCustom = isCustom,
    type = type,
    bucket = bucket,
    iconName = iconName,
    colorHex = colorHex,
    sortOrder = sortOrder,
    isArchived = isArchived,
)

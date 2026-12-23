package com.app.expense.domain.repository

import com.app.expense.domain.model.Category
import com.app.expense.domain.model.CategoryType
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {
    fun observeActiveCategories(): Flow<List<Category>>
    fun observeActiveCategoriesByType(type: CategoryType): Flow<List<Category>>
    fun observeActiveCategoriesByUsage(type: CategoryType): Flow<List<Category>>
    suspend fun getCategoryById(id: Long): Category?
    suspend fun getCategoryByNameKey(nameKey: String): Category?
    suspend fun getCategoryCount(): Int
    suspend fun insertCategory(category: Category): Long
    suspend fun updateCategory(category: Category)
    suspend fun archiveCategory(categoryId: Long)
}

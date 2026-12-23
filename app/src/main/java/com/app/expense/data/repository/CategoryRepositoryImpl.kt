package com.app.expense.data.repository

import com.app.expense.data.local.dao.CategoryDao
import com.app.expense.data.local.entity.toDomain
import com.app.expense.data.local.entity.toEntity
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepositoryImpl @Inject constructor(
    private val categoryDao: CategoryDao,
) : CategoryRepository {

    override fun observeActiveCategories(): Flow<List<Category>> =
        categoryDao.observeActiveCategories().map { list -> list.map { it.toDomain() } }

    override fun observeActiveCategoriesByType(type: CategoryType): Flow<List<Category>> =
        categoryDao.observeActiveByType(type).map { list -> list.map { it.toDomain() } }

    override fun observeActiveCategoriesByUsage(type: CategoryType): Flow<List<Category>> =
        categoryDao.observeActiveByTypeOrderedByUsage(type).map { list -> list.map { it.toDomain() } }

    override suspend fun getCategoryById(id: Long): Category? =
        categoryDao.getById(id)?.toDomain()

    override suspend fun getCategoryByNameKey(nameKey: String): Category? =
        categoryDao.getByNameKey(nameKey)?.toDomain()

    override suspend fun getCategoryCount(): Int =
        categoryDao.getCount()

    override suspend fun insertCategory(category: Category): Long =
        categoryDao.insert(category.toEntity())

    override suspend fun updateCategory(category: Category) {
        categoryDao.update(category.toEntity())
    }

    override suspend fun archiveCategory(categoryId: Long) {
        categoryDao.archive(categoryId)
    }
}

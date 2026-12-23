package com.app.expense.data.repository

import com.app.expense.data.local.dao.QuickPresetDao
import com.app.expense.data.local.entity.toDomain
import com.app.expense.data.local.entity.toEntity
import com.app.expense.domain.model.QuickPreset
import com.app.expense.domain.repository.QuickPresetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QuickPresetRepositoryImpl @Inject constructor(
    private val quickPresetDao: QuickPresetDao,
) : QuickPresetRepository {

    override fun observePresets(): Flow<List<QuickPreset>> =
        quickPresetDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getPresetById(id: Long): QuickPreset? =
        quickPresetDao.getById(id)?.toDomain()

    override suspend fun upsertPreset(preset: QuickPreset): Long =
        quickPresetDao.upsert(preset.toEntity())

    override suspend fun deletePreset(presetId: Long) {
        quickPresetDao.deleteById(presetId)
    }
}

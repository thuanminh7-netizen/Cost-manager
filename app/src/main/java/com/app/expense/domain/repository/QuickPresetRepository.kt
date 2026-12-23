package com.app.expense.domain.repository

import com.app.expense.domain.model.QuickPreset
import kotlinx.coroutines.flow.Flow

interface QuickPresetRepository {
    fun observePresets(): Flow<List<QuickPreset>>
    suspend fun getPresetById(id: Long): QuickPreset?
    suspend fun upsertPreset(preset: QuickPreset): Long
    suspend fun deletePreset(presetId: Long)
}

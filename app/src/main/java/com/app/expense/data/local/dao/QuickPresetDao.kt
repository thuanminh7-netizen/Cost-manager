package com.app.expense.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.app.expense.data.local.entity.QuickPresetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuickPresetDao {

    @Query("SELECT * FROM quick_presets ORDER BY sort_order ASC, id ASC")
    fun observeAll(): Flow<List<QuickPresetEntity>>

    @Query("SELECT * FROM quick_presets WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): QuickPresetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(preset: QuickPresetEntity): Long

    @Query("DELETE FROM quick_presets WHERE id = :presetId")
    suspend fun deleteById(presetId: Long)
}

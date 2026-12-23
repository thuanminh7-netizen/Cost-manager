package com.app.expense.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.app.expense.data.local.entity.RecurringRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringRuleDao {

    @Query("SELECT * FROM recurring_rules WHERE is_active = 1 ORDER BY next_run_at ASC")
    fun observeActive(): Flow<List<RecurringRuleEntity>>

    @Query(
        """
        SELECT * FROM recurring_rules
        WHERE is_active = 1 AND next_run_at <= :untilMillis
        ORDER BY next_run_at ASC
        """,
    )
    fun observeUpcoming(untilMillis: Long): Flow<List<RecurringRuleEntity>>

    @Query(
        """
        SELECT * FROM recurring_rules
        WHERE is_active = 1 AND auto_create = 1 AND next_run_at <= :nowMillis
        ORDER BY next_run_at ASC
        """,
    )
    suspend fun getDueAutoCreate(nowMillis: Long): List<RecurringRuleEntity>

    @Query("SELECT * FROM recurring_rules WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): RecurringRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(rule: RecurringRuleEntity): Long

    @Query("UPDATE recurring_rules SET next_run_at = :nextRunAt WHERE id = :ruleId")
    suspend fun updateNextRunAt(ruleId: Long, nextRunAt: Long)

    @Query("UPDATE recurring_rules SET is_active = :isActive WHERE id = :ruleId")
    suspend fun setActive(ruleId: Long, isActive: Boolean)

    @Query("DELETE FROM recurring_rules WHERE id = :ruleId")
    suspend fun deleteById(ruleId: Long)
}

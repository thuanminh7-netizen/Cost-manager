package com.app.expense.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.app.expense.domain.repository.UserPreferencesRepository
import com.app.expense.domain.usecase.EnsureCycleBudgetsUseCase
import com.app.expense.domain.usecase.ProcessAutoRecurringRulesUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

/**
 * Daily periodic WorkManager worker checking due auto-create recurring bills and auto-renewing budgets.
 */
@HiltWorker
class RecurringTransactionWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val processAutoRecurringRulesUseCase: ProcessAutoRecurringRulesUseCase,
    private val ensureCycleBudgetsUseCase: EnsureCycleBudgetsUseCase,
    private val userPreferencesRepository: UserPreferencesRepository,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val prefs = userPreferencesRepository.userPreferences.first()
            ensureCycleBudgetsUseCase(prefs.cycleStartDay)
            processAutoRecurringRulesUseCase()
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "cost_manager_recurring_transactions"
    }
}

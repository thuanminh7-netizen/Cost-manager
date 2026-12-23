package com.app.expense.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.app.expense.data.remote.BackupOperationResult
import com.app.expense.data.remote.GoogleDriveBackupManager
import com.app.expense.domain.repository.UserPreferencesRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.io.File

/**
 * Periodic 24-hour background backup worker (SPEC.md Section 7).
 * Scheduled strictly with NetworkType.UNMETERED (Wi-Fi) and requiresBatteryNotLow(true).
 * Never uses ForegroundService or polling loops.
 */
@HiltWorker
class DriveAutoBackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val backupManager: GoogleDriveBackupManager,
    private val userPreferencesRepository: UserPreferencesRepository,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val prefs = userPreferencesRepository.userPreferences.first()
        if (!prefs.isAutoBackupEnabled) return Result.success()

        return try {
            // Always maintain a verified encrypted/compressed local recovery snapshot
            val snapshotBytes = backupManager.createSnapshotBytes()
            val backupDir = File(applicationContext.filesDir, "auto_backups").apply { mkdirs() }
            File(backupDir, "expense_backup_v1.json.gz").writeBytes(snapshotBytes)

            // If Google Drive OAuth token is supplied via input data, sync to appDataFolder as well
            val accessToken = inputData.getString(KEY_ACCESS_TOKEN)
            if (backupManager.isOAuthConfigured() && !accessToken.isNullOrBlank()) {
                when (backupManager.uploadBackupToDriveAppData(accessToken)) {
                    is BackupOperationResult.Success -> Result.success()
                    is BackupOperationResult.OAuthNotConfigured -> Result.success()
                    is BackupOperationResult.Failure -> Result.retry()
                }
            } else {
                userPreferencesRepository.setLastBackupTimestamp(System.currentTimeMillis())
                Result.success()
            }
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "cost_manager_drive_auto_backup"
        const val KEY_ACCESS_TOKEN = "drive_access_token"
    }
}

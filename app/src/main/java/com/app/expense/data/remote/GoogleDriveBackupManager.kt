package com.app.expense.data.remote

import androidx.room.withTransaction
import com.app.expense.BuildConfig
import com.app.expense.data.local.AppDatabase
import com.app.expense.data.local.dao.BackupDao
import com.app.expense.di.IoDispatcher
import com.app.expense.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

sealed interface BackupOperationResult {
    data class Success(val recordCount: Int, val timestampMillis: Long) : BackupOperationResult
    data object OAuthNotConfigured : BackupOperationResult
    data class Failure(val reason: String) : BackupOperationResult
}

/**
 * Manages Local + Google Drive REST API v3 Backup & Safe Transactional Restore (SPEC.md Section 7).
 * Strictly limited to minimal Google Play compliant scopes:
 * - `drive.appdata` for private automated/manual snapshots (`expense_backup_v1.json.gz`).
 * - `drive.file` solely when user exports a CSV file directly to Drive.
 */
@Singleton
class GoogleDriveBackupManager @Inject constructor(
    private val appDatabase: AppDatabase,
    private val backupDao: BackupDao,
    private val backupSerializer: BackupSerializer,
    private val csvExportImportManager: CsvExportImportManager,
    private val userPreferencesRepository: UserPreferencesRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    fun isOAuthConfigured(): Boolean = BuildConfig.GOOGLE_OAUTH_CLIENT_ID.isNotBlank()

    suspend fun createSnapshotBytes(): ByteArray = withContext(ioDispatcher) {
        val snapshot = DatabaseBackupSnapshot(
            exportedAt = System.currentTimeMillis(),
            wallets = backupDao.getAllWallets(),
            categories = backupDao.getAllCategories(),
            transactions = backupDao.getAllTransactions(),
            budgets = backupDao.getAllBudgets(),
            recurringRules = backupDao.getAllRecurringRules(),
            quickPresets = backupDao.getAllQuickPresets(),
            keywordLearnings = backupDao.getAllKeywordLearnings(),
        )
        backupSerializer.serializeToGzip(snapshot)
    }

    /**
     * Safe Restore Protocol (SPEC.md Section 7):
     * Verifies GZIP decompression, schemaVersion, and SHA-256 checksum BEFORE opening a single
     * atomic Room transaction (`withTransaction`). Any exception rolls back cleanly without data loss.
     */
    suspend fun restoreFromBackupBytes(bytes: ByteArray): BackupOperationResult = withContext(ioDispatcher) {
        try {
            val snapshot = backupSerializer.deserializeFromGzip(bytes)
            appDatabase.withTransaction {
                // Delete children first to honor FK constraints
                backupDao.clearKeywordLearnings()
                backupDao.clearQuickPresets()
                backupDao.clearRecurringRules()
                backupDao.clearBudgets()
                backupDao.clearTransactions()
                backupDao.clearCategories()
                backupDao.clearWallets()

                // Insert parents first, then children
                backupDao.insertWallets(snapshot.wallets)
                backupDao.insertCategories(snapshot.categories)
                backupDao.insertTransactions(snapshot.transactions)
                backupDao.insertBudgets(snapshot.budgets)
                backupDao.insertRecurringRules(snapshot.recurringRules)
                backupDao.insertQuickPresets(snapshot.quickPresets)
                backupDao.insertKeywordLearnings(snapshot.keywordLearnings)
            }
            val now = System.currentTimeMillis()
            userPreferencesRepository.setLastBackupTimestamp(now)
            BackupOperationResult.Success(snapshot.totalRecordCount, now)
        } catch (e: Exception) {
            BackupOperationResult.Failure(e.message ?: "Restore failed")
        }
    }

    suspend fun exportCsvBytes(): ByteArray = withContext(ioDispatcher) {
        val wallets = backupDao.getAllWallets().associateBy { it.id }
        val categories = backupDao.getAllCategories().associateBy { it.id }
        val txs = backupDao.getAllTransactions()
        csvExportImportManager.exportToCsvBytes(txs, wallets, categories)
    }

    suspend fun importCsvOrBackupBytes(bytes: ByteArray, isCsv: Boolean): BackupOperationResult =
        withContext(ioDispatcher) {
            if (!isCsv) {
                return@withContext restoreFromBackupBytes(bytes)
            }
            try {
                val wallets = backupDao.getAllWallets()
                val categories = backupDao.getAllCategories()
                val parsed = csvExportImportManager.parseCsvTransactions(bytes, wallets, categories)
                appDatabase.withTransaction {
                    backupDao.insertTransactions(parsed)
                }
                BackupOperationResult.Success(parsed.size, System.currentTimeMillis())
            } catch (e: Exception) {
                BackupOperationResult.Failure(e.message ?: "CSV import failed")
            }
        }

    /**
     * Uploads `expense_backup_v1.json.gz` to Google Drive `appDataFolder` via REST API v3.
     * Returns [BackupOperationResult.OAuthNotConfigured] cleanly if Client ID or token is not set.
     */
    suspend fun uploadBackupToDriveAppData(accessToken: String?): BackupOperationResult =
        withContext(ioDispatcher) {
            if (!isOAuthConfigured() || accessToken.isNullOrBlank()) {
                return@withContext BackupOperationResult.OAuthNotConfigured
            }
            try {
                val payload = createSnapshotBytes()
                val existingFileId = findAppDataBackupFileId(accessToken)
                uploadMultipartToDrive(
                    accessToken = accessToken,
                    existingFileId = existingFileId,
                    fileName = BackupSerializer.BACKUP_FILE_NAME,
                    mimeType = "application/gzip",
                    parentFolder = "appDataFolder",
                    content = payload,
                )
                val now = System.currentTimeMillis()
                userPreferencesRepository.setLastBackupTimestamp(now)
                BackupOperationResult.Success(recordCount = 1, timestampMillis = now)
            } catch (e: Exception) {
                BackupOperationResult.Failure(e.message ?: "Drive backup upload failed")
            }
        }

    suspend fun restoreBackupFromDriveAppData(accessToken: String?): BackupOperationResult =
        withContext(ioDispatcher) {
            if (!isOAuthConfigured() || accessToken.isNullOrBlank()) {
                return@withContext BackupOperationResult.OAuthNotConfigured
            }
            try {
                val fileId = findAppDataBackupFileId(accessToken)
                    ?: return@withContext BackupOperationResult.Failure("No backup file found on Drive")
                val bytes = downloadDriveFile(accessToken, fileId)
                restoreFromBackupBytes(bytes)
            } catch (e: Exception) {
                BackupOperationResult.Failure(e.message ?: "Drive restore failed")
            }
        }

    /**
     * Exports UTF-8 BOM CSV directly to user's Drive using `drive.file` scope.
     */
    suspend fun uploadCsvToDrive(accessToken: String?, fileName: String): BackupOperationResult =
        withContext(ioDispatcher) {
            if (!isOAuthConfigured() || accessToken.isNullOrBlank()) {
                return@withContext BackupOperationResult.OAuthNotConfigured
            }
            try {
                val csvBytes = exportCsvBytes()
                uploadMultipartToDrive(
                    accessToken = accessToken,
                    existingFileId = null,
                    fileName = fileName,
                    mimeType = "text/csv",
                    parentFolder = null,
                    content = csvBytes,
                )
                BackupOperationResult.Success(recordCount = 1, timestampMillis = System.currentTimeMillis())
            } catch (e: Exception) {
                BackupOperationResult.Failure(e.message ?: "Drive CSV upload failed")
            }
        }

    private fun findAppDataBackupFileId(accessToken: String): String? {
        val query = URLEncoder.encode("name='${BackupSerializer.BACKUP_FILE_NAME}'", "UTF-8")
        val url = URL("https://www.googleapis.com/drive/v3/files?spaces=appDataFolder&q=$query&fields=files(id,name)")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $accessToken")
            connectTimeout = 15_000
            readTimeout = 15_000
        }
        return try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Drive list failed with HTTP ${conn.responseCode}")
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val files = JSONObject(body).optJSONArray("files")
            if (files != null && files.length() > 0) {
                files.getJSONObject(0).getString("id")
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun downloadDriveFile(accessToken: String, fileId: String): ByteArray {
        val url = URL("https://www.googleapis.com/drive/v3/files/$fileId?alt=media")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("Authorization", "Bearer $accessToken")
            connectTimeout = 15_000
            readTimeout = 30_000
        }
        return try {
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Drive download failed with HTTP ${conn.responseCode}")
            }
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    private fun uploadMultipartToDrive(
        accessToken: String,
        existingFileId: String?,
        fileName: String,
        mimeType: String,
        parentFolder: String?,
        content: ByteArray,
    ) {
        val boundary = "cost_manager_boundary_${System.currentTimeMillis()}"
        val endpoint = if (existingFileId != null) {
            "https://www.googleapis.com/upload/drive/v3/files/$existingFileId?uploadType=multipart"
        } else {
            "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart"
        }
        val metadata = JSONObject().apply {
            put("name", fileName)
            if (existingFileId == null && parentFolder != null) {
                put("parents", org.json.JSONArray().put(parentFolder))
            }
        }

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = if (existingFileId != null) "PATCH" else "POST"
            doOutput = true
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
            connectTimeout = 15_000
            readTimeout = 30_000
        }
        try {
            conn.outputStream.use { out ->
                val part1 = buildString {
                    append("--$boundary\r\n")
                    append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                    append(metadata.toString())
                    append("\r\n--$boundary\r\n")
                    append("Content-Type: $mimeType\r\n\r\n")
                }.toByteArray(StandardCharsets.UTF_8)
                val end = "\r\n--$boundary--\r\n".toByteArray(StandardCharsets.UTF_8)
                out.write(part1)
                out.write(content)
                out.write(end)
                out.flush()
            }
            if (conn.responseCode !in 200..299) {
                throw IllegalStateException("Drive upload failed with HTTP ${conn.responseCode}")
            }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val SCOPE_DRIVE_APPDATA = "https://www.googleapis.com/auth/drive.appdata"
        const val SCOPE_DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"
    }
}

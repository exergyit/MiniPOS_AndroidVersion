package com.chaijunction.app.data.backup

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.chaijunction.app.data.repository.BackupRepository
import com.chaijunction.app.data.repository.SettingsRepository
import com.chaijunction.app.data.settings.SettingsKeys
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import timber.log.Timber

/**
 * Spec Phase 6 / BK1-3 — periodic Drive backup worker.
 *
 * Implements the doWork() flow described verbatim in spec Section 6.1:
 *   1. Insert BackupLog(IN_PROGRESS), capture id.
 *   2. Snapshot the Room db to cacheDir/backup/<name>.db (so the live db is not held open
 *      while we upload).
 *   3. Build Drive credential from [BackupAuthManager]. If sign-in is missing, log + retry later.
 *   4. Upload the snapshot to `appDataFolder` via [DriveServiceHelper].
 *   5. Update BackupLog(SUCCESS, fileId, fileName, size) and bump LAST_BACKUP_TIMESTAMP.
 *   6. Prune the appDataFolder so at most 7 backups remain.
 *   7. Notify success / failure.
 *
 * Failure modes return Result.retry() so WorkManager applies its exponential backoff (BK1-3
 * "Result.retry() (WorkManager will retry with backoff)").
 */
@HiltWorker
class BackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val backupRepository: BackupRepository,
    private val settingsRepository: SettingsRepository,
    private val authManager: BackupAuthManager
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        // 1 — start log row
        val logId = backupRepository.insertLog(STATUS_IN_PROGRESS).toInt()
        Timber.d("BackupWorker started, logId=%d", logId)

        // 2 — snapshot the db so it isn't held open while we upload
        val snapshot: File = try {
            snapshotDatabase()
        } catch (t: Throwable) {
            Timber.e(t, "BackupWorker — DB snapshot failed")
            backupRepository.updateLog(logId, STATUS_FAILED, "", "", 0L)
            BackupNotifications.showBackupFailed(applicationContext)
            return Result.retry()
        }

        // 3 — credential
        val credential = authManager.driveCredential()
        if (credential == null) {
            Timber.w("BackupWorker — no Google account signed in; retrying later")
            backupRepository.updateLog(logId, STATUS_FAILED, "", snapshot.name, snapshot.length())
            BackupNotifications.showBackupFailed(applicationContext)
            snapshot.delete()
            return Result.retry()
        }
        val driveHelper = DriveServiceHelper(credential)

        return try {
            // 4 — upload
            val fileId = driveHelper.uploadFile(snapshot)

            // 5 — success bookkeeping
            val ts = System.currentTimeMillis()
            backupRepository.updateLog(
                id = logId,
                status = STATUS_SUCCESS,
                fileId = fileId,
                fileName = snapshot.name,
                size = snapshot.length()
            )
            settingsRepository.set(SettingsKeys.LAST_BACKUP_TIMESTAMP, ts.toString())
            BackupNotifications.showBackupSuccess(applicationContext, snapshot.length(), ts)

            // 6 — prune — keep only the 7 newest
            cleanOldBackups(driveHelper)

            snapshot.delete()
            Result.success()
        } catch (t: Throwable) {
            Timber.e(t, "BackupWorker — Drive upload failed")
            backupRepository.updateLog(logId, STATUS_FAILED, "", snapshot.name, snapshot.length())
            BackupNotifications.showBackupFailed(applicationContext)
            snapshot.delete()
            Result.retry()
        }
    }

    /**
     * Copies the Room db file to cacheDir/backup/<timestamp>.db. Spec Section 6.1 step 3.
     * Database name `chai_junction.db` is enforced in [com.chaijunction.app.di.AppModule].
     */
    private fun snapshotDatabase(): File {
        val dbFile = applicationContext.getDatabasePath(DB_FILE_NAME)
        check(dbFile.exists()) { "Database file not found: ${dbFile.absolutePath}" }
        val backupDir = File(applicationContext.cacheDir, "backup").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val out = File(backupDir, "chai_backup_$stamp.db")
        dbFile.copyTo(out, overwrite = true)
        return out
    }

    /** Spec Section 6.1 — `cleanOldBackups`: keep at most 7 newest. */
    private suspend fun cleanOldBackups(driveHelper: DriveServiceHelper) {
        try {
            val files = driveHelper.listBackupFiles() // already ASC by createdTime
            val excess = files.size - MAX_BACKUPS
            if (excess > 0) {
                files.take(excess).forEach { f ->
                    runCatching { driveHelper.deleteFile(f.id) }
                        .onFailure { Timber.w(it, "Failed to delete old backup ${f.name}") }
                }
            }
        } catch (t: Throwable) {
            Timber.w(t, "cleanOldBackups failed (non-fatal)")
        }
    }

    private companion object {
        const val DB_FILE_NAME = "chai_junction.db"
        const val MAX_BACKUPS = 7
        const val STATUS_IN_PROGRESS = "IN_PROGRESS"
        const val STATUS_SUCCESS = "SUCCESS"
        const val STATUS_FAILED = "FAILED"
    }
}

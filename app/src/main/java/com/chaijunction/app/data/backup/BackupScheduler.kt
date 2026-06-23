package com.chaijunction.app.data.backup

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import timber.log.Timber

/**
 * Spec Phase 6 / BK1-4 — schedules the periodic Drive backup.
 *
 * Mirrors spec Section 6.2 verbatim:
 *   - Periodic worker name `chai_backup` (renamed from spec's `kirana_backup`).
 *   - NetworkType.CONNECTED constraint so we never burn cellular when offline.
 *   - ExistingPeriodicWorkPolicy.UPDATE so changing the frequency in Settings replaces the
 *     previous schedule.
 */
const val UNIQUE_BACKUP_WORK = "chai_backup"
const val UNIQUE_BACKUP_NOW = "chai_backup_now"

fun scheduleBackup(context: Context, frequencyHours: Long = 24L) {
    val request = PeriodicWorkRequestBuilder<BackupWorker>(frequencyHours, TimeUnit.HOURS)
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
        )
        .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        UNIQUE_BACKUP_WORK,
        ExistingPeriodicWorkPolicy.UPDATE,
        request
    )
    Timber.d("scheduleBackup: periodic '%s' every %d h", UNIQUE_BACKUP_WORK, frequencyHours)
}

/**
 * Spec Phase 6 / BK1-6 — manual "Backup Now" trigger from the Backup screen.
 *
 * Uses ExistingWorkPolicy.KEEP so spamming the button doesn't enqueue duplicates while a previous
 * one-time worker is still running.
 */
fun triggerBackupNow(context: Context) {
    val request = OneTimeWorkRequestBuilder<BackupWorker>()
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
        )
        .build()
    WorkManager.getInstance(context).enqueueUniqueWork(
        UNIQUE_BACKUP_NOW,
        ExistingWorkPolicy.KEEP,
        request
    )
    Timber.d("triggerBackupNow enqueued '%s'", UNIQUE_BACKUP_NOW)
}

package com.chaijunction.app.data.backup

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.chaijunction.app.util.FormatUtils

/**
 * Spec Phase 6 / BK1-5 — backup status notifications + Phase 8 / S1-3 — low-stock alert.
 */
object BackupNotifications {

    private const val ID_BACKUP_SUCCESS = 1001
    private const val ID_BACKUP_FAILED = 1002
    private const val ID_LOW_STOCK = 1003

    fun showBackupSuccess(context: Context, sizeBytes: Long, timestamp: Long) {
        if (!hasNotificationPermission(context)) return
        val sizeMb = sizeBytes / (1024.0 * 1024.0)
        val n = NotificationCompat.Builder(context, ChaiNotificationChannels.BACKUP)
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setContentTitle("Backup Complete")
            .setContentText("Your data was backed up at ${FormatUtils.formatDateTime(timestamp)} (${"%.1f".format(sizeMb)} MB)")
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        NotificationManagerCompat.from(context).notify(ID_BACKUP_SUCCESS, n)
    }

    fun showBackupFailed(context: Context) {
        if (!hasNotificationPermission(context)) return
        val retryIntent = Intent(context, BackupRetryReceiver::class.java)
        val retryPi = PendingIntent.getBroadcast(
            context, 0, retryIntent,
            pendingIntentFlags()
        )
        val n = NotificationCompat.Builder(context, ChaiNotificationChannels.BACKUP)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentTitle("Backup Failed")
            .setContentText("Tap to retry backup")
            .setAutoCancel(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .addAction(0, "Retry", retryPi)
            .build()
        NotificationManagerCompat.from(context).notify(ID_BACKUP_FAILED, n)
    }

    fun showLowStock(context: Context, count: Int, openInventoryIntent: Intent) {
        if (!hasNotificationPermission(context) || count <= 0) return
        val pi = PendingIntent.getActivity(
            context, 0, openInventoryIntent,
            pendingIntentFlags()
        )
        val n = NotificationCompat.Builder(context, ChaiNotificationChannels.ALERTS)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Low Stock Alert")
            .setContentText("$count items are running low on stock")
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(ID_LOW_STOCK, n)
    }

    private fun pendingIntentFlags(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
    }

    /**
     * Android 13+ requires the runtime POST_NOTIFICATIONS permission. If we don't have it (e.g.
     * the user denied it on first launch), silently skip — never crash the worker.
     */
    private fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        return granted && (context.getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() ?: false)
    }
}

/**
 * Receiver for the "Retry" action on the backup-failed notification. Enqueues a fresh one-time
 * BackupWorker via [WorkManager]. Manifest entry is added below this object.
 */
class BackupRetryReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        WorkManager.getInstance(context).enqueue(
            OneTimeWorkRequestBuilder<BackupWorker>().build()
        )
    }
}

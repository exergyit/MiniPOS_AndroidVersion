package com.chaijunction.app.data.backup

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import timber.log.Timber

/**
 * Notification channel IDs used across the app.
 *
 * Spec Section 6.3 defines:
 *   - `kirana_backup`  → renamed to `chai_backup`  for backup success / failure
 *   - `kirana_alerts`  → renamed to `chai_alerts`  for low-stock alerts
 */
object ChaiNotificationChannels {
    const val BACKUP = "chai_backup"
    const val ALERTS = "chai_alerts"
}

/**
 * Creates the notification channels required by spec Sections 6.3 and 8.
 *
 * Safe to call on every app start: [NotificationManager.createNotificationChannel] is idempotent.
 * Channels are only created on API 26+; on older devices this is a no-op.
 */
fun createNotificationChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

    val nm = context.getSystemService(NotificationManager::class.java) ?: return

    val backup = NotificationChannel(
        ChaiNotificationChannels.BACKUP,
        "Backups",
        NotificationManager.IMPORTANCE_LOW
    ).apply {
        description = "Status of Google Drive backups"
    }

    val alerts = NotificationChannel(
        ChaiNotificationChannels.ALERTS,
        "Alerts",
        NotificationManager.IMPORTANCE_DEFAULT
    ).apply {
        description = "Low-stock and other in-app alerts"
    }

    nm.createNotificationChannel(backup)
    nm.createNotificationChannel(alerts)
    Timber.d("Notification channels created: %s, %s", ChaiNotificationChannels.BACKUP, ChaiNotificationChannels.ALERTS)
}

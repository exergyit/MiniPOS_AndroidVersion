package com.chaijunction.app.data.backup

import android.content.Context
import android.content.Intent
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.chaijunction.app.MainActivity
import com.chaijunction.app.data.repository.InventoryRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first
import timber.log.Timber

/**
 * Spec Phase 8 / S1-3 — daily low-stock notification.
 *
 * Reads the current low-stock count via [InventoryRepository.getLowStockItems] (DAO query already
 * filters `quantity <= reorderLevel`). If > 0, fires the alert defined in spec Section 6.3.
 */
@HiltWorker
class LowStockWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val inventoryRepository: InventoryRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val low = inventoryRepository.getLowStockItems().first()
            if (low.isNotEmpty()) {
                val intent = Intent(applicationContext, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                BackupNotifications.showLowStock(applicationContext, low.size, intent)
            }
            Result.success()
        } catch (t: Throwable) {
            Timber.e(t, "LowStockWorker failed")
            Result.retry()
        }
    }
}

private const val UNIQUE_LOW_STOCK_WORK = "chai_low_stock"

/**
 * Spec Phase 8 / S1-3 — schedule the daily low-stock check. Idempotent.
 */
fun scheduleLowStockCheck(context: Context) {
    val request = PeriodicWorkRequestBuilder<LowStockWorker>(24, TimeUnit.HOURS)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.NOT_REQUIRED).build())
        .build()
    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        UNIQUE_LOW_STOCK_WORK,
        ExistingPeriodicWorkPolicy.KEEP,
        request
    )
    Timber.d("scheduleLowStockCheck enqueued '%s'", UNIQUE_LOW_STOCK_WORK)
}

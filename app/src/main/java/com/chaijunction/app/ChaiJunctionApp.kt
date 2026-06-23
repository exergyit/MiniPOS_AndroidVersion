package com.chaijunction.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.chaijunction.app.data.backup.createNotificationChannels
import com.chaijunction.app.data.backup.scheduleBackup
import com.chaijunction.app.data.backup.scheduleLowStockCheck
import com.chaijunction.app.data.repository.SettingsRepository
import com.chaijunction.app.data.settings.SettingsKeys
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Hilt-annotated Application class. Spec Section 1.3 + P0-4 / D1-7.
 *
 * Responsibilities on launch:
 *   1. Bootstrap Hilt (via @HiltAndroidApp).
 *   2. Plant Timber in debug builds only.
 *   3. Create notification channels (spec Section 6.3).
 *   4. Seed app_settings via SettingsRepository.initDefaults() (D1-7 / Section 7 — Settings rule).
 *   5. Schedule the periodic Drive backup using the user's configured frequency (Section 6.2).
 *   6. Schedule the daily low-stock notification worker (Section 6.3 + S1-3).
 *
 * Implements [Configuration.Provider] so HiltWorkerFactory drives WorkManager (BK1-3). The
 * default WorkManager initializer is disabled in AndroidManifest.xml accordingly.
 */
@HiltAndroidApp
class ChaiJunctionApp : Application(), Configuration.Provider {

    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var workerFactory: HiltWorkerFactory

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()

        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }

        createNotificationChannels(this)

        appScope.launch {
            try {
                settingsRepository.initDefaults()
                val freq = settingsRepository.get(SettingsKeys.BACKUP_FREQUENCY_HOURS)
                    ?.toLongOrNull()?.takeIf { it > 0L } ?: 24L
                scheduleBackup(this@ChaiJunctionApp, frequencyHours = freq)
                scheduleLowStockCheck(this@ChaiJunctionApp)
                Timber.d("ChaiJunctionApp.onCreate boot tasks completed")
            } catch (t: Throwable) {
                Timber.e(t, "ChaiJunctionApp boot failed")
            }
        }
    }
}

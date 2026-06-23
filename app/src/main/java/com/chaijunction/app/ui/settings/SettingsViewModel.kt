package com.chaijunction.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import com.chaijunction.app.data.backup.BackupAuthManager
import com.chaijunction.app.data.backup.scheduleBackup
import com.chaijunction.app.data.repository.SettingsRepository
import com.chaijunction.app.data.settings.SettingsKeys
import com.chaijunction.app.ui.common.launchSafely
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Spec Phase 8 / S1-1 — Settings screen state.
 *
 * Each field is auto-saved on focus loss (or explicit `save…` call). Backup frequency change
 * additionally re-schedules the periodic [scheduleBackup] worker so the new cadence takes effect
 * without an app restart (spec S1-1).
 */
data class SettingsUiState(
    val shopName: String = "",
    val gstNumber: String = "",
    val billPrefix: String = "INV",
    val defaultGstRate: String = "5",
    val backupFrequencyHours: String = "24",
    val googleEmail: String = "",
    val loaded: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authManager: BackupAuthManager
) : ViewModel() {

    private val _state = MutableStateFlow(SettingsUiState())
    val state: StateFlow<SettingsUiState> = _state.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init { reload() }

    fun consumeError() { _error.value = null }

    fun reload() {
        launchSafely(
            tag = "SettingsViewModel.reload",
            onError = { _error.value = "Couldn't load settings: ${it.message ?: "unknown"}" }
        ) {
            val all = settingsRepository.getAll()
            _state.value = SettingsUiState(
                shopName = all[SettingsKeys.SHOP_NAME].orEmpty(),
                gstNumber = all[SettingsKeys.GST_NUMBER].orEmpty(),
                billPrefix = all[SettingsKeys.BILL_PREFIX] ?: "INV",
                defaultGstRate = all[SettingsKeys.DEFAULT_GST_RATE] ?: "5",
                backupFrequencyHours = all[SettingsKeys.BACKUP_FREQUENCY_HOURS] ?: "24",
                googleEmail = all[SettingsKeys.GOOGLE_ACCOUNT_EMAIL].orEmpty(),
                loaded = true
            )
        }
    }

    fun saveShopName(value: String) = persist(SettingsKeys.SHOP_NAME, value) {
        _state.value = _state.value.copy(shopName = value)
    }

    fun saveGstNumber(value: String) = persist(SettingsKeys.GST_NUMBER, value) {
        _state.value = _state.value.copy(gstNumber = value)
    }

    fun saveBillPrefix(value: String) = persist(SettingsKeys.BILL_PREFIX, value) {
        _state.value = _state.value.copy(billPrefix = value)
    }

    fun saveDefaultGstRate(value: String) = persist(SettingsKeys.DEFAULT_GST_RATE, value) {
        _state.value = _state.value.copy(defaultGstRate = value)
    }

    /**
     * Spec S1-1: changing backup frequency must re-schedule the periodic worker.
     * Using `ExistingPeriodicWorkPolicy.UPDATE` inside [scheduleBackup] ensures the new cadence
     * replaces the old one without restarting the app.
     */
    fun saveBackupFrequency(hours: Long, context: Context) {
        launchSafely(
            tag = "SettingsViewModel.saveBackupFrequency",
            onError = { _error.value = "Couldn't update backup frequency: ${it.message ?: "unknown"}" }
        ) {
            settingsRepository.set(SettingsKeys.BACKUP_FREQUENCY_HOURS, hours.toString())
            _state.value = _state.value.copy(backupFrequencyHours = hours.toString())
            scheduleBackup(context, frequencyHours = hours)
        }
    }

    fun signOutGoogle() {
        launchSafely(
            tag = "SettingsViewModel.signOutGoogle",
            onError = { _error.value = "Sign-out failed: ${it.message ?: "unknown"}" }
        ) {
            authManager.signOut()
            _state.value = _state.value.copy(googleEmail = "")
        }
    }

    private fun persist(key: String, value: String, onApplied: () -> Unit) {
        launchSafely(
            tag = "SettingsViewModel.persist[$key]",
            onError = { _error.value = "Couldn't save $key: ${it.message ?: "unknown"}" }
        ) {
            settingsRepository.set(key, value)
            onApplied()
        }
    }
}

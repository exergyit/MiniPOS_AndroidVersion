package com.chaijunction.app.ui.backup

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaijunction.app.data.backup.BackupAuthManager
import com.chaijunction.app.data.backup.UNIQUE_BACKUP_NOW
import com.chaijunction.app.data.backup.triggerBackupNow
import com.chaijunction.app.data.db.entities.BackupLogEntity
import com.chaijunction.app.data.repository.BackupRepository
import com.chaijunction.app.data.repository.SettingsRepository
import com.chaijunction.app.data.settings.SettingsKeys
import com.google.android.gms.auth.api.signin.GoogleSignIn
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Spec Phase 6 / BK1-6 — Backup screen state.
 *
 * Surfaces:
 *   - signed-in account email (from [SettingsKeys.GOOGLE_ACCOUNT_EMAIL])
 *   - last successful backup timestamp/size (BackupRepository.getLastSuccessfulBackup)
 *   - recent log entries
 *   - currently configured backup frequency
 *
 * Operations:
 *   - `signIntent()` returns the GoogleSignIn intent for the screen's launcher.
 *   - `onSignInResult(intent)` parses the result and persists the email.
 *   - `signOut()` clears Google's local cache + the stored email.
 *   - `backupNow(ctx)` enqueues a one-time WorkRequest via [triggerBackupNow].
 */
data class BackupUiState(
    val email: String = "",
    val frequencyHours: Long = 24L,
    val lastSuccess: BackupLogEntity? = null,
    val logs: List<BackupLogEntity> = emptyList(),
    val signInError: String? = null
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    private val backupRepository: BackupRepository,
    private val settingsRepository: SettingsRepository,
    private val authManager: BackupAuthManager
) : ViewModel() {

    private val _email = MutableStateFlow("")
    private val _freq = MutableStateFlow(24L)
    private val _lastSuccess = MutableStateFlow<BackupLogEntity?>(null)
    private val _signInError = MutableStateFlow<String?>(null)

    init { reloadSettings(); reloadLastSuccess() }

    val state: StateFlow<BackupUiState> = combine(
        _email,
        _freq,
        _lastSuccess,
        backupRepository.getRecentLogs(),
        _signInError
    ) { email, freq, last, logs, err ->
        BackupUiState(email = email, frequencyHours = freq, lastSuccess = last, logs = logs, signInError = err)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BackupUiState())

    fun signInIntent(): Intent = authManager.signInIntent()

    fun onSignInResult(data: Intent?) {
        viewModelScope.launch {
            try {
                val task = GoogleSignIn.getSignedInAccountFromIntent(data)
                val account = task.getResult(com.google.android.gms.common.api.ApiException::class.java)
                val saved = authManager.persistAccount(account)
                _email.value = saved.orEmpty()
                _signInError.value = null
            } catch (t: Throwable) {
                Timber.e(t, "Google sign-in failed")
                _signInError.value = t.message ?: "Sign-in failed"
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authManager.signOut()
            _email.value = ""
        }
    }

    fun backupNow(context: Context) {
        triggerBackupNow(context)
        Timber.d("Manual backup enqueued ('%s')", UNIQUE_BACKUP_NOW)
    }

    private fun reloadSettings() {
        viewModelScope.launch {
            _email.value = settingsRepository.get(SettingsKeys.GOOGLE_ACCOUNT_EMAIL).orEmpty()
            _freq.value = settingsRepository.get(SettingsKeys.BACKUP_FREQUENCY_HOURS)
                ?.toLongOrNull() ?: 24L
        }
    }

    private fun reloadLastSuccess() {
        viewModelScope.launch {
            _lastSuccess.value = backupRepository.getLastSuccessfulBackup()
        }
    }

    fun refresh() {
        reloadSettings()
        reloadLastSuccess()
    }
}

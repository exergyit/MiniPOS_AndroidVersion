package com.chaijunction.app.ui.onboarding

import android.content.Intent
import androidx.lifecycle.ViewModel
import com.chaijunction.app.data.backup.BackupAuthManager
import com.chaijunction.app.data.repository.SettingsRepository
import com.chaijunction.app.data.settings.SettingsKeys
import com.chaijunction.app.ui.common.launchSafely
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.common.api.ApiException
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import timber.log.Timber

/**
 * Spec Phase 8 / S1-2 — Onboarding 3-step flow.
 *
 * Step 1: shop name + GST → persisted to settings.
 * Step 2: optional Google sign-in for backup (sign-in result handled here).
 * Step 3: confirmation → caller navigates to dashboard.
 */
data class OnboardingState(
    val step: Int = 0,
    val shopName: String = "",
    val gstNumber: String = "",
    val googleEmail: String = "",
    val signInError: String? = null
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authManager: BackupAuthManager
) : ViewModel() {

    private val _state = MutableStateFlow(OnboardingState())
    val state: StateFlow<OnboardingState> = _state.asStateFlow()

    fun setShopName(value: String) { _state.value = _state.value.copy(shopName = value) }
    fun setGstNumber(value: String) { _state.value = _state.value.copy(gstNumber = value) }

    /** Persist Step 1 inputs and advance to Step 2. */
    fun completeStep1(onDone: () -> Unit) {
        val name = _state.value.shopName.trim().ifBlank { "My Shop" }
        launchSafely(
            tag = "OnboardingViewModel.completeStep1",
            onError = { _state.value = _state.value.copy(signInError = "Couldn't save shop details: ${it.message ?: "unknown"}") }
        ) {
            settingsRepository.set(SettingsKeys.SHOP_NAME, name)
            settingsRepository.set(SettingsKeys.GST_NUMBER, _state.value.gstNumber.trim())
            _state.value = _state.value.copy(step = 1)
            onDone()
        }
    }

    fun signInIntent(): Intent = authManager.signInIntent()

    fun onSignInResult(data: Intent?) {
        launchSafely(
            tag = "OnboardingViewModel.onSignInResult",
            onError = { _state.value = _state.value.copy(signInError = "Sign-in failed: ${it.message ?: "unknown"}") }
        ) {
            try {
                val task = GoogleSignIn.getSignedInAccountFromIntent(data)
                val account = task.getResult(ApiException::class.java)
                val email = authManager.persistAccount(account)
                _state.value = _state.value.copy(googleEmail = email.orEmpty(), signInError = null)
            } catch (e: ApiException) {
                Timber.w(e, "Onboarding sign-in failed: %s", e.statusCode)
                _state.value = _state.value.copy(signInError = "Sign-in failed (${e.statusCode}). You can configure it later from Backup.")
            }
        }
    }

    fun skipSignIn() { _state.value = _state.value.copy(step = 2) }
    fun proceedAfterSignIn() { _state.value = _state.value.copy(step = 2) }
}

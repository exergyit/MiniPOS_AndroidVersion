package com.chaijunction.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaijunction.app.data.repository.SettingsRepository
import com.chaijunction.app.data.settings.SettingsKeys
import com.chaijunction.app.navigation.NavRoutes
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Spec Phase 8 / S1-2 — gates the first composition between Onboarding and Dashboard.
 *
 * Reads `SHOP_NAME` once on startup. If empty (or equals the seed default "My Shop") we route to
 * the onboarding flow; otherwise the user lands on the dashboard. The seed default is treated as
 * "not configured yet" so brand-new installs always see the welcome screen even though
 * `initDefaults()` writes a placeholder.
 */
@HiltViewModel
class AppStartViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _startDestination = MutableStateFlow<String?>(null)
    val startDestination: StateFlow<String?> = _startDestination.asStateFlow()

    init {
        viewModelScope.launch {
            val shopName = settingsRepository.get(SettingsKeys.SHOP_NAME).orEmpty()
            _startDestination.value =
                if (shopName.isBlank() || shopName == "My Shop") NavRoutes.ONBOARDING
                else NavRoutes.DASHBOARD
        }
    }
}

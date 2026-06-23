package com.chaijunction.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaijunction.app.data.db.entities.BackupLogEntity
import com.chaijunction.app.data.repository.BackupRepository
import com.chaijunction.app.data.repository.InventoryRepository
import com.chaijunction.app.data.repository.ReportsRepository
import com.chaijunction.app.ui.common.launchSafely
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Calendar
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Spec Phase 9 / T1-1 — Dashboard data:
 *   • today revenue (sum of Sale.total where date BETWEEN startOfDay..now)
 *   • today bill count
 *   • count of low-stock items
 *   • last backup status + timestamp
 *
 * Strategy:
 *   - Inventory low-stock count comes from a Flow (live) so it auto-refreshes.
 *   - Today's totals + last backup are loaded by [refresh] (called from `init` and on screen
 *     re-entry by the screen).
 */
data class DashboardState(
    val todayRevenue: Double = 0.0,
    val todayBillCount: Int = 0,
    val lowStockCount: Int = 0,
    val lastBackup: BackupLogEntity? = null,
    val loaded: Boolean = false
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val reportsRepository: ReportsRepository,
    private val inventoryRepository: InventoryRepository,
    private val backupRepository: BackupRepository
) : ViewModel() {

    private val _todayTotals = MutableStateFlow(0.0 to 0)
    private val _lastBackup = MutableStateFlow<BackupLogEntity?>(null)
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    val state: StateFlow<DashboardState> = combine(
        _todayTotals,
        inventoryRepository.getLowStockItems().map { it.size },
        _lastBackup
    ) { (rev, count), low, last ->
        DashboardState(
            todayRevenue = rev,
            todayBillCount = count,
            lowStockCount = low,
            lastBackup = last,
            loaded = true
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState())

    init { refresh() }

    fun refresh() {
        launchSafely(
            tag = "DashboardViewModel.refresh",
            onError = { _error.value = "Couldn't load dashboard: ${it.message ?: "unknown error"}" }
        ) {
            val (from, to) = todayRange()
            val revenue = reportsRepository.getTotalRevenue(from, to)
            val billCount = reportsRepository.getSalesCount(from, to)
            _todayTotals.value = revenue to billCount
            _lastBackup.value = backupRepository.getLastSuccessfulBackup()
        }
    }

    fun consumeError() { _error.value = null }

    private fun todayRange(): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        val end = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis to end
    }
}

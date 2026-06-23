package com.chaijunction.app.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.chaijunction.app.data.db.dao.DailyRevenue
import com.chaijunction.app.data.db.dao.GstSummaryRow
import com.chaijunction.app.data.db.dao.TopSellingItem
import com.chaijunction.app.data.repository.ReportsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import timber.log.Timber
import java.util.Calendar
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Spec Phase 7 / R1-1..R1-5 — Reports screen state.
 *
 * One ViewModel drives all four tabs. The user-selected [Period] (with optional custom range) is
 * the single source of truth: switching it triggers fresh aggregation queries via
 * [ReportsRepository].
 */
enum class Period { TODAY, WEEK, MONTH, CUSTOM }

data class CustomRange(val from: Long, val to: Long)

data class ReportsTotals(
    val revenue: Double = 0.0,
    val gst: Double = 0.0,
    val billCount: Int = 0,
    val daily: List<DailyRevenue> = emptyList()
)

data class TrendsStats(
    val daily: List<DailyRevenue> = emptyList(),
    val bestDayOfWeek: String? = null,
    val bestCategory: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val reportsRepository: ReportsRepository
) : ViewModel() {

    private val _period = MutableStateFlow(Period.TODAY)
    val period: StateFlow<Period> = _period.asStateFlow()

    private val _customRange = MutableStateFlow<CustomRange?>(null)
    val customRange: StateFlow<CustomRange?> = _customRange.asStateFlow()

    /** Current effective range (start, end) — recomputes whenever period or custom range changes. */
    private val rangeFlow: Flow<CustomRange> = combine(_period, _customRange) { p, custom ->
        rangeFor(p, custom)
    }

    val totals: StateFlow<ReportsTotals> = rangeFlow
        .flatMapLatest { (from, to) -> flow { emit(buildTotals(from, to)) } }
        .catch { Timber.e(it, "ReportsViewModel.totals failed"); emit(ReportsTotals()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsTotals())

    val topSelling: StateFlow<List<TopSellingItem>> = rangeFlow
        .flatMapLatest { (from, to) ->
            flow { emit(reportsRepository.getTopSellingItems(from, to, limit = 10)) }
        }
        .catch { Timber.e(it, "ReportsViewModel.topSelling failed"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val bottomSelling: StateFlow<List<TopSellingItem>> = rangeFlow
        .flatMapLatest { (from, to) ->
            flow { emit(reportsRepository.getBottomSellingItems(from, to, limit = 5)) }
        }
        .catch { Timber.e(it, "ReportsViewModel.bottomSelling failed"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val gstRows: StateFlow<List<GstSummaryRow>> = rangeFlow
        .flatMapLatest { (from, to) ->
            flow { emit(reportsRepository.getGstSummary(from, to)) }
        }
        .catch { Timber.e(it, "ReportsViewModel.gstRows failed"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Trends tab uses the fixed last-30-days window (spec Section 4.5). */
    val trends: StateFlow<TrendsStats> = MutableStateFlow(Unit)
        .flatMapLatest {
            flow {
                val daily = reportsRepository.getDailyRevenueForChart(days = 30)
                val byCategory = reportsRepository.getRevenueByCategory(
                    from = System.currentTimeMillis() - 30L * DAY_MS,
                    to = System.currentTimeMillis()
                )
                emit(
                    TrendsStats(
                        daily = daily,
                        bestDayOfWeek = bestDayOfWeek(daily),
                        bestCategory = byCategory.maxByOrNull { it.revenue }?.day
                    )
                )
            }
        }
        .catch { Timber.e(it, "ReportsViewModel.trends failed"); emit(TrendsStats()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrendsStats())

    val daily: StateFlow<List<DailyRevenue>> = totals.map { it.daily }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setPeriod(p: Period) { _period.value = p }
    fun setCustomRange(from: Long, to: Long) {
        _customRange.value = CustomRange(from, to)
        _period.value = Period.CUSTOM
    }

    private suspend fun buildTotals(from: Long, to: Long): ReportsTotals {
        val days = ((to - from) / DAY_MS).toInt().coerceAtLeast(1) + 1
        val daily = reportsRepository.getDailyRevenueForChart(days = days)
            .filter { it.day >= isoDay(from) }
        val billCount = reportsRepository.getSalesCount(from, to)
        val gst = reportsRepository.getTotalGst(from, to) ?: 0.0
        val revenue = daily.sumOf { it.revenue }
        return ReportsTotals(revenue = revenue, gst = gst, billCount = billCount, daily = daily)
    }

    private fun rangeFor(p: Period, custom: CustomRange?): CustomRange {
        val now = System.currentTimeMillis()
        return when (p) {
            Period.TODAY -> CustomRange(startOfDay(now), now)
            Period.WEEK -> CustomRange(now - 7L * DAY_MS, now)
            Period.MONTH -> CustomRange(now - 30L * DAY_MS, now)
            Period.CUSTOM -> custom ?: CustomRange(startOfDay(now), now)
        }
    }

    private companion object {
        const val DAY_MS = 86_400_000L

        fun startOfDay(ts: Long): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = ts
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }

        fun isoDay(ts: Long): String {
            val cal = Calendar.getInstance().apply { timeInMillis = ts }
            return "%04d-%02d-%02d".format(
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun bestDayOfWeek(daily: List<DailyRevenue>): String? {
            if (daily.isEmpty()) return null
            val agg = HashMap<Int, Double>()
            val parser = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            for (row in daily) {
                val date = runCatching { parser.parse(row.day) }.getOrNull() ?: continue
                val cal = Calendar.getInstance().apply { time = date }
                val dow = cal.get(Calendar.DAY_OF_WEEK)
                agg.merge(dow, row.revenue) { a, b -> a + b }
            }
            val best = agg.maxByOrNull { it.value }?.key ?: return null
            return when (best) {
                Calendar.SUNDAY -> "Sunday"
                Calendar.MONDAY -> "Monday"
                Calendar.TUESDAY -> "Tuesday"
                Calendar.WEDNESDAY -> "Wednesday"
                Calendar.THURSDAY -> "Thursday"
                Calendar.FRIDAY -> "Friday"
                Calendar.SATURDAY -> "Saturday"
                else -> null
            }
        }
    }
}

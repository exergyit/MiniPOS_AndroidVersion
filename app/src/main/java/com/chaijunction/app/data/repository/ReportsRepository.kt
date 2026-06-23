package com.chaijunction.app.data.repository

import com.chaijunction.app.data.db.dao.DailyRevenue
import com.chaijunction.app.data.db.dao.GstSummaryRow
import com.chaijunction.app.data.db.dao.PurchaseDao
import com.chaijunction.app.data.db.dao.SaleDao
import com.chaijunction.app.data.db.dao.TopSellingItem
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Spec Section 4.5 — ReportsRepository.
 *
 * Wraps: SaleDao, PurchaseDao.
 *
 * Read-only; no transactions. `PurchaseDao` is injected per spec even though no purchase report is
 * exposed yet — Section 6 reports may add Purchases-vs-Sales comparison later.
 */
@Singleton
class ReportsRepository @Inject constructor(
    private val saleDao: SaleDao,
    @Suppress("unused") private val purchaseDao: PurchaseDao
) {

    /** Spec Section 4.5 — `getDailyRevenue(since: Long): List<DailyRevenue>`. */
    suspend fun getDailyRevenue(since: Long): List<DailyRevenue> =
        saleDao.getDailyRevenue(since)

    /**
     * Spec Section 4.5 — `getTotalRevenue(from, to): Double`.
     * DAO returns nullable when no rows match; coerce to 0.0 so report screens can format directly.
     */
    suspend fun getTotalRevenue(from: Long, to: Long): Double =
        saleDao.getTotalRevenue(from, to) ?: 0.0

    /** Spec Section 4.5 — `getTotalGst(from, to): Double`. */
    suspend fun getTotalGst(from: Long, to: Long): Double =
        saleDao.getTotalGst(from, to) ?: 0.0

    /** Spec Section 4.5 — `getTopSellingItems(from, to, limit): List<TopSellingItem>`. */
    suspend fun getTopSellingItems(from: Long, to: Long, limit: Int): List<TopSellingItem> =
        saleDao.getTopSellingItems(from, to, limit)

    /**
     * Spec Section 4.5 — `getDailyRevenueForChart(days: Int = 30)`.
     *   → since = System.currentTimeMillis() - (days * 86_400_000L)
     */
    suspend fun getDailyRevenueForChart(days: Int = 30): List<DailyRevenue> {
        val since = System.currentTimeMillis() - (days * 86_400_000L)
        return saleDao.getDailyRevenue(since)
    }

    suspend fun getSalesCount(from: Long, to: Long): Int = saleDao.getSalesCount(from, to)

    /** Spec Phase 7 / R1-3 — bottom 5 slow-mover items in the period. */
    suspend fun getBottomSellingItems(from: Long, to: Long, limit: Int = 5): List<TopSellingItem> =
        saleDao.getBottomSellingItems(from, to, limit)

    /** Spec Phase 7 / R1-4 — GST collected per rate in the period. */
    suspend fun getGstSummary(from: Long, to: Long): List<GstSummaryRow> =
        saleDao.getGstSummary(from, to)

    /** Spec Phase 7 / R1-5 — revenue by category. Returns rows where `day` = category name. */
    suspend fun getRevenueByCategory(from: Long, to: Long): List<DailyRevenue> =
        saleDao.getRevenueByCategory(from, to)
}

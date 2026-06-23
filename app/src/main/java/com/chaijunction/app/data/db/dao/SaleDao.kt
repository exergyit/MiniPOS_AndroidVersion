package com.chaijunction.app.data.db.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import com.chaijunction.app.data.db.entities.SaleEntity
import com.chaijunction.app.data.db.entities.SaleItemEntity
import kotlinx.coroutines.flow.Flow

// Spec Section 3.8 — Room @Relation: SaleEntity with its SaleItemEntity list.
data class SaleWithItems(
    @Embedded val sale: SaleEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "saleId"
    )
    val items: List<SaleItemEntity>
)

/**
 * Top-selling item projection for reports.
 * Columns match SELECT aliases in [SaleDao.getTopSellingItems].
 */
data class TopSellingItem(
    val variantId: Int,
    val label: String,
    val itemName: String,
    val totalQty: Double,
    val totalRevenue: Double
)

/**
 * Daily revenue projection for charts (spec Section 3.8 `getDailyRevenue`).
 * `day` is an ISO date string `YYYY-MM-DD` produced by sqlite `strftime`.
 */
data class DailyRevenue(
    val day: String,
    val revenue: Double
)

/**
 * One sale line joined to its variant + item, for the Bill Preview / PDF.
 * Spec Section 5 — Bill Preview line columns.
 */
data class SaleLineDetails(
    val saleItemId: Int,
    val variantId: Int,
    val qty: Double,
    val sellingPrice: Double,
    val gstRate: Double,
    val itemName: String,
    val variantLabel: String,
    val unit: String
)

/**
 * Per-rate GST aggregation, used by Reports R1-4 (GST tab).
 * `taxableAmount` = SUM(qty * sellingPrice); `gstCollected` = taxableAmount * (gstRate/100).
 */
data class GstSummaryRow(
    val gstRate: Double,
    val taxableAmount: Double,
    val gstCollected: Double
)

// Spec Section 3.8
@Dao
interface SaleDao {

    @Transaction
    @Query("SELECT * FROM sales ORDER BY date DESC")
    fun getAllSales(): Flow<List<SaleWithItems>>

    @Transaction
    @Query("SELECT * FROM sales WHERE date BETWEEN :from AND :to ORDER BY date DESC")
    fun getSalesByDateRange(from: Long, to: Long): Flow<List<SaleWithItems>>

    @Query("SELECT SUM(total) FROM sales WHERE date BETWEEN :from AND :to")
    suspend fun getTotalRevenue(from: Long, to: Long): Double?

    @Query("SELECT SUM(gstTotal) FROM sales WHERE date BETWEEN :from AND :to")
    suspend fun getTotalGst(from: Long, to: Long): Double?

    @Query("SELECT COUNT(*) FROM sales WHERE date BETWEEN :from AND :to")
    suspend fun getSalesCount(from: Long, to: Long): Int

    @Query("SELECT * FROM sales WHERE id = :id LIMIT 1")
    suspend fun getSaleById(id: Int): SaleEntity?

    @Query("SELECT * FROM sales WHERE billNumber = :billNumber LIMIT 1")
    suspend fun getSaleByBillNumber(billNumber: String): SaleEntity?

    @Query(
        """
        SELECT si.id as saleItemId, si.variantId, si.qty, si.sellingPrice, si.gstRate,
               it.name as itemName, iv.label as variantLabel, iv.unit
        FROM sale_items si
        JOIN item_variants iv ON si.variantId = iv.id
        JOIN items it ON iv.itemId = it.id
        WHERE si.saleId = :saleId
        """
    )
    suspend fun getSaleLines(saleId: Int): List<SaleLineDetails>

    @Insert
    suspend fun insertSale(sale: SaleEntity): Long

    @Insert
    suspend fun insertSaleItem(item: SaleItemEntity)

    // Top selling items by qty
    @Query(
        """
        SELECT si.variantId, iv.label, it.name as itemName,
               SUM(si.qty) as totalQty, SUM(si.qty * si.sellingPrice) as totalRevenue
        FROM sale_items si
        JOIN item_variants iv ON si.variantId = iv.id
        JOIN items it ON iv.itemId = it.id
        JOIN sales s ON si.saleId = s.id
        WHERE s.date BETWEEN :from AND :to
        GROUP BY si.variantId
        ORDER BY totalQty DESC
        LIMIT :limit
        """
    )
    suspend fun getTopSellingItems(from: Long, to: Long, limit: Int = 10): List<TopSellingItem>

    // Daily revenue for chart (last 30 days)
    @Query(
        """
        SELECT strftime('%Y-%m-%d', date/1000, 'unixepoch') as day,
               SUM(total) as revenue
        FROM sales
        WHERE date >= :since
        GROUP BY day
        ORDER BY day ASC
        """
    )
    suspend fun getDailyRevenue(since: Long): List<DailyRevenue>

    /**
     * Spec Phase 7 / R1-3 — bottom 5 slow-mover lookup. Variants that exist (active) but have
     * the lowest cumulative quantity sold within the period (including zero, via LEFT JOIN).
     */
    @Query(
        """
        SELECT iv.id as variantId, iv.label, it.name as itemName,
               COALESCE(SUM(si.qty), 0) as totalQty,
               COALESCE(SUM(si.qty * si.sellingPrice), 0) as totalRevenue
        FROM item_variants iv
        JOIN items it ON iv.itemId = it.id
        LEFT JOIN sale_items si ON si.variantId = iv.id
        LEFT JOIN sales s ON si.saleId = s.id AND s.date BETWEEN :from AND :to
        WHERE iv.isActive = 1 AND it.isActive = 1
        GROUP BY iv.id
        ORDER BY totalQty ASC
        LIMIT :limit
        """
    )
    suspend fun getBottomSellingItems(from: Long, to: Long, limit: Int = 5): List<TopSellingItem>

    /**
     * Spec Phase 7 / R1-4 — GST collected per rate within the period.
     */
    @Query(
        """
        SELECT si.gstRate as gstRate,
               SUM(si.qty * si.sellingPrice) as taxableAmount,
               SUM(si.qty * si.sellingPrice * si.gstRate / 100.0) as gstCollected
        FROM sale_items si
        JOIN sales s ON si.saleId = s.id
        WHERE s.date BETWEEN :from AND :to
        GROUP BY si.gstRate
        ORDER BY si.gstRate ASC
        """
    )
    suspend fun getGstSummary(from: Long, to: Long): List<GstSummaryRow>

    /**
     * Spec Phase 7 / R1-5 — best selling category in the period (returns name + total revenue).
     * Categories with NULL row are folded into "Uncategorized".
     */
    @Query(
        """
        SELECT COALESCE(c.name, 'Uncategorized') as day,
               SUM(si.qty * si.sellingPrice) as revenue
        FROM sale_items si
        JOIN item_variants iv ON si.variantId = iv.id
        JOIN items it ON iv.itemId = it.id
        LEFT JOIN categories c ON it.categoryId = c.id
        JOIN sales s ON si.saleId = s.id
        WHERE s.date BETWEEN :from AND :to
        GROUP BY c.name
        ORDER BY revenue DESC
        """
    )
    suspend fun getRevenueByCategory(from: Long, to: Long): List<DailyRevenue>
}

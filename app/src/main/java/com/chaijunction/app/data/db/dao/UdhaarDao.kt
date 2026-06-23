package com.chaijunction.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.chaijunction.app.data.db.entities.UdhaarLedgerEntity
import kotlinx.coroutines.flow.Flow

// Spec Section 3.9
@Dao
interface UdhaarDao {

    @Query("SELECT * FROM udhaar_ledger WHERE customerId = :customerId ORDER BY date DESC")
    fun getLedgerForCustomer(customerId: Int): Flow<List<UdhaarLedgerEntity>>

    /**
     * Spec Phase 5 / U1-3 — ledger view enriched with the bill number for CREDIT rows
     * (PAYMENT rows have saleId = NULL; LEFT JOIN keeps them).
     */
    @Query(
        """
        SELECT u.id as id, u.customerId as customerId, u.saleId as saleId,
               u.amount as amount, u.type as type, u.date as date, u.notes as notes,
               s.billNumber as billNumber
        FROM udhaar_ledger u
        LEFT JOIN sales s ON u.saleId = s.id
        WHERE u.customerId = :customerId
        ORDER BY u.date DESC
        """
    )
    fun getLedgerWithBills(customerId: Int): Flow<List<LedgerEntryWithBill>>

    @Insert
    suspend fun insert(entry: UdhaarLedgerEntity)
}

/**
 * Projection used by [UdhaarDao.getLedgerWithBills]. `billNumber` is null for PAYMENT rows.
 */
data class LedgerEntryWithBill(
    val id: Int,
    val customerId: Int,
    val saleId: Int?,
    val amount: Double,
    val type: String,
    val date: Long,
    val notes: String,
    val billNumber: String?
)

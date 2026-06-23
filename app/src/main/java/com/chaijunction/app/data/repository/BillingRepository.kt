package com.chaijunction.app.data.repository

import androidx.room.withTransaction
import com.chaijunction.app.data.db.AppDatabase
import com.chaijunction.app.data.db.dao.CustomerDao
import com.chaijunction.app.data.db.dao.SaleDao
import com.chaijunction.app.data.db.dao.SaleLineDetails
import com.chaijunction.app.data.db.dao.SaleWithItems
import com.chaijunction.app.data.db.dao.SettingsDao
import com.chaijunction.app.data.db.dao.UdhaarDao
import com.chaijunction.app.data.db.entities.AppSettingsEntity
import com.chaijunction.app.data.db.entities.SaleEntity
import com.chaijunction.app.data.db.entities.SaleItemEntity
import com.chaijunction.app.data.db.entities.UdhaarLedgerEntity
import com.chaijunction.app.data.settings.SettingsKeys
import com.chaijunction.app.domain.model.CartLineItem
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Spec Section 4.3 — BillingRepository.
 *
 * Wraps: SaleDao, InventoryRepository, SettingsDao, CustomerDao, UdhaarDao.
 * AppDatabase is additionally injected for `db.withTransaction` (see PurchaseRepository note).
 *
 * Bill numbers are atomic — read NEXT_BILL_NUMBER, format, increment, all inside one transaction
 * (spec Section 7 — Billing rule).
 */
@Singleton
class BillingRepository @Inject constructor(
    private val db: AppDatabase,
    private val saleDao: SaleDao,
    private val inventoryRepository: InventoryRepository,
    private val settingsDao: SettingsDao,
    private val customerDao: CustomerDao,
    private val udhaarDao: UdhaarDao
) {

    // ---------- Reads ----------

    fun getAllSales(): Flow<List<SaleWithItems>> = saleDao.getAllSales()

    fun getSalesByDateRange(from: Long, to: Long): Flow<List<SaleWithItems>> =
        saleDao.getSalesByDateRange(from, to)

    suspend fun getSaleByBillNumber(billNumber: String) = saleDao.getSaleByBillNumber(billNumber)

    suspend fun getSaleLines(saleId: Int): List<SaleLineDetails> = saleDao.getSaleLines(saleId)

    suspend fun getCustomerById(id: Int) = customerDao.getById(id)

    // ---------- Save bill ----------

    /**
     * Spec Section 4.3 — TRANSACTION:
     *   1. Read BILL_PREFIX and NEXT_BILL_NUMBER from settings
     *   2. billNumber = "$prefix-${number.padStart(4,'0')}"
     *   3. Compute totals (subtotal, gstTotal, grandTotal)
     *      - gst per item = sellingPrice * qty * (gstRate / 100)
     *      - grandTotal   = subtotal + gstTotal - discount
     *   4. Insert SaleEntity → saleId
     *   5. For each cartItem: insert SaleItemEntity (price+gstRate snapshots) and
     *      inventoryRepository.addStockOut(variantId, qty, "SALE", saleId)
     *   6. Increment NEXT_BILL_NUMBER in settings
     *   7. If isUdhaar && customerId != null:
     *      a. Insert UdhaarLedgerEntity(customerId, saleId, grandTotal, type="CREDIT")
     *      b. customerDao.adjustOutstanding(customerId, +grandTotal)
     *
     * Returns the saved billNumber (e.g. "INV-0001") for navigation/preview.
     *
     * Default fallbacks mirror Section 2.1 (prefix="INV", next="1") in case the row is somehow
     * missing — `SettingsRepository.initDefaults()` (D1-7) seeds them on first launch anyway.
     */
    suspend fun saveBill(
        cartItems: List<CartLineItem>,
        customerId: Int?,
        isUdhaar: Boolean,
        discount: Double
    ): String = db.withTransaction {
        // 1 — read settings (with spec defaults if missing)
        val prefix = settingsDao.get(SettingsKeys.BILL_PREFIX) ?: "INV"
        val nextNumberStr = settingsDao.get(SettingsKeys.NEXT_BILL_NUMBER) ?: "1"
        val nextNumber = nextNumberStr.toIntOrNull() ?: 1

        // 2 — format
        val billNumber = "$prefix-${nextNumber.toString().padStart(4, '0')}"

        // 3 — totals
        val subtotal = cartItems.sumOf { it.sellingPrice * it.qty }
        val gstTotal = cartItems.sumOf { it.sellingPrice * it.qty * (it.gstRate / 100.0) }
        val grandTotal = subtotal + gstTotal - discount

        // 4 — sale row
        val saleId = saleDao.insertSale(
            SaleEntity(
                billNumber = billNumber,
                customerId = customerId,
                total = grandTotal,
                gstTotal = gstTotal,
                discount = discount,
                isUdhaar = isUdhaar && customerId != null
            )
        ).toInt()

        // 5 — sale items + stock out
        for (line in cartItems) {
            saleDao.insertSaleItem(
                SaleItemEntity(
                    saleId = saleId,
                    variantId = line.variantId,
                    qty = line.qty,
                    sellingPrice = line.sellingPrice,
                    gstRate = line.gstRate
                )
            )
            inventoryRepository.addStockOut(
                variantId = line.variantId,
                qty = line.qty,
                reason = "SALE",
                refId = saleId
            )
        }

        // 6 — increment NEXT_BILL_NUMBER
        settingsDao.set(
            AppSettingsEntity(
                key = SettingsKeys.NEXT_BILL_NUMBER,
                value = (nextNumber + 1).toString()
            )
        )

        // 7 — udhaar bookkeeping
        if (isUdhaar && customerId != null) {
            udhaarDao.insert(
                UdhaarLedgerEntity(
                    customerId = customerId,
                    saleId = saleId,
                    amount = grandTotal,
                    type = "CREDIT"
                )
            )
            customerDao.adjustOutstanding(customerId, grandTotal)
        }

        billNumber
    }
}

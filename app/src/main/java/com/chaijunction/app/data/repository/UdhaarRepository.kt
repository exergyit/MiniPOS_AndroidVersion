package com.chaijunction.app.data.repository

import androidx.room.withTransaction
import com.chaijunction.app.data.db.AppDatabase
import com.chaijunction.app.data.db.dao.CustomerDao
import com.chaijunction.app.data.db.dao.LedgerEntryWithBill
import com.chaijunction.app.data.db.dao.UdhaarDao
import com.chaijunction.app.data.db.entities.CustomerEntity
import com.chaijunction.app.data.db.entities.UdhaarLedgerEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Spec Section 4.4 — UdhaarRepository.
 *
 * Wraps: UdhaarDao, CustomerDao. AppDatabase injected for `db.withTransaction`.
 */
@Singleton
class UdhaarRepository @Inject constructor(
    private val db: AppDatabase,
    private val udhaarDao: UdhaarDao,
    private val customerDao: CustomerDao
) {

    // ---------- Customers ----------

    fun getAllCustomers(): Flow<List<CustomerEntity>> = customerDao.getAllCustomers()

    fun searchCustomers(query: String): Flow<List<CustomerEntity>> =
        customerDao.searchCustomers(query)

    /** Spec Section 4.4 — `addCustomer(name, phone)`. */
    suspend fun addCustomer(name: String, phone: String): Long =
        customerDao.insert(CustomerEntity(name = name, phone = phone))

    // ---------- Ledger ----------

    fun getLedgerForCustomer(customerId: Int): Flow<List<UdhaarLedgerEntity>> =
        udhaarDao.getLedgerForCustomer(customerId)

    fun getLedgerWithBills(customerId: Int): Flow<List<LedgerEntryWithBill>> =
        udhaarDao.getLedgerWithBills(customerId)

    suspend fun getCustomerById(id: Int) = customerDao.getById(id)

    /**
     * Spec Section 4.4 — TRANSACTION:
     *   1. Insert UdhaarLedgerEntity(customerId, saleId=null, amount, type="PAYMENT", notes)
     *   2. customerDao.adjustOutstanding(customerId, -amount)
     *
     * Section 7 — Udhaar rule: totalOutstanding must never go below 0; validate before recording
     * a payment. Throw so the caller's UI surfaces the error and the transaction rolls back.
     */
    suspend fun recordPayment(customerId: Int, amount: Double, notes: String) = db.withTransaction {
        val customer = customerDao.getById(customerId)
            ?: error("Customer id=$customerId does not exist")
        check(amount <= customer.totalOutstanding) {
            "Payment ${amount} exceeds outstanding ${customer.totalOutstanding} for customer id=$customerId"
        }
        udhaarDao.insert(
            UdhaarLedgerEntity(
                customerId = customerId,
                saleId = null,
                amount = amount,
                type = "PAYMENT",
                notes = notes
            )
        )
        customerDao.adjustOutstanding(customerId, -amount)
    }
}

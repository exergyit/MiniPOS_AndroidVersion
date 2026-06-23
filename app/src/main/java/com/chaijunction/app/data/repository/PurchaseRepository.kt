package com.chaijunction.app.data.repository

import androidx.room.withTransaction
import com.chaijunction.app.data.db.AppDatabase
import com.chaijunction.app.data.db.dao.PurchaseDao
import com.chaijunction.app.data.db.dao.PurchaseWithItems
import com.chaijunction.app.data.db.dao.SupplierDao
import com.chaijunction.app.data.db.entities.PurchaseEntity
import com.chaijunction.app.data.db.entities.PurchaseItemEntity
import com.chaijunction.app.data.db.entities.SupplierEntity
import com.chaijunction.app.domain.model.PurchaseLineItem
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Spec Section 4.2 — PurchaseRepository.
 *
 * Wraps: PurchaseDao, SupplierDao, InventoryRepository.
 *
 * `AppDatabase` is also injected so that `savePurchase` can use `db.withTransaction { }` per spec
 * rule 9 ("Purchase save... is multi-step — wrap in withTransaction"). Spec doesn't list AppDatabase
 * in the wrap, but `withTransaction` is an extension on RoomDatabase and there is no other way to
 * obtain a Room transaction context from a repository.
 */
@Singleton
class PurchaseRepository @Inject constructor(
    private val db: AppDatabase,
    private val purchaseDao: PurchaseDao,
    private val supplierDao: SupplierDao,
    private val inventoryRepository: InventoryRepository
) {

    // ---------- Suppliers ----------

    fun getAllSuppliers(): Flow<List<SupplierEntity>> = supplierDao.getAllSuppliers()

    suspend fun addSupplier(supplier: SupplierEntity): Long = supplierDao.insert(supplier)

    suspend fun updateSupplier(supplier: SupplierEntity) = supplierDao.update(supplier)

    suspend fun deleteSupplier(supplier: SupplierEntity) = supplierDao.delete(supplier)

    // ---------- Purchases ----------

    fun getAllPurchases(): Flow<List<PurchaseWithItems>> = purchaseDao.getAllPurchases()

    /**
     * Spec Section 4.2 — TRANSACTION:
     *   1. Insert PurchaseEntity → get purchaseId
     *   2. For each lineItem:
     *      a. Insert PurchaseItemEntity(purchaseId, variantId, qty, costPrice)
     *      b. Call inventoryRepository.addStockIn(variantId, qty, "PURCHASE", purchaseId)
     *
     * Total is computed as sum(qty * costPrice) and stored on PurchaseEntity.total.
     * Returns the new purchaseId.
     */
    suspend fun savePurchase(
        supplierId: Int?,
        date: Long,
        notes: String,
        lineItems: List<PurchaseLineItem>
    ): Int = db.withTransaction {
        val total = lineItems.sumOf { it.qty * it.costPrice }
        val purchaseId = purchaseDao.insertPurchase(
            PurchaseEntity(
                supplierId = supplierId,
                date = date,
                total = total,
                notes = notes
            )
        ).toInt()

        for (line in lineItems) {
            purchaseDao.insertPurchaseItem(
                PurchaseItemEntity(
                    purchaseId = purchaseId,
                    variantId = line.variantId,
                    qty = line.qty,
                    costPrice = line.costPrice
                )
            )
            inventoryRepository.addStockIn(
                variantId = line.variantId,
                qty = line.qty,
                reason = "PURCHASE",
                refId = purchaseId
            )
        }

        purchaseId
    }
}

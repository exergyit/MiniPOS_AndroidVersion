package com.chaijunction.app.data.repository

import com.chaijunction.app.data.db.dao.CategoryDao
import com.chaijunction.app.data.db.dao.InventoryDao
import com.chaijunction.app.data.db.dao.InventoryWithDetails
import com.chaijunction.app.data.db.dao.ItemDao
import com.chaijunction.app.data.db.dao.ItemVariantDao
import com.chaijunction.app.data.db.entities.CategoryEntity
import com.chaijunction.app.data.db.entities.InventoryEntity
import com.chaijunction.app.data.db.entities.InventoryLogEntity
import com.chaijunction.app.data.db.entities.ItemEntity
import com.chaijunction.app.data.db.entities.ItemVariantEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Spec Section 4.1 — InventoryRepository.
 *
 * Wraps: ItemDao, ItemVariantDao, InventoryDao, CategoryDao.
 *
 * Threading note: every Room `suspend fun` here is dispatched on Room's internal IO executor
 * (the contract of room-ktx coroutine DAOs). Spec rule "all DB calls on Dispatchers.IO" is therefore
 * honoured without an outer `withContext(Dispatchers.IO)`. We deliberately do NOT add one because
 * `addStockIn` / `addStockOut` are also called from inside `db.withTransaction { }` blocks in
 * PurchaseRepository / BillingRepository, and switching dispatchers inside a Room transaction
 * silently breaks atomicity (Room ties the transaction to a single coroutine context).
 */
@Singleton
class InventoryRepository @Inject constructor(
    private val itemDao: ItemDao,
    private val itemVariantDao: ItemVariantDao,
    private val inventoryDao: InventoryDao,
    private val categoryDao: CategoryDao
) {

    // ---------- Reads (Flow) ----------

    fun getAllActiveItems(): Flow<List<ItemEntity>> = itemDao.getAllActiveItems()

    fun searchItems(query: String): Flow<List<ItemEntity>> = itemDao.searchItems(query)

    fun getInventoryWithDetails(): Flow<List<InventoryWithDetails>> =
        inventoryDao.getAllInventoryWithDetails()

    fun getLowStockItems(): Flow<List<InventoryWithDetails>> = inventoryDao.getLowStockItems()

    fun getAllCategories(): Flow<List<CategoryEntity>> = categoryDao.getAllCategories()

    fun getVariantsForItem(itemId: Int): Flow<List<ItemVariantEntity>> =
        itemVariantDao.getVariantsForItem(itemId)

    suspend fun getItemById(id: Int): ItemEntity? = itemDao.getById(id)

    suspend fun getVariantById(id: Int): ItemVariantEntity? = itemVariantDao.getById(id)

    suspend fun updateItem(item: ItemEntity) = itemDao.update(item)

    suspend fun updateVariant(variant: ItemVariantEntity) = itemVariantDao.update(variant)

    suspend fun softDeleteVariant(id: Int) = itemVariantDao.softDelete(id)

    suspend fun getInventoryByVariant(variantId: Int) = inventoryDao.getByVariantId(variantId)

    // ---------- Items / variants ----------

    /** Spec Section 4.1 — `addItem(name, categoryId, gstRate, imagePath, reorderLevel)`. */
    suspend fun addItem(
        name: String,
        categoryId: Int?,
        gstRate: Double,
        imagePath: String?,
        reorderLevel: Int
    ): Long = itemDao.insert(
        ItemEntity(
            name = name,
            categoryId = categoryId,
            gstRate = gstRate,
            imagePath = imagePath,
            reorderLevel = reorderLevel
        )
    )

    /**
     * Spec Section 4.1 — `addVariant(itemId, label, unit, sellingPrice)`.
     *
     * Also creates the matching InventoryEntity with quantity=0, per Section 7 — Inventory rule:
     * "InventoryEntity for a variant is always created (with qty=0) when a variant is added,
     * even if never purchased." Enforcing the invariant at the data layer keeps screen code (I1-3
     * Add Item) trivial and prevents orphan variants.
     *
     * Returns the new variantId (Long from autoGenerate).
     */
    suspend fun addVariant(
        itemId: Int,
        label: String,
        unit: String,
        sellingPrice: Double
    ): Long {
        val variantId = itemVariantDao.insert(
            ItemVariantEntity(
                itemId = itemId,
                label = label,
                unit = unit,
                sellingPrice = sellingPrice
            )
        )
        inventoryDao.insert(
            InventoryEntity(variantId = variantId.toInt(), quantity = 0.0)
        )
        return variantId
    }

    suspend fun softDeleteItem(id: Int) = itemDao.softDelete(id)

    // ---------- Stock movements ----------

    /**
     * Spec Section 4.1: stock IN.
     *  → inventoryDao.adjustQuantity(+qty)
     *  → inserts InventoryLogEntity(reason, changeQty=+qty, refId)
     */
    suspend fun addStockIn(variantId: Int, qty: Double, reason: String, refId: Int?) {
        inventoryDao.adjustQuantity(variantId, qty)
        inventoryDao.insertLog(
            InventoryLogEntity(
                variantId = variantId,
                changeQty = qty,
                reason = reason,
                refId = refId
            )
        )
    }

    /**
     * Spec Section 4.1: stock OUT.
     *  → inventoryDao.adjustQuantity(-qty)
     *  → inserts InventoryLogEntity(reason, changeQty=-qty, refId)
     *
     * Section 7 — Inventory: "Stock can never go below 0. Before addStockOut, check current quantity.
     * If qty > currentQuantity, show error 'Insufficient stock'." Throw here so the surrounding
     * transaction (e.g. BillingRepository.saveBill) rolls back; the UI catches and renders the message.
     */
    suspend fun addStockOut(variantId: Int, qty: Double, reason: String, refId: Int?) {
        val current = inventoryDao.getByVariantId(variantId)?.quantity ?: 0.0
        check(qty <= current) {
            "Insufficient stock for variantId=$variantId (have=$current, requested=$qty)"
        }
        inventoryDao.adjustQuantity(variantId, -qty)
        inventoryDao.insertLog(
            InventoryLogEntity(
                variantId = variantId,
                changeQty = -qty,
                reason = reason,
                refId = refId
            )
        )
    }

    // ---------- Categories ----------

    suspend fun addCategory(category: CategoryEntity): Long = categoryDao.insert(category)

    suspend fun updateCategory(category: CategoryEntity) = categoryDao.update(category)

    suspend fun deleteCategory(category: CategoryEntity) = categoryDao.delete(category)
}

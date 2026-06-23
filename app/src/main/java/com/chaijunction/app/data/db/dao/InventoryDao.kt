package com.chaijunction.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.chaijunction.app.data.db.entities.InventoryEntity
import com.chaijunction.app.data.db.entities.InventoryLogEntity
import kotlinx.coroutines.flow.Flow

/**
 * Projection of an inventory row joined to its variant + item, used by Section 3.4 queries
 * (`getAllInventoryWithDetails`, `getLowStockItems`).
 *
 * Columns map directly to SELECT output:
 *   - `i.*`          → id, variantId, quantity, lastUpdated (InventoryEntity columns)
 *   - `iv.label`     → label
 *   - `iv.unit`      → unit
 *   - `it.name`      → itemName (aliased)
 *   - `it.reorderLevel` → reorderLevel
 */
data class InventoryWithDetails(
    val id: Int,
    val variantId: Int,
    val quantity: Double,
    val lastUpdated: Long,
    val label: String,
    val unit: String,
    val itemId: Int,
    val itemName: String,
    val reorderLevel: Int
)

// Spec Section 3.4
@Dao
interface InventoryDao {

    @Query("SELECT * FROM inventory WHERE variantId = :variantId")
    suspend fun getByVariantId(variantId: Int): InventoryEntity?

    @Query(
        """
        SELECT i.*, iv.label, iv.unit, it.id as itemId, it.name as itemName, it.reorderLevel
        FROM inventory i
        JOIN item_variants iv ON i.variantId = iv.id
        JOIN items it ON iv.itemId = it.id
        WHERE it.isActive = 1 AND iv.isActive = 1
        ORDER BY it.name ASC
        """
    )
    fun getAllInventoryWithDetails(): Flow<List<InventoryWithDetails>>

    @Query(
        """
        SELECT i.*, iv.label, iv.unit, it.id as itemId, it.name as itemName, it.reorderLevel
        FROM inventory i
        JOIN item_variants iv ON i.variantId = iv.id
        JOIN items it ON iv.itemId = it.id
        WHERE i.quantity <= it.reorderLevel AND it.isActive = 1
        """
    )
    fun getLowStockItems(): Flow<List<InventoryWithDetails>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(inventory: InventoryEntity)

    @Query(
        "UPDATE inventory SET quantity = quantity + :delta, lastUpdated = :ts WHERE variantId = :variantId"
    )
    suspend fun adjustQuantity(
        variantId: Int,
        delta: Double,
        ts: Long = System.currentTimeMillis()
    )

    @Insert
    suspend fun insertLog(log: InventoryLogEntity)
}

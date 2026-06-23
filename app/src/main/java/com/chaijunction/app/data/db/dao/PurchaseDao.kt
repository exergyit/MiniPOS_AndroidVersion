package com.chaijunction.app.data.db.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import com.chaijunction.app.data.db.entities.PurchaseEntity
import com.chaijunction.app.data.db.entities.PurchaseItemEntity
import kotlinx.coroutines.flow.Flow

// Spec Section 3.6 — Room @Relation: PurchaseEntity with its PurchaseItemEntity list.
data class PurchaseWithItems(
    @Embedded val purchase: PurchaseEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "purchaseId"
    )
    val items: List<PurchaseItemEntity>
)

// Spec Section 3.6
@Dao
interface PurchaseDao {

    @Transaction
    @Query("SELECT * FROM purchases ORDER BY date DESC")
    fun getAllPurchases(): Flow<List<PurchaseWithItems>>

    @Insert
    suspend fun insertPurchase(purchase: PurchaseEntity): Long

    @Insert
    suspend fun insertPurchaseItem(item: PurchaseItemEntity)
}

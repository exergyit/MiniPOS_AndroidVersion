package com.chaijunction.app.data.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

// Spec Section 2.1
@Entity(tableName = "inventory_log")
data class InventoryLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val variantId: Int,
    val changeQty: Double,  // positive = stock IN, negative = stock OUT
    val reason: String,     // "PURCHASE" | "SALE" | "MANUAL_ADJUST"
    val refId: Int? = null, // Purchases.id or Sales.id
    val timestamp: Long = System.currentTimeMillis()
)

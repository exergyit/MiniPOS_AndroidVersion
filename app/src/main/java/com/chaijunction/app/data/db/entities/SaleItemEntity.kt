package com.chaijunction.app.data.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

// Spec Section 2.1
@Entity(tableName = "sale_items")
data class SaleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val saleId: Int,
    val variantId: Int,
    val qty: Double,
    val sellingPrice: Double,   // SNAPSHOT of price at time of sale
    val gstRate: Double         // SNAPSHOT of GST rate at time of sale
)

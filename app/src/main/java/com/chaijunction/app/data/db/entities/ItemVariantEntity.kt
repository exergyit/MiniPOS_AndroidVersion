package com.chaijunction.app.data.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

// Spec Section 2.1
@Entity(
    tableName = "item_variants",
    foreignKeys = [ForeignKey(
        entity = ItemEntity::class,
        parentColumns = ["id"],
        childColumns = ["itemId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class ItemVariantEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val itemId: Int,
    val label: String,          // e.g. "1 kg", "500 ml", "1 piece"
    val unit: String,           // "kg" | "litre" | "piece" | "packet" | "dozen"
    val sellingPrice: Double,   // current MRP/selling price
    val isActive: Boolean = true
)

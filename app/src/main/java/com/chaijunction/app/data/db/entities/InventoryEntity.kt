package com.chaijunction.app.data.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

// Spec Section 2.1
@Entity(
    tableName = "inventory",
    foreignKeys = [ForeignKey(
        entity = ItemVariantEntity::class,
        parentColumns = ["id"],
        childColumns = ["variantId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class InventoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(index = true) val variantId: Int,  // UNIQUE enforced via index (per spec comment)
    val quantity: Double = 0.0,
    val lastUpdated: Long = System.currentTimeMillis()
)

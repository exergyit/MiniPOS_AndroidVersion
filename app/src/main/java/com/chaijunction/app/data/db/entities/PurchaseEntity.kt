package com.chaijunction.app.data.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

// Spec Section 2.1
@Entity(
    tableName = "purchases",
    foreignKeys = [ForeignKey(
        entity = SupplierEntity::class,
        parentColumns = ["id"],
        childColumns = ["supplierId"],
        onDelete = ForeignKey.SET_NULL
    )]
)
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val supplierId: Int?,
    val date: Long = System.currentTimeMillis(),
    val total: Double,
    val notes: String = ""
)

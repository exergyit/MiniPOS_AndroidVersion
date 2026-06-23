package com.chaijunction.app.data.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

// Spec Section 2.1
@Entity(
    tableName = "sales",
    foreignKeys = [ForeignKey(
        entity = CustomerEntity::class,
        parentColumns = ["id"],
        childColumns = ["customerId"],
        onDelete = ForeignKey.SET_NULL
    )]
)
data class SaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val billNumber: String,             // e.g. "INV-0001" — unique, never resets
    val customerId: Int? = null,        // NULL = walk-in customer
    val total: Double,
    val gstTotal: Double,
    val discount: Double = 0.0,
    val date: Long = System.currentTimeMillis(),
    val isUdhaar: Boolean = false       // true only if customerId != null
)

package com.chaijunction.app.data.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

// Spec Section 2.1
@Entity(tableName = "udhaar_ledger")
data class UdhaarLedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val customerId: Int,
    val saleId: Int? = null,    // NULL for repayment entries
    val amount: Double,
    val type: String,           // "CREDIT" | "PAYMENT"
    val date: Long = System.currentTimeMillis(),
    val notes: String = ""
)

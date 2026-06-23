package com.chaijunction.app.data.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey

// Spec Section 2.1
@Entity(
    tableName = "items",
    foreignKeys = [ForeignKey(
        entity = CategoryEntity::class,
        parentColumns = ["id"],
        childColumns = ["categoryId"],
        onDelete = ForeignKey.SET_NULL
    )]
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val categoryId: Int?,
    val gstRate: Double = 0.0,     // per-item GST %: 0, 5, 12, 18, 28
    val imagePath: String? = null, // absolute local path to WebP thumbnail
    val reorderLevel: Int = 5,     // alert when stock <= this
    val isActive: Boolean = true   // soft delete
)

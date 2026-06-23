package com.chaijunction.app.data.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

// Spec Section 2.1
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val iconName: String = "" // Material icon name string, optional
)

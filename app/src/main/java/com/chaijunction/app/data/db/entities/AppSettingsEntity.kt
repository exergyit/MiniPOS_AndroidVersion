package com.chaijunction.app.data.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

// Spec Section 2.1
@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val key: String,
    val value: String
)

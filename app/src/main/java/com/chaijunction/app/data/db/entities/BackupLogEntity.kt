package com.chaijunction.app.data.db.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

// Spec Section 2.1
@Entity(tableName = "backup_log")
data class BackupLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String,          // "SUCCESS" | "FAILED" | "IN_PROGRESS"
    val driveFileId: String = "",
    val driveFileName: String = "",
    val backupSizeBytes: Long = 0L
)

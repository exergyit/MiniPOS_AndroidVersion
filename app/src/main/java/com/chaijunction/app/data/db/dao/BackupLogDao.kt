package com.chaijunction.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.chaijunction.app.data.db.entities.BackupLogEntity
import kotlinx.coroutines.flow.Flow

// Spec Section 3.10
@Dao
interface BackupLogDao {

    @Query("SELECT * FROM backup_log ORDER BY timestamp DESC LIMIT 10")
    fun getRecentLogs(): Flow<List<BackupLogEntity>>

    @Query("SELECT * FROM backup_log WHERE status = 'SUCCESS' ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLastSuccessfulBackup(): BackupLogEntity?

    @Insert
    suspend fun insert(log: BackupLogEntity): Long

    @Query(
        "UPDATE backup_log SET status = :status, driveFileId = :fileId, " +
            "driveFileName = :fileName, backupSizeBytes = :size WHERE id = :id"
    )
    suspend fun updateLog(
        id: Int,
        status: String,
        fileId: String,
        fileName: String,
        size: Long
    )
}

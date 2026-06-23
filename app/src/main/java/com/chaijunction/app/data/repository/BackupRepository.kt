package com.chaijunction.app.data.repository

import com.chaijunction.app.data.db.dao.BackupLogDao
import com.chaijunction.app.data.db.dao.SettingsDao
import com.chaijunction.app.data.db.entities.BackupLogEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/**
 * Spec Section 4.7 — BackupRepository.
 *
 * Wraps: BackupLogDao, SettingsDao. SettingsDao is injected per spec even though no method below
 * touches it directly — the BackupWorker (Phase 6 / BK1-4) will need it via this repo to read
 * BACKUP_FREQUENCY_HOURS and write LAST_BACKUP_TIMESTAMP. Keeping it on the constructor now so the
 * Hilt graph in D1-5 already has the wiring.
 */
@Singleton
class BackupRepository @Inject constructor(
    private val backupLogDao: BackupLogDao,
    @Suppress("unused") private val settingsDao: SettingsDao
) {

    fun getRecentLogs(): Flow<List<BackupLogEntity>> = backupLogDao.getRecentLogs()

    suspend fun getLastSuccessfulBackup(): BackupLogEntity? = backupLogDao.getLastSuccessfulBackup()

    /** Spec Section 4.7 — `insertLog(status): Long`. Returns the new log id. */
    suspend fun insertLog(status: String): Long =
        backupLogDao.insert(BackupLogEntity(status = status))

    /** Spec Section 4.7 — `updateLog(id, status, fileId, fileName, size)`. */
    suspend fun updateLog(
        id: Int,
        status: String,
        fileId: String,
        fileName: String,
        size: Long
    ) = backupLogDao.updateLog(id, status, fileId, fileName, size)
}

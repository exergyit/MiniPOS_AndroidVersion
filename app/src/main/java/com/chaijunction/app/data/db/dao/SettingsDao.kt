package com.chaijunction.app.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.chaijunction.app.data.db.entities.AppSettingsEntity

// Spec Section 3.11. `key` is backtick-quoted in SQL because it is a sqlite reserved word.
@Dao
interface SettingsDao {

    @Query("SELECT value FROM app_settings WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun set(setting: AppSettingsEntity)

    @Query("SELECT * FROM app_settings")
    suspend fun getAll(): List<AppSettingsEntity>
}

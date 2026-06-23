package com.chaijunction.app.data.repository

import com.chaijunction.app.data.db.dao.SettingsDao
import com.chaijunction.app.data.db.entities.AppSettingsEntity
import com.chaijunction.app.data.settings.SettingsKeys
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Spec Section 4.6 — SettingsRepository.
 *
 * Wraps: SettingsDao.
 *
 * Default values mirror Section 2.1's app_settings seed list (8 keys), referenced via
 * [SettingsKeys] constants from D1-6.
 */
@Singleton
class SettingsRepository @Inject constructor(
    private val settingsDao: SettingsDao
) {

    suspend fun get(key: String): String? = settingsDao.get(key)

    suspend fun set(key: String, value: String) =
        settingsDao.set(AppSettingsEntity(key = key, value = value))

    suspend fun getAll(): Map<String, String> =
        settingsDao.getAll().associate { it.key to it.value }

    /**
     * Spec Section 4.6 / Section 7 — Settings rule:
     * "initDefaults() is called on every app launch but only writes keys that don't already exist
     *  (use INSERT OR IGNORE semantics)."
     *
     * We implement that explicitly: read each key, only insert if absent. Avoids clobbering
     * user-edited values such as SHOP_NAME or NEXT_BILL_NUMBER.
     */
    suspend fun initDefaults() {
        DEFAULTS.forEach { (key, value) ->
            if (settingsDao.get(key) == null) {
                settingsDao.set(AppSettingsEntity(key = key, value = value))
            }
        }
    }

    private companion object {
        // Section 2.1 — app_settings seed values.
        val DEFAULTS: Map<String, String> = mapOf(
            SettingsKeys.SHOP_NAME              to "My Shop",
            SettingsKeys.GST_NUMBER             to "",
            SettingsKeys.BILL_PREFIX            to "INV",
            SettingsKeys.NEXT_BILL_NUMBER       to "1",
            SettingsKeys.DEFAULT_GST_RATE       to "5",
            SettingsKeys.BACKUP_FREQUENCY_HOURS to "24",
            SettingsKeys.LAST_BACKUP_TIMESTAMP  to "0",
            SettingsKeys.GOOGLE_ACCOUNT_EMAIL   to ""
        )
    }
}

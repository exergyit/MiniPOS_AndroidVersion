package com.chaijunction.app.data.settings

/**
 * Spec Section 2.1 — `app_settings` keys (D1-6).
 *
 * Centralised so SettingsRepository, BillingRepository, BackupWorker, and any future settings UI
 * all reference the same string. Defaults live in `SettingsRepository.DEFAULTS` and are seeded by
 * `SettingsRepository.initDefaults()` on app start (D1-7).
 */
object SettingsKeys {
    const val SHOP_NAME              = "SHOP_NAME"
    const val GST_NUMBER             = "GST_NUMBER"
    const val BILL_PREFIX            = "BILL_PREFIX"
    const val NEXT_BILL_NUMBER       = "NEXT_BILL_NUMBER"
    const val DEFAULT_GST_RATE       = "DEFAULT_GST_RATE"
    const val BACKUP_FREQUENCY_HOURS = "BACKUP_FREQUENCY_HOURS"
    const val LAST_BACKUP_TIMESTAMP  = "LAST_BACKUP_TIMESTAMP"
    const val GOOGLE_ACCOUNT_EMAIL   = "GOOGLE_ACCOUNT_EMAIL"
}

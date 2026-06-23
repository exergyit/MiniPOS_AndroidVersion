package com.chaijunction.app.di

import android.content.Context
import androidx.room.Room
import com.chaijunction.app.data.db.AppDatabase
import com.chaijunction.app.data.db.dao.BackupLogDao
import com.chaijunction.app.data.db.dao.CategoryDao
import com.chaijunction.app.data.db.dao.CustomerDao
import com.chaijunction.app.data.db.dao.InventoryDao
import com.chaijunction.app.data.db.dao.ItemDao
import com.chaijunction.app.data.db.dao.ItemVariantDao
import com.chaijunction.app.data.db.dao.PurchaseDao
import com.chaijunction.app.data.db.dao.SaleDao
import com.chaijunction.app.data.db.dao.SettingsDao
import com.chaijunction.app.data.db.dao.SupplierDao
import com.chaijunction.app.data.db.dao.UdhaarDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Application-wide singletons. Spec Section 2.2 + D1-4.
 *
 * Database file name: `chai_junction.db` (renamed from spec's `kirana_dukaan.db`).
 * No migrations needed at version 1 — `exportSchema = true` is configured via
 * KSP arg `room.schemaLocation = app/schemas` in app/build.gradle.kts.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    private const val DATABASE_NAME = "chai_junction.db"

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            DATABASE_NAME
        ).build()
    }

    @Provides fun provideCategoryDao(db: AppDatabase): CategoryDao         = db.categoryDao()
    @Provides fun provideItemDao(db: AppDatabase): ItemDao                 = db.itemDao()
    @Provides fun provideItemVariantDao(db: AppDatabase): ItemVariantDao   = db.itemVariantDao()
    @Provides fun provideInventoryDao(db: AppDatabase): InventoryDao       = db.inventoryDao()
    @Provides fun provideSupplierDao(db: AppDatabase): SupplierDao         = db.supplierDao()
    @Provides fun providePurchaseDao(db: AppDatabase): PurchaseDao         = db.purchaseDao()
    @Provides fun provideCustomerDao(db: AppDatabase): CustomerDao         = db.customerDao()
    @Provides fun provideSaleDao(db: AppDatabase): SaleDao                 = db.saleDao()
    @Provides fun provideUdhaarDao(db: AppDatabase): UdhaarDao             = db.udhaarDao()
    @Provides fun provideBackupLogDao(db: AppDatabase): BackupLogDao       = db.backupLogDao()
    @Provides fun provideSettingsDao(db: AppDatabase): SettingsDao         = db.settingsDao()
}

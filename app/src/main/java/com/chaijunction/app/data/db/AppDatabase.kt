package com.chaijunction.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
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
import com.chaijunction.app.data.db.entities.AppSettingsEntity
import com.chaijunction.app.data.db.entities.BackupLogEntity
import com.chaijunction.app.data.db.entities.CategoryEntity
import com.chaijunction.app.data.db.entities.CustomerEntity
import com.chaijunction.app.data.db.entities.InventoryEntity
import com.chaijunction.app.data.db.entities.InventoryLogEntity
import com.chaijunction.app.data.db.entities.ItemEntity
import com.chaijunction.app.data.db.entities.ItemVariantEntity
import com.chaijunction.app.data.db.entities.PurchaseEntity
import com.chaijunction.app.data.db.entities.PurchaseItemEntity
import com.chaijunction.app.data.db.entities.SaleEntity
import com.chaijunction.app.data.db.entities.SaleItemEntity
import com.chaijunction.app.data.db.entities.SupplierEntity
import com.chaijunction.app.data.db.entities.UdhaarLedgerEntity

// Spec Section 2.2. Singleton built via Hilt in D1-4. DB file name: chai_junction.db (per rename).
@Database(
    entities = [
        CategoryEntity::class, ItemEntity::class, ItemVariantEntity::class,
        InventoryEntity::class, InventoryLogEntity::class,
        SupplierEntity::class, PurchaseEntity::class, PurchaseItemEntity::class,
        CustomerEntity::class, SaleEntity::class, SaleItemEntity::class,
        UdhaarLedgerEntity::class, BackupLogEntity::class, AppSettingsEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun itemDao(): ItemDao
    abstract fun itemVariantDao(): ItemVariantDao
    abstract fun inventoryDao(): InventoryDao
    abstract fun supplierDao(): SupplierDao
    abstract fun purchaseDao(): PurchaseDao
    abstract fun customerDao(): CustomerDao
    abstract fun saleDao(): SaleDao
    abstract fun udhaarDao(): UdhaarDao
    abstract fun backupLogDao(): BackupLogDao
    abstract fun settingsDao(): SettingsDao
}

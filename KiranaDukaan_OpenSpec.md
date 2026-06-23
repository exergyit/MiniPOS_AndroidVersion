# Kirana Dukaan — Open Specification & LLM Task List
> **Version:** 1.0 MVP | **Platform:** Android (Kotlin + Jetpack Compose) | **Mode:** Offline-First

---

## HOW TO USE THIS DOCUMENT

This file is the single source of truth for the LLM (Cursor/Claude) building this app.
- Read **Section 1–4** fully before writing any code.
- Implement tasks **in the exact phase order listed** — later phases depend on earlier ones.
- Each task block contains: goal, inputs, outputs, exact logic, and edge cases.
- Never skip a task. Never reorder phases. Never invent schema fields not listed here.

---

## SECTION 1 — PROJECT CONFIGURATION

### 1.1 App Identity
```
App Name:         Kirana Dukaan
Package Name:     com.kiranaDukaan.app
Min SDK:          21 (Android 5.0 Lollipop)
Target SDK:       34
Language:         Kotlin
UI:               Jetpack Compose + Material 3
Architecture:     MVVM + Repository Pattern
```

### 1.2 Gradle Dependencies
Add exactly these to `build.gradle.kts (app)`:

```kotlin
// Core
implementation("androidx.core:core-ktx:1.12.0")
implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
implementation("androidx.activity:activity-compose:1.8.2")

// Compose BOM
implementation(platform("androidx.compose:compose-bom:2024.02.00"))
implementation("androidx.compose.ui:ui")
implementation("androidx.compose.material3:material3")
implementation("androidx.compose.ui:ui-tooling-preview")
implementation("androidx.navigation:navigation-compose:2.7.6")

// Room
implementation("androidx.room:room-runtime:2.6.1")
implementation("androidx.room:room-ktx:2.6.1")
ksp("androidx.room:room-compiler:2.6.1")

// Hilt
implementation("com.google.dagger:hilt-android:2.50")
ksp("com.google.dagger:hilt-compiler:2.50")
implementation("androidx.hilt:hilt-navigation-compose:1.1.0")

// Vico Charts
implementation("com.patrykandpatrick.vico:compose-m3:1.13.1")

// WorkManager
implementation("androidx.work:work-runtime-ktx:2.9.0")
implementation("androidx.hilt:hilt-work:1.1.0")

// Coil (image loading)
implementation("io.coil-kt:coil-compose:2.5.0")

// Google Drive + Auth
implementation("com.google.android.gms:play-services-auth:21.0.0")
implementation("com.google.api-client:google-api-client-android:2.2.0")
implementation("com.google.apis:google-api-services-drive:v3-rev20231128-2.0.0")

// Timber
implementation("com.jakewharton.timber:timber:5.0.1")

// Coroutines
implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
```

### 1.3 Folder Structure
Create this exact package structure under `com.kiranaDukaan.app`:

```
com.kiranaDukaan.app/
├── KiranaDukaanApp.kt           # Hilt Application class
├── MainActivity.kt
├── navigation/
│   └── AppNavGraph.kt
├── data/
│   ├── db/
│   │   ├── AppDatabase.kt
│   │   ├── entities/            # One file per entity
│   │   └── dao/                 # One file per DAO
│   ├── repository/              # One file per domain
│   └── backup/
│       └── BackupWorker.kt
├── domain/
│   └── model/                   # Clean domain models if needed
├── ui/
│   ├── theme/
│   │   ├── Color.kt
│   │   ├── Type.kt
│   │   └── Theme.kt
│   ├── common/                  # Shared composables (SearchBar, EmptyState, etc.)
│   ├── dashboard/
│   ├── inventory/
│   ├── purchase/
│   ├── billing/
│   ├── udhaar/
│   ├── reports/
│   ├── backup/
│   └── settings/
└── di/
    └── AppModule.kt             # Hilt module
```

### 1.4 Theme & Colors
Define in `ui/theme/Color.kt`:

```kotlin
val PrimaryBlue      = Color(0xFF1A56A0)
val SecondaryBlue    = Color(0xFF2E75B6)
val LightBlue        = Color(0xFFD6E4F7)
val SuccessGreen     = Color(0xFF1A7A4A)
val AlertOrange      = Color(0xFFC45C00)
val DangerRed        = Color(0xFFA0001A)
val BackgroundGray   = Color(0xFFF5F7FA)
val DarkText         = Color(0xFF1A1A2E)
```

Material 3 theme: use `PrimaryBlue` as seed color. No custom fonts needed — use system default.

---

## SECTION 2 — DATABASE SCHEMA (LOCKED)

> ⚠️ This schema is final. Do not add, remove, or rename any field without a migration.

### 2.1 All Room Entities

#### `CategoryEntity`
```kotlin
@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val iconName: String = ""          // Material icon name string, optional
)
```

#### `ItemEntity`
```kotlin
@Entity(
    tableName = "items",
    foreignKeys = [ForeignKey(entity = CategoryEntity::class,
        parentColumns = ["id"], childColumns = ["categoryId"],
        onDelete = ForeignKey.SET_NULL)]
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val categoryId: Int?,
    val gstRate: Double = 0.0,         // per-item GST %: 0, 5, 12, 18, 28
    val imagePath: String? = null,     // absolute local path to WebP thumbnail
    val reorderLevel: Int = 5,         // alert when stock <= this
    val isActive: Boolean = true       // soft delete
)
```

#### `ItemVariantEntity`
```kotlin
@Entity(
    tableName = "item_variants",
    foreignKeys = [ForeignKey(entity = ItemEntity::class,
        parentColumns = ["id"], childColumns = ["itemId"],
        onDelete = ForeignKey.CASCADE)]
)
data class ItemVariantEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val itemId: Int,
    val label: String,                 // e.g. "1 kg", "500 ml", "1 piece"
    val unit: String,                  // "kg" | "litre" | "piece" | "packet" | "dozen"
    val sellingPrice: Double,          // current MRP/selling price
    val isActive: Boolean = true
)
```

#### `InventoryEntity`
```kotlin
@Entity(
    tableName = "inventory",
    foreignKeys = [ForeignKey(entity = ItemVariantEntity::class,
        parentColumns = ["id"], childColumns = ["variantId"],
        onDelete = ForeignKey.CASCADE)]
)
data class InventoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(index = true) val variantId: Int,  // UNIQUE enforced via index
    val quantity: Double = 0.0,
    val lastUpdated: Long = System.currentTimeMillis()
)
```

#### `InventoryLogEntity`
```kotlin
@Entity(tableName = "inventory_log")
data class InventoryLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val variantId: Int,
    val changeQty: Double,             // positive = stock IN, negative = stock OUT
    val reason: String,                // "PURCHASE" | "SALE" | "MANUAL_ADJUST"
    val refId: Int? = null,            // Purchases.id or Sales.id
    val timestamp: Long = System.currentTimeMillis()
)
```

#### `SupplierEntity`
```kotlin
@Entity(tableName = "suppliers")
data class SupplierEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val phone: String = "",
    val address: String = ""
)
```

#### `PurchaseEntity`
```kotlin
@Entity(
    tableName = "purchases",
    foreignKeys = [ForeignKey(entity = SupplierEntity::class,
        parentColumns = ["id"], childColumns = ["supplierId"],
        onDelete = ForeignKey.SET_NULL)]
)
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val supplierId: Int?,
    val date: Long = System.currentTimeMillis(),
    val total: Double,
    val notes: String = ""
)
```

#### `PurchaseItemEntity`
```kotlin
@Entity(tableName = "purchase_items")
data class PurchaseItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val purchaseId: Int,
    val variantId: Int,
    val qty: Double,
    val costPrice: Double              // cost at time of this purchase
)
```

#### `CustomerEntity`
```kotlin
@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val phone: String = "",
    val totalOutstanding: Double = 0.0  // running credit balance, keep in sync
)
```

#### `SaleEntity`
```kotlin
@Entity(
    tableName = "sales",
    foreignKeys = [ForeignKey(entity = CustomerEntity::class,
        parentColumns = ["id"], childColumns = ["customerId"],
        onDelete = ForeignKey.SET_NULL)]
)
data class SaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val billNumber: String,            // e.g. "INV-0001" — unique, never resets
    val customerId: Int? = null,       // NULL = walk-in customer
    val total: Double,
    val gstTotal: Double,
    val discount: Double = 0.0,
    val date: Long = System.currentTimeMillis(),
    val isUdhaar: Boolean = false      // true only if customerId != null
)
```

#### `SaleItemEntity`
```kotlin
@Entity(tableName = "sale_items")
data class SaleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val saleId: Int,
    val variantId: Int,
    val qty: Double,
    val sellingPrice: Double,          // SNAPSHOT of price at time of sale
    val gstRate: Double                // SNAPSHOT of GST rate at time of sale
)
```

#### `UdhaarLedgerEntity`
```kotlin
@Entity(tableName = "udhaar_ledger")
data class UdhaarLedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val customerId: Int,
    val saleId: Int? = null,           // NULL for repayment entries
    val amount: Double,
    val type: String,                  // "CREDIT" | "PAYMENT"
    val date: Long = System.currentTimeMillis(),
    val notes: String = ""
)
```

#### `BackupLogEntity`
```kotlin
@Entity(tableName = "backup_log")
data class BackupLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val status: String,                // "SUCCESS" | "FAILED" | "IN_PROGRESS"
    val driveFileId: String = "",
    val driveFileName: String = "",
    val backupSizeBytes: Long = 0L
)
```

#### `AppSettingsEntity`
```kotlin
@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val key: String,
    val value: String
)
```

**AppSettings keys (hardcode these constants in a `SettingsKeys` object):**
```
SHOP_NAME               → default: "My Shop"
GST_NUMBER              → default: ""
BILL_PREFIX             → default: "INV"
NEXT_BILL_NUMBER        → default: "1"   (increment as integer, format with prefix)
DEFAULT_GST_RATE        → default: "5"
BACKUP_FREQUENCY_HOURS  → default: "24"
LAST_BACKUP_TIMESTAMP   → default: "0"
GOOGLE_ACCOUNT_EMAIL    → default: ""
```

---

### 2.2 AppDatabase

```kotlin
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
```

Build the singleton in the Hilt `AppModule` using `Room.databaseBuilder`. Database file name: `kirana_dukaan.db`.

---

## SECTION 3 — DAO SPECIFICATIONS

Each DAO lists only the queries needed. Implement exactly these — no extras.

### 3.1 CategoryDao
```kotlin
@Query("SELECT * FROM categories ORDER BY name ASC")
fun getAllCategories(): Flow<List<CategoryEntity>>

@Insert(onConflict = OnConflictStrategy.REPLACE)
suspend fun insert(category: CategoryEntity): Long

@Update
suspend fun update(category: CategoryEntity)

@Delete
suspend fun delete(category: CategoryEntity)
```

### 3.2 ItemDao
```kotlin
@Query("SELECT * FROM items WHERE isActive = 1 ORDER BY name ASC")
fun getAllActiveItems(): Flow<List<ItemEntity>>

@Query("SELECT * FROM items WHERE isActive = 1 AND name LIKE '%' || :query || '%'")
fun searchItems(query: String): Flow<List<ItemEntity>>

@Query("SELECT * FROM items WHERE categoryId = :categoryId AND isActive = 1")
fun getItemsByCategory(categoryId: Int): Flow<List<ItemEntity>>

@Query("SELECT * FROM items WHERE id = :id")
suspend fun getById(id: Int): ItemEntity?

@Insert(onConflict = OnConflictStrategy.REPLACE)
suspend fun insert(item: ItemEntity): Long

@Update
suspend fun update(item: ItemEntity)

// Soft delete — never hard delete items
@Query("UPDATE items SET isActive = 0 WHERE id = :id")
suspend fun softDelete(id: Int)
```

### 3.3 ItemVariantDao
```kotlin
@Query("SELECT * FROM item_variants WHERE itemId = :itemId AND isActive = 1")
fun getVariantsForItem(itemId: Int): Flow<List<ItemVariantEntity>>

@Query("SELECT * FROM item_variants WHERE id = :id")
suspend fun getById(id: Int): ItemVariantEntity?

@Insert(onConflict = OnConflictStrategy.REPLACE)
suspend fun insert(variant: ItemVariantEntity): Long

@Update
suspend fun update(variant: ItemVariantEntity)

@Query("UPDATE item_variants SET isActive = 0 WHERE id = :id")
suspend fun softDelete(id: Int)
```

### 3.4 InventoryDao
```kotlin
@Query("SELECT * FROM inventory WHERE variantId = :variantId")
suspend fun getByVariantId(variantId: Int): InventoryEntity?

@Query("""
    SELECT i.*, iv.label, iv.unit, it.name as itemName, it.reorderLevel
    FROM inventory i
    JOIN item_variants iv ON i.variantId = iv.id
    JOIN items it ON iv.itemId = it.id
    WHERE it.isActive = 1 AND iv.isActive = 1
    ORDER BY it.name ASC
""")
fun getAllInventoryWithDetails(): Flow<List<InventoryWithDetails>>

@Query("""
    SELECT i.*, iv.label, iv.unit, it.name as itemName, it.reorderLevel
    FROM inventory i
    JOIN item_variants iv ON i.variantId = iv.id
    JOIN items it ON iv.itemId = it.id
    WHERE i.quantity <= it.reorderLevel AND it.isActive = 1
""")
fun getLowStockItems(): Flow<List<InventoryWithDetails>>

@Insert(onConflict = OnConflictStrategy.REPLACE)
suspend fun insert(inventory: InventoryEntity)

@Query("UPDATE inventory SET quantity = quantity + :delta, lastUpdated = :ts WHERE variantId = :variantId")
suspend fun adjustQuantity(variantId: Int, delta: Double, ts: Long = System.currentTimeMillis())

@Insert
suspend fun insertLog(log: InventoryLogEntity)
```

Define `InventoryWithDetails` as a data class annotated with `@DatabaseView` or as a plain data class used with raw queries. It must contain: `variantId, quantity, lastUpdated, label, unit, itemName, reorderLevel`.

### 3.5 SupplierDao
```kotlin
@Query("SELECT * FROM suppliers ORDER BY name ASC")
fun getAllSuppliers(): Flow<List<SupplierEntity>>

@Insert(onConflict = OnConflictStrategy.REPLACE)
suspend fun insert(supplier: SupplierEntity): Long

@Update
suspend fun update(supplier: SupplierEntity)

@Delete
suspend fun delete(supplier: SupplierEntity)
```

### 3.6 PurchaseDao
```kotlin
@Transaction
@Query("SELECT * FROM purchases ORDER BY date DESC")
fun getAllPurchases(): Flow<List<PurchaseWithItems>>

@Insert
suspend fun insertPurchase(purchase: PurchaseEntity): Long

@Insert
suspend fun insertPurchaseItem(item: PurchaseItemEntity)
```

`PurchaseWithItems` is a Room relation: `PurchaseEntity` with `@Relation` list of `PurchaseItemEntity`.

### 3.7 CustomerDao
```kotlin
@Query("SELECT * FROM customers ORDER BY totalOutstanding DESC")
fun getAllCustomers(): Flow<List<CustomerEntity>>

@Query("SELECT * FROM customers WHERE name LIKE '%' || :query || '%'")
fun searchCustomers(query: String): Flow<List<CustomerEntity>>

@Query("SELECT * FROM customers WHERE id = :id")
suspend fun getById(id: Int): CustomerEntity?

@Insert(onConflict = OnConflictStrategy.REPLACE)
suspend fun insert(customer: CustomerEntity): Long

@Update
suspend fun update(customer: CustomerEntity)

@Query("UPDATE customers SET totalOutstanding = totalOutstanding + :delta WHERE id = :customerId")
suspend fun adjustOutstanding(customerId: Int, delta: Double)
```

### 3.8 SaleDao
```kotlin
@Transaction
@Query("SELECT * FROM sales ORDER BY date DESC")
fun getAllSales(): Flow<List<SaleWithItems>>

@Transaction
@Query("SELECT * FROM sales WHERE date BETWEEN :from AND :to ORDER BY date DESC")
fun getSalesByDateRange(from: Long, to: Long): Flow<List<SaleWithItems>>

@Query("SELECT SUM(total) FROM sales WHERE date BETWEEN :from AND :to")
suspend fun getTotalRevenue(from: Long, to: Long): Double?

@Query("SELECT SUM(gstTotal) FROM sales WHERE date BETWEEN :from AND :to")
suspend fun getTotalGst(from: Long, to: Long): Double?

@Insert
suspend fun insertSale(sale: SaleEntity): Long

@Insert
suspend fun insertSaleItem(item: SaleItemEntity)

// Top selling items by qty
@Query("""
    SELECT si.variantId, iv.label, it.name as itemName,
           SUM(si.qty) as totalQty, SUM(si.qty * si.sellingPrice) as totalRevenue
    FROM sale_items si
    JOIN item_variants iv ON si.variantId = iv.id
    JOIN items it ON iv.itemId = it.id
    JOIN sales s ON si.saleId = s.id
    WHERE s.date BETWEEN :from AND :to
    GROUP BY si.variantId
    ORDER BY totalQty DESC
    LIMIT :limit
""")
suspend fun getTopSellingItems(from: Long, to: Long, limit: Int = 10): List<TopSellingItem>

// Daily revenue for chart (last 30 days)
@Query("""
    SELECT strftime('%Y-%m-%d', date/1000, 'unixepoch') as day,
           SUM(total) as revenue
    FROM sales
    WHERE date >= :since
    GROUP BY day
    ORDER BY day ASC
""")
suspend fun getDailyRevenue(since: Long): List<DailyRevenue>
```

Define data classes: `SaleWithItems`, `TopSellingItem`, `DailyRevenue`.

### 3.9 UdhaarDao
```kotlin
@Query("SELECT * FROM udhaar_ledger WHERE customerId = :customerId ORDER BY date DESC")
fun getLedgerForCustomer(customerId: Int): Flow<List<UdhaarLedgerEntity>>

@Insert
suspend fun insert(entry: UdhaarLedgerEntity)
```

### 3.10 BackupLogDao
```kotlin
@Query("SELECT * FROM backup_log ORDER BY timestamp DESC LIMIT 10")
fun getRecentLogs(): Flow<List<BackupLogEntity>>

@Query("SELECT * FROM backup_log WHERE status = 'SUCCESS' ORDER BY timestamp DESC LIMIT 1")
suspend fun getLastSuccessfulBackup(): BackupLogEntity?

@Insert
suspend fun insert(log: BackupLogEntity): Long

@Query("UPDATE backup_log SET status = :status, driveFileId = :fileId, driveFileName = :fileName, backupSizeBytes = :size WHERE id = :id")
suspend fun updateLog(id: Int, status: String, fileId: String, fileName: String, size: Long)
```

### 3.11 SettingsDao
```kotlin
@Query("SELECT value FROM app_settings WHERE `key` = :key")
suspend fun get(key: String): String?

@Insert(onConflict = OnConflictStrategy.REPLACE)
suspend fun set(setting: AppSettingsEntity)

@Query("SELECT * FROM app_settings")
suspend fun getAll(): List<AppSettingsEntity>
```

---

## SECTION 4 — REPOSITORY LAYER

Each repository is injected via Hilt. All database calls run on `Dispatchers.IO`.

### 4.1 InventoryRepository
```
Wraps: ItemDao, ItemVariantDao, InventoryDao, CategoryDao
Exposes:
  - getAllActiveItems(): Flow
  - searchItems(query): Flow
  - getInventoryWithDetails(): Flow
  - getLowStockItems(): Flow
  - addItem(name, categoryId, gstRate, imagePath, reorderLevel)
  - addVariant(itemId, label, unit, sellingPrice)
  - addStockIn(variantId, qty, reason, refId)
    → calls inventoryDao.adjustQuantity(+qty)
    → inserts InventoryLogEntity(reason=reason, changeQty=+qty, refId=refId)
  - addStockOut(variantId, qty, reason, refId)
    → calls inventoryDao.adjustQuantity(-qty)
    → inserts InventoryLogEntity(reason=reason, changeQty=-qty, refId=refId)
  - softDeleteItem(id)
  - getAllCategories(): Flow
  - addCategory / updateCategory / deleteCategory
```

### 4.2 PurchaseRepository
```
Wraps: PurchaseDao, SupplierDao, InventoryRepository
Exposes:
  - getAllSuppliers(): Flow
  - addSupplier / updateSupplier / deleteSupplier
  - getAllPurchases(): Flow
  - savePurchase(supplierId, date, notes, lineItems: List<PurchaseLineItem>)
    TRANSACTION:
      1. Insert PurchaseEntity → get purchaseId
      2. For each lineItem:
         a. Insert PurchaseItemEntity(purchaseId, variantId, qty, costPrice)
         b. Call inventoryRepository.addStockIn(variantId, qty, "PURCHASE", purchaseId)
```

### 4.3 BillingRepository
```
Wraps: SaleDao, InventoryRepository, SettingsDao, CustomerDao, UdhaarDao
Exposes:
  - saveBill(cartItems, customerId?, isUdhaar, discount)
    TRANSACTION:
      1. Read BILL_PREFIX and NEXT_BILL_NUMBER from settings
      2. Format: billNumber = "$prefix-${number.toString().padStart(4, '0')}"
      3. Calculate total, gstTotal per item: gst = price * qty * (gstRate/100)
      4. Insert SaleEntity → get saleId
      5. For each cartItem:
         a. Insert SaleItemEntity (price + gstRate snapshots)
         b. Call inventoryRepository.addStockOut(variantId, qty, "SALE", saleId)
      6. Increment NEXT_BILL_NUMBER in settings
      7. If isUdhaar && customerId != null:
         a. Insert UdhaarLedgerEntity(customerId, saleId, total, type="CREDIT")
         b. Call customerDao.adjustOutstanding(customerId, +total)
  - getAllSales(): Flow
  - getSalesByDateRange(from, to): Flow
```

### 4.4 UdhaarRepository
```
Wraps: UdhaarDao, CustomerDao
Exposes:
  - getAllCustomers(): Flow
  - searchCustomers(query): Flow
  - addCustomer(name, phone)
  - getLedgerForCustomer(customerId): Flow
  - recordPayment(customerId, amount, notes)
    TRANSACTION:
      1. Insert UdhaarLedgerEntity(customerId, saleId=null, amount, type="PAYMENT")
      2. Call customerDao.adjustOutstanding(customerId, -amount)
```

### 4.5 ReportsRepository
```
Wraps: SaleDao, PurchaseDao
Exposes:
  - getDailyRevenue(since: Long): List<DailyRevenue>
  - getTotalRevenue(from, to): Double
  - getTotalGst(from, to): Double
  - getTopSellingItems(from, to, limit): List<TopSellingItem>
  - getDailyRevenueForChart(days: Int = 30): List<DailyRevenue>
    → since = System.currentTimeMillis() - (days * 86400000L)
```

### 4.6 SettingsRepository
```
Wraps: SettingsDao
Exposes:
  - get(key: String): String?
  - set(key: String, value: String)
  - getAll(): Map<String, String>
  - initDefaults()   → inserts defaults only if key not already present
```

### 4.7 BackupRepository
```
Wraps: BackupLogDao, SettingsDao
Exposes:
  - getRecentLogs(): Flow<List<BackupLogEntity>>
  - getLastSuccessfulBackup(): BackupLogEntity?
  - insertLog(status): Long   → returns log id
  - updateLog(id, status, fileId, fileName, size)
```

---

## SECTION 5 — SCREEN SPECIFICATIONS

Each screen section defines: route, ViewModel, UI elements, and all user interactions.

---

### SCREEN: Dashboard (Home)
**Route:** `dashboard`
**ViewModel:** `DashboardViewModel`

**Data to display:**
- Today's total revenue (sum of Sales.total where date = today)
- Today's bill count
- Count of low-stock items (items where inventory.qty <= reorderLevel)
- Last backup status + timestamp from BackupLog

**Quick action buttons (grid of 4):**
- New Bill → navigate to `billing/cart`
- Add Purchase → navigate to `purchase/new`
- Add Item → navigate to `inventory/add`
- Udhaar → navigate to `udhaar`

**Low stock banner:** if lowStockCount > 0, show orange banner "X items running low" → taps to inventory filtered by low stock.

---

### SCREEN: Inventory List
**Route:** `inventory`
**ViewModel:** `InventoryViewModel`

**UI:**
- SearchBar at top (filters items by name in real time via `searchItems()`)
- Category filter chips row (horizontal scroll) — "All" selected by default
- LazyColumn of ItemCards
- FAB: "Add Item"

**ItemCard shows:** item name, category, current stock qty (sum across variants), low-stock warning icon if below reorderLevel.

**Tap item:** navigate to `inventory/detail/{itemId}`

---

### SCREEN: Item Detail / Edit
**Route:** `inventory/detail/{itemId}`

**Shows:**
- Item name, category, GST rate, reorder level (all editable)
- Thumbnail image (tap to replace from gallery)
- List of variants with label, unit, selling price (each editable inline)
- "Add Variant" button
- Current stock per variant
- "Delete Item" (soft delete — confirm dialog first)

---

### SCREEN: Add Item
**Route:** `inventory/add`

**Form fields:**
- Name (required, TextField)
- Category (dropdown from categories list + "New Category" option)
- GST Rate (dropdown: 0%, 5%, 12%, 18%, 28%)
- Reorder Level (NumberField, default 5)
- Thumbnail (optional — "Pick Image" → gallery → compress to WebP max 100KB → save to app internal storage)
- At least one variant required: label + unit + selling price

**On Save:**
1. Validate: name not empty, at least one variant with price > 0
2. Insert ItemEntity
3. Insert ItemVariantEntity(s)
4. Insert InventoryEntity(variantId, quantity=0) for each variant
5. Navigate back to inventory list

---

### SCREEN: Purchase List
**Route:** `purchase`

**LazyColumn** of purchases: supplier name, date, total, item count. Tap → Purchase Detail.
**FAB:** "New Purchase" → `purchase/new`

---

### SCREEN: New Purchase
**Route:** `purchase/new`

**Form:**
- Supplier picker (searchable dropdown, + "Add New Supplier" inline)
- Date (defaults to today, tappable to change)
- Notes (optional)
- Line items section: dynamic list, each row has:
  - Item/variant search (same searchbar as billing)
  - Qty (NumberField)
  - Cost Price (NumberField — what vendor paid)
  - Delete row button
- "Add Item" button adds new empty row
- Total auto-calculated from line items

**On Save:** call `PurchaseRepository.savePurchase()` which handles transaction.

---

### SCREEN: Billing — Cart
**Route:** `billing/cart`

**UI layout:**
- Top half: Search bar + item results list
- Bottom half: Cart items

**Search behavior:**
- Search items by name — show variant options on tap
- Recently added cart items appear at top of search results (session-only)
- Tapping a variant adds it to cart (or increments qty if already there)

**Cart item row:** variant name, qty stepper (+/-), unit price, line total (price × qty), GST amount.

**Cart summary panel (sticky bottom):**
- Subtotal, GST total (per rate if multiple rates), Discount field, Grand Total
- Customer selector: "Walk-in" default → tap to search/select customer → toggle "Udhaar?" if customer selected
- "Generate Bill" button

**On Generate Bill:** call `BillingRepository.saveBill()` → on success navigate to `billing/preview/{saleId}`.

---

### SCREEN: Bill Preview
**Route:** `billing/preview/{saleId}`

**Shows:** rendered bill layout (shop name from settings, GST number, bill number, date, items table, totals, customer name if present).

**Actions:**
- "Save to Phone" → generate PDF using Android PdfDocument API → save to `Downloads/KiranaDukaan/` folder
- "Done" → navigate back to dashboard

**PDF layout must include:**
```
[SHOP NAME]                    Bill No: INV-0001
[GST Number if set]            Date: DD/MM/YYYY
----------------------------------------------------
Item            Qty   Price    GST    Total
----------------------------------------------------
[line items]
----------------------------------------------------
                        Subtotal:    ₹XXX.XX
                        GST Total:   ₹XXX.XX
                        Discount:    ₹XXX.XX
                        GRAND TOTAL: ₹XXX.XX
----------------------------------------------------
[Customer: Name]   [Udhaar: ₹XXX.XX]
```

---

### SCREEN: Saved Bills
**Route:** `billing/history`

LazyColumn: bill number, date, customer (or "Walk-in"), total, udhaar badge if applicable. Tap → re-open Bill Preview.

---

### SCREEN: Udhaar — Customer List
**Route:** `udhaar`

LazyColumn sorted by `totalOutstanding` descending. Each row: customer name, phone, outstanding amount (red if > 0, green if 0).
**FAB:** Add Customer.
**Tap customer:** navigate to `udhaar/customer/{customerId}`.

---

### SCREEN: Customer Detail
**Route:** `udhaar/customer/{customerId}`

**Shows:**
- Customer name, phone (editable)
- Total outstanding balance (large, prominent)
- Ledger entries list: CREDIT entries (sales) and PAYMENT entries, chronological
- "Record Payment" button → bottom sheet with amount + notes fields → calls `UdhaarRepository.recordPayment()`

---

### SCREEN: Reports
**Route:** `reports`

**Tab layout with 4 tabs:**

**Tab 1 — Sales:**
- Period selector (Today / This Week / This Month / Custom)
- Revenue card, Bill count card, GST collected card
- Bar chart: daily revenue for selected period (Vico BarChart)

**Tab 2 — Top Items:**
- Period selector
- List: top 10 selling items by qty, with revenue column
- List: bottom 5 (least selling) items

**Tab 3 — GST Report:**
- Period selector
- Table: GST Rate | Taxable Amount | GST Collected
- Total row at bottom

**Tab 4 — Trends:**
- Line chart: last 30 days revenue trend (Vico LineChart)
- "Best day of week" stat (aggregate by weekday)
- "Best selling category" stat

---

### SCREEN: Backup
**Route:** `backup`

**Shows:**
- Google account email (or "Not connected" → sign-in button)
- Last successful backup: date, time, file size
- Status of last attempt (Success / Failed / Never)
- Recent backup log (last 10 entries with status icons)
- "Backup Now" button → triggers BackupWorker manually → shows progress indicator
- Backup frequency setting (links to Settings screen)

---

### SCREEN: Settings
**Route:** `settings`

**Grouped form:**

*Shop Details:*
- Shop Name (TextField)
- GST Number (TextField, optional)

*Billing:*
- Bill Prefix (TextField, e.g. "INV")
- Default GST Rate (dropdown: 0/5/12/18/28%)

*Backup:*
- Backup Frequency (dropdown: Every 12 hours / Daily / Every 2 days / Weekly)

*Account:*
- Google Account (shows email, Sign Out option)

**Auto-save:** each field saves to `SettingsRepository` on focus-loss or Done IME action. No explicit Save button needed.

---

### SCREEN: Onboarding (First Launch Only)
**Route:** `onboarding` (shown only if `SHOP_NAME` setting is empty)

**3 steps:**
1. Enter Shop Name + optional GST Number → saves to settings
2. Google Sign-In for backup (can skip — show warning "Backup will not work without sign-in")
3. "All Set!" confirmation screen → navigate to dashboard

---

## SECTION 6 — BACKUP SYSTEM SPECIFICATION

### 6.1 BackupWorker
```kotlin
@HiltWorker
class BackupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val backupRepository: BackupRepository,
    private val settingsRepository: SettingsRepository
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        // 1. Insert BackupLog with status=IN_PROGRESS, get logId
        // 2. Get DB file path: applicationContext.getDatabasePath("kirana_dukaan.db")
        // 3. Copy DB file to: cacheDir/backup/kirana_backup_<timestamp>.db
        // 4. Get OAuth token from stored account
        // 5. Upload to Drive app folder using multipart upload
        //    - File name: kirana_backup_YYYYMMDD_HHmmss.db
        //    - MIME type: application/octet-stream
        //    - Parent: appDataFolder
        // 6. On success:
        //    - Update BackupLog(SUCCESS, driveFileId, fileName, size)
        //    - Update LAST_BACKUP_TIMESTAMP in settings
        //    - Call cleanOldBackups() — delete Drive files if count > 7
        //    - Show success notification
        //    - Return Result.success()
        // 7. On failure:
        //    - Update BackupLog(FAILED)
        //    - Show failure notification with retry action
        //    - Return Result.retry() (WorkManager will retry with backoff)
    }

    private suspend fun cleanOldBackups(driveService: Drive) {
        // List all files in appDataFolder ordered by createdTime ASC
        // If count > 7, delete the oldest (count - 7) files
    }
}
```

### 6.2 Scheduling
```kotlin
// Call this from Application.onCreate() and whenever backup frequency setting changes
fun scheduleBackup(context: Context, frequencyHours: Long = 24) {
    val request = PeriodicWorkRequestBuilder<BackupWorker>(frequencyHours, TimeUnit.HOURS)
        .setConstraints(
            Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
        )
        .build()

    WorkManager.getInstance(context).enqueueUniquePeriodicWork(
        "kirana_backup",
        ExistingPeriodicWorkPolicy.UPDATE,  // UPDATE replaces old schedule
        request
    )
}
```

### 6.3 Notifications

Create a notification channel `kirana_backup` on app start.

**Success notification:**
```
Title: "Backup Complete"
Body:  "Your data was backed up at HH:mm (X.X MB)"
Icon:  ic_cloud_done
Auto-cancel: true
```

**Failure notification:**
```
Title: "Backup Failed"
Body:  "Tap to retry backup"
Icon:  ic_cloud_off
Action button: "Retry" → triggers BackupWorker immediately
Auto-cancel: false
```

**Low stock notification:**
```
Channel: kirana_alerts
Title: "Low Stock Alert"
Body:  "X items are running low on stock"
Tap action: opens Inventory screen filtered to low-stock
```

---

## SECTION 7 — BUSINESS LOGIC RULES

These rules must be enforced everywhere, not just in the UI layer:

### Inventory
- Stock can never go below 0. Before `addStockOut`, check current quantity. If `qty > currentQuantity`, show error "Insufficient stock".
- `InventoryEntity` for a variant is always created (with qty=0) when a variant is added, even if never purchased.
- Quantity values use `Double` to support fractional units (e.g. 0.5 kg).

### Billing
- `billNumber` is atomic: read `NEXT_BILL_NUMBER`, format it, increment it — all inside a database transaction.
- `sellingPrice` and `gstRate` in `SaleItemEntity` are snapshots. Never JOIN back to current item price for historical bills.
- GST calculation: `gstAmount = sellingPrice * qty * (gstRate / 100)`. Grand total = sum(sellingPrice * qty) + sum(gstAmount) - discount.
- A bill cannot be edited or deleted after generation. It is permanent.

### Udhaar
- `Customer.totalOutstanding` is a denormalized running total. It must be updated atomically using `adjustOutstanding()` every time a CREDIT or PAYMENT ledger entry is written.
- `totalOutstanding` should never go below 0. Validate before recording a payment.

### Settings
- `NEXT_BILL_NUMBER` starts at 1, increments by 1 on every bill. Store as integer string. Format: `"$BILL_PREFIX-${number.toString().padStart(4, '0')}"`.
- `initDefaults()` is called on every app launch but only writes keys that don't already exist (use INSERT OR IGNORE semantics).

### Data Formatting (Indian locale)
- All monetary amounts displayed as: `₹1,23,456.00` (Indian comma system)
- Dates displayed as: `DD MMM YYYY` (e.g. 12 Apr 2025)
- Create a `FormatUtils.kt` with: `formatCurrency(amount: Double): String` and `formatDate(timestamp: Long): String`

---

## SECTION 8 — DEVELOPMENT TASK LIST

> Execute tasks in this exact order. Do not start a phase until the previous one is complete and compiles without errors.

---

### PHASE 0 — Project Bootstrap

```
[ ] P0-1  Create new Android project
          - Package: com.kiranaDukaan.app
          - Min SDK: 21, Target SDK: 34
          - Enable Kotlin DSL (build.gradle.kts)
          - Enable Jetpack Compose
          DONE WHEN: App runs on emulator showing default Compose screen

[ ] P0-2  Add all Gradle dependencies from Section 1.2
          - Enable KSP plugin
          - Add Hilt plugin
          DONE WHEN: Project syncs without errors

[ ] P0-3  Create folder structure from Section 1.3
          - Create all packages as empty folders with .gitkeep
          DONE WHEN: All folders exist in project tree

[ ] P0-4  Create KiranaDukaanApp.kt
          - Annotate with @HiltAndroidApp
          - Register in AndroidManifest.xml
          - Initialize Timber in onCreate()
          - Call scheduleBackup() with default 24h frequency
          - Call notification channel creation
          DONE WHEN: App compiles with Hilt

[ ] P0-5  Create Material 3 theme
          - Color.kt with all colors from Section 1.4
          - Theme.kt using MaterialTheme with primary=PrimaryBlue
          - Apply theme in MainActivity
          DONE WHEN: App launches with correct theme

[ ] P0-6  Create AppNavGraph.kt
          - Define all routes as constants in a NavRoutes object
          - Set up NavHost with all screen composables as stubs (empty Box)
          - Wire MainActivity to use AppNavGraph
          DONE WHEN: App navigates between stub screens without crash
```

---

### PHASE 1 — Database Layer

```
[ ] D1-1  Create all 14 Room entities from Section 2.1
          - One file per entity in data/db/entities/
          - All ForeignKey constraints exactly as specified
          DONE WHEN: All entities compile

[ ] D1-2  Create AppDatabase.kt from Section 2.2
          - All entities registered
          - All abstract DAO functions declared
          - Version = 1
          DONE WHEN: Database compiles

[ ] D1-3  Create all 11 DAO files from Section 3
          - Implement every query listed, no extras
          - All custom return types (InventoryWithDetails, etc.) defined
          DONE WHEN: All DAOs compile

[ ] D1-4  Create AppModule.kt (Hilt)
          - Provide AppDatabase singleton via Room.databaseBuilder("kirana_dukaan.db")
          - Provide each DAO from the database instance
          DONE WHEN: Hilt graph compiles

[ ] D1-5  Create all 7 Repository classes from Section 4
          - All repositories annotated with @Singleton and @Inject constructor
          - All methods run on Dispatchers.IO
          - Transactions implemented exactly as specified
          DONE WHEN: Repositories compile and inject correctly

[ ] D1-6  Create SettingsKeys.kt
          - Object with all 8 key constants as const val strings
          DONE WHEN: File created

[ ] D1-7  Call SettingsRepository.initDefaults() from Application.onCreate()
          - Inserts all defaults only if not already present
          DONE WHEN: On first launch, all 8 settings keys are populated

[ ] D1-8  Create FormatUtils.kt
          - formatCurrency(amount: Double): String  → "₹1,23,456.00"
          - formatDate(timestamp: Long): String     → "12 Apr 2025"
          - formatDateTime(timestamp: Long): String → "12 Apr 2025, 02:14 AM"
          DONE WHEN: Unit test passes for each function
```

---

### PHASE 2 — Inventory Module

```
[ ] I1-1  Create CategoryViewModel + CategoryRepository wiring
          - getAllCategories(): StateFlow
          - addCategory(), updateCategory(), deleteCategory()

[ ] I1-2  Build Inventory List screen (inventory/)
          - SearchBar (Material3 SearchBar composable)
          - Category filter chips (horizontal LazyRow)
          - Item LazyColumn with ItemCard
          - ItemCard: name, category, total stock qty, low-stock icon
          - FAB navigates to Add Item
          DONE WHEN: Shows seeded test data

[ ] I1-3  Build Add Item screen (inventory/add)
          - All form fields from Section 5
          - Category dropdown with "New Category" inline creation
          - GST rate dropdown (0/5/12/18/28)
          - Variant section: at least one required
          - Image picker → compress → save locally
          - Validates before saving
          - On save: calls InventoryRepository methods in correct order
          DONE WHEN: Item + variant + inventory row created in DB

[ ] I1-4  Build Item Detail / Edit screen (inventory/detail/{itemId})
          - Load item, variants, inventory from DB
          - All fields editable
          - Variant list with edit inline
          - Add Variant button
          - Soft delete with confirmation dialog
          DONE WHEN: Edits persist correctly

[ ] I1-5  Build Category Management (accessible from Settings or Add Item)
          - List + Add + Edit + Delete categories
          DONE WHEN: CRUD works for categories

[ ] I1-6  InventoryViewModel
          - Expose: allItems, filteredItems (by search + category), lowStockItems
          - All as StateFlow derived from repository Flows
          DONE WHEN: ViewModel compiles and UI reacts to DB changes
```

---

### PHASE 3 — Purchase Module

```
[ ] PU1-1 SupplierViewModel + Supplier List/Add/Edit screen
          - Simple CRUD screen at purchase/suppliers
          DONE WHEN: Can add/edit/delete suppliers

[ ] PU1-2 Purchase List screen (purchase/)
          - LazyColumn of PurchaseWithItems
          - Each row: supplier name, date, total, item count
          - FAB → New Purchase
          DONE WHEN: Shows purchases list (empty state OK)

[ ] PU1-3 New Purchase screen (purchase/new)
          - Supplier picker (searchable, inline add)
          - Date picker (defaults today)
          - Notes field
          - Dynamic line items (add/remove rows)
          - Each row: variant search, qty, cost price
          - Auto-calculated total
          DONE WHEN: Form renders correctly

[ ] PU1-4 Wire New Purchase save
          - Calls PurchaseRepository.savePurchase()
          - Inventory quantities update correctly
          - InventoryLog entries written with reason="PURCHASE"
          DONE WHEN: After saving a purchase, inventory qty increases correctly
```

---

### PHASE 4 — Billing Module

```
[ ] B1-1  Build Cart screen (billing/cart)
          - Split layout: search top, cart bottom
          - Item/variant search with recent items at top
          - Tap variant → add to cart (or increment qty)
          - Cart row: variant name, qty stepper, price, GST, line total
          DONE WHEN: Can add/remove items from cart

[ ] B1-2  Cart summary panel
          - Subtotal, GST breakdown by rate, discount input, grand total
          - Customer selector (Walk-in default, searchable customer list)
          - Udhaar toggle (only visible when customer selected)
          - "Generate Bill" button
          DONE WHEN: All calculations correct

[ ] B1-3  Wire Generate Bill
          - Calls BillingRepository.saveBill() with full transaction
          - Bill number generated correctly (INV-0001, INV-0002...)
          - Inventory decremented, logs written
          - Udhaar ledger written if applicable
          DONE WHEN: Full flow works end-to-end

[ ] B1-4  Bill Preview screen (billing/preview/{saleId})
          - Loads SaleWithItems from DB
          - Renders bill layout as specified in Section 5
          - "Save to Phone" button
          DONE WHEN: Bill displays correctly

[ ] B1-5  PDF generation
          - Uses Android PdfDocument API
          - Renders bill layout from Section 5 as PDF
          - Saves to Downloads/KiranaDukaan/{billNumber}.pdf
          - Uses FileProvider for Android 10+ scoped storage
          - Shows success toast with file path
          DONE WHEN: PDF file opens correctly in PDF viewer

[ ] B1-6  Saved Bills history screen (billing/history)
          - LazyColumn of all sales
          - Each row: bill number, date, customer/Walk-in, total, udhaar badge
          - Tap → Bill Preview
          DONE WHEN: History screen shows all saved bills
```

---

### PHASE 5 — Udhaar Module

```
[ ] U1-1  Customer List screen (udhaar/)
          - LazyColumn sorted by totalOutstanding DESC
          - Row: name, phone, outstanding (red if > 0)
          - FAB: Add Customer
          DONE WHEN: Shows customers with balances

[ ] U1-2  Add Customer bottom sheet or screen
          - Name (required), phone (optional)
          - Calls UdhaarRepository.addCustomer()
          DONE WHEN: Customer appears in list after add

[ ] U1-3  Customer Detail screen (udhaar/customer/{customerId})
          - Outstanding balance (large, prominent)
          - Ledger: CREDIT entries (linked to bill number), PAYMENT entries
          - "Record Payment" button → bottom sheet
          DONE WHEN: Ledger shows all entries correctly

[ ] U1-4  Record Payment bottom sheet
          - Amount field (validate <= totalOutstanding)
          - Notes field (optional)
          - Calls UdhaarRepository.recordPayment()
          - totalOutstanding updates immediately
          DONE WHEN: Payment recorded and balance decreases
```

---

### PHASE 6 — Backup Module

```
[ ] BK1-1 Google Sign-In setup
          - Add OAuth client ID in Google Cloud Console (SHA-1 from debug keystore)
          - Add client ID to strings.xml
          - Implement sign-in flow using GoogleSignInClient
          - Store account email to AppSettings.GOOGLE_ACCOUNT_EMAIL
          DONE WHEN: Can sign in and account email is saved

[ ] BK1-2 Drive REST API helper
          - Create DriveServiceHelper.kt
          - Build Drive service from signed-in account credential
          - Implement: uploadFile(filePath, fileName): String (returns fileId)
          - Implement: listBackupFiles(): List<DriveFile>
          - Implement: deleteFile(fileId)
          DONE WHEN: Can upload a test file to Drive app folder

[ ] BK1-3 BackupWorker implementation from Section 6.1
          - Full doWork() logic as specified
          - Registered with Hilt @HiltWorker
          DONE WHEN: Manual trigger uploads DB file successfully

[ ] BK1-4 WorkManager scheduling
          - scheduleBackup() function from Section 6.2
          - Called from Application.onCreate()
          DONE WHEN: Worker runs in background (verify in WorkManager inspector)

[ ] BK1-5 Notification channel + backup notifications
          - Create channel on app start
          - Success + failure notifications from Section 6.3
          DONE WHEN: Notifications appear after backup attempt

[ ] BK1-6 Backup screen (backup/)
          - All UI from Section 5 Backup screen spec
          - "Backup Now" triggers WorkManager one-time request
          DONE WHEN: Screen shows last backup info and manual trigger works
```

---

### PHASE 7 — Reports Module

```
[ ] R1-1  Reports screen shell with 4-tab layout
          - TabRow with: Sales, Top Items, GST, Trends
          DONE WHEN: Tabs switch correctly

[ ] R1-2  Sales tab
          - Period selector (Today/Week/Month/Custom date range)
          - Revenue, bill count, GST collected cards
          - Vico BarChart for daily revenue
          DONE WHEN: Chart shows real data

[ ] R1-3  Top Items tab
          - Period selector
          - Top 10 by qty list with revenue
          - Bottom 5 slow-movers list
          DONE WHEN: Lists populate from DB

[ ] R1-4  GST Report tab
          - Period selector
          - Table: GST Rate | Taxable Amount | GST Collected
          - Build from SaleItems grouped by gstRate
          DONE WHEN: Correct GST totals per rate shown

[ ] R1-5  Trends tab
          - Vico LineChart: last 30 days revenue
          - Best day of week calculation
          - Best selling category calculation
          DONE WHEN: Chart and stats render correctly
```

---

### PHASE 8 — Settings & Onboarding

```
[ ] S1-1  Settings screen (settings/)
          - All fields from Section 5 Settings spec
          - Auto-save on each field change
          - Re-schedules backup when frequency changes
          DONE WHEN: Changes persist across app restarts

[ ] S1-2  Onboarding screen (onboarding/)
          - 3 steps as specified in Section 5
          - Check on launch: if SHOP_NAME is empty → show onboarding
          - Skip if already set up
          DONE WHEN: First launch shows onboarding, subsequent launches skip it

[ ] S1-3  Low stock notification worker
          - Periodic WorkManager task (daily)
          - Queries getLowStockItems()
          - If count > 0: send notification from Section 6.3
          DONE WHEN: Notification fires when stock is low
```

---

### PHASE 9 — Dashboard & Polish

```
[ ] T1-1  Dashboard screen (dashboard/)
          - Today's revenue + bill count from DB
          - Low stock count badge
          - Last backup status
          - 4 quick action buttons
          - Low stock orange banner if applicable
          DONE WHEN: All data loads and navigation works

[ ] T1-2  Empty states
          - Every LazyColumn must have an EmptyState composable
          - Show relevant message + action button (e.g. "No items yet — Add your first item")
          DONE WHEN: Every list screen has empty state

[ ] T1-3  Error handling
          - Wrap all repository calls in try/catch in ViewModels
          - Show Snackbar on error with message
          - Log errors with Timber.e()
          DONE WHEN: No uncaught exceptions in any user flow

[ ] T1-4  Indian locale formatting
          - Apply formatCurrency() to every monetary display in the app
          - Apply formatDate() to every date display
          DONE WHEN: All amounts show ₹ with Indian comma format

[ ] T1-5  ProGuard / R8 configuration
          - Add keep rules for: Room entities, Hilt, Vico, Drive API models
          - Test release build
          DONE WHEN: Release APK runs without crashes

[ ] T1-6  Android version compatibility
          - Test on API 21 emulator
          - Fix any API level issues (use ActivityCompat, ContextCompat wrappers)
          - Test FileProvider for PDF save on Android 10+ and Android 7
          DONE WHEN: App works correctly on API 21 and API 30+ emulators

[ ] T1-7  APK size check
          - Build release APK
          - Verify size < 20 MB
          - Enable resource shrinking in release build config
          DONE WHEN: APK under size limit

[ ] T1-8  End-to-end smoke test
          - Add category → Add item + variant → New Purchase (stock IN)
          - Verify inventory qty increased
          - New Bill → add item to cart → Generate Bill
          - Verify inventory qty decreased, bill number correct, PDF saved
          - Add customer → generate Udhaar bill → record payment
          - Verify ledger and outstanding balance correct
          - Trigger manual backup → verify Drive file exists
          DONE WHEN: All 4 flows pass without errors
```

---

## SECTION 9 — CONSTRAINTS & RULES FOR THE LLM

1. **Never invent schema fields.** Only use fields defined in Section 2.
2. **Never skip a transaction.** Purchase save, Bill save, and Payment recording are all multi-step — wrap in `withTransaction {}`.
3. **All DB calls on IO dispatcher.** Use `viewModelScope.launch(Dispatchers.IO)` or repository-level coroutine scoping.
4. **StateFlow, not LiveData.** All ViewModel state exposed as `StateFlow<T>`.
5. **LazyColumn always.** Never use `Column` with `verticalScroll` for lists.
6. **Soft delete items and variants.** Never hard delete. Set `isActive = false`.
7. **Price and GST snapshots on SaleItems.** Never recalculate historical bill prices from current item data.
8. **Bill numbers are atomic.** Use a database transaction to read + increment `NEXT_BILL_NUMBER`.
9. **No internet required for core functions.** All inventory, billing, udhaar, reports work fully offline. Backup is the only network operation.
10. **Respect minSdk 21.** Do not use any API above level 21 without a compat wrapper.
11. **PDF uses Android PdfDocument API only.** No third-party PDF library.
12. **One ViewModel per screen.** Do not share ViewModels across screens except for data passing via nav args.
13. **Hilt for all injection.** No manual dependency passing. No companion object singletons.
14. **Test each phase before moving to next.** A phase is done only when all its tasks compile and run correctly on an emulator.

---

*End of Open Specification — Kirana Dukaan v1.0 MVP*

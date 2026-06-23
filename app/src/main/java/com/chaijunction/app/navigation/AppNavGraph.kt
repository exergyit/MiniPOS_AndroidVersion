package com.chaijunction.app.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

/**
 * Central registry of every navigation route in the app.
 *
 * Sourced from spec Section 5 and the Phase task list.
 * Parametric routes expose a helper function that builds the concrete path;
 * screens read the arg via [androidx.navigation.NavBackStackEntry.arguments].
 *
 * All routes are stub-only in Phase 0 / P0-6. Later phases (2–9) will replace the stub
 * composables with real screens in their respective [com.chaijunction.app.ui] sub-packages.
 */
object NavRoutes {
    const val DASHBOARD            = "dashboard"

    const val INVENTORY_LIST       = "inventory"
    const val INVENTORY_ADD        = "inventory/add"
    const val INVENTORY_DETAIL     = "inventory/detail/{itemId}"
    fun inventoryDetail(itemId: Int) = "inventory/detail/$itemId"
    const val ARG_ITEM_ID          = "itemId"
    const val INVENTORY_CATEGORIES = "inventory/categories"

    const val PURCHASE_LIST        = "purchase"
    const val PURCHASE_NEW         = "purchase/new"
    const val PURCHASE_SUPPLIERS   = "purchase/suppliers"

    const val BILLING_CART         = "billing/cart"
    const val BILLING_PREVIEW      = "billing/preview/{billNumber}"
    fun billingPreview(billNumber: String) = "billing/preview/$billNumber"
    const val ARG_BILL_NUMBER      = "billNumber"
    const val BILLING_HISTORY      = "billing/history"

    const val UDHAAR_LIST          = "udhaar"
    const val UDHAAR_CUSTOMER      = "udhaar/customer/{customerId}"
    fun udhaarCustomer(customerId: Int) = "udhaar/customer/$customerId"
    const val ARG_CUSTOMER_ID      = "customerId"

    const val REPORTS              = "reports"
    const val BACKUP               = "backup"
    const val SETTINGS             = "settings"
    const val ONBOARDING           = "onboarding"
}

@Composable
fun AppNavGraph(
    navController: NavHostController = rememberNavController(),
    startDestination: String = NavRoutes.DASHBOARD
) {
    NavHost(
        navController    = navController,
        startDestination = startDestination
    ) {
        composable(NavRoutes.DASHBOARD) {
            com.chaijunction.app.ui.dashboard.DashboardScreen(
                onNewBill = { navController.navigate(NavRoutes.BILLING_CART) },
                onAddPurchase = { navController.navigate(NavRoutes.PURCHASE_NEW) },
                onAddItem = { navController.navigate(NavRoutes.INVENTORY_ADD) },
                onUdhaar = { navController.navigate(NavRoutes.UDHAAR_LIST) },
                onInventory = { navController.navigate(NavRoutes.INVENTORY_LIST) },
                onReports = { navController.navigate(NavRoutes.REPORTS) },
                onBackup = { navController.navigate(NavRoutes.BACKUP) },
                onSettings = { navController.navigate(NavRoutes.SETTINGS) }
            )
        }

        composable(NavRoutes.INVENTORY_LIST) {
            com.chaijunction.app.ui.inventory.InventoryListScreen(
                onAddItem = { navController.navigate(NavRoutes.INVENTORY_ADD) },
                onItemClick = { id -> navController.navigate(NavRoutes.inventoryDetail(id)) },
                onManageCategories = { navController.navigate(NavRoutes.INVENTORY_CATEGORIES) }
            )
        }
        composable(NavRoutes.INVENTORY_ADD) {
            com.chaijunction.app.ui.inventory.AddItemScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() }
            )
        }
        composable(
            route     = NavRoutes.INVENTORY_DETAIL,
            arguments = listOf(navArgument(NavRoutes.ARG_ITEM_ID) { type = NavType.IntType })
        ) {
            com.chaijunction.app.ui.inventory.ItemDetailScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(NavRoutes.INVENTORY_CATEGORIES) {
            com.chaijunction.app.ui.inventory.CategoryManagementScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(NavRoutes.PURCHASE_LIST) {
            com.chaijunction.app.ui.purchase.PurchaseListScreen(
                onBack = { navController.popBackStack() },
                onNewPurchase = { navController.navigate(NavRoutes.PURCHASE_NEW) },
                onSuppliers = { navController.navigate(NavRoutes.PURCHASE_SUPPLIERS) }
            )
        }
        composable(NavRoutes.PURCHASE_NEW) {
            com.chaijunction.app.ui.purchase.NewPurchaseScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() }
            )
        }
        composable(NavRoutes.PURCHASE_SUPPLIERS) {
            com.chaijunction.app.ui.purchase.SupplierManagementScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(NavRoutes.BILLING_CART) {
            com.chaijunction.app.ui.billing.CartScreen(
                onBack = { navController.popBackStack() },
                onBillSaved = { billNumber ->
                    navController.navigate(NavRoutes.billingPreview(billNumber)) {
                        popUpTo(NavRoutes.BILLING_CART) { inclusive = true }
                    }
                },
                onHistory = { navController.navigate(NavRoutes.BILLING_HISTORY) }
            )
        }
        composable(
            route     = NavRoutes.BILLING_PREVIEW,
            arguments = listOf(navArgument(NavRoutes.ARG_BILL_NUMBER) { type = NavType.StringType })
        ) {
            com.chaijunction.app.ui.billing.BillPreviewScreen(
                onBack = { navController.popBackStack() },
                onDone = {
                    navController.popBackStack(NavRoutes.DASHBOARD, inclusive = false)
                }
            )
        }
        composable(NavRoutes.BILLING_HISTORY) {
            com.chaijunction.app.ui.billing.BillsHistoryScreen(
                onBack = { navController.popBackStack() },
                onOpenBill = { billNumber ->
                    navController.navigate(NavRoutes.billingPreview(billNumber))
                }
            )
        }

        composable(NavRoutes.UDHAAR_LIST) {
            com.chaijunction.app.ui.udhaar.CustomerListScreen(
                onBack = { navController.popBackStack() },
                onCustomerClick = { id -> navController.navigate(NavRoutes.udhaarCustomer(id)) }
            )
        }
        composable(
            route     = NavRoutes.UDHAAR_CUSTOMER,
            arguments = listOf(navArgument(NavRoutes.ARG_CUSTOMER_ID) { type = NavType.IntType })
        ) {
            com.chaijunction.app.ui.udhaar.CustomerDetailScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(NavRoutes.REPORTS) {
            com.chaijunction.app.ui.reports.ReportsScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(NavRoutes.BACKUP) {
            com.chaijunction.app.ui.backup.BackupScreen(
                onBack = { navController.popBackStack() },
                onSettings = { navController.navigate(NavRoutes.SETTINGS) }
            )
        }
        composable(NavRoutes.SETTINGS) {
            com.chaijunction.app.ui.settings.SettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(NavRoutes.ONBOARDING) {
            com.chaijunction.app.ui.onboarding.OnboardingScreen(
                onFinished = {
                    navController.navigate(NavRoutes.DASHBOARD) {
                        popUpTo(NavRoutes.ONBOARDING) { inclusive = true }
                    }
                }
            )
        }
    }
}


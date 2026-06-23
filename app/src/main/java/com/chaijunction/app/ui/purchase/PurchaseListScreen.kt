package com.chaijunction.app.ui.purchase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.chaijunction.app.ui.common.EmptyState
import com.chaijunction.app.util.FormatUtils

/**
 * Spec Phase 3 — PU1-2: Purchase List screen.
 *
 * Each row: supplier name (or "Walk-in"), date, total, item count.
 * Tap a row → Purchase Detail. Spec doesn't define a Purchase Detail screen explicitly so
 * tapping currently does nothing meaningful — the row stays tappable but `onPurchaseClick` is
 * a no-op from the nav graph until a future spec extension adds the detail screen. This keeps
 * the API stable for that future addition.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PurchaseListScreen(
    onBack: () -> Unit,
    onNewPurchase: () -> Unit,
    onSuppliers: () -> Unit,
    viewModel: PurchaseListViewModel = hiltViewModel()
) {
    val purchases by viewModel.purchases.collectAsState()
    val supplierNames by viewModel.supplierNames.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Purchases") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    TextButton(onClick = onSuppliers) { Text("Suppliers") }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onNewPurchase) { Text("New purchase") }
        }
    ) { padding ->
        if (purchases.isEmpty()) {
            EmptyState(
                message = "No purchases yet",
                actionLabel = "Record your first purchase",
                onAction = onNewPurchase,
                modifier = Modifier.fillMaxSize().padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(purchases, key = { it.purchase.id }) { p ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = p.purchase.supplierId?.let { supplierNames[it] } ?: "Walk-in supplier",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = FormatUtils.formatDate(p.purchase.date),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${p.items.size} items",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = FormatUtils.formatCurrency(p.purchase.total),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

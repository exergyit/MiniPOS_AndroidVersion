package com.chaijunction.app.ui.billing

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
 * Spec Phase 4 / B1-6 — saved-bills list. Tap → preview.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillsHistoryScreen(
    onBack: () -> Unit,
    onOpenBill: (String) -> Unit,
    viewModel: BillsHistoryViewModel = hiltViewModel()
) {
    val bills by viewModel.bills.collectAsState()
    val customerNames by viewModel.customerNames.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Saved bills") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        if (bills.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                EmptyState(message = "No bills yet. Save your first bill from the cart.")
            }
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(bills, key = { it.sale.id }) { sw ->
                val sale = sw.sale
                val customer = sale.customerId?.let { customerNames[it] } ?: "Walk-in"
                Card(modifier = Modifier.fillMaxWidth().clickable { onOpenBill(sale.billNumber) }) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(sale.billNumber, style = MaterialTheme.typography.titleSmall)
                            Text(
                                FormatUtils.formatCurrency(sale.total),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "$customer • ${FormatUtils.formatDateTime(sale.date)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${sw.items.size} item${if (sw.items.size == 1) "" else "s"}" +
                                if (sale.isUdhaar) " • udhaar" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

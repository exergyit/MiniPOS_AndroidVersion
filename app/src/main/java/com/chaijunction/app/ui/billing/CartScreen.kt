package com.chaijunction.app.ui.billing

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.chaijunction.app.data.db.dao.InventoryWithDetails
import com.chaijunction.app.data.db.entities.CustomerEntity
import com.chaijunction.app.ui.common.EmptyState
import com.chaijunction.app.util.FormatUtils

/**
 * Spec Phase 4 / B1-1, B1-2, B1-3 — Billing Cart screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartScreen(
    onBack: () -> Unit,
    onBillSaved: (String) -> Unit,
    onHistory: () -> Unit,
    viewModel: CartViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val saveState by viewModel.saveState.collectAsState()
    val variants by viewModel.pickableVariants.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showVariantPicker by remember { mutableStateOf(false) }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showAddCustomer by remember { mutableStateOf(false) }

    LaunchedEffect(saveState) {
        when (val s = saveState) {
            is CartSaveState.Success -> { viewModel.consumeSaveState(); onBillSaved(s.billNumber) }
            is CartSaveState.Error -> { snackbarHostState.showSnackbar(s.message); viewModel.consumeSaveState() }
            else -> Unit
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New bill") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    IconButton(onClick = onHistory) {
                        Icon(Icons.Default.History, contentDescription = "Saved bills")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            CartTotalsBar(
                state = state,
                onSave = viewModel::save,
                saving = saveState is CartSaveState.Saving
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                CustomerRow(
                    customer = state.customer,
                    isUdhaar = state.isUdhaar,
                    onPickCustomer = { showCustomerPicker = true },
                    onClearCustomer = { viewModel.setCustomer(null) },
                    onUdhaarChange = viewModel::setUdhaar
                )
            }

            item {
                OutlinedTextField(
                    value = if (state.discount == 0.0) "" else state.discount.toString(),
                    onValueChange = { viewModel.setDiscount(it.toDoubleOrNull() ?: 0.0) },
                    label = { Text("Discount ₹") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Items", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { showVariantPicker = true }) {
                        Icon(Icons.Default.Add, contentDescription = null); Text(" Add item")
                    }
                }
            }

            if (state.lines.isEmpty()) {
                item {
                    EmptyState(
                        message = "No items in cart yet",
                        actionLabel = "Add an item",
                        onAction = { showVariantPicker = true }
                    )
                }
            }

            itemsIndexed(state.lines, key = { _, l -> l.variantId }) { _, line ->
                CartLineCard(
                    line = line,
                    onQtyChange = { qty -> viewModel.setLineQty(line.variantId, qty) },
                    onRemove = { viewModel.removeLine(line.variantId) }
                )
            }
        }
    }

    if (showVariantPicker) {
        VariantPickerDialog(
            variants = variants,
            onPick = { v -> viewModel.addOrIncrement(v); showVariantPicker = false },
            onDismiss = { showVariantPicker = false }
        )
    }

    if (showCustomerPicker) {
        CustomerPickerDialog(
            viewModel = viewModel,
            onPick = { c -> viewModel.setCustomer(c); showCustomerPicker = false },
            onAddNew = { showCustomerPicker = false; showAddCustomer = true },
            onDismiss = { showCustomerPicker = false }
        )
    }

    if (showAddCustomer) {
        AddCustomerInlineDialog(
            onDismiss = { showAddCustomer = false },
            onCreate = { name, phone ->
                viewModel.addCustomerInline(name, phone) { /* selected via setCustomer */ }
                showAddCustomer = false
            }
        )
    }
}

@Composable
private fun CartTotalsBar(state: CartState, onSave: () -> Unit, saving: Boolean) {
    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TotalRow("Subtotal", state.totals.subtotal)
        if (state.totals.gstByRate.isNotEmpty()) {
            state.totals.gstByRate.forEach { (rate, amount) ->
                TotalRow("GST @ ${"%.0f".format(rate)}%", amount, small = true)
            }
        }
        if (state.discount > 0.0) TotalRow("Discount", -state.discount)
        HorizontalDivider()
        TotalRow("Grand total", state.totals.grandTotal, big = true)
        Button(
            onClick = onSave,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            enabled = !saving && state.lines.isNotEmpty()
        ) { Text(if (saving) "Saving…" else "Save bill") }
    }
}

@Composable
private fun TotalRow(label: String, amount: Double, big: Boolean = false, small: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = when {
                big -> MaterialTheme.typography.titleMedium
                small -> MaterialTheme.typography.bodySmall
                else -> MaterialTheme.typography.bodyMedium
            }
        )
        Text(
            text = FormatUtils.formatCurrency(amount),
            style = when {
                big -> MaterialTheme.typography.titleLarge
                small -> MaterialTheme.typography.bodySmall
                else -> MaterialTheme.typography.bodyMedium
            }
        )
    }
}

@Composable
private fun CustomerRow(
    customer: CustomerEntity?,
    isUdhaar: Boolean,
    onPickCustomer: () -> Unit,
    onClearCustomer: () -> Unit,
    onUdhaarChange: (Boolean) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Customer", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = customer?.name ?: "Walk-in",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (customer != null) {
                    OutlinedButton(onClick = onClearCustomer) { Text("Clear") }
                }
                Button(onClick = onPickCustomer, modifier = Modifier.padding(start = 8.dp)) { Text("Pick") }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Mark as udhaar (credit)")
                Switch(checked = isUdhaar, onCheckedChange = onUdhaarChange, enabled = customer != null)
            }
        }
    }
}

@Composable
private fun CartLineCard(
    line: CartLine,
    onQtyChange: (Double) -> Unit,
    onRemove: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${line.itemName} — ${line.variantLabel}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${FormatUtils.formatCurrency(line.sellingPrice)} per ${line.unit} • GST ${"%.0f".format(line.gstRate)}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, contentDescription = "Remove") }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = line.qty.toString(),
                    onValueChange = { v -> v.toDoubleOrNull()?.let(onQtyChange) },
                    label = { Text("Qty") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Stock ${"%.0f".format(line.availableStock)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider()
            Text(
                text = "Line total: ${FormatUtils.formatCurrency(line.sellingPrice * line.qty * (1.0 + line.gstRate / 100.0))}",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.End
            )
        }
    }
}

@Composable
private fun VariantPickerDialog(
    variants: List<InventoryWithDetails>,
    onPick: (InventoryWithDetails) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, variants) {
        if (query.isBlank()) variants else variants.filter {
            it.itemName.contains(query, ignoreCase = true) ||
                it.label.contains(query, ignoreCase = true)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick a variant") },
        text = {
            Column {
                OutlinedTextField(query, { query = it }, label = { Text("Search") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Box(modifier = Modifier.heightIn(max = 320.dp)) {
                    if (filtered.isEmpty()) {
                        Text("No variants in stock.", modifier = Modifier.padding(top = 16.dp))
                    } else {
                        LazyColumn {
                            items(filtered, key = { it.variantId }) { v ->
                                TextButton(onClick = { onPick(v) }, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text("${v.itemName} — ${v.label}", style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            "Stock ${"%.0f".format(v.quantity)} ${v.unit}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun CustomerPickerDialog(
    viewModel: CartViewModel,
    onPick: (CustomerEntity) -> Unit,
    onAddNew: () -> Unit,
    onDismiss: () -> Unit
) {
    val query by viewModel.customerQuery.collectAsState()
    val results by viewModel.customerResults.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick customer") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = viewModel::setCustomerQuery,
                    label = { Text("Search by name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Box(modifier = Modifier.heightIn(max = 280.dp)) {
                    if (results.isEmpty()) {
                        Text("No matching customers.", modifier = Modifier.padding(top = 16.dp))
                    } else {
                        LazyColumn {
                            items(results, key = { it.id }) { c ->
                                TextButton(onClick = { onPick(c) }, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Text(c.name, style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            text = if (c.phone.isBlank()) "Outstanding ${FormatUtils.formatCurrency(c.totalOutstanding)}"
                                            else "${c.phone} • Outstanding ${FormatUtils.formatCurrency(c.totalOutstanding)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onAddNew) { Text("+ Add new") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun AddCustomerInlineDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add customer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onCreate(name, phone) }) { Text("Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

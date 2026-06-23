package com.chaijunction.app.ui.purchase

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.chaijunction.app.data.db.dao.InventoryWithDetails
import com.chaijunction.app.util.FormatUtils

/**
 * Spec Phase 3 — PU1-3 / PU1-4: New Purchase form.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewPurchaseScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: NewPurchaseViewModel = hiltViewModel()
) {
    val form by viewModel.form.collectAsState()
    val saveState by viewModel.saveState.collectAsState()
    val suppliers by viewModel.suppliers.collectAsState()
    val variants by viewModel.pickableVariants.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var showDatePicker by remember { mutableStateOf(false) }
    var showVariantPicker by remember { mutableStateOf(false) }
    var showAddSupplier by remember { mutableStateOf(false) }

    val totalState = remember(form.lines) {
        derivedStateOf { form.lines.sumOf { it.lineTotal() } }
    }

    LaunchedEffect(saveState) {
        when (val s = saveState) {
            is NewPurchaseSaveState.Success -> { viewModel.consumeSaveState(); onSaved() }
            is NewPurchaseSaveState.Error -> { snackbarHostState.showSnackbar(s.message); viewModel.consumeSaveState() }
            else -> Unit
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New purchase") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Total", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = FormatUtils.formatCurrency(totalState.value),
                        style = MaterialTheme.typography.titleLarge
                    )
                }
                Button(
                    onClick = viewModel::save,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    enabled = saveState !is NewPurchaseSaveState.Saving
                ) { Text(if (saveState is NewPurchaseSaveState.Saving) "Saving…" else "Save purchase") }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SupplierPicker(
                    suppliers = suppliers.map { it.id to it.name },
                    selectedId = form.supplierId,
                    onSelect = viewModel::setSupplierId,
                    onAddNew = { showAddSupplier = true }
                )
            }

            item {
                OutlinedTextField(
                    value = FormatUtils.formatDate(form.date),
                    onValueChange = {},
                    label = { Text("Date") },
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth(),
                    trailingIcon = {
                        TextButton(onClick = { showDatePicker = true }) { Text("Change") }
                    }
                )
            }

            item {
                OutlinedTextField(
                    value = form.notes,
                    onValueChange = viewModel::setNotes,
                    label = { Text("Notes") },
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

            itemsIndexed(form.lines) { index, line ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${line.itemName} — ${line.variantLabel}", style = MaterialTheme.typography.titleSmall)
                                Text(line.unit, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { viewModel.removeLine(index) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove")
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = line.qty,
                                onValueChange = { v -> viewModel.updateLine(index) { it.copy(qty = v) } },
                                label = { Text("Qty") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = line.costPrice,
                                onValueChange = { v -> viewModel.updateLine(index) { it.copy(costPrice = v) } },
                                label = { Text("Cost ₹") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                        }
                        HorizontalDivider()
                        Text(
                            text = "Line total: ${FormatUtils.formatCurrency(line.lineTotal())}",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = androidx.compose.ui.text.style.TextAlign.End
                        )
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = form.date)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let(viewModel::setDate)
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }

    if (showVariantPicker) {
        VariantPickerDialog(
            variants = variants,
            onPick = { v -> viewModel.addLine(v); showVariantPicker = false },
            onDismiss = { showVariantPicker = false }
        )
    }

    if (showAddSupplier) {
        InlineAddSupplierDialog(
            onDismiss = { showAddSupplier = false },
            onCreate = { name, phone, addr ->
                viewModel.addSupplierInline(name, phone, addr) {}
                showAddSupplier = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SupplierPicker(
    suppliers: List<Pair<Int, String>>,
    selectedId: Int?,
    onSelect: (Int?) -> Unit,
    onAddNew: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val label = suppliers.firstOrNull { it.first == selectedId }?.second ?: "Walk-in (no supplier)"
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = label,
            onValueChange = {},
            label = { Text("Supplier") },
            readOnly = true,
            modifier = Modifier.menuAnchor().fillMaxWidth(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Walk-in (no supplier)") }, onClick = { onSelect(null); expanded = false })
            suppliers.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { onSelect(id); expanded = false })
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("+ Add supplier…") },
                onClick = { expanded = false; onAddNew() }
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
        if (query.isBlank()) variants
        else variants.filter {
            it.itemName.contains(query, ignoreCase = true) ||
                it.label.contains(query, ignoreCase = true)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick a variant") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Box(modifier = Modifier.heightIn(max = 320.dp)) {
                    if (filtered.isEmpty()) {
                        Text(
                            "No variants found. Add an item first.",
                            modifier = Modifier.padding(top = 16.dp)
                        )
                    } else {
                        LazyColumn {
                            itemsIndexed(filtered) { _, v ->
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
private fun InlineAddSupplierDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add supplier") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, singleLine = true)
                OutlinedTextField(address, { address = it }, label = { Text("Address") })
            }
        },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onCreate(name, phone, address) }) { Text("Create") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

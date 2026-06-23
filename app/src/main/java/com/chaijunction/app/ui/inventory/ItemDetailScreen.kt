package com.chaijunction.app.ui.inventory

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.chaijunction.app.data.db.entities.ItemVariantEntity
import com.chaijunction.app.util.ImageStorage
import kotlinx.coroutines.launch

private val GST_RATES = listOf(0.0, 5.0, 12.0, 18.0, 28.0)
private val UNIT_OPTIONS = listOf("kg", "litre", "piece", "packet", "dozen")

/**
 * Spec Phase 2 — I1-4: Item Detail / Edit screen.
 *
 * All fields editable; updates persist to Room via the ViewModel. Variants edit inline; tap +
 * to add a new variant; tap delete to soft-delete a variant. Soft-deleting the item itself goes
 * through a confirm dialog and pops back to the inventory list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemDetailScreen(
    onBack: () -> Unit,
    viewModel: ItemDetailViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by viewModel.state.collectAsState()
    val deleted by viewModel.deleted.collectAsState()
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showAddVariant by remember { mutableStateOf(false) }

    val pickImage = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = ImageStorage.saveItemImage(context, uri)
                viewModel.setImagePath(saved)
            }
        }
    }

    LaunchedEffect(deleted) { if (deleted) onBack() }

    val item = state.item
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(item?.name ?: "Item") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                },
                actions = {
                    TextButton(onClick = { showDeleteDialog = true }) {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            )
        }
    ) { padding ->
        if (item == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Loading…")
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ThumbnailRow(item.imagePath, onPick = { pickImage.launch(PickVisualMediaRequest()) })
            }
            item {
                OutlinedTextField(
                    value = item.name,
                    onValueChange = { v -> viewModel.updateItem { it.copy(name = v) } },
                    label = { Text("Item name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
            item {
                CategoryDropdown(
                    categories = state.categories.map { it.id to it.name },
                    selectedId = item.categoryId,
                    onSelect = { id -> viewModel.updateItem { it.copy(categoryId = id) } }
                )
            }
            item {
                GstDropdown(
                    selected = item.gstRate,
                    onSelect = { rate -> viewModel.updateItem { it.copy(gstRate = rate) } }
                )
            }
            item {
                OutlinedTextField(
                    value = item.reorderLevel.toString(),
                    onValueChange = { v -> viewModel.updateItem { it.copy(reorderLevel = v.toIntOrNull() ?: 0) } },
                    label = { Text("Reorder level") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Variants", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { showAddVariant = true }) {
                        Icon(Icons.Default.Add, contentDescription = null); Text(" Add variant")
                    }
                }
            }

            items(state.variants, key = { it.id }) { variant ->
                VariantEditCard(
                    variant = variant,
                    currentStock = state.inventoryByVariant[variant.id] ?: 0.0,
                    onUpdate = viewModel::updateVariant,
                    onDelete = { viewModel.deleteVariant(variant.id) }
                )
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete item?") },
            text = { Text("This will hide the item from the catalogue. Past sales remain unaffected.") },
            confirmButton = {
                TextButton(onClick = { showDeleteDialog = false; viewModel.deleteItem() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddVariant) {
        AddVariantDialog(
            onDismiss = { showAddVariant = false },
            onAdd = { label, unit, price ->
                viewModel.addVariant(label, unit, price)
                showAddVariant = false
            }
        )
    }
}

@Composable
private fun ThumbnailRow(imagePath: String?, onPick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                if (imagePath != null) AsyncImage(model = imagePath, contentDescription = null)
                else Icon(Icons.Default.Image, contentDescription = null)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Thumbnail", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = if (imagePath != null) "Tap to replace" else "Tap to pick from gallery",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onPick) { Text(if (imagePath != null) "Replace" else "Pick") }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryDropdown(
    categories: List<Pair<Int, String>>,
    selectedId: Int?,
    onSelect: (Int?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val label = categories.firstOrNull { it.first == selectedId }?.second ?: "Uncategorized"
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = label,
            onValueChange = {},
            label = { Text("Category") },
            readOnly = true,
            modifier = Modifier.menuAnchor().fillMaxWidth(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Uncategorized") }, onClick = { onSelect(null); expanded = false })
            categories.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { onSelect(id); expanded = false })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GstDropdown(selected: Double, onSelect: (Double) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = "${selected.toInt()}%",
            onValueChange = {},
            label = { Text("GST rate") },
            readOnly = true,
            modifier = Modifier.menuAnchor().fillMaxWidth(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            GST_RATES.forEach { rate ->
                DropdownMenuItem(text = { Text("${rate.toInt()}%") }, onClick = { onSelect(rate); expanded = false })
            }
        }
    }
}

@Composable
private fun VariantEditCard(
    variant: ItemVariantEntity,
    currentStock: Double,
    onUpdate: (ItemVariantEntity) -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = variant.label,
                onValueChange = { v -> onUpdate(variant.copy(label = v)) },
                label = { Text("Label") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            UnitDropdown(variant.unit) { v -> onUpdate(variant.copy(unit = v)) }
            OutlinedTextField(
                value = variant.sellingPrice.toString(),
                onValueChange = { v -> onUpdate(variant.copy(sellingPrice = v.toDoubleOrNull() ?: 0.0)) },
                label = { Text("Selling price (₹)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Stock: ${"%.0f".format(currentStock)} ${variant.unit}", style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = null)
                    Text(" Remove")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnitDropdown(selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected.ifBlank { "Pick unit" },
            onValueChange = {},
            label = { Text("Unit") },
            readOnly = true,
            modifier = Modifier.menuAnchor().fillMaxWidth(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            UNIT_OPTIONS.forEach { unit ->
                DropdownMenuItem(text = { Text(unit) }, onClick = { onSelect(unit); expanded = false })
            }
        }
    }
}

@Composable
private fun AddVariantDialog(
    onDismiss: () -> Unit,
    onAdd: (label: String, unit: String, price: Double) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("piece") }
    var price by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add variant") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label, onValueChange = { label = it },
                    label = { Text("Label e.g. 1 kg") }, singleLine = true
                )
                UnitDropdown(unit) { unit = it }
                OutlinedTextField(
                    value = price, onValueChange = { price = it },
                    label = { Text("Price (₹)") }, singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val p = price.toDoubleOrNull() ?: 0.0
                if (label.isNotBlank() && p > 0.0) onAdd(label, unit, p)
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}


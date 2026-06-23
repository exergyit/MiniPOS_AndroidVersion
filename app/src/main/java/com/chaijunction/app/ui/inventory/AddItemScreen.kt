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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.material3.TextField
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
import com.chaijunction.app.util.ImageStorage
import kotlinx.coroutines.launch

private val GST_RATES = listOf(0.0, 5.0, 12.0, 18.0, 28.0)
private val UNIT_OPTIONS = listOf("kg", "litre", "piece", "packet", "dozen")

/**
 * Spec Phase 2 — I1-3: Add Item screen.
 *
 * On Save → ViewModel runs the create transaction (item + variants + inventory rows). Successful
 * save navigates back to the Inventory List via [onSaved].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddItemScreen(
    onBack: () -> Unit,
    onSaved: () -> Unit,
    viewModel: AddItemViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val form by viewModel.form.collectAsState()
    val saveState by viewModel.saveState.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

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

    LaunchedEffect(saveState) {
        when (val s = saveState) {
            is AddItemSaveState.Success -> {
                viewModel.consumeSaveState()
                onSaved()
            }
            is AddItemSaveState.Error -> {
                snackbarHostState.showSnackbar(s.message)
                viewModel.consumeSaveState()
            }
            else -> Unit
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Add Item") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = viewModel::save,
                    enabled = saveState !is AddItemSaveState.Saving
                ) { Text(if (saveState is AddItemSaveState.Saving) "Saving…" else "Save") }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = form.name,
                    onValueChange = viewModel::setName,
                    label = { Text("Item name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            item {
                CategoryPicker(
                    categories = categories.map { it.id to it.name },
                    selectedId = form.categoryId,
                    onSelect = viewModel::setCategoryId,
                    onCreate = { name -> viewModel.addCategoryInline(name) {} }
                )
            }

            item {
                GstRateDropdown(
                    selected = form.gstRate,
                    onSelect = viewModel::setGstRate
                )
            }

            item {
                OutlinedTextField(
                    value = form.reorderLevel.toString(),
                    onValueChange = { v -> viewModel.setReorderLevel(v.toIntOrNull() ?: 0) },
                    label = { Text("Reorder level") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }

            item { ThumbnailPicker(form.imagePath, onPick = { pickImage.launch(PickVisualMediaRequest()) }) }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Variants", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = viewModel::addVariantRow) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Text(" Add variant")
                    }
                }
            }

            itemsIndexed(form.variants) { index, draft ->
                VariantRow(
                    draft = draft,
                    onLabelChange = { v -> viewModel.updateVariant(index) { it.copy(label = v) } },
                    onUnitChange = { v -> viewModel.updateVariant(index) { it.copy(unit = v) } },
                    onPriceChange = { v -> viewModel.updateVariant(index) { it.copy(sellingPrice = v) } },
                    onRemove = { viewModel.removeVariantRow(index) },
                    canRemove = form.variants.size > 1
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryPicker(
    categories: List<Pair<Int, String>>,
    selectedId: Int?,
    onSelect: (Int?) -> Unit,
    onCreate: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var showCreateDialog by remember { mutableStateOf(false) }
    val selectedLabel = categories.firstOrNull { it.first == selectedId }?.second ?: "Uncategorized"

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            label = { Text("Category") },
            readOnly = true,
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Uncategorized") }, onClick = { onSelect(null); expanded = false })
            categories.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { onSelect(id); expanded = false })
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("+ New category…") },
                onClick = { expanded = false; showCreateDialog = true }
            )
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New category") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category name") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (name.isNotBlank()) {
                        onCreate(name.trim())
                        showCreateDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GstRateDropdown(selected: Double, onSelect: (Double) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = "${selected.toInt()}%",
            onValueChange = {},
            label = { Text("GST rate") },
            readOnly = true,
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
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
private fun ThumbnailPicker(imagePath: String?, onPick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier.size(64.dp),
                contentAlignment = Alignment.Center
            ) {
                if (imagePath != null) {
                    AsyncImage(model = imagePath, contentDescription = null)
                } else {
                    Icon(Icons.Default.Image, contentDescription = null)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Thumbnail", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = if (imagePath != null) "Tap to replace" else "Optional — tap to pick",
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
private fun VariantRow(
    draft: VariantDraft,
    onLabelChange: (String) -> Unit,
    onUnitChange: (String) -> Unit,
    onPriceChange: (String) -> Unit,
    onRemove: () -> Unit,
    canRemove: Boolean
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = draft.label,
                onValueChange = onLabelChange,
                label = { Text("Label e.g. 1 kg") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            UnitPicker(draft.unit, onUnitChange)
            OutlinedTextField(
                value = draft.sellingPrice,
                onValueChange = onPriceChange,
                label = { Text("Selling price (₹)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            if (canRemove) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onRemove) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Text(" Remove")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnitPicker(selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = selected.ifBlank { "Pick unit" },
            onValueChange = {},
            label = { Text("Unit") },
            readOnly = true,
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) }
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            UNIT_OPTIONS.forEach { unit ->
                DropdownMenuItem(text = { Text(unit) }, onClick = { onSelect(unit); expanded = false })
            }
        }
    }
}

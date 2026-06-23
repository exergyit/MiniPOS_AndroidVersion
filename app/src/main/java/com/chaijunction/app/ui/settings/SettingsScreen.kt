package com.chaijunction.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

/**
 * Spec Phase 8 / S1-1 — Settings screen.
 *
 * Auto-save: text fields commit on focus loss; dropdowns commit on selection. Backup frequency
 * triggers `scheduleBackup` so the WorkManager periodic schedule updates immediately.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val error by viewModel.error.collectAsState()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(error) {
        error?.let {
            snackbar.showSnackbar(it)
            viewModel.consumeError()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        if (!state.loaded) return@Scaffold
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SettingsGroup("Shop Details") {
                    AutoSaveTextField(
                        value = state.shopName,
                        label = "Shop Name",
                        onCommit = viewModel::saveShopName
                    )
                    AutoSaveTextField(
                        value = state.gstNumber,
                        label = "GST Number (optional)",
                        onCommit = viewModel::saveGstNumber
                    )
                }
            }
            item {
                SettingsGroup("Billing") {
                    AutoSaveTextField(
                        value = state.billPrefix,
                        label = "Bill Prefix (e.g. INV)",
                        onCommit = viewModel::saveBillPrefix
                    )
                    DropdownField(
                        label = "Default GST Rate",
                        value = "${state.defaultGstRate}%",
                        options = listOf("0", "5", "12", "18", "28").map { it to "$it%" },
                        onSelect = viewModel::saveDefaultGstRate
                    )
                }
            }
            item {
                SettingsGroup("Backup") {
                    val frequencies = listOf(
                        "12" to "Every 12 hours",
                        "24" to "Daily",
                        "48" to "Every 2 days",
                        "168" to "Weekly"
                    )
                    val currentLabel = frequencies.firstOrNull { it.first == state.backupFrequencyHours }?.second
                        ?: "Every ${state.backupFrequencyHours}h"
                    DropdownField(
                        label = "Backup Frequency",
                        value = currentLabel,
                        options = frequencies,
                        onSelect = { hours ->
                            viewModel.saveBackupFrequency(hours.toLong(), context)
                        }
                    )
                }
            }
            item {
                SettingsGroup("Account") {
                    if (state.googleEmail.isBlank()) {
                        Text(
                            "Not signed in. Sign in from the Backup screen.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Google account", style = MaterialTheme.typography.labelMedium)
                                Text(state.googleEmail, style = MaterialTheme.typography.bodyMedium)
                            }
                            OutlinedButton(onClick = viewModel::signOutGoogle) { Text("Sign out") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun AutoSaveTextField(
    value: String,
    label: String,
    onCommit: (String) -> Unit
) {
    var local by remember(value) { mutableStateOf(value) }
    OutlinedTextField(
        value = local,
        onValueChange = { local = it },
        label = { Text(label) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focus ->
                if (!focus.isFocused && local != value) onCommit(local)
            }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DropdownField(
    label: String,
    value: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        trailingIcon = {
            IconButton(onClick = { expanded = true }) {
                Icon(Icons.Default.ArrowDropDown, contentDescription = "Open")
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
        options.forEach { (key, label) ->
            DropdownMenuItem(
                text = { Text(label) },
                onClick = {
                    onSelect(key)
                    expanded = false
                }
            )
        }
    }
}

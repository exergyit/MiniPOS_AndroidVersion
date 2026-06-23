package com.chaijunction.app.ui.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.chaijunction.app.data.db.entities.BackupLogEntity
import com.chaijunction.app.util.FormatUtils

/**
 * Spec Phase 6 / BK1-6 — Backup screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    onBack: () -> Unit,
    onSettings: () -> Unit,
    viewModel: BackupViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val signInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result -> viewModel.onSignInResult(result.data) }

    LaunchedEffect(state.signInError) {
        state.signInError?.let { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Backup") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Google account", style = MaterialTheme.typography.titleMedium)
                        if (state.email.isBlank()) {
                            Text(
                                "Not connected — backups will not run.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Button(onClick = { signInLauncher.launch(viewModel.signInIntent()) }) {
                                Text("Sign in with Google")
                            }
                        } else {
                            Text(state.email, style = MaterialTheme.typography.bodyMedium)
                            OutlinedButton(onClick = viewModel::signOut) { Text("Sign out") }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Last successful backup", style = MaterialTheme.typography.titleMedium)
                        val last = state.lastSuccess
                        if (last == null) {
                            Text("Never", style = MaterialTheme.typography.bodyLarge)
                        } else {
                            Text(FormatUtils.formatDateTime(last.timestamp), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "${"%.1f".format(last.backupSizeBytes / (1024.0 * 1024.0))} MB",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = { viewModel.backupNow(context) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Backup now") }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Backup frequency", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Every ${state.frequencyHours} hours",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = onSettings) { Text("Change") }
                    }
                }
            }

            item {
                Text("Recent activity", style = MaterialTheme.typography.titleMedium)
            }

            if (state.logs.isEmpty()) {
                item { Text("No backup attempts yet.") }
            } else {
                items(state.logs, key = { it.id }) { log -> BackupLogRow(log) }
            }
        }
    }
}

@Composable
private fun BackupLogRow(log: BackupLogEntity) {
    val (label, color) = when (log.status) {
        "SUCCESS" -> "Success" to MaterialTheme.colorScheme.primary
        "FAILED" -> "Failed" to MaterialTheme.colorScheme.error
        else -> "In progress" to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.padding(end = 8.dp)) {
                Text(label, style = MaterialTheme.typography.titleSmall, color = color)
                Text(
                    FormatUtils.formatDateTime(log.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (log.backupSizeBytes > 0L) {
                Text(
                    "${"%.1f".format(log.backupSizeBytes / (1024.0 * 1024.0))} MB",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

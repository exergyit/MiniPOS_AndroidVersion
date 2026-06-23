package com.chaijunction.app.ui.udhaar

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.chaijunction.app.data.db.dao.LedgerEntryWithBill
import com.chaijunction.app.ui.common.EmptyState
import com.chaijunction.app.util.FormatUtils

/**
 * Spec Phase 5 / U1-3 + U1-4 — Customer detail screen with payment dialog.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerDetailScreen(
    onBack: () -> Unit,
    viewModel: CustomerDetailViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val paymentState by viewModel.paymentState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showPayment by remember { mutableStateOf(false) }

    LaunchedEffect(paymentState) {
        when (val p = paymentState) {
            is PaymentState.Error -> {
                snackbarHostState.showSnackbar(p.message)
                viewModel.consumePaymentState()
            }
            is PaymentState.Success -> {
                showPayment = false
                viewModel.consumePaymentState()
            }
            else -> Unit
        }
    }

    val customer = state.customer
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(customer?.name ?: "Customer") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Button(
                onClick = { showPayment = true },
                enabled = (customer?.totalOutstanding ?: 0.0) > 0.0,
                modifier = Modifier.fillMaxWidth().padding(16.dp)
            ) { Text("Record payment") }
        }
    ) { padding ->
        if (customer == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Customer not found")
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (customer.totalOutstanding > 0.0)
                            MaterialTheme.colorScheme.errorContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Outstanding", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = FormatUtils.formatCurrency(customer.totalOutstanding),
                            style = MaterialTheme.typography.headlineMedium
                        )
                        if (customer.phone.isNotBlank()) {
                            Text(customer.phone, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            item {
                Text("Ledger", style = MaterialTheme.typography.titleMedium)
            }

            if (state.ledger.isEmpty()) {
                item {
                    EmptyState(message = "No ledger entries yet.")
                }
                return@LazyColumn
            }

            items(state.ledger, key = { it.id }) { entry -> LedgerRow(entry) }
        }
    }

    if (showPayment) {
        RecordPaymentDialog(
            maxAmount = customer?.totalOutstanding ?: 0.0,
            saving = paymentState is PaymentState.Saving,
            onDismiss = { showPayment = false },
            onSubmit = { amount, notes -> viewModel.recordPayment(amount, notes) }
        )
    }
}

@Composable
private fun LedgerRow(entry: LedgerEntryWithBill) {
    val isCredit = entry.type == "CREDIT"
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isCredit) "Credit" else "Payment",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = FormatUtils.formatDateTime(entry.date),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isCredit && !entry.billNumber.isNullOrBlank()) {
                    Text(
                        text = "Bill ${entry.billNumber}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (entry.notes.isNotBlank()) {
                    Text(entry.notes, style = MaterialTheme.typography.bodySmall)
                }
            }
            Text(
                text = (if (isCredit) "+ " else "- ") + FormatUtils.formatCurrency(entry.amount),
                style = MaterialTheme.typography.titleMedium,
                color = if (isCredit) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun RecordPaymentDialog(
    maxAmount: Double,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (Double, String) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    val parsed = amountText.toDoubleOrNull()
    val isValid = parsed != null && parsed > 0.0 && parsed <= maxAmount + 0.001
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record payment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Outstanding: ${FormatUtils.formatCurrency(maxAmount)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text("Amount ₹") },
                    singleLine = true,
                    isError = amountText.isNotEmpty() && !isValid
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") }
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid && !saving,
                onClick = { parsed?.let { onSubmit(it, notes) } }
            ) { Text(if (saving) "Saving…" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

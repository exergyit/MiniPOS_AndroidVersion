package com.chaijunction.app.ui.billing

import android.content.Intent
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
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import com.chaijunction.app.util.FormatUtils
import com.chaijunction.app.util.PdfBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Spec Phase 4 / B1-4 + B1-5 — Bill Preview screen.
 *
 * Renders the saved bill in a print-like layout, plus a "Share PDF" action that builds the PDF
 * via [PdfBuilder] (B1-5) and fires `Intent.ACTION_SEND`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillPreviewScreen(
    onBack: () -> Unit,
    onDone: () -> Unit,
    viewModel: BillPreviewViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Bill ${viewModel.billNumber}") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val sale = state.sale
                    if (sale != null) {
                        IconButton(onClick = {
                            scope.launch {
                                try {
                                    val file = withContext(Dispatchers.IO) {
                                        PdfBuilder.buildBillPdf(
                                            context = context,
                                            data = PdfBuilder.BillPdfData(
                                                sale = sale,
                                                lines = state.lines,
                                                customer = state.customer,
                                                shopName = state.shopName,
                                                gstNumber = state.gstNumber
                                            )
                                        )
                                    }
                                    val uri = FileProvider.getUriForFile(
                                        context, "${context.packageName}.fileprovider", file
                                    )
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share bill"))
                                } catch (t: Throwable) {
                                    Timber.e(t, "PDF share failed")
                                    snackbarHostState.showSnackbar(t.message ?: "PDF generation failed")
                                }
                            }
                        }) {
                            Icon(Icons.Default.Share, contentDescription = "Share PDF")
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Button(
                onClick = onDone,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                enabled = state.sale != null
            ) { Text("Done") }
        }
    ) { padding ->
        when {
            state.loading -> {
                Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            state.notFound -> {
                Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Bill not found")
                        OutlinedButton(onClick = onBack, modifier = Modifier.padding(top = 8.dp)) { Text("Back") }
                    }
                }
            }
            else -> BillContent(state, padding)
        }
    }
}

@Composable
private fun BillContent(state: BillPreviewState, padding: PaddingValues) {
    val sale = state.sale ?: return
    val gstByRate = remember(state.lines) {
        state.lines.groupBy { it.gstRate }
            .mapValues { (_, ls) -> ls.sumOf { it.qty * it.sellingPrice * (it.gstRate / 100.0) } }
    }
    val subtotal = state.lines.sumOf { it.qty * it.sellingPrice }
    val gstTotal = gstByRate.values.sum()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(padding),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = state.shopName.ifBlank { "ChaiJunction" },
                        style = MaterialTheme.typography.titleLarge
                    )
                    if (state.gstNumber.isNotBlank()) {
                        Text(
                            text = "GSTIN: ${state.gstNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text("Tax Invoice", style = MaterialTheme.typography.titleMedium)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    KeyValueRow("Bill #", sale.billNumber)
                    KeyValueRow("Date", FormatUtils.formatDateTime(sale.date))
                    KeyValueRow(
                        label = "Customer",
                        value = state.customer?.name ?: "Walk-in",
                        sub = state.customer?.phone?.takeIf { it.isNotBlank() }
                    )
                    if (sale.isUdhaar) {
                        Text(
                            text = "Marked as udhaar / on credit",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        item {
            Text("Items", style = MaterialTheme.typography.titleMedium)
        }

        items(state.lines, key = { it.saleItemId }) { line ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${line.itemName} — ${line.variantLabel}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${"%.2f".format(line.qty)} ${line.unit} × ${FormatUtils.formatCurrency(line.sellingPrice)} • GST ${"%.0f".format(line.gstRate)}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = FormatUtils.formatCurrency(
                            line.qty * line.sellingPrice * (1.0 + line.gstRate / 100.0)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.End
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    KeyValueRow("Subtotal", FormatUtils.formatCurrency(subtotal))
                    gstByRate.toSortedMap().forEach { (rate, amount) ->
                        KeyValueRow("GST @ ${"%.0f".format(rate)}%", FormatUtils.formatCurrency(amount))
                    }
                    if (sale.discount > 0.0) {
                        KeyValueRow("Discount", "- ${FormatUtils.formatCurrency(sale.discount)}")
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    KeyValueRow("Grand total", FormatUtils.formatCurrency(sale.total), big = true)
                }
            }
        }
    }
}

@Composable
private fun KeyValueRow(label: String, value: String, sub: String? = null, big: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text(
                text = label,
                style = if (big) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium
            )
            sub?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            text = value,
            style = if (big) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium
        )
    }
}

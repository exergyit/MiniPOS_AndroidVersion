package com.chaijunction.app.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.DateRangePicker
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.chaijunction.app.data.db.dao.GstSummaryRow
import com.chaijunction.app.data.db.dao.TopSellingItem
import com.chaijunction.app.ui.common.EmptyState
import com.chaijunction.app.util.FormatUtils
import com.patrykandpatrick.vico.compose.axis.horizontal.rememberBottomAxis
import com.patrykandpatrick.vico.compose.axis.vertical.rememberStartAxis
import com.patrykandpatrick.vico.compose.chart.Chart
import com.patrykandpatrick.vico.compose.chart.column.columnChart
import com.patrykandpatrick.vico.compose.chart.line.lineChart
import com.patrykandpatrick.vico.core.entry.entryModelOf

/**
 * Spec Phase 7 / R1-1..R1-5 — Reports screen with 4 tabs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    onBack: () -> Unit,
    viewModel: ReportsViewModel = hiltViewModel()
) {
    var tab by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Reports") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back") }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                listOf("Sales", "Top items", "GST", "Trends").forEachIndexed { idx, label ->
                    Tab(
                        selected = tab == idx,
                        onClick = { tab = idx },
                        text = { Text(label) }
                    )
                }
            }

            when (tab) {
                0 -> SalesTab(viewModel)
                1 -> TopItemsTab(viewModel)
                2 -> GstTab(viewModel)
                3 -> TrendsTab(viewModel)
            }
        }
    }
}

@Composable
private fun SalesTab(viewModel: ReportsViewModel) {
    val totals by viewModel.totals.collectAsState()
    val daily = totals.daily
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { PeriodSelector(viewModel) }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("Revenue", FormatUtils.formatCurrency(totals.revenue), Modifier.weight(1f))
                StatCard("Bills", totals.billCount.toString(), Modifier.weight(1f))
                StatCard("GST", FormatUtils.formatCurrency(totals.gst), Modifier.weight(1f))
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Daily revenue", style = MaterialTheme.typography.titleMedium)
                    if (daily.isEmpty()) {
                        EmptyState(message = "No sales in this period yet.")
                    } else {
                        val values = daily.map { it.revenue.toFloat() }.ifEmpty { listOf(0f) }
                        Chart(
                            chart = columnChart(),
                            model = entryModelOf(*values.toTypedArray()),
                            startAxis = rememberStartAxis(),
                            bottomAxis = rememberBottomAxis(),
                            modifier = Modifier.fillMaxWidth().height(220.dp).padding(top = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopItemsTab(viewModel: ReportsViewModel) {
    val top by viewModel.topSelling.collectAsState()
    val bottom by viewModel.bottomSelling.collectAsState()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { PeriodSelector(viewModel) }
        item { Text("Top 10 by quantity sold", style = MaterialTheme.typography.titleMedium) }
        if (top.isEmpty()) item { EmptyState(message = "No sales in this period.") }
        items(top, key = { "top-${it.variantId}" }) { row -> TopItemRow(row) }
        item { HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp)) }
        item { Text("Bottom 5 (slow movers)", style = MaterialTheme.typography.titleMedium) }
        if (bottom.isEmpty()) item { EmptyState(message = "No active variants.") }
        items(bottom, key = { "bot-${it.variantId}" }) { row -> TopItemRow(row) }
    }
}

@Composable
private fun TopItemRow(item: TopSellingItem) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${item.itemName} — ${item.label}", style = MaterialTheme.typography.titleSmall)
                Text(
                    "Qty sold: ${"%.2f".format(item.totalQty)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                FormatUtils.formatCurrency(item.totalRevenue),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun GstTab(viewModel: ReportsViewModel) {
    val rows by viewModel.gstRows.collectAsState()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item { PeriodSelector(viewModel) }
        item { Text("GST collected by rate", style = MaterialTheme.typography.titleMedium) }
        item { GstHeader() }
        if (rows.isEmpty()) item { EmptyState(message = "No taxable sales in this period.") }
        items(rows, key = { "gst-${it.gstRate}" }) { row -> GstRow(row) }
        if (rows.isNotEmpty()) {
            item {
                val totalTaxable = rows.sumOf { it.taxableAmount }
                val totalGst = rows.sumOf { it.gstCollected }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        CellText("Total", weight = 1f, bold = true)
                        CellText(FormatUtils.formatCurrency(totalTaxable), weight = 1.5f, bold = true, end = true)
                        CellText(FormatUtils.formatCurrency(totalGst), weight = 1.5f, bold = true, end = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun GstHeader() {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            CellText("Rate", weight = 1f, bold = true)
            CellText("Taxable", weight = 1.5f, bold = true, end = true)
            CellText("GST", weight = 1.5f, bold = true, end = true)
        }
    }
}

@Composable
private fun GstRow(row: GstSummaryRow) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            CellText("${"%.0f".format(row.gstRate)}%", weight = 1f)
            CellText(FormatUtils.formatCurrency(row.taxableAmount), weight = 1.5f, end = true)
            CellText(FormatUtils.formatCurrency(row.gstCollected), weight = 1.5f, end = true)
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.CellText(
    text: String,
    weight: Float,
    bold: Boolean = false,
    end: Boolean = false
) {
    Text(
        text = text,
        modifier = Modifier.weight(weight),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        textAlign = if (end) TextAlign.End else TextAlign.Start
    )
}

@Composable
private fun TrendsTab(viewModel: ReportsViewModel) {
    val stats by viewModel.trends.collectAsState()
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Last 30 days revenue", style = MaterialTheme.typography.titleMedium)
                    if (stats.daily.isEmpty()) {
                        EmptyState(message = "No sales recorded yet.")
                    } else {
                        val values = stats.daily.map { it.revenue.toFloat() }.ifEmpty { listOf(0f) }
                        Chart(
                            chart = lineChart(),
                            model = entryModelOf(*values.toTypedArray()),
                            startAxis = rememberStartAxis(),
                            bottomAxis = rememberBottomAxis(),
                            modifier = Modifier.fillMaxWidth().height(220.dp).padding(top = 8.dp)
                        )
                    }
                }
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCard("Best day of week", stats.bestDayOfWeek ?: "—", Modifier.weight(1f))
                StatCard("Best category", stats.bestCategory ?: "—", Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PeriodSelector(viewModel: ReportsViewModel) {
    val period by viewModel.period.collectAsState()
    val custom by viewModel.customRange.collectAsState()
    var showRange by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Period.entries.forEach { p ->
            AssistChip(
                onClick = { if (p == Period.CUSTOM) showRange = true else viewModel.setPeriod(p) },
                label = { Text(label(p, custom)) },
                colors = if (period == p)
                    AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                else AssistChipDefaults.assistChipColors()
            )
        }
    }
    if (showRange) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showRange = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val from = state.selectedStartDateMillis
                        val to = state.selectedEndDateMillis
                        if (from != null && to != null) viewModel.setCustomRange(from, to)
                        showRange = false
                    }
                ) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { showRange = false }) { Text("Cancel") } }
        ) { DateRangePicker(state = state) }
    }
}

private fun label(p: Period, custom: CustomRange?): String = when (p) {
    Period.TODAY -> "Today"
    Period.WEEK -> "Week"
    Period.MONTH -> "Month"
    Period.CUSTOM -> if (custom == null) "Custom"
    else "${FormatUtils.formatDate(custom.from)} → ${FormatUtils.formatDate(custom.to)}"
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

package com.example.ui.screens.tabs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.DataSource
import com.example.domain.model.HealthReading
import com.example.domain.model.HistoryDateFilter
import com.example.domain.model.TrendPeriod
import com.example.ui.MainUiState
import com.example.ui.components.DemoDataBadge
import com.example.ui.components.ManualEntrySheet
import com.example.ui.components.SourceChip
import com.example.ui.components.VitalBarChart
import com.example.ui.components.VitalLineChart
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalVitalColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TrendsScreen(
    uiState: MainUiState,
    onOpenInsights: () -> Unit
) {
    val vitalColors = LocalVitalColors.current
    var selectedPeriod by rememberSaveable { mutableStateOf(TrendPeriod.WEEK) }

    val now = remember(uiState.allReadings) { System.currentTimeMillis() }
    val currentReadings = remember(uiState.allReadings, selectedPeriod, now) {
        val start = now - selectedPeriod.durationMs
        uiState.allReadings.filter { it.timestamp >= start }.sortedBy { it.timestamp }
    }
    val previousReadings = remember(uiState.allReadings, selectedPeriod, now) {
        val end = now - selectedPeriod.durationMs
        val start = end - selectedPeriod.durationMs
        uiState.allReadings.filter { it.timestamp in start until end }
    }

    val hrDelta = remember(currentReadings, previousReadings) {
        computeDelta(
            currentReadings.mapNotNull { it.heartRate?.toDouble() },
            previousReadings.mapNotNull { it.heartRate?.toDouble() },
            "bpm"
        )
    }
    val bpDelta = remember(currentReadings, previousReadings) {
        computeDelta(
            currentReadings.mapNotNull { it.systolic?.toDouble() },
            previousReadings.mapNotNull { it.systolic?.toDouble() },
            "mmHg sys"
        )
    }
    val stepsDelta = remember(currentReadings, previousReadings) {
        computeDelta(
            currentReadings.mapNotNull { it.steps?.toDouble() },
            previousReadings.mapNotNull { it.steps?.toDouble() },
            "steps"
        )
    }
    val sleepDelta = remember(currentReadings, previousReadings) {
        computeDelta(
            currentReadings.mapNotNull { it.sleepHours },
            previousReadings.mapNotNull { it.sleepHours },
            "hrs",
            decimals = true
        )
    }

    val periodLabel = when (selectedPeriod) {
        TrendPeriod.DAY -> "vs prev day"
        TrendPeriod.WEEK -> "vs prev week"
        TrendPeriod.MONTH -> "vs prev month"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.trends_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${currentReadings.size} readings in selected ${selectedPeriod.label.lowercase()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenInsights,
                        modifier = Modifier.testTag("trends_open_insights_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Insights,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Insights")
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrendPeriod.entries.forEach { period ->
                        FilterChip(
                            selected = selectedPeriod == period,
                            onClick = { selectedPeriod = period },
                            label = { Text(period.label) },
                            modifier = Modifier.testTag("trend_period_${period.name.lowercase()}")
                        )
                    }
                }
            }

            if (uiState.prefs.demoModeEnabled) {
                item { DemoDataBadge(label = stringResource(R.string.demo_badge_label)) }
            }

            item {
                TrendChartCard(
                    title = "Heart Rate",
                    deltaBadge = "$hrDelta $periodLabel"
                ) {
                    VitalLineChart(
                        values = currentReadings.takeLast(32).mapNotNull { it.heartRate?.toFloat() },
                        lineColor = vitalColors.heart,
                        unit = "bpm",
                        primaryLabel = "BPM"
                    )
                }
            }

            item {
                TrendChartCard(
                    title = "Blood Pressure",
                    deltaBadge = "$bpDelta $periodLabel"
                ) {
                    val bpSlice = currentReadings.takeLast(32).filter { it.systolic != null && it.diastolic != null }
                    VitalLineChart(
                        values = bpSlice.map { it.systolic!!.toFloat() },
                        lineColor = vitalColors.bloodPressure,
                        secondaryValues = bpSlice.map { it.diastolic!!.toFloat() },
                        secondaryColor = vitalColors.sleep,
                        unit = "mmHg",
                        primaryLabel = "Systolic",
                        secondaryLabel = "Diastolic"
                    )
                }
            }

            item {
                TrendChartCard(
                    title = "Steps",
                    deltaBadge = "$stepsDelta $periodLabel"
                ) {
                    VitalBarChart(
                        values = currentReadings.takeLast(20).mapNotNull { it.steps?.toFloat() },
                        barColor = vitalColors.steps,
                        unit = "steps",
                        goalLineValue = uiState.goal.dailySteps.toFloat()
                    )
                }
            }

            item {
                TrendChartCard(
                    title = "Sleep",
                    deltaBadge = "$sleepDelta $periodLabel"
                ) {
                    VitalBarChart(
                        values = currentReadings.takeLast(20).mapNotNull { it.sleepHours?.toFloat() },
                        barColor = vitalColors.sleep,
                        unit = "hrs",
                        goalLineValue = uiState.goal.sleepHours.toFloat()
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun TrendChartCard(
    title: String,
    deltaBadge: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = deltaBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            content()
        }
    }
}

@Composable
fun HistoryScreen(
    uiState: MainUiState,
    onAddManualReading: (Int?, Int?, Int?, Int?, Double?) -> Unit,
    onUpdateReading: (HealthReading) -> Unit,
    onDeleteReading: (Long) -> Unit
) {
    var dateFilter by rememberSaveable { mutableStateOf(HistoryDateFilter.ALL) }
    var sourceFilter by rememberSaveable { mutableStateOf<DataSource?>(null) }
    var showAddSheet by rememberSaveable { mutableStateOf(false) }
    var editingReading by remember { mutableStateOf<HealthReading?>(null) }
    var pendingDelete by remember { mutableStateOf<HealthReading?>(null) }

    val filteredReadings = remember(uiState.allReadings, dateFilter, sourceFilter) {
        val now = System.currentTimeMillis()
        val cutoff = when (dateFilter) {
            HistoryDateFilter.ALL -> 0L
            HistoryDateFilter.TODAY -> now - 24L * 60L * 60L * 1000L
            HistoryDateFilter.WEEK -> now - 7L * 24L * 60L * 60L * 1000L
            HistoryDateFilter.MONTH -> now - 30L * 24L * 60L * 60L * 1000L
        }
        uiState.allReadings.filter { r ->
            r.timestamp >= cutoff && (sourceFilter == null || r.source == sourceFilter)
        }
    }

    if (showAddSheet) {
        ManualEntrySheet(
            editingReading = null,
            onDismiss = { showAddSheet = false },
            onSave = onAddManualReading
        )
    }

    editingReading?.let { target ->
        ManualEntrySheet(
            editingReading = target,
            onDismiss = { editingReading = null },
            onSave = { hr, sys, dia, steps, sleep ->
                onUpdateReading(
                    target.copy(
                        heartRate = hr,
                        systolic = sys,
                        diastolic = dia,
                        steps = steps,
                        sleepHours = sleep
                    )
                )
            }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete Reading?") },
            text = { Text("This entry will be permanently removed from your local database.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteReading(target.id)
                        pendingDelete = null
                    },
                    modifier = Modifier.testTag("history_confirm_delete_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 16.dp,
                bottom = 88.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${filteredReadings.size} of ${uiState.allReadings.size} readings shown",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Date filter chips
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HistoryDateFilter.entries.forEach { filter ->
                        FilterChip(
                            selected = dateFilter == filter,
                            onClick = { dateFilter = filter },
                            label = { Text(filter.label) },
                            modifier = Modifier.testTag("history_date_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            // Source filter chips
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = sourceFilter == null,
                        onClick = { sourceFilter = null },
                        label = { Text("All Sources") },
                        modifier = Modifier.testTag("history_source_all")
                    )
                    DataSource.entries.forEach { source ->
                        FilterChip(
                            selected = sourceFilter == source,
                            onClick = { sourceFilter = source },
                            label = { Text(source.displayLabel) },
                            modifier = Modifier.testTag("history_source_${source.name.lowercase()}")
                        )
                    }
                }
            }

            if (filteredReadings.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterListOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "No readings match these filters",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Button(
                                onClick = {
                                    dateFilter = HistoryDateFilter.ALL
                                    sourceFilter = null
                                },
                                modifier = Modifier.testTag("history_clear_filters_button")
                            ) {
                                Text("Clear Filters")
                            }
                        }
                    }
                }
            } else {
                items(filteredReadings.take(80), key = { it.id }) { reading ->
                    EditableHistoryRow(
                        reading = reading,
                        onEdit = { editingReading = reading },
                        onDelete = { pendingDelete = reading }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddSheet = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("history_add_reading_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add manual reading")
        }
    }
}

@Composable
private fun EditableHistoryRow(
    reading: HealthReading,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("MMM d · HH:mm:ss", Locale.getDefault()) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatter.format(Date(reading.timestamp)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SourceChip(source = reading.source)
                }
                Text(
                    text = "HR ${reading.heartRate ?: "No data"} · BP ${reading.bloodPressureFormatted ?: "No data"}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = JetBrainsMono,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Steps ${reading.steps ?: "No data"} · Sleep ${reading.sleepHours?.let { String.format(Locale.getDefault(), "%.1fh", it) } ?: "No data"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("history_edit_${reading.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit reading",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("history_delete_${reading.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete reading",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

private fun computeDelta(
    current: List<Double>,
    previous: List<Double>,
    unit: String,
    decimals: Boolean = false
): String {
    if (current.isEmpty() || previous.isEmpty()) return "No baseline"
    val diff = current.average() - previous.average()
    val arrow = when {
        diff > 0.05 -> "↑"
        diff < -0.05 -> "↓"
        else -> "→"
    }
    val absText = if (decimals) {
        String.format(Locale.getDefault(), "%.1f", kotlin.math.abs(diff))
    } else {
        kotlin.math.abs(diff).roundToInt().toString()
    }
    return "$arrow $absText $unit"
}

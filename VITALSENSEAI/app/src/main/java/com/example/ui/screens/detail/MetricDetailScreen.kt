package com.example.ui.screens.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.HealthReading
import com.example.domain.model.MetricType
import com.example.ui.MainUiState
import com.example.ui.components.ManualEntrySheet
import com.example.ui.components.SourceChip
import com.example.ui.components.VitalBarChart
import com.example.ui.components.VitalLineChart
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalVitalColors
import com.example.ui.theme.VitalMetricStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetricDetailScreen(
    metricType: MetricType,
    uiState: MainUiState,
    onBack: () -> Unit,
    onUpdateReading: (HealthReading) -> Unit,
    onDeleteReading: (Long) -> Unit
) {
    val vitalColors = LocalVitalColors.current
    var editingReading by remember { mutableStateOf<HealthReading?>(null) }
    var pendingDelete by remember { mutableStateOf<HealthReading?>(null) }

    val matchingReadings = remember(uiState.allReadings, metricType) {
        uiState.allReadings.filter { reading ->
            when (metricType) {
                MetricType.HEART_RATE -> reading.heartRate != null
                MetricType.BLOOD_PRESSURE -> reading.systolic != null && reading.diastolic != null
                MetricType.STEPS -> reading.steps != null
                MetricType.SLEEP -> reading.sleepHours != null
            }
        }
    }

    val chartReadings = remember(matchingReadings) {
        matchingReadings.take(24).reversed()
    }

    val accentColor = when (metricType) {
        MetricType.HEART_RATE -> vitalColors.heart
        MetricType.BLOOD_PRESSURE -> vitalColors.bloodPressure
        MetricType.STEPS -> vitalColors.steps
        MetricType.SLEEP -> vitalColors.sleep
    }

    val (minText, avgText, maxText) = remember(matchingReadings, metricType) {
        when (metricType) {
            MetricType.HEART_RATE -> {
                val vals = matchingReadings.mapNotNull { it.heartRate }
                if (vals.isEmpty()) Triple("No data", "No data", "No data")
                else Triple("${vals.min()}", "${vals.average().roundToInt()}", "${vals.max()}")
            }
            MetricType.BLOOD_PRESSURE -> {
                val sys = matchingReadings.mapNotNull { it.systolic }
                val dia = matchingReadings.mapNotNull { it.diastolic }
                if (sys.isEmpty() || dia.isEmpty()) Triple("No data", "No data", "No data")
                else Triple(
                    "${sys.min()}/${dia.min()}",
                    "${sys.average().roundToInt()}/${dia.average().roundToInt()}",
                    "${sys.max()}/${dia.max()}"
                )
            }
            MetricType.STEPS -> {
                val vals = matchingReadings.mapNotNull { it.steps }
                if (vals.isEmpty()) Triple("No data", "No data", "No data")
                else Triple(
                    String.format(Locale.getDefault(), "%,d", vals.min()),
                    String.format(Locale.getDefault(), "%,d", vals.average().roundToInt()),
                    String.format(Locale.getDefault(), "%,d", vals.max())
                )
            }
            MetricType.SLEEP -> {
                val vals = matchingReadings.mapNotNull { it.sleepHours }
                if (vals.isEmpty()) Triple("No data", "No data", "No data")
                else Triple(
                    String.format(Locale.getDefault(), "%.1f", vals.min()),
                    String.format(Locale.getDefault(), "%.1f", vals.average()),
                    String.format(Locale.getDefault(), "%.1f", vals.max())
                )
            }
        }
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
            text = { Text("This entry will be permanently removed from your local history.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteReading(target.id)
                        pendingDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_reading_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = { Text(metricType.displayLabel) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("metric_detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Chart card
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        ),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Recent ${metricType.displayLabel} Trend",
                                style = MaterialTheme.typography.titleMedium
                            )
                            when (metricType) {
                                MetricType.HEART_RATE -> {
                                    VitalLineChart(
                                        values = chartReadings.mapNotNull { it.heartRate?.toFloat() },
                                        lineColor = accentColor,
                                        unit = metricType.unit,
                                        primaryLabel = "BPM"
                                    )
                                }
                                MetricType.BLOOD_PRESSURE -> {
                                    VitalLineChart(
                                        values = chartReadings.mapNotNull { it.systolic?.toFloat() },
                                        lineColor = vitalColors.bloodPressure,
                                        secondaryValues = chartReadings.mapNotNull { it.diastolic?.toFloat() },
                                        secondaryColor = vitalColors.sleep,
                                        unit = metricType.unit,
                                        primaryLabel = "Systolic",
                                        secondaryLabel = "Diastolic"
                                    )
                                }
                                MetricType.STEPS -> {
                                    VitalBarChart(
                                        values = chartReadings.mapNotNull { it.steps?.toFloat() },
                                        barColor = accentColor,
                                        unit = metricType.unit,
                                        goalLineValue = uiState.goal.dailySteps.toFloat()
                                    )
                                }
                                MetricType.SLEEP -> {
                                    VitalBarChart(
                                        values = chartReadings.mapNotNull { it.sleepHours?.toFloat() },
                                        barColor = accentColor,
                                        unit = metricType.unit,
                                        goalLineValue = uiState.goal.sleepHours.toFloat()
                                    )
                                }
                            }
                        }
                    }
                }

                // Min / Average / Max stats row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatSummaryCard("Minimum", minText, metricType.unit, Modifier.weight(1f))
                        StatSummaryCard("Average", avgText, metricType.unit, Modifier.weight(1f))
                        StatSummaryCard("Maximum", maxText, metricType.unit, Modifier.weight(1f))
                    }
                }

                item {
                    Text(
                        text = "Recent Readings (${matchingReadings.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                if (matchingReadings.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No ${metricType.displayLabel.lowercase()} readings recorded yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(matchingReadings.take(30), key = { it.id }) { reading ->
                        val fmt = remember { SimpleDateFormat("MMM d · HH:mm:ss", Locale.getDefault()) }
                        val valueLabel = when (metricType) {
                            MetricType.HEART_RATE -> "${reading.heartRate} bpm"
                            MetricType.BLOOD_PRESSURE -> "${reading.bloodPressureFormatted} mmHg"
                            MetricType.STEPS -> "${String.format(Locale.getDefault(), "%,d", reading.steps)} steps"
                            MetricType.SLEEP -> "${String.format(Locale.getDefault(), "%.1f", reading.sleepHours)} hrs"
                        }
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                            ),
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = valueLabel,
                                        style = VitalMetricStyle.copy(
                                            fontSize = MaterialTheme.typography.titleMedium.fontSize
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = fmt.format(Date(reading.timestamp)),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMono,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        SourceChip(source = reading.source)
                                    }
                                }
                                Row {
                                    IconButton(
                                        onClick = { editingReading = reading },
                                        modifier = Modifier.testTag("detail_edit_${reading.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit reading",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = { pendingDelete = reading },
                                        modifier = Modifier.testTag("detail_delete_${reading.id}")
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
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun StatSummaryCard(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = VitalMetricStyle.copy(
                    fontSize = MaterialTheme.typography.titleLarge.fontSize
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            if (value != "No data") {
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

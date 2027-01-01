package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun VitalLineChart(
    values: List<Float>,
    lineColor: Color,
    unit: String,
    modifier: Modifier = Modifier,
    secondaryValues: List<Float>? = null,
    secondaryColor: Color? = null,
    primaryLabel: String = "",
    secondaryLabel: String = ""
) {
    if (values.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(170.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No data for this period",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val combined = if (secondaryValues != null) values + secondaryValues else values
    val rawMin = combined.minOrNull() ?: 0f
    val rawMax = combined.maxOrNull() ?: 1f
    val padding = ((rawMax - rawMin) * 0.14f).coerceAtLeast(4f)
    val minVal = (rawMin - padding).coerceAtLeast(0f)
    val maxVal = rawMax + padding
    val span = (maxVal - minVal).coerceAtLeast(1f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${maxVal.roundToInt()} $unit",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (primaryLabel.isNotBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "● $primaryLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = lineColor
                    )
                    if (secondaryLabel.isNotBlank() && secondaryColor != null) {
                        Text(
                            text = "● $secondaryLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = secondaryColor
                        )
                    }
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .padding(vertical = 4.dp)
        ) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            // Horizontal guide lines
            for (i in 0..2) {
                val y = size.height * (i / 2f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dash
                )
            }

            fun drawSeries(series: List<Float>, color: Color, fillArea: Boolean) {
                if (series.size == 1) {
                    val norm = (series.first() - minVal) / span
                    val y = size.height - norm * size.height
                    drawCircle(color = color, radius = 5.dp.toPx(), center = Offset(size.width / 2f, y))
                    return
                }
                val stepX = size.width / (series.size - 1)
                val linePath = Path()
                val fillPath = Path()

                series.forEachIndexed { idx, value ->
                    val norm = ((value - minVal) / span).coerceIn(0f, 1f)
                    val x = idx * stepX
                    val y = size.height - norm * size.height
                    if (idx == 0) {
                        linePath.moveTo(x, y)
                        fillPath.moveTo(x, size.height)
                        fillPath.lineTo(x, y)
                    } else {
                        linePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                if (fillArea) {
                    fillPath.lineTo(size.width, size.height)
                    fillPath.close()
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(color.copy(alpha = 0.24f), color.copy(alpha = 0.0f))
                        )
                    )
                }
                drawPath(
                    path = linePath,
                    color = color,
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
                // Latest marker dot
                val lastY = size.height - ((series.last() - minVal) / span).coerceIn(0f, 1f) * size.height
                drawCircle(color = color, radius = 4.5.dp.toPx(), center = Offset(size.width, lastY))
            }

            drawSeries(values, lineColor, fillArea = secondaryValues == null)
            if (secondaryValues != null && secondaryColor != null && secondaryValues.isNotEmpty()) {
                drawSeries(secondaryValues, secondaryColor, fillArea = false)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${minVal.roundToInt()} $unit",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${values.size} points",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun VitalBarChart(
    values: List<Float>,
    barColor: Color,
    unit: String,
    goalLineValue: Float? = null,
    modifier: Modifier = Modifier
) {
    if (values.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(160.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No data for this period",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val maxVal = maxOf(values.maxOrNull() ?: 1f, goalLineValue ?: 0f, 1f) * 1.12f
    val goalColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${maxVal.roundToInt()} $unit",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (goalLineValue != null) {
                Text(
                    text = "Goal: ${goalLineValue.roundToInt()} $unit",
                    style = MaterialTheme.typography.labelSmall,
                    color = goalColor
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val count = values.size.coerceAtLeast(1)
            val slotW = size.width / count
            val barW = (slotW * 0.62f).coerceIn(4.dp.toPx(), 28.dp.toPx())

            values.forEachIndexed { idx, value ->
                val norm = (value / maxVal).coerceIn(0f, 1f)
                val barH = (norm * size.height).coerceAtLeast(2.dp.toPx())
                val x = idx * slotW + (slotW - barW) / 2f
                val y = size.height - barH
                drawRoundRect(
                    color = if (goalLineValue != null && value >= goalLineValue) {
                        barColor
                    } else {
                        barColor.copy(alpha = 0.65f)
                    },
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                )
            }

            if (goalLineValue != null) {
                val goalY = size.height - (goalLineValue / maxVal).coerceIn(0f, 1f) * size.height
                drawLine(
                    color = goalColor,
                    start = Offset(0f, goalY),
                    end = Offset(size.width, goalY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "0 $unit",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${values.size} entries",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

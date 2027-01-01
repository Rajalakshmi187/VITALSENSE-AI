package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.DataSource
import com.example.domain.model.RiskLevel
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalVitalColors
import com.example.ui.theme.VitalMetricStyle
import kotlin.math.roundToInt

@Composable
fun VitalMetricCard(
    title: String,
    valueText: String,
    unit: String,
    statusLabel: String,
    riskLevel: RiskLevel,
    lastUpdatedText: String,
    accentColor: Color,
    icon: ImageVector,
    sparklinePoints: List<Float>,
    source: DataSource?,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (source != null) {
                    SourceChip(source = source)
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = valueText,
                    style = VitalMetricStyle,
                    color = if (valueText == "No data") {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1
                )
                if (valueText != "No data" && unit.isNotBlank()) {
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            }

            if (sparklinePoints.size >= 2) {
                MiniSparkline(
                    points = sparklinePoints,
                    lineColor = accentColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                )
            } else {
                Spacer(modifier = Modifier.height(26.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RiskLevelBadge(
                    riskLevel = riskLevel,
                    labelOverride = statusLabel
                )
            }

            Text(
                text = lastUpdatedText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}

@Composable
fun MiniSparkline(
    points: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (points.size < 2) return@Canvas
        val minVal = points.minOrNull() ?: 0f
        val maxVal = points.maxOrNull() ?: 1f
        val span = (maxVal - minVal).coerceAtLeast(1f)
        val stepX = size.width / (points.size - 1)
        val paddingY = 3.dp.toPx()
        val usableH = (size.height - paddingY * 2).coerceAtLeast(4f)

        val coords = points.mapIndexed { idx, value ->
            val norm = (value - minVal) / span
            Offset(
                x = idx * stepX,
                y = size.height - paddingY - norm * usableH
            )
        }

        for (i in 0 until coords.lastIndex) {
            drawLine(
                color = lineColor.copy(alpha = 0.8f),
                start = coords[i],
                end = coords[i + 1],
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        drawCircle(
            color = lineColor,
            radius = 3.dp.toPx(),
            center = coords.last()
        )
    }
}

@Composable
fun GoalRingsCard(
    currentSteps: Int?,
    goalSteps: Int,
    currentSleepHours: Double?,
    goalSleepHours: Double,
    modifier: Modifier = Modifier
) {
    val vitalColors = LocalVitalColors.current
    val stepsRatio = if (currentSteps != null && goalSteps > 0) {
        (currentSteps.toFloat() / goalSteps).coerceIn(0f, 1f)
    } else 0f
    val sleepRatio = if (currentSleepHours != null && goalSleepHours > 0) {
        (currentSleepHours.toFloat() / goalSleepHours.toFloat()).coerceIn(0f, 1f)
    } else 0f
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(104.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val outerStroke = 10.dp.toPx()
                    val innerStroke = 10.dp.toPx()
                    val outerDiameter = minOf(size.width, size.height) - outerStroke
                    val innerDiameter = outerDiameter - (outerStroke * 2.5f)

                    val outerTopLeft = Offset(
                        (size.width - outerDiameter) / 2f,
                        (size.height - outerDiameter) / 2f
                    )
                    val innerTopLeft = Offset(
                        (size.width - innerDiameter) / 2f,
                        (size.height - innerDiameter) / 2f
                    )

                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = outerTopLeft,
                        size = Size(outerDiameter, outerDiameter),
                        style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                    )
                    if (stepsRatio > 0f) {
                        drawArc(
                            color = vitalColors.steps,
                            startAngle = -90f,
                            sweepAngle = 360f * stepsRatio,
                            useCenter = false,
                            topLeft = outerTopLeft,
                            size = Size(outerDiameter, outerDiameter),
                            style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                        )
                    }

                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = innerTopLeft,
                        size = Size(innerDiameter, innerDiameter),
                        style = Stroke(width = innerStroke, cap = StrokeCap.Round)
                    )
                    if (sleepRatio > 0f) {
                        drawArc(
                            color = vitalColors.sleep,
                            startAngle = -90f,
                            sweepAngle = 360f * sleepRatio,
                            useCenter = false,
                            topLeft = innerTopLeft,
                            size = Size(innerDiameter, innerDiameter),
                            style = Stroke(width = innerStroke, cap = StrokeCap.Round)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(18.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GoalRingLegendRow(
                    icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                    label = "Steps Goal",
                    valueText = "${currentSteps ?: 0} / $goalSteps",
                    percent = (stepsRatio * 100).roundToInt(),
                    color = vitalColors.steps
                )
                GoalRingLegendRow(
                    icon = Icons.Rounded.Bedtime,
                    label = "Sleep Goal",
                    valueText = "${currentSleepHours?.let { String.format("%.1f", it) } ?: "0.0"} / ${String.format("%.1f", goalSleepHours)} hrs",
                    percent = (sleepRatio * 100).roundToInt(),
                    color = vitalColors.sleep
                )
            }
        }
    }
}

@Composable
private fun GoalRingLegendRow(
    icon: ImageVector,
    label: String,
    valueText: String,
    percent: Int,
    color: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = "$percent%",
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium,
            color = color
        )
    }
}

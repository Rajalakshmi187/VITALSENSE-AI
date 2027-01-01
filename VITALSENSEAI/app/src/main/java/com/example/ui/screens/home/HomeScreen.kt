package com.example.ui.screens.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.DemoScenario
import com.example.domain.model.HealthReading
import com.example.domain.model.MetricType
import com.example.domain.model.RiskLevel
import com.example.ui.MainUiState
import com.example.ui.components.DemoDataBadge
import com.example.ui.components.GoalRingsCard
import com.example.ui.components.ManualEntrySheet
import com.example.ui.components.RiskGaugeHeroCard
import com.example.ui.components.SosDialog
import com.example.ui.components.SourceChip
import com.example.ui.components.VitalMetricCard
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalVitalColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    uiState: MainUiState,
    onSelectScenario: (DemoScenario) -> Unit,
    onToggleDemoPaused: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenMetricDetail: (MetricType) -> Unit,
    onOpenInsights: () -> Unit,
    onOpenWellness: () -> Unit,
    onOpenBreathing: () -> Unit,
    onExportPdf: () -> Unit,
    onAddManualReading: (Int?, Int?, Int?, Int?, Double?) -> Unit,
    onDismissAlert: () -> Unit
) {
    val vitalColors = LocalVitalColors.current
    var showSosDialog by rememberSaveable { mutableStateOf(false) }
    var showAddSheet by rememberSaveable { mutableStateOf(false) }

    val latest = uiState.latestReading
    val chronologicalRecent = remember(uiState.recentReadings) {
        uiState.recentReadings.take(10).reversed()
    }

    val hrSpark = remember(chronologicalRecent) { chronologicalRecent.mapNotNull { it.heartRate?.toFloat() } }
    val bpSpark = remember(chronologicalRecent) { chronologicalRecent.mapNotNull { it.systolic?.toFloat() } }
    val stepsSpark = remember(chronologicalRecent) { chronologicalRecent.mapNotNull { it.steps?.toFloat() } }
    val sleepSpark = remember(chronologicalRecent) { chronologicalRecent.mapNotNull { it.sleepHours?.toFloat() } }

    val greetingText = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 0..11 -> R.string.greeting_morning
            in 12..16 -> R.string.greeting_afternoon
            else -> R.string.greeting_evening
        }
    }
    val displayName = uiState.profile.name.ifBlank { "Guest" }
    val updatedText = latest?.let { formatTimeAgo(it.timestamp) } ?: stringResource(R.string.no_data)

    if (showSosDialog) {
        SosDialog(
            profile = uiState.profile,
            latestReading = latest,
            onDismiss = { showSosDialog = false }
        )
    }

    if (showAddSheet) {
        ManualEntrySheet(
            editingReading = null,
            onDismiss = { showAddSheet = false },
            onSave = onAddManualReading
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(greetingText),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(
                            onClick = onOpenProfile,
                            modifier = Modifier.testTag("home_profile_avatar_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = displayName.firstOrNull()?.uppercase() ?: "G",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onToggleTheme,
                            modifier = Modifier.testTag("home_theme_toggle_button")
                        ) {
                            Icon(
                                imageVector = if (vitalColors.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = stringResource(R.string.cd_toggle_theme),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Button(
                            onClick = { showSosDialog = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = vitalColors.riskHigh,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("home_sos_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Emergency,
                                contentDescription = stringResource(R.string.cd_sos_button),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.sos_button_label),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            // Consecutive Abnormal Alert Banner (2 readings in a row)
            item {
                val activeAlert = uiState.activeAlert
                AnimatedVisibility(
                    visible = activeAlert != null && latest?.isHypertensiveCrisis != true,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    if (activeAlert != null) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("consecutive_alert_banner"),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = vitalColors.riskModerateContainer
                            ),
                            border = BorderStroke(1.dp, vitalColors.riskModerate)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = vitalColors.riskModerate
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeAlert.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = vitalColors.riskModerate
                                    )
                                    Text(
                                        text = activeAlert.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                IconButton(
                                    onClick = onDismissAlert,
                                    modifier = Modifier.testTag("dismiss_alert_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Dismiss alert",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Demo Mode Control Bar
            if (uiState.prefs.demoModeEnabled) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        ),
                        border = BorderStroke(1.dp, vitalColors.riskModerate.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DemoDataBadge(label = stringResource(R.string.demo_badge_label))

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (uiState.prefs.demoPaused) vitalColors.riskModerate
                                                else vitalColors.riskLow
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (uiState.prefs.demoPaused) {
                                            stringResource(R.string.demo_paused)
                                        } else {
                                            "Next ${uiState.secondsToNextTick}s"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    IconButton(
                                        onClick = onToggleDemoPaused,
                                        modifier = Modifier.testTag("demo_pause_resume_button")
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.prefs.demoPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                            contentDescription = stringResource(R.string.cd_pause_resume_demo),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DemoScenario.entries.forEach { scenario ->
                                    val selected = uiState.prefs.demoScenario == scenario
                                    val accent = when (scenario) {
                                        DemoScenario.NORMAL -> vitalColors.riskLow
                                        DemoScenario.STRESSED -> vitalColors.riskModerate
                                        DemoScenario.HIGH_RISK -> vitalColors.riskHigh
                                    }
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectScenario(scenario) },
                                        label = {
                                            Text(
                                                text = scenario.label,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = accent.copy(alpha = 0.16f),
                                            selectedLabelColor = accent
                                        ),
                                        modifier = Modifier.testTag("demo_scenario_${scenario.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // High BP Safety Alert (>180/120 mmHg)
            item {
                AnimatedVisibility(
                    visible = latest?.isHypertensiveCrisis == true,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("high_bp_crisis_banner"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = vitalColors.riskHighContainer),
                        border = BorderStroke(1.5.dp, vitalColors.riskHigh)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Warning, contentDescription = null, tint = vitalColors.riskHigh)
                                Text(
                                    text = stringResource(R.string.high_bp_alert_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = vitalColors.riskHigh
                                )
                            }
                            Text(
                                text = stringResource(R.string.high_bp_alert_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Button(
                                onClick = { showSosDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = vitalColors.riskHigh,
                                    contentColor = MaterialTheme.colorScheme.onError
                                ),
                                modifier = Modifier.testTag("high_bp_sos_button")
                            ) {
                                Text(text = stringResource(R.string.sos_action_call))
                            }
                        }
                    }
                }
            }

            // Risk Gauge Hero Card -> tap opens Insights
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RiskGaugeHeroCard(
                        prediction = uiState.prediction,
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(onClick = onOpenInsights)
                            .testTag("home_risk_gauge_card")
                    )
                    Surface(
                        onClick = onOpenInsights,
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_view_insights_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Insights,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "View Ranked Risk Insights (${uiState.prediction?.factors?.size ?: 0} active)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Text(
                                text = "Open →",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 2×2 Clickable Vitals Grid -> tap opens Metric Detail
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val hrVal = latest?.heartRate
                        val (hrLabel, hrRisk) = when {
                            hrVal == null -> "No data" to RiskLevel.MODERATE
                            hrVal > uiState.prefs.alertLimits.hrHigh -> "High" to RiskLevel.HIGH
                            hrVal < uiState.prefs.alertLimits.hrLow -> "Low" to RiskLevel.MODERATE
                            hrVal > 85 -> "Elevated" to RiskLevel.MODERATE
                            else -> "Normal" to RiskLevel.LOW
                        }
                        VitalMetricCard(
                            title = stringResource(R.string.vital_heart_rate),
                            valueText = hrVal?.toString() ?: stringResource(R.string.no_data),
                            unit = stringResource(R.string.unit_bpm),
                            statusLabel = hrLabel,
                            riskLevel = hrRisk,
                            lastUpdatedText = updatedText,
                            accentColor = vitalColors.heart,
                            icon = Icons.Rounded.Favorite,
                            sparklinePoints = hrSpark,
                            source = latest?.source,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable { onOpenMetricDetail(MetricType.HEART_RATE) }
                                .testTag("vital_card_heart_rate")
                        )

                        val sys = latest?.systolic
                        val dia = latest?.diastolic
                        val bpText = latest?.bloodPressureFormatted ?: stringResource(R.string.no_data)
                        val (bpLabel, bpRisk) = when {
                            sys == null || dia == null -> "No data" to RiskLevel.MODERATE
                            sys > 180 || dia > 120 -> "Critical" to RiskLevel.HIGH
                            sys >= uiState.prefs.alertLimits.systolicHigh || dia >= uiState.prefs.alertLimits.diastolicHigh -> "High" to RiskLevel.HIGH
                            sys >= 125 || dia >= 82 -> "Elevated" to RiskLevel.MODERATE
                            else -> "Normal" to RiskLevel.LOW
                        }
                        VitalMetricCard(
                            title = stringResource(R.string.vital_blood_pressure),
                            valueText = bpText,
                            unit = stringResource(R.string.unit_mmhg),
                            statusLabel = bpLabel,
                            riskLevel = bpRisk,
                            lastUpdatedText = updatedText,
                            accentColor = vitalColors.bloodPressure,
                            icon = Icons.Rounded.Bloodtype,
                            sparklinePoints = bpSpark,
                            source = latest?.source,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable { onOpenMetricDetail(MetricType.BLOOD_PRESSURE) }
                                .testTag("vital_card_blood_pressure")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val stepsVal = latest?.steps
                        val (stepsLabel, stepsRisk) = when {
                            stepsVal == null -> "No data" to RiskLevel.MODERATE
                            stepsVal >= uiState.goal.dailySteps -> "On track" to RiskLevel.LOW
                            stepsVal >= 4000 -> "Moderate" to RiskLevel.MODERATE
                            else -> "Low" to RiskLevel.HIGH
                        }
                        VitalMetricCard(
                            title = stringResource(R.string.vital_steps),
                            valueText = stepsVal?.let { String.format(Locale.getDefault(), "%,d", it) }
                                ?: stringResource(R.string.no_data),
                            unit = stringResource(R.string.unit_steps),
                            statusLabel = stepsLabel,
                            riskLevel = stepsRisk,
                            lastUpdatedText = updatedText,
                            accentColor = vitalColors.steps,
                            icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                            sparklinePoints = stepsSpark,
                            source = latest?.source,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable { onOpenMetricDetail(MetricType.STEPS) }
                                .testTag("vital_card_steps")
                        )

                        val sleepVal = latest?.sleepHours
                        val (sleepLabel, sleepRisk) = when {
                            sleepVal == null -> "No data" to RiskLevel.MODERATE
                            sleepVal >= 7.0 -> "Normal" to RiskLevel.LOW
                            sleepVal >= 6.0 -> "Light" to RiskLevel.MODERATE
                            else -> "Low" to RiskLevel.HIGH
                        }
                        VitalMetricCard(
                            title = stringResource(R.string.vital_sleep),
                            valueText = sleepVal?.let { String.format(Locale.getDefault(), "%.1f", it) }
                                ?: stringResource(R.string.no_data),
                            unit = stringResource(R.string.unit_hrs),
                            statusLabel = sleepLabel,
                            riskLevel = sleepRisk,
                            lastUpdatedText = updatedText,
                            accentColor = vitalColors.sleep,
                            icon = Icons.Rounded.Bedtime,
                            sparklinePoints = sleepSpark,
                            source = latest?.source,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable { onOpenMetricDetail(MetricType.SLEEP) }
                                .testTag("vital_card_sleep")
                        )
                    }
                }
            }

            // Daily Goal Rings
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.goal_rings_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    GoalRingsCard(
                        currentSteps = latest?.steps,
                        goalSteps = uiState.goal.dailySteps,
                        currentSleepHours = latest?.sleepHours,
                        goalSleepHours = uiState.goal.sleepHours
                    )
                }
            }

            // Stage 4 Wellness Quick Actions
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onOpenWellness,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("home_open_reminders_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Reminders & Badges (${uiState.streaksAndBadges.currentStreakDays}d)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenBreathing,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("home_open_breathing_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.SelfImprovement, contentDescription = null, tint = vitalColors.sleep, modifier = Modifier.size(18.dp))
                            Text(
                                text = stringResource(R.string.breathing_title),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Surface(
                        onClick = onExportPdf,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("home_export_pdf_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = vitalColors.riskHigh, modifier = Modifier.size(18.dp))
                            Text(
                                text = stringResource(R.string.action_export_pdf),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.recent_readings_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${uiState.allReadings.size} stored",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            items(uiState.recentReadings.take(6), key = { it.id }) { reading ->
                RecentReadingRow(reading = reading)
            }
        }

        FloatingActionButton(
            onClick = { showAddSheet = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("home_add_reading_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add manual reading")
        }
    }
}

@Composable
fun RecentReadingRow(
    reading: HealthReading,
    modifier: Modifier = Modifier
) {
    val formatter = remember { SimpleDateFormat("MMM d · HH:mm:ss", Locale.getDefault()) }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
                    text = "HR ${reading.heartRate ?: "No data"} · BP ${reading.bloodPressureFormatted ?: "No data"} · Sleep ${reading.sleepHours?.let { String.format(Locale.getDefault(), "%.1fh", it) } ?: "No data"}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = JetBrainsMono,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

private fun formatTimeAgo(timestampMs: Long): String {
    val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 5 -> "Updated just now"
        diffSec < 60 -> "Updated ${diffSec}s ago"
        diffSec < 3600 -> "Updated ${diffSec / 60}m ago"
        diffSec < 86400 -> "Updated ${diffSec / 3600}h ago"
        else -> "Updated ${diffSec / 86400}d ago"
    }
}

package com.example.ui.screens.profile

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import com.example.R
import com.example.domain.model.AlertLimits
import com.example.domain.model.AppLanguage
import com.example.domain.model.DataSource
import com.example.domain.model.Goal
import com.example.domain.model.HealthConnectAvailability
import com.example.domain.model.ThemeMode
import com.example.firebase.GoogleSignInButton
import com.example.ui.CloudSyncStatus
import com.example.ui.MainUiState
import com.example.ui.components.RiskLevelBadge
import com.example.ui.theme.LocalVitalColors
import kotlin.math.roundToInt

@Composable
fun ProfileSettingsScreen(
    uiState: MainUiState,
    hasNotificationPermission: Boolean,
    healthConnectPermissions: Set<String>,
    onHealthConnectPermissionsResult: (Set<String>) -> Unit,
    onSyncHealthConnect: () -> Unit,
    onEditProfile: () -> Unit,
    onOpenWellness: () -> Unit,
    onOpenBreathing: () -> Unit,
    onSelectDataSource: (DataSource) -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onRegenerateDemoHistory: () -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onUpdateGoal: (Goal) -> Unit,
    onUpdateAlertLimits: (AlertLimits) -> Unit,
    onExportPdf: () -> Unit,
    onExportCsv: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccountAndData: () -> Unit
) {
    val hcPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        onHealthConnectPermissionsResult(granted)
    }
    val vitalColors = LocalVitalColors.current
    var showDisclaimer by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var notifGranted by remember { mutableStateOf(hasNotificationPermission) }
    var notifDeniedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
        if (!granted) notifDeniedOnce = true
    }

    var stepsSlider by remember(uiState.goal.dailySteps) {
        mutableFloatStateOf(uiState.goal.dailySteps.toFloat())
    }
    var sleepSlider by remember(uiState.goal.sleepHours) {
        mutableFloatStateOf(uiState.goal.sleepHours.toFloat())
    }
    var hrLowSlider by remember(uiState.prefs.alertLimits.hrLow) {
        mutableFloatStateOf(uiState.prefs.alertLimits.hrLow.toFloat())
    }
    var hrHighSlider by remember(uiState.prefs.alertLimits.hrHigh) {
        mutableFloatStateOf(uiState.prefs.alertLimits.hrHigh.toFloat())
    }
    var sysHighSlider by remember(uiState.prefs.alertLimits.systolicHigh) {
        mutableFloatStateOf(uiState.prefs.alertLimits.systolicHigh.toFloat())
    }
    var diaHighSlider by remember(uiState.prefs.alertLimits.diastolicHigh) {
        mutableFloatStateOf(uiState.prefs.alertLimits.diastolicHigh.toFloat())
    }

    if (showDisclaimer) {
        AlertDialog(
            onDismissRequest = { showDisclaimer = false },
            shape = RoundedCornerShape(24.dp),
            icon = { Icon(Icons.Rounded.Info, contentDescription = null) },
            title = { Text(stringResource(R.string.onboarding_page3_title)) },
            text = { Text(stringResource(R.string.onboarding_page3_body)) },
            confirmButton = {
                TextButton(onClick = { showDisclaimer = false }) { Text("Close") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            shape = RoundedCornerShape(24.dp),
            icon = {
                Icon(
                    Icons.Rounded.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text("Delete Account & Data?") },
            text = {
                Text(
                    if (uiState.authUser.isSignedIn) {
                        "This permanently removes your cloud Firestore records (profile, manual readings, predictions) and resets all local app data. This cannot be undone."
                    } else {
                        "This permanently clears your local profile, goals, reminders, and reading history from this device."
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteAccountAndData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("Delete Everything")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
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
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.profile_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Profile Summary Card
            item {
                val p = uiState.profile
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(52.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = p.name.firstOrNull()?.uppercase() ?: "G",
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = p.name.ifBlank { "Guest User" },
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text(
                                        text = if (p.age > 0) "${p.age} yrs · ${p.activityLevel.displayLabel}" else "Local Guest Session",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            p.bmiCategory?.let { cat ->
                                RiskLevelBadge(
                                    riskLevel = cat.riskLevel,
                                    labelOverride = "BMI ${p.bmi} · ${cat.label}"
                                )
                            }
                        }

                        if (p.emergencyName.isNotBlank() || p.emergencyPhone.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "SOS Contact: ${p.emergencyName.ifBlank { "Emergency" }} (${p.emergencyPhone.ifBlank { "112" }})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onEditProfile,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("edit_profile_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_edit_profile))
                        }
                    }
                }
            }

            // Cloud Account & Sync Card
            item {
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.authUser.isSignedIn) {
                                    Icons.Rounded.CloudDone
                                } else {
                                    Icons.Rounded.CloudSync
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Cloud Account & Backup",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        if (uiState.authUser.isSignedIn) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = uiState.authUser.displayName?.takeIf { it.isNotBlank() }
                                            ?: "Google Account",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = uiState.authUser.email.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }

                            when (val status = uiState.syncStatus) {
                                is CloudSyncStatus.Syncing -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Text(
                                            text = "Syncing manual records with Firestore...",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                is CloudSyncStatus.Synced -> {
                                    Text(
                                        text = status.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = vitalColors.riskLow
                                    )
                                }
                                is CloudSyncStatus.Error -> {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = status.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                CloudSyncStatus.Idle -> {
                                    Text(
                                        text = "Demo Mode data always stays local and is never uploaded.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onSyncNow,
                                    enabled = uiState.syncStatus !is CloudSyncStatus.Syncing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("sync_now_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.CloudSync,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sync Now")
                                }
                                OutlinedButton(
                                    onClick = onSignOut,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("sign_out_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.Logout,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sign Out")
                                }
                            }
                        } else {
                            Text(
                                text = "You are using a local Guest session. Sign in with Google to back up your profile, goals, and manual readings privately.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            GoogleSignInButton(
                                label = stringResource(R.string.action_sign_in_google),
                                onAuthSuccess = {
                                    authError = null
                                    onSyncNow()
                                },
                                onAuthError = { msg -> authError = msg }
                            )
                            authError?.let { msg ->
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        TextButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("delete_account_data_button")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteForever,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Delete Account & Data",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            // Alert Limits & Notification Permission Card
            item {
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Health Alerts & Limits",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Text(
                            text = "Notifies only after 2 abnormal HR or BP readings in a row.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notifGranted) {
                            Button(
                                onClick = {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("enable_notifications_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Enable Alert Notifications")
                            }
                            if (notifDeniedOnce) {
                                Text(
                                    text = "Notifications are denied. In-app alert banners will still appear on Home.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = vitalColors.riskModerate
                                )
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = vitalColors.riskLowContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Notifications active for consecutive abnormal readings.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = vitalColors.riskLow,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        Text(
                            text = "Low HR Alert Limit: ${hrLowSlider.roundToInt()} bpm",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = hrLowSlider,
                            onValueChange = { hrLowSlider = it },
                            valueRange = 35f..70f,
                            onValueChangeFinished = {
                                onUpdateAlertLimits(
                                    uiState.prefs.alertLimits.copy(hrLow = hrLowSlider.roundToInt())
                                )
                            },
                            modifier = Modifier.testTag("alert_hr_low_slider")
                        )

                        Text(
                            text = "High HR Alert Limit: ${hrHighSlider.roundToInt()} bpm",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = hrHighSlider,
                            onValueChange = { hrHighSlider = it },
                            valueRange = 85f..150f,
                            onValueChangeFinished = {
                                onUpdateAlertLimits(
                                    uiState.prefs.alertLimits.copy(hrHigh = hrHighSlider.roundToInt())
                                )
                            },
                            modifier = Modifier.testTag("alert_hr_high_slider")
                        )

                        Text(
                            text = "High Systolic BP Limit: ${sysHighSlider.roundToInt()} mmHg",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = sysHighSlider,
                            onValueChange = { sysHighSlider = it },
                            valueRange = 120f..170f,
                            onValueChangeFinished = {
                                onUpdateAlertLimits(
                                    uiState.prefs.alertLimits.copy(systolicHigh = sysHighSlider.roundToInt())
                                )
                            },
                            modifier = Modifier.testTag("alert_sys_high_slider")
                        )

                        Text(
                            text = "High Diastolic BP Limit: ${diaHighSlider.roundToInt()} mmHg",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = diaHighSlider,
                            onValueChange = { diaHighSlider = it },
                            valueRange = 75f..115f,
                            onValueChangeFinished = {
                                onUpdateAlertLimits(
                                    uiState.prefs.alertLimits.copy(diastolicHigh = diaHighSlider.roundToInt())
                                )
                            },
                            modifier = Modifier.testTag("alert_dia_high_slider")
                        )
                    }
                }
            }

            // Demo Mode Settings Card
            item {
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
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Science,
                                    contentDescription = null,
                                    tint = vitalColors.riskModerate
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.settings_demo_mode),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_demo_mode_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = uiState.prefs.demoModeEnabled,
                                onCheckedChange = onToggleDemoMode,
                                modifier = Modifier.testTag("settings_demo_mode_switch")
                            )
                        }

                        OutlinedButton(
                            onClick = onRegenerateDemoHistory,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("regenerate_demo_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.settings_regenerate_demo))
                        }
                    }
                }
            }

            // Appearance Theme & Language Selector
            item {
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
                        Text(
                            text = stringResource(R.string.settings_theme),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = uiState.prefs.themeMode == mode,
                                    onClick = { onSelectTheme(mode) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.settings_language),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = uiState.prefs.language == lang,
                                    onClick = { onSelectLanguage(lang) },
                                    label = { Text(lang.displayLabel) },
                                    modifier = Modifier.testTag("language_chip_${lang.code}")
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.settings_data_source),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DataSource.entries.forEach { src ->
                                FilterChip(
                                    selected = uiState.prefs.preferredDataSource == src,
                                    onClick = { onSelectDataSource(src) },
                                    label = { Text(src.displayLabel) },
                                    modifier = Modifier.testTag("source_chip_${src.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            // Health Connect Integration Card
            item {
                val hc = uiState.healthConnect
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HealthAndSafety,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.health_connect_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        val availabilityLabel = when (hc.availability) {
                            HealthConnectAvailability.AVAILABLE ->
                                if (hc.permissionsGranted) "Connected · Read permissions granted"
                                else "Available · Permission needed to read vitals"
                            HealthConnectAvailability.UPDATE_REQUIRED ->
                                "Health Connect requires an update from Google Play."
                            HealthConnectAvailability.API_TOO_OLD ->
                                "Health Connect requires Android 8.0 or newer."
                            HealthConnectAvailability.UNAVAILABLE ->
                                "Health Connect is not installed on this device. Manual entry and Demo Mode work normally."
                        }
                        Text(
                            text = availabilityLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (hc.statusMessage.isNotBlank()) {
                            Text(
                                text = hc.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (hc.availability == HealthConnectAvailability.AVAILABLE) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (!hc.permissionsGranted) {
                                    Button(
                                        onClick = { hcPermissionLauncher.launch(healthConnectPermissions) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("hc_request_permission_button"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Text("Connect")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onSyncHealthConnect,
                                    enabled = !hc.isSyncing,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("hc_sync_now_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    if (hc.isSyncing) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("Sync Vitals")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Wellness Shortcuts + Reports & Export Card
            item {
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
                        Text(
                            text = "Wellness Tools & Reports",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenWellness,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_open_reminders_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Reminders")
                            }
                            OutlinedButton(
                                onClick = onOpenBreathing,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_open_breathing_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.SelfImprovement, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Breathing")
                            }
                        }
                        Text(
                            text = stringResource(R.string.settings_reports),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onExportPdf,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_pdf_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("PDF")
                            }
                            OutlinedButton(
                                onClick = onExportCsv,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("export_csv_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("CSV")
                            }
                        }
                        uiState.exportStatusMessage?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Daily Goals Card
            item {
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_goals),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Daily Steps: ${((stepsSlider / 500f).roundToInt() * 500)} steps",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = stepsSlider,
                            onValueChange = { stepsSlider = it },
                            valueRange = 2000f..20000f,
                            onValueChangeFinished = {
                                val snapped = ((stepsSlider / 500f).roundToInt() * 500)
                                onUpdateGoal(uiState.goal.copy(dailySteps = snapped))
                            },
                            modifier = Modifier.testTag("goal_steps_slider")
                        )

                        Text(
                            text = "Sleep Goal: ${String.format("%.1f", sleepSlider)} hrs",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = sleepSlider,
                            onValueChange = { sleepSlider = it },
                            valueRange = 5f..11f,
                            onValueChangeFinished = {
                                val rounded = ((sleepSlider * 2f).roundToInt() / 2.0)
                                onUpdateGoal(uiState.goal.copy(sleepHours = rounded))
                            },
                            modifier = Modifier.testTag("goal_sleep_slider")
                        )
                    }
                }
            }

            // Project Roadmap + Disclaimer
            item {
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.settings_roadmap),
                            style = MaterialTheme.typography.titleMedium
                        )
                        RoadmapRow(done = true, text = "Stage 1: Theme, Nav, Room, Profile, Demo Mode, Home")
                        RoadmapRow(done = true, text = "Stage 2: Manual entry, Risk Insights, Trends, History, Alerts")
                        RoadmapRow(done = true, text = "Stage 3: Firebase Auth, Firestore sync, AI Assistant")
                        RoadmapRow(done = true, text = "Stage 4: Health Connect, Reminders, PDF, Widget, Tamil")
                        Spacer(modifier = Modifier.height(4.dp))
                        TextButton(
                            onClick = { showDisclaimer = true },
                            modifier = Modifier.testTag("view_disclaimer_button")
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.settings_disclaimer))
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun RoadmapRow(done: Boolean, text: String) {
    val vitalColors = LocalVitalColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
            contentDescription = null,
            tint = if (done) vitalColors.riskLow else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = if (done) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

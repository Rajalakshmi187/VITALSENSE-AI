package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.HealthReading
import com.example.domain.model.UserProfile
import com.example.ui.theme.LocalVitalColors

@Composable
fun SosDialog(
    profile: UserProfile,
    latestReading: HealthReading?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val vitalColors = LocalVitalColors.current
    val emergencyNumber = profile.emergencyPhone.ifBlank { "112" }
    val contactDisplay = if (profile.emergencyName.isNotBlank() && profile.emergencyPhone.isNotBlank()) {
        "${profile.emergencyName} ($emergencyNumber)"
    } else {
        emergencyNumber
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = vitalColors.riskHigh,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.sos_dialog_title),
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.sos_dialog_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Target: $contactDisplay",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Button(
                    onClick = {
                        launchDialer(context, emergencyNumber)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sos_call_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = vitalColors.riskHigh,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.sos_action_call))
                }
                OutlinedButton(
                    onClick = {
                        launchPrefilledSms(context, emergencyNumber, profile, latestReading)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sos_sms_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Message,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.sos_action_sms))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("sos_cancel_button")
                ) {
                    Text(text = stringResource(R.string.sos_action_cancel))
                }
            }
        }
    )
}

private fun launchDialer(context: Context, phone: String) {
    val sanitized = phone.filter { it.isDigit() || it == '+' }.ifBlank { "112" }
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$sanitized"))
    runCatching { context.startActivity(intent) }
}

private fun launchPrefilledSms(
    context: Context,
    phone: String,
    profile: UserProfile,
    reading: HealthReading?
) {
    val sanitized = phone.filter { it.isDigit() || it == '+' }.ifBlank { "" }
    val hrPart = reading?.heartRate?.let { "HR: $it bpm" } ?: "HR: No data"
    val bpPart = reading?.bloodPressureFormatted?.let { "BP: $it mmHg" } ?: "BP: No data"
    val namePart = profile.name.ifBlank { "VitalSense user" }
    val body = "EMERGENCY ALERT from $namePart via VitalSense AI. Please check on me. Latest reading — $hrPart, $bpPart."
    val smsUri = Uri.parse("smsto:$sanitized")
    val intent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
        putExtra("sms_body", body)
    }
    runCatching { context.startActivity(intent) }
}

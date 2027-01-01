package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bloodtype
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.HealthReading
import com.example.domain.model.VitalValidation

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualEntrySheet(
    editingReading: HealthReading?,
    onDismiss: () -> Unit,
    onSave: (
        heartRate: Int?,
        systolic: Int?,
        diastolic: Int?,
        steps: Int?,
        sleepHours: Double?
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var hrText by remember(editingReading) { mutableStateOf(editingReading?.heartRate?.toString() ?: "") }
    var sysText by remember(editingReading) { mutableStateOf(editingReading?.systolic?.toString() ?: "") }
    var diaText by remember(editingReading) { mutableStateOf(editingReading?.diastolic?.toString() ?: "") }
    var stepsText by remember(editingReading) { mutableStateOf(editingReading?.steps?.toString() ?: "") }
    var sleepText by remember(editingReading) { mutableStateOf(editingReading?.sleepHours?.toString() ?: "") }
    var submitted by remember { mutableStateOf(false) }

    val validation = remember(hrText, sysText, diaText, stepsText, sleepText) {
        VitalValidation.validateReadingInput(hrText, sysText, diaText, stepsText, sleepText)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (editingReading == null) "Add Manual Reading" else "Edit Reading",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Leave any field blank to store as \"No data\". Values are validated before saving.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = hrText,
                onValueChange = { hrText = it.filter { c -> c.isDigit() } },
                label = { Text("Heart Rate (30–220 bpm)") },
                leadingIcon = { Icon(Icons.Rounded.Favorite, contentDescription = null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = submitted && validation.heartRateError != null,
                supportingText = if (submitted && validation.heartRateError != null) {
                    { Text(validation.heartRateError) }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_hr_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = sysText,
                    onValueChange = { sysText = it.filter { c -> c.isDigit() } },
                    label = { Text("Systolic (70–250)") },
                    leadingIcon = { Icon(Icons.Rounded.Bloodtype, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = submitted && validation.systolicError != null,
                    supportingText = if (submitted && validation.systolicError != null) {
                        { Text(validation.systolicError) }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manual_sys_input")
                )

                OutlinedTextField(
                    value = diaText,
                    onValueChange = { diaText = it.filter { c -> c.isDigit() } },
                    label = { Text("Diastolic (40–150)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = submitted && validation.diastolicError != null,
                    supportingText = if (submitted && validation.diastolicError != null) {
                        { Text(validation.diastolicError) }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manual_dia_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = stepsText,
                    onValueChange = { stepsText = it.filter { c -> c.isDigit() } },
                    label = { Text("Steps (0–100k)") },
                    leadingIcon = {
                        Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, contentDescription = null)
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = submitted && validation.stepsError != null,
                    supportingText = if (submitted && validation.stepsError != null) {
                        { Text(validation.stepsError) }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manual_steps_input")
                )

                OutlinedTextField(
                    value = sleepText,
                    onValueChange = { sleepText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Sleep (0–16 hrs)") },
                    leadingIcon = { Icon(Icons.Rounded.Bedtime, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = submitted && validation.sleepError != null,
                    supportingText = if (submitted && validation.sleepError != null) {
                        { Text(validation.sleepError) }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("manual_sleep_input")
                )
            }

            if (submitted && validation.formError != null) {
                Text(
                    text = validation.formError,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("manual_cancel_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Cancel")
                }

                Button(
                    onClick = {
                        submitted = true
                        if (validation.isValid) {
                            onSave(
                                validation.heartRate,
                                validation.systolic,
                                validation.diastolic,
                                validation.steps,
                                validation.sleepHours
                            )
                            onDismiss()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("manual_save_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (editingReading == null) "Save Reading" else "Save Changes")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

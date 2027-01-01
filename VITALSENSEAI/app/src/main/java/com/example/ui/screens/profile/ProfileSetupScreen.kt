package com.example.ui.screens.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ContactPhone
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ActivityLevel
import com.example.domain.model.Gender
import com.example.domain.model.UserProfile
import com.example.domain.model.VitalValidation
import com.example.ui.components.RiskLevelBadge
import com.example.ui.theme.VitalMetricStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSetupScreen(
    existingProfile: UserProfile,
    isEditing: Boolean,
    onSave: (UserProfile) -> Unit,
    onBack: (() -> Unit)? = null
) {
    var name by rememberSaveable { mutableStateOf(existingProfile.name) }
    var ageText by rememberSaveable {
        mutableStateOf(if (existingProfile.age > 0) existingProfile.age.toString() else "")
    }
    var heightText by rememberSaveable {
        mutableStateOf(if (existingProfile.heightCm > 0) existingProfile.heightCm.toString() else "")
    }
    var weightText by rememberSaveable {
        mutableStateOf(if (existingProfile.weightKg > 0) existingProfile.weightKg.toString() else "")
    }
    var selectedGender by rememberSaveable { mutableStateOf(existingProfile.gender) }
    var selectedActivity by rememberSaveable { mutableStateOf(existingProfile.activityLevel) }
    var emergencyName by rememberSaveable { mutableStateOf(existingProfile.emergencyName) }
    var emergencyPhone by rememberSaveable { mutableStateOf(existingProfile.emergencyPhone) }
    var submittedOnce by rememberSaveable { mutableStateOf(false) }

    val parsedAge = ageText.toIntOrNull()
    val parsedHeight = heightText.toDoubleOrNull()
    val parsedWeight = weightText.toDoubleOrNull()

    val nameError = submittedOnce && name.trim().isEmpty()
    val ageError = submittedOnce && (parsedAge == null || parsedAge !in 1..120)
    val heightError = submittedOnce && (parsedHeight == null || parsedHeight !in 50.0..250.0)
    val weightError = submittedOnce && (parsedWeight == null || parsedWeight !in 10.0..300.0)
    val phoneError = submittedOnce && !VitalValidation.isValidPhone(emergencyPhone)

    val previewProfile = remember(name, parsedAge, parsedHeight, parsedWeight, selectedGender, selectedActivity) {
        UserProfile(
            name = name.trim(),
            age = parsedAge ?: 0,
            gender = selectedGender,
            heightCm = parsedHeight ?: 0.0,
            weightKg = parsedWeight ?: 0.0,
            activityLevel = selectedActivity,
            emergencyName = emergencyName.trim(),
            emergencyPhone = emergencyPhone.trim()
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
                title = {
                    Text(
                        text = stringResource(
                            if (isEditing) R.string.profile_edit_title else R.string.profile_setup_title
                        ),
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("profile_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.profile_setup_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Live Automatic BMI Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.bmi_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val bmiVal = previewProfile.bmi
                            if (bmiVal != null) {
                                Text(
                                    text = String.format("%.1f", bmiVal),
                                    style = VitalMetricStyle,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.bmi_placeholder),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        previewProfile.bmiCategory?.let { category ->
                            RiskLevelBadge(
                                riskLevel = category.riskLevel,
                                labelOverride = category.label
                            )
                        }
                    }
                }

                // Name
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.field_full_name)) },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text(stringResource(R.string.error_name_required)) }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_name_input")
                )

                // Age & Gender
                OutlinedTextField(
                    value = ageText,
                    onValueChange = { if (it.length <= 3) ageText = it.filter { ch -> ch.isDigit() } },
                    label = { Text(stringResource(R.string.field_age)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = ageError,
                    supportingText = if (ageError) {
                        { Text(stringResource(R.string.error_age_invalid)) }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_age_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.field_gender),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Gender.entries.forEach { gender ->
                            FilterChip(
                                selected = selectedGender == gender,
                                onClick = { selectedGender = gender },
                                label = { Text(gender.displayLabel) },
                                modifier = Modifier.testTag("gender_chip_${gender.name.lowercase()}")
                            )
                        }
                    }
                }

                // Height & Weight side by side
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(stringResource(R.string.field_height)) },
                        leadingIcon = { Icon(Icons.Rounded.Height, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = heightError,
                        supportingText = if (heightError) {
                            { Text(stringResource(R.string.error_height_invalid)) }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_height_input")
                    )

                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                        label = { Text(stringResource(R.string.field_weight)) },
                        leadingIcon = { Icon(Icons.Rounded.MonitorWeight, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = weightError,
                        supportingText = if (weightError) {
                            { Text(stringResource(R.string.error_weight_invalid)) }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_weight_input")
                    )
                }

                // Activity level
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.field_activity),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ActivityLevel.entries.forEach { level ->
                            FilterChip(
                                selected = selectedActivity == level,
                                onClick = { selectedActivity = level },
                                label = { Text(level.displayLabel) },
                                modifier = Modifier.testTag("activity_chip_${level.name.lowercase()}")
                            )
                        }
                    }
                }

                // Emergency Contact Section
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceContainerLow,
                            RoundedCornerShape(18.dp)
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContactPhone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.section_emergency_contact),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.section_emergency_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = emergencyName,
                        onValueChange = { emergencyName = it },
                        label = { Text(stringResource(R.string.field_emergency_name)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_emergency_name_input")
                    )

                    OutlinedTextField(
                        value = emergencyPhone,
                        onValueChange = { emergencyPhone = it },
                        label = { Text(stringResource(R.string.field_emergency_phone)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        isError = phoneError,
                        supportingText = if (phoneError) {
                            { Text(stringResource(R.string.error_phone_invalid)) }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_emergency_phone_input")
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = {
                        submittedOnce = true
                        val validName = name.trim().isNotEmpty()
                        val validAge = parsedAge != null && parsedAge in 1..120
                        val validHeight = parsedHeight != null && parsedHeight in 50.0..250.0
                        val validWeight = parsedWeight != null && parsedWeight in 10.0..300.0
                        val validPhone = VitalValidation.isValidPhone(emergencyPhone)

                        if (validName && validAge && validHeight && validWeight && validPhone) {
                            onSave(
                                UserProfile(
                                    name = name.trim(),
                                    age = parsedAge!!,
                                    gender = selectedGender,
                                    heightCm = parsedHeight!!,
                                    weightKg = parsedWeight!!,
                                    activityLevel = selectedActivity,
                                    emergencyName = emergencyName.trim(),
                                    emergencyPhone = emergencyPhone.trim(),
                                    isCompleted = true
                                )
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("profile_save_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = stringResource(
                            if (isEditing) R.string.action_update_profile else R.string.action_save_profile
                        ),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

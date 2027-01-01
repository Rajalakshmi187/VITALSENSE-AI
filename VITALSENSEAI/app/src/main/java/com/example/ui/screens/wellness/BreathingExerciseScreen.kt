package com.example.ui.screens.wellness

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.delay

enum class BreathingPattern(
    val label: String,
    val inhaleSec: Int,
    val holdSec: Int,
    val exhaleSec: Int,
    val totalCycles: Int
) {
    CALM_478("4-7-8 Calm", 4, 7, 8, 4),
    BOX_444("Box 4-4-4", 4, 4, 4, 5)
}

private enum class BreathPhase(val label: String, val hint: String) {
    READY("Ready", "Sit comfortably and tap Start when ready."),
    INHALE("Inhale", "Breathe in gently through your nose."),
    HOLD("Hold", "Keep your shoulders relaxed and still."),
    EXHALE("Exhale", "Release slowly through your mouth."),
    DONE("Session Complete", "Notice how calm your breathing feels.")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BreathingExerciseScreen(
    onBack: () -> Unit
) {
    var pattern by rememberSaveable { mutableStateOf(BreathingPattern.CALM_478) }
    var isRunning by rememberSaveable { mutableStateOf(false) }
    var phase by rememberSaveable { mutableStateOf(BreathPhase.READY) }
    var secondsLeft by rememberSaveable { mutableIntStateOf(pattern.inhaleSec) }
    var completedCycles by rememberSaveable { mutableIntStateOf(0) }

    val targetScale = when (phase) {
        BreathPhase.INHALE, BreathPhase.HOLD -> 1.0f
        BreathPhase.EXHALE -> 0.42f
        BreathPhase.READY -> 0.58f
        BreathPhase.DONE -> 0.72f
    }
    val phaseDurationMs = when (phase) {
        BreathPhase.INHALE -> pattern.inhaleSec * 1000
        BreathPhase.EXHALE -> pattern.exhaleSec * 1000
        else -> 600
    }
    val animatedScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = tween(durationMillis = phaseDurationMs, easing = FastOutSlowInEasing),
        label = "breath_orb_scale"
    )

    LaunchedEffect(isRunning, pattern) {
        if (!isRunning) return@LaunchedEffect
        if (phase == BreathPhase.READY || phase == BreathPhase.DONE) {
            completedCycles = 0
            phase = BreathPhase.INHALE
            secondsLeft = pattern.inhaleSec
        }
        while (isRunning && completedCycles < pattern.totalCycles) {
            delay(1_000L)
            if (secondsLeft > 1) {
                secondsLeft--
            } else {
                when (phase) {
                    BreathPhase.INHALE -> {
                        phase = BreathPhase.HOLD
                        secondsLeft = pattern.holdSec
                    }
                    BreathPhase.HOLD -> {
                        phase = BreathPhase.EXHALE
                        secondsLeft = pattern.exhaleSec
                    }
                    BreathPhase.EXHALE -> {
                        completedCycles++
                        if (completedCycles >= pattern.totalCycles) {
                            phase = BreathPhase.DONE
                            isRunning = false
                            secondsLeft = 0
                        } else {
                            phase = BreathPhase.INHALE
                            secondsLeft = pattern.inhaleSec
                        }
                    }
                    else -> {
                        phase = BreathPhase.INHALE
                        secondsLeft = pattern.inhaleSec
                    }
                }
            }
        }
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val containerColor = MaterialTheme.colorScheme.primaryContainer

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.breathing_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("breathing_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 520.dp)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BreathingPattern.entries.forEach { p ->
                        FilterChip(
                            selected = pattern == p,
                            onClick = {
                                isRunning = false
                                pattern = p
                                phase = BreathPhase.READY
                                completedCycles = 0
                                secondsLeft = p.inhaleSec
                            },
                            label = { Text(p.label) },
                            modifier = Modifier.testTag("breathing_pattern_${p.name.lowercase()}")
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(
                        modifier = Modifier.size(260.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val maxRadius = size.minDimension / 2f
                            drawCircle(
                                color = containerColor.copy(alpha = 0.45f),
                                radius = maxRadius * animatedScale,
                                center = center
                            )
                            drawCircle(
                                color = primaryColor.copy(alpha = 0.25f),
                                radius = maxRadius * animatedScale * 0.78f,
                                center = center
                            )
                            drawCircle(
                                color = primaryColor,
                                radius = maxRadius * animatedScale * 0.56f,
                                center = center
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = phase.label,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            if (phase != BreathPhase.READY && phase != BreathPhase.DONE) {
                                Text(
                                    text = "${secondsLeft}s",
                                    style = MaterialTheme.typography.displaySmall,
                                    fontFamily = JetBrainsMono,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }

                    Text(
                        text = phase.hint,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Text(
                            text = "Cycle ${completedCycles.coerceAtMost(pattern.totalCycles)} of ${pattern.totalCycles}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            isRunning = false
                            phase = BreathPhase.READY
                            completedCycles = 0
                            secondsLeft = pattern.inhaleSec
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("breathing_reset_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reset")
                    }
                    Button(
                        onClick = { isRunning = !isRunning },
                        modifier = Modifier
                            .weight(1.4f)
                            .height(52.dp)
                            .testTag("breathing_start_pause_button"),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(
                            imageVector = if (isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isRunning) "Pause" else if (phase == BreathPhase.DONE) "Restart" else "Start")
                    }
                }
            }
        }
    }
}

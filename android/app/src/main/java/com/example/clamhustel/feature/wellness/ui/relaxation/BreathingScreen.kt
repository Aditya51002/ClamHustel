package com.example.clamhustel.feature.wellness.ui.relaxation

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.ProgressBar
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import kotlinx.coroutines.delay

data class BreathingPhase(val label: String, val seconds: Int)
data class BreathingPattern(val name: String, val phases: List<BreathingPhase>, val cycles: Int)

enum class BreathingSessionState {
    READY,
    RUNNING,
    PAUSED,
    COMPLETED
}

val BoxBreathing = BreathingPattern(
    name = "Box Breathing (4-4-4-4)",
    phases = listOf(
        BreathingPhase("Inhale", 4),
        BreathingPhase("Hold", 4),
        BreathingPhase("Exhale", 4),
        BreathingPhase("Hold", 4)
    ),
    cycles = 4
)

internal fun computeBreathingCircleScale(
    phaseIndex: Int,
    phaseLabel: String,
    phaseFraction: Float,
    sessionState: BreathingSessionState
): Float {
    val minScale = 0.56f
    val maxScale = 1.0f
    if (sessionState == BreathingSessionState.READY) return minScale
    if (sessionState == BreathingSessionState.COMPLETED) return 0.78f
    val t = phaseFraction.coerceIn(0f, 1f)
    return when {
        phaseLabel.equals("Inhale", ignoreCase = true) -> minScale + (maxScale - minScale) * t
        phaseLabel.equals("Exhale", ignoreCase = true) -> maxScale - (maxScale - minScale) * t
        phaseIndex == 1 -> maxScale
        else -> minScale
    }
}

internal fun computeRemainingPhaseSeconds(phaseSeconds: Int, elapsedMsInPhase: Long): Int {
    val totalMs = phaseSeconds.coerceAtLeast(1) * 1000L
    val remainingMs = (totalMs - elapsedMsInPhase).coerceAtLeast(0L)
    return ((remainingMs + 999L) / 1000L).toInt().coerceIn(0, phaseSeconds)
}

@Composable
fun BreathingScreen(
    pattern: BreathingPattern = BoxBreathing,
    awardedXp: Int? = null,
    onCompleted: (cyclesCompleted: Int, durationSec: Int) -> Unit = { _, _ -> },
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val accent = Glass.colors.accent
    val accentAlt = Glass.colors.accentAlt
    val trackColor = Glass.colors.borderFocal

    var sessionState by rememberSaveable { mutableStateOf(BreathingSessionState.READY) }
    var currentCycle by rememberSaveable { mutableIntStateOf(1) }
    var currentPhaseIndex by rememberSaveable { mutableIntStateOf(0) }
    var elapsedMsInPhase by rememberSaveable { mutableLongStateOf(0L) }
    var totalElapsedMs by rememberSaveable { mutableLongStateOf(0L) }
    var completionDispatched by rememberSaveable { mutableStateOf(false) }

    val currentPhase = pattern.phases.getOrNull(currentPhaseIndex) ?: pattern.phases.first()
    val phaseDurationMs = currentPhase.seconds.coerceAtLeast(1) * 1000L
    val phaseFraction = (elapsedMsInPhase.toFloat() / phaseDurationMs.toFloat()).coerceIn(0f, 1f)
    val secondsLeft = computeRemainingPhaseSeconds(currentPhase.seconds, elapsedMsInPhase)

    val totalPhases = pattern.cycles * pattern.phases.size
    val completedPhases = when (sessionState) {
        BreathingSessionState.READY -> 0f
        BreathingSessionState.COMPLETED -> totalPhases.toFloat()
        else -> ((currentCycle - 1) * pattern.phases.size + currentPhaseIndex + phaseFraction)
    }
    val overallProgress = if (totalPhases > 0) (completedPhases / totalPhases).coerceIn(0f, 1f) else 0f

    LaunchedEffect(sessionState, currentCycle, currentPhaseIndex) {
        if (sessionState == BreathingSessionState.RUNNING) {
            triggerHaptic(context)
            var lastTick = System.currentTimeMillis()
            while (sessionState == BreathingSessionState.RUNNING) {
                delay(50L)
                val now = System.currentTimeMillis()
                val delta = (now - lastTick).coerceIn(0L, 250L)
                lastTick = now
                elapsedMsInPhase += delta
                totalElapsedMs += delta

                if (elapsedMsInPhase >= phaseDurationMs) {
                    elapsedMsInPhase = 0L
                    if (currentPhaseIndex < pattern.phases.size - 1) {
                        currentPhaseIndex += 1
                    } else if (currentCycle < pattern.cycles) {
                        currentPhaseIndex = 0
                        currentCycle += 1
                    } else {
                        sessionState = BreathingSessionState.COMPLETED
                    }
                    break
                }
            }
        }
    }

    LaunchedEffect(sessionState) {
        if (sessionState == BreathingSessionState.COMPLETED && !completionDispatched) {
            completionDispatched = true
            onCompleted(pattern.cycles, (totalElapsedMs / 1000L).toInt().coerceAtLeast(1))
        }
    }

    val circleScale = computeBreathingCircleScale(
        phaseIndex = currentPhaseIndex,
        phaseLabel = currentPhase.label,
        phaseFraction = phaseFraction,
        sessionState = sessionState
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(GlassSpacing.ScreenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = GlassSpacing.ItemGap),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
        ) {
            Text(
                text = pattern.name,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = Glass.colors.textPrimary
            )
            Surface(
                color = Glass.colors.surfaceRaised,
                shape = GlassShapes.Pill,
                border = BorderStroke(GlassSpacing.Space1, Glass.colors.borderSubtle)
            ) {
                Text(
                    text = stringResource(R.string.breathing_cycle_format, currentCycle, pattern.cycles),
                    style = MaterialTheme.typography.labelLarge,
                    color = Glass.colors.textSecondary,
                    modifier = Modifier
                        .padding(horizontal = GlassSpacing.ItemGap, vertical = GlassSpacing.Space4)
                        .testTag("breathing_cycle_label")
                )
            }
            ProgressBar(
                progress = overallProgress,
                modifier = Modifier.fillMaxWidth().padding(top = GlassSpacing.Space4)
            )
        }

        Box(
            modifier = Modifier
                .size(GlassSpacing.Space220)
                .padding(GlassSpacing.Space8),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val maxRadius = size.minDimension / 2f - 8.dp.toPx()
                drawCircle(
                    color = trackColor.copy(alpha = 0.45f),
                    radius = maxRadius,
                    style = Stroke(width = 2.dp.toPx())
                )
                val activeRadius = maxRadius * circleScale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentAlt.copy(alpha = 0.42f), accent.copy(alpha = 0.16f))
                    ),
                    radius = activeRadius
                )
                drawCircle(
                    color = accentAlt.copy(alpha = 0.8f),
                    radius = activeRadius,
                    style = Stroke(width = 3.dp.toPx())
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val mainLabel = when (sessionState) {
                    BreathingSessionState.READY -> stringResource(R.string.breathing_ready)
                    BreathingSessionState.PAUSED -> stringResource(R.string.breathing_paused)
                    BreathingSessionState.COMPLETED -> stringResource(R.string.breathing_completed_title)
                    BreathingSessionState.RUNNING -> currentPhase.label
                }
                Text(
                    text = mainLabel,
                    style = if (sessionState == BreathingSessionState.COMPLETED) {
                        MaterialTheme.typography.titleLarge
                    } else {
                        MaterialTheme.typography.headlineMedium
                    },
                    fontWeight = FontWeight.Bold,
                    color = Glass.colors.textPrimary,
                    modifier = Modifier.testTag("breathing_phase_label")
                )
                if (sessionState == BreathingSessionState.RUNNING || sessionState == BreathingSessionState.PAUSED) {
                    Spacer(Modifier.height(GlassSpacing.Space4))
                    Text(
                        text = "${secondsLeft}s",
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        color = accentAlt,
                        modifier = Modifier.testTag("breathing_phase_countdown")
                    )
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(bottom = GlassSpacing.ItemGap),
            verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (sessionState == BreathingSessionState.COMPLETED) {
                FocalCard(modifier = Modifier.testTag("breathing_completion_card")) {
                    Text(
                        text = stringResource(R.string.breathing_completed_subtitle, pattern.cycles),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Glass.colors.textPrimary
                    )
                    if ((awardedXp ?: 0) > 0) {
                        Spacer(Modifier.height(GlassSpacing.Space4))
                        Text(
                            text = stringResource(R.string.breathing_xp_earned, awardedXp ?: 0),
                            style = MaterialTheme.typography.labelLarge,
                            color = Glass.colors.accentAlt
                        )
                    }
                }
                PrimaryButton(
                    text = stringResource(R.string.breathing_done),
                    onClick = onFinish
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                ) {
                    if (sessionState == BreathingSessionState.READY) {
                        PrimaryButton(
                            text = stringResource(R.string.breathing_start),
                            onClick = {
                                currentCycle = 1
                                currentPhaseIndex = 0
                                elapsedMsInPhase = 0L
                                totalElapsedMs = 0L
                                completionDispatched = false
                                sessionState = BreathingSessionState.RUNNING
                            },
                            modifier = Modifier.weight(1f).testTag("breathing_primary_action")
                        )
                    } else {
                        PrimaryButton(
                            text = stringResource(
                                if (sessionState == BreathingSessionState.RUNNING) R.string.breathing_pause
                                else R.string.breathing_resume
                            ),
                            onClick = {
                                sessionState = if (sessionState == BreathingSessionState.RUNNING) {
                                    BreathingSessionState.PAUSED
                                } else {
                                    BreathingSessionState.RUNNING
                                }
                            },
                            modifier = Modifier.weight(1f).testTag("breathing_primary_action")
                        )
                        OutlinedButton(
                            onClick = {
                                sessionState = BreathingSessionState.READY
                                onFinish()
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Glass.colors.textSecondary),
                            border = BorderStroke(GlassSpacing.Space1, Glass.colors.borderSubtle),
                            modifier = Modifier
                                .heightIn(min = GlassSpacing.ControlTarget)
                                .testTag("breathing_end_early")
                        ) {
                            Text(stringResource(R.string.breathing_end_early))
                        }
                    }
                }
                if (sessionState == BreathingSessionState.READY) {
                    TextButton(onClick = onFinish) {
                        Text(stringResource(R.string.back), color = Glass.colors.textSecondary)
                    }
                }
            }
        }
    }
}

private fun triggerHaptic(context: Context) {
    try {
        @Suppress("DEPRECATION")
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createOneShot(45, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(45)
        }
    } catch (_: Exception) {
    }
}

package com.example.clamhustel.feature.wellness.ui.relaxation

import com.example.clamhustel.ui.theme.GlassSpacing
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.clamhustel.ui.theme.Glass
import kotlinx.coroutines.delay

data class BreathingPhase(val label: String, val seconds: Int)
data class BreathingPattern(val name: String, val phases: List<BreathingPhase>, val cycles: Int)

// Mocked loading from raw/breathing_patterns.json
val BoxBreathing = BreathingPattern(
    "Box Breathing (4-4-4-4)",
    listOf(BreathingPhase("Inhale", 4), BreathingPhase("Hold", 4), BreathingPhase("Exhale", 4), BreathingPhase("Hold", 4)),
    4
)

@Composable
fun BreathingScreen(
    pattern: BreathingPattern = BoxBreathing,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val accentAlt = Glass.colors.accentAlt
    var currentCycle by remember { mutableIntStateOf(1) }
    var currentPhaseIndex by remember { mutableIntStateOf(0) }
    var isActive by remember { mutableStateOf(false) }

    val currentPhase = pattern.phases.getOrNull(currentPhaseIndex)

    val infiniteTransition = rememberInfiniteTransition(label = "breathing")
    val scale by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    LaunchedEffect(isActive, currentPhaseIndex, currentCycle) {
        if (isActive && currentPhase != null) {
            triggerHaptic(context)
            delay(currentPhase.seconds * 1000L)

            if (currentPhaseIndex < pattern.phases.size - 1) {
                currentPhaseIndex++
            } else {
                if (currentCycle < pattern.cycles) {
                    currentPhaseIndex = 0
                    currentCycle++
                } else {
                    isActive = false
                    onFinish()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(GlassSpacing.ScreenHorizontal),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(pattern.name, style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(GlassSpacing.Space8))
        Text("Cycle $currentCycle / ${pattern.cycles}", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(GlassSpacing.Space32))

        Box(modifier = Modifier.size(GlassSpacing.Space200), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val effectiveScale = if (isActive) {
                    when (currentPhase?.label) {
                        "Inhale" -> scale // Grows
                        "Exhale" -> 2f - scale // Shrinks (rough mapping)
                        else -> 1f // Hold
                    }
                } else 1f

                drawCircle(
                    color = accentAlt.copy(alpha = 0.3f),
                    radius = (size.width / 4) * effectiveScale
                )
            }
            Text(
                text = if (isActive) currentPhase?.label ?: "" else "Ready",
                style = MaterialTheme.typography.headlineLarge
            )
        }

        Spacer(modifier = Modifier.height(GlassSpacing.ControlTarget))

        Button(onClick = {
            if (!isActive) {
                currentCycle = 1
                currentPhaseIndex = 0
                isActive = true
            } else {
                isActive = false
            }
        }) {
            Text(if (isActive) "Stop" else "Start")
        }
    }
}

private fun triggerHaptic(context: Context) {
    try {
        @Suppress("DEPRECATION")
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(50)
        }
    } catch (e: Exception) {
        // Ignore haptics fail
    }
}

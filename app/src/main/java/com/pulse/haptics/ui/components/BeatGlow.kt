package com.pulse.haptics.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.pulse.haptics.data.model.HapticEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow

/**
 * App-wide heartbeat: a faint ember bloom rising from the bottom edge on every *downbeat*,
 * riding the same tick flow that drives the actuator -- so even while browsing the Library,
 * the whole surface warms in time with what the hand feels. Downbeats only (not every
 * onset): a full-rate flicker across an entire screen would be exhausting rather than
 * ambient. Draws over content at very low alpha and never intercepts input.
 */
@Composable
fun BeatGlow(ticks: SharedFlow<HapticEvent>, modifier: Modifier = Modifier) {
    var beat by remember { mutableStateOf(false) }
    LaunchedEffect(ticks) {
        ticks.collect { event ->
            if (event.isDownbeat) {
                beat = true
                delay(110)
                beat = false
            }
        }
    }

    // Fast attack, slow decay -- an ember flaring and settling, not a strobe.
    val glow by animateFloatAsState(
        targetValue = if (beat) 1f else 0f,
        animationSpec = if (beat) tween(durationMillis = 70) else tween(durationMillis = 650),
        label = "beatGlow",
    )

    val ember = MaterialTheme.colorScheme.primary
    Canvas(modifier = modifier.fillMaxSize()) {
        if (glow <= 0.01f) return@Canvas
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(ember.copy(alpha = 0.09f * glow), Color.Transparent),
                center = Offset(size.width / 2f, size.height),
                radius = size.height * 0.7f,
            ),
        )
    }
}

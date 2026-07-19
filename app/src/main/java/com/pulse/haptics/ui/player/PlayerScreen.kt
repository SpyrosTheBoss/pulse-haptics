package com.pulse.haptics.ui.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(viewModel: PlayerViewModel, onBack: () -> Unit) {
    val playback by viewModel.playbackState.collectAsState()
    val intensity by viewModel.intensity.collectAsState()
    val hapticStatus by viewModel.hapticStatus.collectAsState()
    val latencyOffsetMs by viewModel.latencyOffsetMs.collectAsState()

    // Swipe-down-to-dismiss: track vertical drag offset, commit onBack() past a threshold,
    // otherwise spring back to zero. Additive to the existing back-button affordance.
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val dismissThresholdPx = 240f
    val animatedOffsetY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = spring(dampingRatio = 0.7f),
        label = "playerDismissOffset",
    )

    val coverBrush = remember(playback.currentSong?.id) {
        gradientCoverBrush(playback.currentSong?.id ?: playback.currentSong?.title ?: "pulse")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(playback.currentSong?.title ?: "") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                ),
            )
        },
        containerColor = Color.Transparent,
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationY = animatedOffsetY }
                .background(coverBrush)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (dragOffsetY > dismissThresholdPx) onBack() else dragOffsetY = 0f
                        },
                        onDragCancel = { dragOffsetY = 0f },
                        onVerticalDrag = { _, delta ->
                            dragOffsetY = (dragOffsetY + delta).coerceAtLeast(0f)
                        },
                    )
                },
        ) {
            // Darkening scrim so overlaid text/controls stay legible over the generated cover.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.15f),
                                Color.Black.copy(alpha = 0.55f),
                                Color.Black.copy(alpha = 0.85f),
                            ),
                        ),
                    ),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    AmbientVisualizer(
                        intensity = intensity,
                        active = hapticStatus == HapticStatus.READY,
                        analyzing = hapticStatus == HapticStatus.ANALYZING,
                    )
                    Icon(
                        Icons.Filled.MusicNote,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(0.22f),
                        tint = Color.White.copy(alpha = 0.9f),
                    )
                }

                Text(
                    text = playback.currentSong?.title ?: "",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                )
                Text(
                    text = playback.currentSong?.artist ?: "",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.75f),
                )

                HapticStatusLabel(hapticStatus)

                // Track the drag position locally and only commit a seek on release --
                // calling seekTo() on every drag delta was spamming the player with
                // real seeks (and rebuffering) for every pixel moved.
                var dragFraction by remember { mutableStateOf<Float?>(null) }
                val committedFraction = if (playback.durationMs > 0) {
                    playback.positionMs.toFloat() / playback.durationMs
                } else {
                    0f
                }
                Slider(
                    value = dragFraction ?: committedFraction,
                    onValueChange = { fraction -> dragFraction = fraction },
                    onValueChangeFinished = {
                        val fraction = dragFraction
                        if (fraction != null) {
                            viewModel.seekTo((fraction * playback.durationMs).toLong())
                            dragFraction = null
                        }
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TransportButton(
                        icon = Icons.Filled.SkipPrevious,
                        onClick = viewModel::skipPrevious,
                        sizeDp = 44.dp,
                        iconFraction = 0.6f,
                    )
                    TransportButton(
                        icon = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        onClick = viewModel::togglePlayPause,
                        sizeDp = 76.dp,
                        iconFraction = 0.5f,
                        filled = true,
                    )
                    TransportButton(
                        icon = Icons.Filled.SkipNext,
                        onClick = viewModel::skipNext,
                        sizeDp = 44.dp,
                        iconFraction = 0.6f,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        com.pulse.haptics.ui.components.HapticIntensitySlider(
                            value = intensity,
                            onValueChange = viewModel::setIntensity,
                            label = "Haptic intensity",
                        )
                        VibrationTimingSlider(
                            valueMs = latencyOffsetMs,
                            onValueChangeFinished = viewModel::setLatencyOffsetMs,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Ambient, non-sample-accurate visualizer: concentric rings pulse on a smooth infinite loop
 * whose amplitude scales with [intensity]. Only actively pulses once haptics are READY (nothing
 * meaningful to react to before then); shows a slow idle shimmer while ANALYZING so the screen
 * doesn't feel dead during the wait.
 */
@Composable
private fun AmbientVisualizer(intensity: Float, active: Boolean, analyzing: Boolean) {
    val infinite = rememberInfiniteTransition(label = "visualizerPulse")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 900 else 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulsePhase",
    )
    val amplitude = if (active) intensity.coerceIn(0f, 1f) else if (analyzing) 0.15f else 0f

    Canvas(modifier = Modifier.fillMaxSize()) {
        val maxRadius = size.minDimension / 2f
        val ringCount = 3
        for (ring in 0 until ringCount) {
            val ringPhase = (pulse + ring / ringCount.toFloat()) % 1f
            val radius = maxRadius * (0.35f + 0.65f * ringPhase) * (0.5f + 0.5f * amplitude)
            val alpha = (1f - ringPhase) * (0.15f + 0.35f * amplitude)
            if (alpha > 0.01f) {
                drawCircle(
                    color = Color.White.copy(alpha = alpha),
                    radius = radius,
                    center = Offset(size.width / 2f, size.height / 2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx()),
                )
            }
        }
    }
}

@Composable
private fun TransportButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    sizeDp: androidx.compose.ui.unit.Dp,
    iconFraction: Float,
    filled: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.5f),
        label = "transportButtonScale",
    )

    Surface(
        shape = CircleShape,
        color = if (filled) Color.White else Color.White.copy(alpha = 0.12f),
        modifier = Modifier
            .size(sizeDp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        IconButton(onClick = onClick, interactionSource = interactionSource) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (filled) Color.Black else Color.White,
                modifier = Modifier.fillMaxSize(iconFraction),
            )
        }
    }
}

/**
 * Actual actuator rise time varies by device, so the schedule-ahead compensation is tuned
 * by ear here rather than hardcoded: negative moves pulses earlier, positive moves them later.
 */
@Composable
private fun VibrationTimingSlider(valueMs: Int, onValueChangeFinished: (Int) -> Unit) {
    var dragValue by remember { mutableStateOf<Float?>(null) }
    val displayedMs = dragValue?.toInt() ?: valueMs

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Vibration timing: ${if (displayedMs > 0) "+" else ""}${displayedMs}ms",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
        )
        Slider(
            value = dragValue ?: valueMs.toFloat(),
            valueRange = -200f..100f,
            onValueChange = { dragValue = it },
            onValueChangeFinished = {
                val ms = dragValue
                if (ms != null) {
                    onValueChangeFinished(ms.toInt())
                    dragValue = null
                }
            },
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color.White,
                inactiveTrackColor = Color.White.copy(alpha = 0.3f),
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun HapticStatusLabel(status: HapticStatus) {
    val text = when (status) {
        HapticStatus.IDLE -> ""
        HapticStatus.ANALYZING -> "Tuning haptics to this track…"
        HapticStatus.READY -> "Haptics locked to the beat"
    }
    if (text.isNotEmpty()) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
    }
}

/** Curated palette the deterministic gradient draws from -- kept local since this unit must not depend on other units' theme files. */
private val CoverPalette = listOf(
    Color(0xFF7C5CFF),
    Color(0xFF00D3B4),
    Color(0xFFFF6584),
    Color(0xFFFFB84C),
    Color(0xFF4C6FFF),
    Color(0xFF00B8D9),
)

/** Deterministic per-song gradient so every track gets a distinct, consistent "cover" without any image asset. */
private fun gradientCoverBrush(seed: String): Brush {
    val hash = abs(seed.hashCode())
    val first = CoverPalette[hash % CoverPalette.size]
    val second = CoverPalette[(hash / CoverPalette.size) % CoverPalette.size]
    return Brush.linearGradient(colors = listOf(first, second))
}

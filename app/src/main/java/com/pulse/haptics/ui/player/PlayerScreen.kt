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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.pulse.haptics.ui.theme.gradientArtBrush

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(viewModel: PlayerViewModel, onBack: () -> Unit) {
    val playback by viewModel.playbackState.collectAsState()
    val intensity by viewModel.intensity.collectAsState()
    val hapticStatus by viewModel.hapticStatus.collectAsState()
    val latencyOffsetMs by viewModel.latencyOffsetMs.collectAsState()

    // Swipe-down-to-dismiss: track vertical drag offset, commit onBack() past a threshold,
    // otherwise spring back to zero. Additive to the existing back-button affordance.
    //
    // The content column below is scrollable (the haptic intensity/timing controls get clipped
    // off the bottom otherwise), so the dismiss gesture can't be a plain ad-hoc pointerInput on
    // the parent -- it would compete with the scroll for ownership of every vertical drag.
    // Instead this rides Compose's nestedScroll machinery: the scrollable Column consumes drags
    // normally, and only the *leftover* downward drag it couldn't consume (i.e. content is
    // already pinned at the top) bubbles up into the dismiss offset -- the same pattern
    // pull-to-refresh indicators use.
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val dismissThresholdPx = 240f
    val animatedOffsetY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = spring(dampingRatio = 0.7f),
        label = "playerDismissOffset",
    )
    val latestOnBack = rememberUpdatedState(onBack)
    val dismissNestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Already mid-dismiss-drag and the user reversed direction: absorb the upward
                // motion here first so the offset collapses back to zero before the content
                // itself starts scrolling.
                if (source != NestedScrollSource.Drag || dragOffsetY <= 0f || available.y >= 0f) {
                    return Offset.Zero
                }
                val consumedY = available.y.coerceAtLeast(-dragOffsetY)
                dragOffsetY = (dragOffsetY + consumedY).coerceAtLeast(0f)
                return Offset(0f, consumedY)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // Downward drag left over after the scrollable content consumed what it could
                // (i.e. it's already pinned at the top) becomes the dismiss signal.
                if (source != NestedScrollSource.Drag || available.y <= 0f) {
                    return Offset.Zero
                }
                dragOffsetY += available.y
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragOffsetY > dismissThresholdPx) {
                    latestOnBack.value()
                } else if (dragOffsetY > 0f) {
                    dragOffsetY = 0f
                }
                return Velocity.Zero
            }
        }
    }

    val coverBrush = remember(playback.currentSong?.id) {
        gradientArtBrush(playback.currentSong?.id ?: playback.currentSong?.title ?: "pulse")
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
                    navigationIconContentColor = Color.White,
                    titleContentColor = Color.White,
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
                .nestedScroll(dismissNestedScrollConnection),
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
                    .verticalScroll(rememberScrollState())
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
                        active = hapticStatus == HapticStatus.READY || hapticStatus == HapticStatus.REFINING,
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
                val hasDuration = playback.durationMs > 0
                val committedFraction = if (hasDuration) {
                    // Position can briefly overshoot duration by a frame or two right at the end
                    // of a track; clamp so the Slider never receives a value outside its 0..1
                    // range (and stays well-defined if duration/position ever disagree).
                    (playback.positionMs.toFloat() / playback.durationMs).coerceIn(0f, 1f)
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
                    // A song with no readable duration (corrupt/unsupported file) has nothing
                    // meaningful to seek within -- keep the slider visible but inert rather than
                    // letting it be dragged around and silently no-op back to position 0.
                    enabled = hasDuration,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                        disabledThumbColor = Color.White.copy(alpha = 0.4f),
                        disabledActiveTrackColor = Color.White.copy(alpha = 0.4f),
                        disabledInactiveTrackColor = Color.White.copy(alpha = 0.15f),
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

    // This Canvas redraws on every tick of the infinite pulse animation (dozens of times a
    // second while a song is active). Build the ring stroke once per density rather than
    // allocating a fresh Stroke object on every ring, on every frame.
    val density = LocalDensity.current
    val ringStroke = remember(density) { Stroke(width = with(density) { 3.dp.toPx() }) }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width / 2f, size.height / 2f)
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
                    center = center,
                    style = ringStroke,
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
        HapticStatus.ANALYZING -> "Finding the beat…"
        HapticStatus.REFINING -> "Haptics on — refining timing…"
        HapticStatus.READY -> "Haptics locked to the beat"
    }
    if (text.isNotEmpty()) {
        Text(text = text, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.8f))
    }
}

package com.pulse.haptics.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutSine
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.pulse.haptics.ui.theme.DismissSettleSpring
import com.pulse.haptics.ui.theme.gradientArtHues
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun PlayerScreen(viewModel: PlayerViewModel, onBack: () -> Unit) {
    val playback by viewModel.playbackState.collectAsState()
    val intensity by viewModel.intensity.collectAsState()
    val hapticStatus by viewModel.hapticStatus.collectAsState()
    val silentMode by viewModel.silentMode.collectAsState()

    // Swipe-down-to-dismiss. The content column below is scrollable, so this can't be an
    // ad-hoc pointerInput on the parent -- it would fight the scroll for every vertical
    // drag. Instead it rides nestedScroll: the column consumes drags normally, and only the
    // leftover downward drag it couldn't use (content already pinned at the top) becomes the
    // dismiss offset, the same way a pull-to-refresh indicator works.
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val dismissThresholdPx = 240f
    val animatedOffsetY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = DismissSettleSpring,
        label = "playerDismissOffset",
    )
    val latestOnBack = rememberUpdatedState(onBack)
    val dismissNestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Mid-dismiss and the user reversed direction: absorb the upward motion here
                // so the sheet collapses back before the content itself starts scrolling.
                if (source != NestedScrollSource.Drag || dragOffsetY <= 0f || available.y >= 0f) {
                    return Offset.Zero
                }
                val consumedY = available.y.coerceAtLeast(-dragOffsetY)
                dragOffsetY = (dragOffsetY + consumedY).coerceAtLeast(0f)
                return Offset(0f, consumedY)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.Drag || available.y <= 0f) return Offset.Zero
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

    val song = playback.currentSong
    val seed = song?.id?.ifBlank { song.title } ?: "pulse"
    val hues = remember(seed) { gradientArtHues(seed) }

    // How far into the dismiss gesture we are, 0..1 -- drives the sheet's corner radius and
    // how much the background gives up its color as it shrinks away.
    val dismissProgress = (dragOffsetY / (dismissThresholdPx * 2f)).coerceIn(0f, 1f)
    val cornerRadius = 26.dp * dismissProgress

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { translationY = animatedOffsetY }
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(dismissNestedScrollConnection),
    ) {
        BreathingBackground(
            hues = hues,
            status = hapticStatus,
            ticks = viewModel.ticks,
            dimming = dismissProgress,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .width(38.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)),
            )

            Spacer(Modifier.weight(1f))

            Text(
                text = song?.title.orEmpty(),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = song?.artist.orEmpty(),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp),
            )

            Spacer(Modifier.height(18.dp))
            HapticStatusPill(status = hapticStatus, ticks = viewModel.ticks)

            Spacer(Modifier.weight(1.4f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            ) {
                SeekBar(
                    positionMs = playback.positionMs,
                    durationMs = playback.durationMs,
                    onSeek = viewModel::seekTo,
                )

                Spacer(Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TransportGlyph(
                        icon = Icons.Filled.SkipPrevious,
                        contentDescription = "Previous",
                        size = 34.dp,
                        onClick = viewModel::skipPrevious,
                    )
                    Spacer(Modifier.width(48.dp))
                    TransportGlyph(
                        icon = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (playback.isPlaying) "Pause" else "Play",
                        size = 52.dp,
                        onClick = viewModel::togglePlayPause,
                    )
                    Spacer(Modifier.width(48.dp))
                    TransportGlyph(
                        icon = Icons.Filled.SkipNext,
                        contentDescription = "Next",
                        size = 34.dp,
                        onClick = viewModel::skipNext,
                    )
                }

                Spacer(Modifier.height(28.dp))

                IntensityBar(
                    value = intensity,
                    onValueChange = viewModel::setIntensity,
                )

                Spacer(Modifier.height(18.dp))

                FeelOnlyToggle(
                    active = silentMode,
                    onToggle = { viewModel.setSilentMode(!silentMode) },
                )

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/**
 * The song's own two cover hues, full-bleed, breathing on every real haptic tick.
 *
 * This is the screen performing the concept rather than describing it: what the eye sees
 * and what the hand feels are the same event, because both come off the tick flow the
 * actuator is driven by. Amplitude and saturation escalate through the status states, so
 * the picture visibly firms up as the analysis converges.
 */
@Composable
private fun BreathingBackground(
    hues: Pair<Color, Color>,
    status: HapticStatus,
    ticks: kotlinx.coroutines.flow.SharedFlow<com.pulse.haptics.data.model.HapticEvent>,
    dimming: Float,
) {
    // Escalation targets per state -- see the status table in the design spec.
    val targetAmplitude = when (status) {
        HapticStatus.IDLE -> 0f
        HapticStatus.ANALYZING -> 0f
        HapticStatus.READY -> 0.045f
    }
    val targetSaturation = when (status) {
        HapticStatus.IDLE -> 0.40f
        HapticStatus.ANALYZING -> 0.75f
        HapticStatus.READY -> 1.05f
    }
    val amplitude by animateFloatAsState(
        targetValue = targetAmplitude,
        animationSpec = tween(1200),
        label = "breatheAmplitude",
    )
    val saturation by animateFloatAsState(
        targetValue = targetSaturation,
        animationSpec = tween(1200),
        label = "breatheSaturation",
    )

    // One scale impulse per actual vibration.
    var beat by remember { mutableStateOf(false) }
    val beatScale by animateFloatAsState(
        targetValue = if (beat) 1f + amplitude else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "breatheScale",
    )
    LaunchedEffect(ticks) {
        ticks.collect {
            beat = true
            delay(90)
            beat = false
        }
    }

    // While analyzing there are no ticks yet, so a slow ambient drift stands in -- explicitly
    // *not* beat-shaped, so it never implies a rhythm that isn't being felt.
    val ambient = rememberInfiniteTransition(label = "playerAmbient")
    val drift by ambient.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(8_000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "playerAmbientDrift",
    )
    val analyzing = status == HapticStatus.ANALYZING || status == HapticStatus.IDLE
    val driftOffset = if (analyzing) (drift - 0.5f) * 0.06f else 0f

    val background = MaterialTheme.colorScheme.background
    val (hueA, hueB) = hues
    val a = hueA.saturated(saturation).copy(alpha = 1f - dimming * 0.6f)
    val b = hueB.saturated(saturation).copy(alpha = 1f - dimming * 0.6f)

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { scaleX = beatScale; scaleY = beatScale },
    ) {
        // Oversized radial bloom: hue A as a light source high on the screen, hue B behind
        // it, resolving into the app background well before the bottom controls.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(a, b, background),
                center = Offset(size.width * (0.5f + driftOffset), size.height * (0.32f + driftOffset)),
                radius = size.maxDimension * 0.78f,
            ),
        )

        // Scrims: keep the status bar area and the whole control stack legible regardless of
        // which two hues this particular song landed on.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(background.copy(alpha = 0.5f), Color.Transparent),
                startY = 0f,
                endY = size.height * 0.22f,
            ),
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, background),
                startY = size.height * 0.40f,
                endY = size.height,
            ),
        )

        // Grain, matching the cover-art treatment so the Player reads as the same material.
        val grain = Color.Black.copy(alpha = 0.10f)
        var y = 0f
        while (y < size.height) {
            drawRect(color = grain, topLeft = Offset(0f, y), size = Size(size.width, 1f))
            y += 3f
        }
    }
}

/** Cheap saturation nudge around the color's own luminance — enough to read as "coming alive". */
private fun Color.saturated(factor: Float): Color {
    val gray = 0.299f * red + 0.587f * green + 0.114f * blue
    return Color(
        red = (gray + (red - gray) * factor).coerceIn(0f, 1f),
        green = (gray + (green - gray) * factor).coerceIn(0f, 1f),
        blue = (gray + (blue - gray) * factor).coerceIn(0f, 1f),
        alpha = alpha,
    )
}

/**
 * The signature component: a glass pill whose equalizer bars bounce on the real haptic
 * ticks, so the label's claim ("haptics on") is evidenced by the thing itself moving.
 */
@Composable
private fun HapticStatusPill(
    status: HapticStatus,
    ticks: kotlinx.coroutines.flow.SharedFlow<com.pulse.haptics.data.model.HapticEvent>,
) {
    if (status == HapticStatus.IDLE) return

    val text = when (status) {
        HapticStatus.IDLE -> ""
        HapticStatus.ANALYZING -> "Finding the beat…"
        HapticStatus.READY -> "Locked to the beat"
    }

    // The moment analysis lands is the payoff, so it gets a brief bloom before settling.
    var justLocked by remember { mutableStateOf(false) }
    LaunchedEffect(status) {
        if (status == HapticStatus.READY) {
            justLocked = true
            delay(2_500)
            justLocked = false
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val containerColor by animateColorAsState(
        targetValue = if (justLocked) {
            primary.copy(alpha = 0.30f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f)
        },
        animationSpec = tween(400),
        label = "statusPillFill",
    )
    val textColor = when (status) {
        HapticStatus.ANALYZING -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(containerColor)
            .padding(horizontal = 14.dp, vertical = 9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MiniEqualizer(status = status, ticks = ticks)
            Spacer(Modifier.width(9.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                maxLines = 1,
            )
        }
    }
}

/**
 * Three bars: an idle wave while analyzing (nothing is firing yet, so nothing should look
 * like it is), then a snap on every real tick once haptics are live.
 */
@Composable
private fun MiniEqualizer(
    status: HapticStatus,
    ticks: kotlinx.coroutines.flow.SharedFlow<com.pulse.haptics.data.model.HapticEvent>,
) {
    val live = status == HapticStatus.READY

    var beat by remember { mutableStateOf(false) }
    LaunchedEffect(ticks) {
        ticks.collect {
            beat = true
            delay(80)
            beat = false
        }
    }

    val infinite = rememberInfiniteTransition(label = "eqIdle")
    val wave by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1_400, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "eqIdleWave",
    )

    val barColor = if (live) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
    }

    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.height(12.dp),
    ) {
        repeat(3) { index ->
            val phase = (wave + index * 0.22f) % 1f
            val target = if (live) {
                if (beat) 1f else 0.30f
            } else {
                0.35f + 0.4f * phase
            }
            val fraction by animateFloatAsState(
                targetValue = target,
                animationSpec = if (live) {
                    spring(dampingRatio = 0.5f, stiffness = 900f)
                } else {
                    tween(160)
                },
                label = "eqBar$index",
            )
            Box(
                modifier = Modifier
                    .width(2.5f.dp)
                    .fillMaxHeight(fraction.coerceIn(0.15f, 1f))
                    .clip(RoundedCornerShape(percent = 50))
                    .background(barColor),
            )
        }
    }
}

/**
 * Thumbless seek bar: the track itself is the control, thickening under the finger.
 * Seeks commit on release rather than on every delta -- dragging used to fire a real seek
 * (and a rebuffer) for every pixel moved.
 */
@Composable
private fun SeekBar(positionMs: Long, durationMs: Long, onSeek: (Long) -> Unit) {
    val hasDuration = durationMs > 0
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var pressed by remember { mutableStateOf(false) }

    val committed = if (hasDuration) {
        (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    val fraction = dragFraction ?: committed

    val trackHeight by animateFloatAsState(
        targetValue = if (pressed) 10f else 7f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "seekTrackHeight",
    )

    val onSurface = MaterialTheme.colorScheme.onBackground
    var widthPx by remember { mutableFloatStateOf(1f) }

    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight.dp)
                .clip(RoundedCornerShape(percent = 50))
                .background(onSurface.copy(alpha = 0.22f))
                .then(
                    if (!hasDuration) {
                        Modifier
                    } else {
                        // A single gesture loop covering both tap-to-seek and drag, rather than
                        // two separate detectHorizontalDragGestures/detectTapGestures blocks --
                        // stacked detectors race for the same pointer stream and their
                        // down/up bookkeeping fights over who owns the gesture. That race is
                        // mostly invisible with a real finger's dense stream of small move
                        // events, but scrcpy's mouse-simulated touch sends coarser, less
                        // frequent moves and reliably tripped it, making drags feel like they
                        // kept getting cut short instead of tracking the cursor.
                        Modifier.pointerInput(durationMs) {
                            widthPx = size.width.toFloat()
                            awaitEachGesture {
                                val down = awaitFirstDown()
                                pressed = true
                                dragFraction = (down.position.x / widthPx).coerceIn(0f, 1f)
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id }
                                        ?: break
                                    if (!change.pressed) {
                                        change.consume()
                                        break
                                    }
                                    change.consume()
                                    dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                                }
                                pressed = false
                                dragFraction?.let { onSeek((it * durationMs).toLong()) }
                                dragFraction = null
                            }
                        }
                    },
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(onSurface.copy(alpha = 0.95f)),
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = formatTime((fraction * durationMs).toLong()),
                style = MaterialTheme.typography.labelMedium,
                color = onSurface.copy(alpha = 0.55f),
            )
            Text(
                text = if (hasDuration) "−${formatTime(durationMs - (fraction * durationMs).toLong())}" else "",
                style = MaterialTheme.typography.labelMedium,
                color = onSurface.copy(alpha = 0.55f),
            )
        }
    }
}

/**
 * Silent-mode toggle: audio muted, haptics untouched -- "listening" through the hand only.
 * Deliberately a labelled pill rather than a bare mute glyph, because muting the *music* in
 * a music player is surprising enough to need its name spelled out.
 */
@Composable
private fun FeelOnlyToggle(active: Boolean, onToggle: () -> Unit) {
    val container by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        },
        animationSpec = tween(250),
        label = "feelOnlyContainer",
    )
    val content by animateColorAsState(
        targetValue = if (active) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
        },
        animationSpec = tween(250),
        label = "feelOnlyContent",
    )

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .clip(RoundedCornerShape(percent = 50))
                .background(container)
                .clickable(onClick = onToggle)
                .padding(horizontal = 16.dp, vertical = 9.dp),
        ) {
            Icon(
                imageVector = if (active) {
                    Icons.AutoMirrored.Filled.VolumeOff
                } else {
                    Icons.AutoMirrored.Filled.VolumeUp
                },
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (active) "Feel only — sound is off" else "Feel only",
                style = MaterialTheme.typography.labelMedium,
                color = content,
                maxLines = 1,
            )
        }
    }
}

/** Thumbless intensity fader, cream-to-ember, previewing haptics live as it moves. */
@Composable
private fun IntensityBar(value: Float, onValueChange: (Float) -> Unit) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    val onSurface = MaterialTheme.colorScheme.onBackground
    val primary = MaterialTheme.colorScheme.primary

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(onSurface.copy(alpha = 0.4f)),
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(7.dp)
                    .clip(RoundedCornerShape(percent = 50))
                    .background(onSurface.copy(alpha = 0.22f))
                    // Unified press/drag/release loop: the old drag-only detector ignored a
                    // plain tap entirely (onDragStart only fires past touch slop) and let the
                    // Player's scroll/dismiss gestures steal a small drag. Consuming each
                    // event claims the pointer, and a bare press now sets the value too.
                    .pointerInput(Unit) {
                        widthPx = size.width.toFloat()
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            onValueChange((down.position.x / widthPx).coerceIn(0f, 1f))
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    break
                                }
                                change.consume()
                                onValueChange((change.position.x / widthPx).coerceIn(0f, 1f))
                            }
                        }
                    },
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(value.coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(percent = 50))
                        .background(
                            Brush.horizontalGradient(listOf(onSurface.copy(alpha = 0.9f), primary)),
                        ),
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(onSurface.copy(alpha = 0.75f)),
            )
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = "HAPTIC INTENSITY",
            style = MaterialTheme.typography.labelSmall,
            color = onSurface.copy(alpha = 0.45f),
        )
    }
}

/** Glyph-only transport control — no container, just the icon and a press bounce. */
@Composable
private fun TransportGlyph(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    size: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.85f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "transportScale",
    )
    val latestOnClick by rememberUpdatedState(onClick)

    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { latestOnClick() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .size(size)
                .graphicsLayer { scaleX = scale; scaleY = scale },
        )
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = (abs(ms) / 1000L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

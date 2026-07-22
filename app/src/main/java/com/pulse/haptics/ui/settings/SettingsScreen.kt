package com.pulse.haptics.ui.settings

import android.os.VibrationEffect
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pulse.haptics.audio.LibraryAnalysisRunner
import com.pulse.haptics.data.model.HapticStyle
import com.pulse.haptics.ui.components.horizontalTrackInput
import com.pulse.haptics.data.prefs.ThemeMode
import com.pulse.haptics.haptics.DeviceHapticProfile
import com.pulse.haptics.haptics.HapticTier
import com.pulse.haptics.ui.components.IslandContentBottomPadding
import com.pulse.haptics.ui.theme.DurationStandardMs
import com.pulse.haptics.ui.theme.RadiusFullPercent
import com.pulse.haptics.ui.theme.RadiusLg
import kotlin.math.abs
import kotlin.math.roundToInt

// ---- Layout constants (spec 8.7) --------------------------------------------

private val ScreenHorizontalPadding = 24.dp
private val ScreenTitleTopOffset = 26.dp
private val CardPadding = 18.dp
private val CardSpacing = 14.dp

private val FaderTrackHeight = 44.dp
private val FaderThumbWidth = 14.dp
private val FaderThumbHeight = 54.dp
private val FaderTickWidth = 2.dp
private val FaderTickPitch = 6.dp

private val TrimTrackHeight = 3.dp
private val TrimThumbSize = 20.dp

/** The real, persisted range of the vibration-timing trim (negative = fire the pulse earlier). */
private const val TrimMinMs = -200
private const val TrimMaxMs = 100

/** Snap window around zero, so "no trim" is reachable without pixel-hunting. */
private const val TrimDetentMs = 4

private val SegmentPillHeight = 48.dp

/**
 * "Controls" — the haptics instrument panel.
 *
 * No top app bar by design: the floating [com.pulse.haptics.ui.components.Island] owns navigation,
 * so [onBack] is kept only for callers that still want a programmatic way out of this screen.
 */
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    @Suppress("UNUSED_PARAMETER") onBack: () -> Unit,
) {
    val intensity by viewModel.intensity.collectAsState()
    val latencyOffsetMs by viewModel.latencyOffsetMs.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()
    val hapticStyle by viewModel.hapticStyle.collectAsState()
    val runnerState by viewModel.analysisRunnerState.collectAsState()
    val coverage by viewModel.analysisCoverage.collectAsState()
    val profile = viewModel.deviceHapticProfile

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = ScreenHorizontalPadding)
            .padding(top = ScreenTitleTopOffset, bottom = IslandContentBottomPadding),
        verticalArrangement = Arrangement.spacedBy(CardSpacing),
    ) {
        Text(
            text = "Controls",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(bottom = 10.dp),
        )

        HapticIntensityCard(
            intensity = intensity,
            profile = profile,
            onPreview = viewModel::previewIntensity,
            onCommit = viewModel::setIntensity,
        )

        HapticStyleCard(
            style = hapticStyle,
            profile = profile,
            onStyleChange = viewModel::setHapticStyle,
        )

        BeatTimingTrimCard(
            valueMs = latencyOffsetMs,
            profile = profile,
            onCommit = viewModel::setLatencyOffsetMs,
        )

        AppearanceCard(mode = themeMode, profile = profile, onModeChange = viewModel::setThemeMode)

        DeviceInfoCard(profile = profile)

        ExperimentalCard(
            runnerState = runnerState,
            coverage = coverage,
            onStart = viewModel::startFullAnalysis,
            onCancel = viewModel::cancelFullAnalysis,
        )
    }
}

// ---- Card chrome -------------------------------------------------------------

/**
 * The one card style on this screen: 20dp radius, `surfaceContainer` fill, 8%-alpha hairline.
 * Cards sit directly on `background` — nothing nests inside another card.
 */
@Composable
private fun ControlCard(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(RadiusLg)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), shape)
            .padding(CardPadding),
        content = content,
    )
}

/** Card title on the left, live mono readout (ember) on the right. */
@Composable
private fun CardHeader(title: String, readout: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = readout,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun CardCaption(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
        modifier = Modifier.padding(top = 3.dp),
    )
}

// ---- Haptic intensity --------------------------------------------------------

@Composable
private fun HapticIntensityCard(
    intensity: Float,
    profile: DeviceHapticProfile,
    onPreview: (Float) -> Unit,
    onCommit: (Float) -> Unit,
) {
    ControlCard {
        CardHeader(
            title = "Haptic intensity",
            readout = "${(intensity.coerceIn(0f, 1f) * 100).roundToInt()}%",
        )
        CardCaption("Pulses under your thumb while you drag")
        Spacer(modifier = Modifier.height(16.dp))
        TickFader(
            value = intensity,
            profile = profile,
            onPreview = onPreview,
            onCommit = onCommit,
        )
    }
}

/**
 * The fader: a wall of 2dp ticks whose filled portion burns ember, with a cream thumb bar riding
 * over it. Every tick the thumb crosses fires a real vibration at the value being set, so the
 * control is felt as well as seen.
 *
 * Built locally rather than reusing `ui/components/HapticIntensitySlider` — that shared component
 * is a stock Material `Slider` still used by the player screen, which this unit doesn't own.
 */
@Composable
private fun TickFader(
    value: Float,
    profile: DeviceHapticProfile,
    onPreview: (Float) -> Unit,
    onCommit: (Float) -> Unit,
) {
    val density = LocalDensity.current
    val tickColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val fillColor = MaterialTheme.colorScheme.primary
    val thumbColor = MaterialTheme.colorScheme.onBackground

    var dragValue by remember { mutableStateOf<Float?>(null) }
    var trackWidthPx by remember { mutableStateOf(0f) }
    var lastTickIndex by remember { mutableStateOf(-1) }

    val displayed = (dragValue ?: value).coerceIn(0f, 1f)
    val thumbWidthPx = with(density) { FaderThumbWidth.toPx() }
    val tickPitchPx = with(density) { FaderTickPitch.toPx() }

    // Fraction is measured against the thumb's travel, so the thumb's *centre* tracks the finger
    // and both ends stay reachable without the bar hanging off the track.
    fun fractionForX(x: Float): Float {
        val travel = trackWidthPx - thumbWidthPx
        if (travel <= 0f) return 0f
        return ((x - thumbWidthPx / 2f) / travel).coerceIn(0f, 1f)
    }

    fun onDragTo(x: Float) {
        val fraction = fractionForX(x)
        dragValue = fraction
        onPreview(fraction)
        if (tickPitchPx > 0f) {
            val tickIndex = (fraction * trackWidthPx / tickPitchPx).toInt()
            if (tickIndex != lastTickIndex) {
                lastTickIndex = tickIndex
                profile.previewPulse(fraction)
            }
        }
    }

    fun commit() {
        dragValue?.let { onCommit(it) }
        dragValue = null
        lastTickIndex = -1
    }

    val percent = (displayed * 100).roundToInt()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(FaderThumbHeight)
            .semantics { contentDescription = "Haptic intensity $percent percent" }
            // Shared track-gesture handler: tap-to-set + drag that fires a preview pulse per
            // tick crossed, while vertical drags fall through to the Settings screen's scroll
            // instead of being captured here (see horizontalTrackInput).
            .horizontalTrackInput(
                onValue = { x, _ -> onDragTo(x) },
                onCommit = { commit() },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(FaderTrackHeight)
                .align(Alignment.Center)
                .drawBehind {
                    trackWidthPx = size.width
                    val tickW = FaderTickWidth.toPx()
                    val pitch = FaderTickPitch.toPx()
                    if (pitch <= 0f) return@drawBehind
                    val thumbCentre = thumbWidthPx / 2f + displayed * (size.width - thumbWidthPx)
                    var x = 0f
                    while (x + tickW <= size.width) {
                        val centre = x + tickW / 2f
                        drawLine(
                            color = if (centre <= thumbCentre) fillColor else tickColor,
                            start = Offset(centre, 0f),
                            end = Offset(centre, size.height),
                            strokeWidth = tickW,
                            cap = StrokeCap.Round,
                        )
                        x += pitch
                    }
                },
        )

        val travelDp = with(density) { (trackWidthPx - thumbWidthPx).coerceAtLeast(0f).toDp() }
        Box(
            modifier = Modifier
                .offset(x = travelDp * displayed)
                .size(width = FaderThumbWidth, height = FaderThumbHeight)
                .clip(RoundedCornerShape(5.dp))
                .background(thumbColor),
        )
    }
}

// ---- Haptic style ------------------------------------------------------------

private val StyleOptions = listOf(
    HapticStyle.FULL_GROOVE to "Groove",
    HapticStyle.HEARTBEAT to "Heartbeat",
    HapticStyle.BASSLINE to "Bassline",
)

@Composable
private fun HapticStyleCard(
    style: HapticStyle,
    profile: DeviceHapticProfile,
    onStyleChange: (HapticStyle) -> Unit,
) {
    ControlCard {
        Text(
            text = "Haptic style",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        CardCaption(
            when (style) {
                HapticStyle.FULL_GROOVE -> "Everything the analyzer found — bass, treble, accents"
                HapticStyle.HEARTBEAT -> "A soft thump once a bar, like a pulse"
                HapticStyle.BASSLINE -> "Low end only — no treble ticks"
            },
        )
        Spacer(modifier = Modifier.height(16.dp))
        val selectedIndex = StyleOptions.indexOfFirst { it.first == style }.coerceAtLeast(0)
        SegmentPill(
            labels = StyleOptions.map { it.second },
            selectedIndex = selectedIndex,
            profile = profile,
            onSelect = { onStyleChange(StyleOptions[it].first) },
        )
    }
}

// ---- Beat timing trim --------------------------------------------------------

@Composable
private fun BeatTimingTrimCard(
    valueMs: Int,
    profile: DeviceHapticProfile,
    onCommit: (Int) -> Unit,
) {
    var dragMs by remember { mutableStateOf<Int?>(null) }
    val displayedMs = (dragMs ?: valueMs).coerceIn(TrimMinMs, TrimMaxMs)

    ControlCard {
        CardHeader(title = "Beat timing trim", readout = formatMs(displayedMs))
        CardCaption("Nudge if the buzz lands early or late")
        Spacer(modifier = Modifier.height(18.dp))
        CenteredZeroSlider(
            valueMs = displayedMs,
            profile = profile,
            onDrag = { dragMs = it },
            onCommit = {
                dragMs?.let(onCommit)
                dragMs = null
            },
        )
    }
}

/** "−18 MS" / "+40 MS" / "0 MS", with a real Unicode minus to match the mono readout style. */
private fun formatMs(ms: Int): String = when {
    ms > 0 -> "+$ms MS"
    ms < 0 -> "−${-ms} MS"
    else -> "0 MS"
}

/**
 * A slider whose fill grows *out of zero* rather than out of the left edge, because the value is a
 * signed offset. Zero sits at 2/3 of the track (the real range is asymmetric: -200..+100), gets a
 * notch mark, and snaps with a tick so "no trim" is easy to find again.
 */
@Composable
private fun CenteredZeroSlider(
    valueMs: Int,
    profile: DeviceHapticProfile,
    onDrag: (Int) -> Unit,
    onCommit: () -> Unit,
) {
    val density = LocalDensity.current
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val fillColor = MaterialTheme.colorScheme.primary
    val notchColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    val thumbColor = MaterialTheme.colorScheme.onBackground

    val span = (TrimMaxMs - TrimMinMs).toFloat()
    val zeroFraction = -TrimMinMs / span
    val fraction = (valueMs - TrimMinMs) / span

    var trackWidthPx by remember { mutableStateOf(0f) }
    var lastDetented by remember { mutableStateOf(false) }
    val thumbPx = with(density) { TrimThumbSize.toPx() }

    fun msForX(x: Float): Int {
        val travel = trackWidthPx - thumbPx
        if (travel <= 0f) return valueMs
        val f = ((x - thumbPx / 2f) / travel).coerceIn(0f, 1f)
        val raw = TrimMinMs + f * span
        return if (abs(raw) <= TrimDetentMs) 0 else raw.roundToInt()
    }

    fun onDragTo(x: Float) {
        val ms = msForX(x)
        if (ms == 0 && !lastDetented) {
            lastDetented = true
            profile.previewPulse(0.45f)
        } else if (ms != 0) {
            lastDetented = false
        }
        onDrag(ms)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(TrimThumbSize)
                .semantics { contentDescription = "Beat timing trim ${valueMs} milliseconds" }
                // Shared track-gesture handler -- tap-to-set + drag with the zero detent,
                // vertical drags left to the Settings scroll (see horizontalTrackInput).
                .horizontalTrackInput(
                    onValue = { x, _ -> onDragTo(x) },
                    onCommit = {
                        lastDetented = false
                        onCommit()
                    },
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            val widthDp: Dp = maxWidth
            trackWidthPx = with(density) { widthDp.toPx() }
            val travelDp = (widthDp - TrimThumbSize).coerceAtLeast(0.dp)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TrimThumbSize)
                    .drawBehind {
                        val trackH = TrimTrackHeight.toPx()
                        val midY = size.height / 2f
                        val left = thumbPx / 2f
                        val right = size.width - thumbPx / 2f
                        drawLine(
                            color = trackColor,
                            start = Offset(left, midY),
                            end = Offset(right, midY),
                            strokeWidth = trackH,
                            cap = StrokeCap.Round,
                        )
                        val zeroX = left + zeroFraction * (right - left)
                        val thumbX = left + fraction * (right - left)
                        drawLine(
                            color = fillColor,
                            start = Offset(zeroX, midY),
                            end = Offset(thumbX, midY),
                            strokeWidth = trackH,
                            cap = StrokeCap.Round,
                        )
                        val notchH = 14.dp.toPx()
                        drawLine(
                            color = notchColor,
                            start = Offset(zeroX, midY - notchH / 2f),
                            end = Offset(zeroX, midY + notchH / 2f),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    },
            )

            Box(
                modifier = Modifier
                    .offset(x = travelDp * fraction)
                    .size(TrimThumbSize)
                    .clip(RoundedCornerShape(percent = RadiusFullPercent))
                    .background(thumbColor),
            )

            Spacer(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = travelDp * zeroFraction)
                    .size(0.dp),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Labelled to the *actual* persisted range, not the mockup's illustrative ±50.
        Box(modifier = Modifier.fillMaxWidth()) {
            ScaleLabel("EARLY −200", Modifier.align(Alignment.CenterStart))
            ScaleLabel(
                text = "0",
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth(zeroFraction),
                alignEnd = true,
            )
            ScaleLabel("LATE +100", Modifier.align(Alignment.CenterEnd))
        }
    }
}

@Composable
private fun ScaleLabel(text: String, modifier: Modifier = Modifier, alignEnd: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
        textAlign = if (alignEnd) TextAlign.End else TextAlign.Start,
        modifier = modifier,
    )
}

// ---- Appearance --------------------------------------------------------------

private val AppearanceOptions = listOf(
    ThemeMode.DARK to "Dark",
    ThemeMode.LIGHT to "Light",
    ThemeMode.SYSTEM to "System",
)

@Composable
private fun AppearanceCard(
    mode: ThemeMode,
    profile: DeviceHapticProfile,
    onModeChange: (ThemeMode) -> Unit,
) {
    ControlCard {
        Text(
            text = "Appearance",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(16.dp))
        ThemeModeSegments(mode = mode, profile = profile, onModeChange = onModeChange)
    }
}

@Composable
private fun ThemeModeSegments(
    mode: ThemeMode,
    profile: DeviceHapticProfile,
    onModeChange: (ThemeMode) -> Unit,
) {
    val selectedIndex = AppearanceOptions.indexOfFirst { it.first == mode }.coerceAtLeast(0)
    SegmentPill(
        labels = AppearanceOptions.map { it.second },
        selectedIndex = selectedIndex,
        profile = profile,
        onSelect = { onModeChange(AppearanceOptions[it].first) },
    )
}

/** The one segmented control on this screen, shared by Appearance and Haptic style. */
@Composable
private fun SegmentPill(
    labels: List<String>,
    selectedIndex: Int,
    profile: DeviceHapticProfile,
    onSelect: (Int) -> Unit,
) {
    val pillShape = RoundedCornerShape(percent = RadiusFullPercent)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(SegmentPillHeight)
            .clip(pillShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)),
    ) {
        val segmentWidth = maxWidth / labels.size
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
            label = "segmentOffset",
        )

        // Tick as the sliding indicator crosses each segment, so a far-left-to-far-right jump
        // is felt travelling over the ones in between -- a light tick for each segment passed,
        // a stronger one as it lands on the destination. Driven off the real animated offset
        // (not the tap) so the ticks stay in step with what the eye sees sliding.
        var lastTickedIndex by remember { mutableStateOf(selectedIndex) }
        LaunchedEffect(selectedIndex) {
            snapshotFlow {
                val w = segmentWidth.value
                if (w > 0f) (indicatorOffset.value / w).roundToInt().coerceIn(0, labels.lastIndex)
                else selectedIndex
            }.collect { crossed ->
                if (crossed != lastTickedIndex) {
                    lastTickedIndex = crossed
                    profile.previewPulse(if (crossed == selectedIndex) 0.7f else 0.4f)
                }
            }
        }

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .height(SegmentPillHeight)
                .clip(pillShape)
                .background(MaterialTheme.colorScheme.onBackground),
        )

        Row(modifier = Modifier.fillMaxWidth()) {
            labels.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val textColor by animateColorAsState(
                    targetValue = if (selected) {
                        MaterialTheme.colorScheme.background
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    },
                    animationSpec = tween(DurationStandardMs),
                    label = "segmentText",
                )
                Box(
                    modifier = Modifier
                        .width(segmentWidth)
                        .height(SegmentPillHeight)
                        // .clickable, not a raw detectTapGestures: it cooperates with the
                        // enclosing vertical scroll's gesture arbitration, so a clean tap
                        // still fires instead of being swallowed by the scroll container the
                        // way the raw detector's up-event was.
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            // Haptics are driven off the indicator's travel above (a tick per
                            // segment crossed, landing on the destination), not fired here.
                            if (!selected) onSelect(index)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = textColor,
                    )
                }
            }
        }
    }
}

// ---- Experimental ------------------------------------------------------------

/**
 * The Experimental zone: one card at the bottom of the panel, visibly marked, for features
 * that trade politeness for power. First resident: a full-library analysis sweep that runs
 * right now, ignoring the pre-warm queue's battery/playback etiquette, so a fresh library
 * can be made felt-ready in one sitting.
 */
@Composable
private fun ExperimentalCard(
    runnerState: LibraryAnalysisRunner.State,
    coverage: Pair<Int, Int>,
    onStart: () -> Unit,
    onCancel: () -> Unit,
) {
    val (analyzedCount, totalCount) = coverage
    val running = runnerState is LibraryAnalysisRunner.State.Running ||
        runnerState is LibraryAnalysisRunner.State.Preparing

    ControlCard {
        CardHeader(title = "Experimental", readout = "BETA")
        CardCaption("Pre-compute the beat map for every song at full speed — may warm the phone")
        Spacer(modifier = Modifier.height(16.dp))

        // Coverage bar: how much of the library is felt-ready right now, whoever did the work.
        val fraction = if (totalCount > 0) analyzedCount.toFloat() / totalCount else 0f
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(percent = RadiusFullPercent))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .clip(RoundedCornerShape(percent = RadiusFullPercent))
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = when (runnerState) {
                LibraryAnalysisRunner.State.Preparing -> "Waiting for the library scan…"
                is LibraryAnalysisRunner.State.Running ->
                    "Analyzing “${runnerState.currentTitle}” — ${runnerState.done + 1} of ${runnerState.total}"
                is LibraryAnalysisRunner.State.Finished ->
                    if (runnerState.attempted == 0) {
                        "Everything is already analyzed"
                    } else {
                        "Done — ${runnerState.analyzed} of ${runnerState.attempted} songs analyzed"
                    }
                LibraryAnalysisRunner.State.Idle ->
                    "$analyzedCount of $totalCount songs felt-ready"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
        )

        Spacer(modifier = Modifier.height(14.dp))
        Surface(
            onClick = { if (running) onCancel() else onStart() },
            shape = RoundedCornerShape(percent = RadiusFullPercent),
            color = if (running) {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
            } else {
                MaterialTheme.colorScheme.onBackground
            },
            contentColor = if (running) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.background
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = if (running) "Stop" else "Analyze everything now",
                style = MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.padding(vertical = 14.dp),
            )
        }
    }
}

// ---- Device info -------------------------------------------------------------

@Composable
private fun DeviceInfoCard(profile: DeviceHapticProfile) {
    ControlCard {
        Text(
            text = "This device",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        CardCaption("What the actuator in your phone can actually do")
        Spacer(modifier = Modifier.height(14.dp))
        InfoRow(
            "Haptic tier",
            if (profile.hasVibrator) profile.tier.describe() else "No vibrator hardware",
        )
        InfoRow("Vibrator", if (profile.hasVibrator) "Yes" else "No")
        InfoRow("Amplitude control", if (profile.hasAmplitudeControl) "Yes" else "No")
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun HapticTier.describe(): String = when (this) {
    HapticTier.RICH_COMPOSITION -> "Rich composition (best)"
    HapticTier.AMPLITUDE_WAVEFORM -> "Amplitude waveform"
    HapticTier.BASIC -> "Basic"
}

// ---- Live preview pulse ------------------------------------------------------

/**
 * Fires one short pulse at [intensity] so the fader is felt while it's dragged. Uses the vibrator
 * already probed by [DeviceHapticProfile] rather than a new engine hook — this is a transient UI
 * preview, not part of the playback haptic timeline.
 */
private fun DeviceHapticProfile.previewPulse(intensity: Float) {
    if (!hasVibrator) return
    val strength = intensity.coerceIn(0f, 1f)
    if (strength <= 0.02f) return
    val effect = if (hasAmplitudeControl) {
        val amplitude = (strength * 255f).roundToInt().coerceIn(1, 255)
        VibrationEffect.createOneShot(12L, amplitude)
    } else {
        VibrationEffect.createOneShot(12L, VibrationEffect.DEFAULT_AMPLITUDE)
    }
    vibrator.vibrate(effect)
}

package com.pulse.haptics.ui.workout

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulse.haptics.ui.components.IslandContentBottomPadding
import com.pulse.haptics.ui.player.PlayerViewModel
import com.pulse.haptics.ui.theme.RadiusFullPercent
import com.pulse.haptics.ui.theme.RadiusLg
import com.pulse.haptics.ui.theme.RadiusMd
import com.pulse.haptics.ui.theme.gradientArt
import kotlin.math.roundToInt

private val ScreenPadding = 24.dp

private data class CadencePreset(val label: String, val spm: Int)

private val CadencePresets = listOf(
    CadencePreset("Walk", 130),
    CadencePreset("Jog", 160),
    CadencePreset("Run", 175),
    CadencePreset("Sprint", 190),
)

/**
 * Workout mode: dial in a step cadence and get the slice of the library whose analyzed
 * tempo -- straight, half-time, or double-time -- lands on it. Every haptic downbeat then
 * doubles as a pace metronome in the hand. Matching runs off the cached BPM column, so
 * this screen needs no analysis of its own; matches stream in as the pre-warm completes.
 */
@Composable
fun WorkoutScreen(
    viewModel: WorkoutViewModel,
    playerViewModel: PlayerViewModel,
    onOpenPlayer: () -> Unit,
) {
    val cadence by viewModel.cadence.collectAsState()
    val matches by viewModel.matches.collectAsState()
    val pendingCount by viewModel.pendingCount.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        Text(
            text = "Workout",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .padding(horizontal = ScreenPadding)
                .padding(top = 26.dp, bottom = 14.dp),
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = IslandContentBottomPadding),
        ) {
            item(key = "cadence") {
                CadenceCard(
                    cadence = cadence,
                    onPreview = viewModel::previewCadence,
                    onCommit = viewModel::setCadence,
                    modifier = Modifier
                        .padding(horizontal = ScreenPadding)
                        .padding(bottom = 18.dp),
                )
            }

            if (matches.isNotEmpty()) {
                item(key = "start") {
                    StartWorkoutButton(
                        matchCount = matches.size,
                        onClick = {
                            playerViewModel.playQueue(matches.map { it.song }, 0)
                            onOpenPlayer()
                        },
                        modifier = Modifier
                            .padding(horizontal = ScreenPadding)
                            .padding(bottom = 6.dp),
                    )
                }
                itemsIndexed(matches, key = { _, m -> m.song.id }) { index, match ->
                    MatchRow(
                        match = match,
                        onClick = {
                            playerViewModel.playQueue(matches.map { it.song }, index)
                            onOpenPlayer()
                        },
                    )
                }
            } else {
                item(key = "empty") {
                    Text(
                        text = if (pendingCount > 0) {
                            "No matches at this cadence yet — $pendingCount songs are still being analyzed."
                        } else {
                            "Nothing in your library lands on this cadence. Try nudging it a few steps."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ScreenPadding)
                            .padding(top = 28.dp),
                    )
                }
            }

            if (matches.isNotEmpty() && pendingCount > 0) {
                item(key = "pendingNote") {
                    Text(
                        text = "$pendingCount songs still analyzing — more matches may appear.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ScreenPadding)
                            .padding(top = 14.dp),
                    )
                }
            }
        }
    }
}

// ---- Cadence card -----------------------------------------------------------

@Composable
private fun CadenceCard(
    cadence: Int,
    onPreview: (Int) -> Unit,
    onCommit: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(RadiusLg)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), shape)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "$cadence",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "STEPS / MIN",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 7.dp),
            )
        }
        Text(
            text = "Songs matching this pace — half- and double-time count too",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
            modifier = Modifier.padding(top = 3.dp),
        )

        Spacer(Modifier.height(16.dp))
        CadenceBar(value = cadence, onPreview = onPreview, onCommit = onCommit)
        Spacer(Modifier.height(14.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CadencePresets.forEach { preset ->
                PresetChip(
                    label = preset.label,
                    selected = cadence == preset.spm,
                    onClick = { onCommit(preset.spm) },
                )
            }
        }
    }
}

/** Thumbless cadence track, same gesture treatment as the Player's seek bar. */
@Composable
private fun CadenceBar(value: Int, onPreview: (Int) -> Unit, onCommit: (Int) -> Unit) {
    val range = WorkoutViewModel.CadenceMax - WorkoutViewModel.CadenceMin
    var pressed by remember { mutableStateOf(false) }
    var widthPx by remember { mutableFloatStateOf(1f) }

    val trackHeight by animateFloatAsState(
        targetValue = if (pressed) 10f else 7f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 500f),
        label = "cadenceTrackHeight",
    )
    val fraction = (value - WorkoutViewModel.CadenceMin).toFloat() / range

    fun cadenceForX(x: Float): Int =
        (WorkoutViewModel.CadenceMin + (x / widthPx).coerceIn(0f, 1f) * range).roundToInt()

    val onSurface = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(trackHeight.dp)
            .clip(RoundedCornerShape(percent = RadiusFullPercent))
            .background(onSurface.copy(alpha = 0.15f))
            .pointerInput(Unit) {
                widthPx = size.width.toFloat()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    pressed = true
                    var latest = cadenceForX(down.position.x)
                    onPreview(latest)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        latest = cadenceForX(change.position.x)
                        onPreview(latest)
                    }
                    pressed = false
                    onCommit(latest)
                }
            },
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(fraction)
                .clip(RoundedCornerShape(percent = RadiusFullPercent))
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

@Composable
private fun PresetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val container by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onBackground
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        },
        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        label = "presetChipContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.background
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        },
        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        label = "presetChipContent",
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(percent = RadiusFullPercent),
        color = container,
        contentColor = content,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
        )
    }
}

// ---- Matches ----------------------------------------------------------------

@Composable
private fun StartWorkoutButton(matchCount: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(percent = RadiusFullPercent),
        color = MaterialTheme.colorScheme.onBackground,
        contentColor = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = "Start workout · $matchCount songs",
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(vertical = 16.dp),
        )
    }
}

@Composable
private fun MatchRow(match: WorkoutMatch, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = ScreenPadding, vertical = 9.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(RadiusMd))
                .gradientArt(match.song.id),
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = match.song.title.ifBlank { "Untitled" },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = match.song.artist.ifBlank { "Unknown artist" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${match.effectiveSpm.roundToInt()} SPM",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            val fold = when (match.factor) {
                2f -> "double-time"
                0.5f -> "half-time"
                else -> null
            }
            Text(
                text = fold?.let { "${match.songBpm.roundToInt()} BPM · $it" }
                    ?: "${match.songBpm.roundToInt()} BPM",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
            )
        }
    }
}

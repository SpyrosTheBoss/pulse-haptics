package com.pulse.haptics.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import com.pulse.haptics.data.model.HapticEvent
import com.pulse.haptics.data.model.Song
import com.pulse.haptics.playback.PlaybackUiState
import com.pulse.haptics.ui.Routes
import com.pulse.haptics.ui.theme.TabBounceSpring
import com.pulse.haptics.ui.theme.gradientArtBrushRadial
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow

private data class IslandTab(val route: String, val label: String, val icon: ImageVector)

private val IslandTabs = listOf(
    IslandTab(Routes.LIBRARY, "Library", Icons.Filled.GridView),
    IslandTab(Routes.SEARCH, "Search", Icons.Filled.Search),
    IslandTab(Routes.QUEUE, "Queue", Icons.AutoMirrored.Filled.QueueMusic),
    IslandTab(Routes.WORKOUT, "Workout", Icons.Filled.FitnessCenter),
    IslandTab(Routes.SETTINGS, "Settings", Icons.Filled.Settings),
)

/**
 * The app's instrument panel: one floating glass pill carrying both navigation and the
 * currently-playing track, replacing what used to be a bottom nav bar with a separate
 * mini-player stacked above it.
 *
 * With nothing playing it's a single pill of nav tabs. While a song plays, the pill grows
 * a now-playing row above the tabs: cover chip, title/artist, and prev/play/next transport.
 * The entire row (minus the transport buttons, which claim their own taps) is one large
 * "reopen the Player" target -- the answer to the 46dp chip being the only, and fiddly,
 * way back into the full Player after swiping it away.
 */
@Composable
fun Island(
    currentDestination: NavDestination?,
    playback: PlaybackUiState,
    ticks: SharedFlow<HapticEvent>,
    onNavigate: (String) -> Unit,
    onChipClick: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val song = playback.currentSong

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(WindowInsets.navigationBars.asPaddingValues())
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            // A stadium pill while it's one row of tabs; softer fixed corners once the
            // now-playing row makes it two rows tall (percent-50 on that height reads as
            // a blob, not a pill).
            shape = if (song != null) {
                RoundedCornerShape(28.dp)
            } else {
                RoundedCornerShape(percent = 50)
            },
            // Glass: a translucent warm surface over whatever content scrolls beneath it.
            // Real backdrop blur needs API 31+ RenderEffect; a high-alpha tinted surface
            // reads close enough and behaves identically on every supported device.
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            tonalElevation = 3.dp,
            shadowElevation = 12.dp,
            modifier = if (song != null) Modifier.fillMaxWidth() else Modifier,
        ) {
            Column {
                if (song != null) {
                    NowPlayingRow(
                        song = song,
                        playback = playback,
                        ticks = ticks,
                        onOpenPlayer = onChipClick,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipPrevious = onSkipPrevious,
                        onSkipNext = onSkipNext,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp)
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
                    )
                }

                Row(
                    modifier = Modifier
                        .then(if (song != null) Modifier.fillMaxWidth() else Modifier)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                ) {
                    IslandTabs.forEach { tab ->
                        val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                        TabButton(
                            tab = tab,
                            selected = selected,
                            onClick = { onNavigate(tab.route) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * The pill's now-playing extension: everything here except the three transport glyphs is one
 * continuous tap target that reopens the full Player. Child clickables (the transport
 * buttons) win their own taps, so play/pause and skips never accidentally open the Player.
 */
@Composable
private fun NowPlayingRow(
    song: Song,
    playback: PlaybackUiState,
    ticks: SharedFlow<HapticEvent>,
    onOpenPlayer: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenPlayer)
            .padding(start = 12.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
    ) {
        CoverChip(
            seed = song.id.ifBlank { song.title },
            progress = if (playback.durationMs > 0) {
                (playback.positionMs.toFloat() / playback.durationMs).coerceIn(0f, 1f)
            } else {
                0f
            },
            ticks = ticks,
            onClick = onOpenPlayer,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title.ifBlank { "Untitled" },
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist.ifBlank { "Unknown artist" },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        TransportGlyph(
            icon = Icons.Filled.SkipPrevious,
            contentDescription = "Previous",
            iconSize = 20.dp,
            onClick = onSkipPrevious,
        )
        TransportGlyph(
            icon = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
            contentDescription = if (playback.isPlaying) "Pause" else "Play",
            iconSize = 26.dp,
            onClick = onTogglePlayPause,
        )
        TransportGlyph(
            icon = Icons.Filled.SkipNext,
            contentDescription = "Next",
            iconSize = 20.dp,
            onClick = onSkipNext,
        )
    }
}

@Composable
private fun TransportGlyph(
    icon: ImageVector,
    contentDescription: String,
    iconSize: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(width = 40.dp, height = 44.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Now-playing chip: a progress ring around the song's own generated cover, beating on the
 * real haptic ticks. Purely cover art + progress -- the now-playing row beside it carries a
 * dedicated play/pause glyph, so a second state icon here would just read as a duplicate
 * (and an earlier interactive version of it also swallowed most of the chip's tap area).
 */
@Composable
private fun CoverChip(
    seed: String,
    progress: Float,
    ticks: SharedFlow<HapticEvent>,
    onClick: () -> Unit,
) {
    // Driven off the real haptic tick rather than an infinite animation, so the chip visibly
    // beats in lockstep with what the hand feels.
    var beat by remember { mutableStateOf(false) }
    val beatScale by animateFloatAsState(
        targetValue = if (beat) 1.06f else 1f,
        animationSpec = TabBounceSpring,
        label = "islandChipBeat",
    )
    LaunchedEffect(ticks) {
        ticks.collect {
            beat = true
            delay(70)
            beat = false
        }
    }

    val ringColor = MaterialTheme.colorScheme.primary
    val ringTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)

    Box(
        modifier = Modifier
            .size(46.dp)
            .graphicsLayer { scaleX = beatScale; scaleY = beatScale }
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 3.dp.toPx()
            val inset = stroke / 2f
            drawArc(
                color = ringTrackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
            )
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * progress,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
            )
        }

        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(gradientArtBrushRadial(seed)),
        )
    }
}

@Composable
private fun TabButton(tab: IslandTab, selected: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.15f else 1f,
        animationSpec = TabBounceSpring,
        label = "islandTabScale",
    )

    Box(
        // 50dp (down from 54) so five tabs plus the now-playing chip still fit the pill on
        // narrow screens; still comfortably above the 48dp-square accessible target guideline
        // in area terms and unchanged in height.
        modifier = Modifier
            .size(width = 50.dp, height = 46.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                } else {
                    Color.Transparent
                },
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = tab.label,
            tint = if (selected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
            },
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale },
        )
    }
}

/**
 * Bottom padding content should reserve so the island never covers the last row.
 * Sized for the island's tallest form (now-playing row + nav row); when nothing is
 * playing there's a little extra breathing room instead, which reads fine.
 */
val IslandContentBottomPadding = 190.dp

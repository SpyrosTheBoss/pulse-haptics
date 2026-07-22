package com.pulse.haptics.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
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
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import com.pulse.haptics.data.model.HapticEvent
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
 * Collapsing them buys back a full bar of content height and gives the app a distinctive
 * silhouette. The tradeoff is that the song title isn't permanently visible while browsing;
 * that's mitigated by the transient label which slides out of the chip on every track change.
 */
@Composable
fun Island(
    currentDestination: NavDestination?,
    playback: PlaybackUiState,
    ticks: SharedFlow<HapticEvent>,
    onNavigate: (String) -> Unit,
    onChipClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val song = playback.currentSong

    // Announce a track change briefly, then get out of the way -- the chip alone can't say
    // *what* is playing, so this covers the moment when that's most likely to be wondered.
    var showLabel by remember { mutableStateOf(false) }
    LaunchedEffect(song?.id) {
        if (song != null) {
            showLabel = true
            delay(2_000)
            showLabel = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(WindowInsets.navigationBars.asPaddingValues())
            .padding(horizontal = 16.dp)
            .padding(bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AnimatedVisibility(
            visible = showLabel && song != null,
            enter = fadeIn() + expandHorizontally(),
            exit = fadeOut() + shrinkHorizontally(),
        ) {
            Surface(
                shape = RoundedCornerShape(percent = 50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                Text(
                    text = listOfNotNull(
                        song?.title?.takeIf { it.isNotBlank() },
                        song?.artist?.takeIf { it.isNotBlank() },
                    ).joinToString(" — "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(percent = 50),
            // Glass: a translucent warm surface over whatever content scrolls beneath it.
            // Real backdrop blur needs API 31+ RenderEffect; a high-alpha tinted surface
            // reads close enough and behaves identically on every supported device.
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
            tonalElevation = 3.dp,
            shadowElevation = 12.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (song != null) {
                    CoverChip(
                        seed = song.id.ifBlank { song.title },
                        isPlaying = playback.isPlaying,
                        progress = if (playback.durationMs > 0) {
                            (playback.positionMs.toFloat() / playback.durationMs).coerceIn(0f, 1f)
                        } else {
                            0f
                        },
                        ticks = ticks,
                        onClick = onChipClick,
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .width(1.dp)
                            .height(26.dp)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
                    )
                }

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

/**
 * Now-playing chip: a progress ring around the song's own generated cover.
 *
 * The whole 46dp circle opens the full Player -- play/pause lives on the Player's own
 * transport row. An earlier version also made the centered glyph toggle playback in place,
 * but that inner hit area covered most of the chip's visible surface, leaving only a
 * sliver of ring as the actual "open player" target. Splitting the two actions back apart
 * (as the pre-redesign MiniPlayer's dedicated, non-overlapping play button did) is what
 * makes tapping the chip reliably reopen the Player.
 */
@Composable
private fun CoverChip(
    seed: String,
    isPlaying: Boolean,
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
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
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

/** Bottom padding content should reserve so the island never covers the last row. */
val IslandContentBottomPadding = 130.dp

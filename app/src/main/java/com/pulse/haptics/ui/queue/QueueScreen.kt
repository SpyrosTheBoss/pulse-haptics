package com.pulse.haptics.ui.queue

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.pulse.haptics.data.model.HapticEvent
import com.pulse.haptics.data.model.Song
import com.pulse.haptics.ui.components.IslandContentBottomPadding
import com.pulse.haptics.ui.theme.RadiusFullPercent
import com.pulse.haptics.ui.theme.RadiusSm
import com.pulse.haptics.ui.theme.ReorderSpring
import com.pulse.haptics.ui.theme.gradientArtBrush
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlin.math.roundToInt

/**
 * "Up Next" — Analog Heat.
 *
 * One scrolling column under the floating island: screen title, the pinned now-playing card
 * (ember-tinted glass, never draggable), a mono "QUEUED · n" eyebrow, then the reorderable
 * rows. Content scrolls *under* the island, hence the [IslandContentBottomPadding] tail.
 */
private val QueueRowHeight = 68.dp
private val ScreenPadding = 24.dp

/**
 * `ReorderSpring` in the theme is typed for floats; LazyColumn's placement animation needs
 * the same curve over `IntOffset`. Same numbers, so rows displace on exactly the spec's
 * spring(400, 0.9).
 */
private val ReorderPlacementSpring: FiniteAnimationSpec<IntOffset> = spring(
    dampingRatio = 0.9f,
    stiffness = 400f,
    visibilityThreshold = IntOffset.VisibilityThreshold,
)

@Composable
fun QueueScreen(viewModel: QueueViewModel, onBack: () -> Unit) {
    val queue by viewModel.queue.collectAsState()
    val playback by viewModel.playbackState.collectAsState()

    // Local, freely-reorderable copy of the queue used to drive live drag feedback. Re-synced
    // from the ViewModel's flow whenever it changes (e.g. a track finishes and the queue
    // advances) as long as the user isn't mid-drag.
    var items by remember { mutableStateOf(queue) }
    var draggingIndex by remember { mutableStateOf(-1) }
    LaunchedEffect(queue) {
        if (draggingIndex == -1) {
            items = queue
        }
    }

    var dragOffsetY by remember { mutableStateOf(0f) }
    val rowHeightPx = with(LocalDensity.current) { QueueRowHeight.toPx() }

    val currentId = playback.currentSong?.id
    // The now-playing track is pinned out of the draggable region and rendered as its own
    // card. Rows after it keep their real index in `items` (which the drag math operates on)
    // via `firstDraggableIndex`.
    val nowPlayingIndex = items.indexOfFirst { it.id == currentId }
    val nowPlaying = items.getOrNull(nowPlayingIndex)
    val firstDraggableIndex = if (nowPlayingIndex >= 0) nowPlayingIndex + 1 else 0
    val queued = items.drop(firstDraggableIndex)

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    if (items.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(top = topInset, bottom = IslandContentBottomPadding),
        ) {
            ScreenTitle()
            EmptyQueueState(onBrowseLibrary = onBack)
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(top = topInset, bottom = IslandContentBottomPadding),
    ) {
        item(key = "title") { ScreenTitle() }

        if (nowPlaying != null) {
            item(key = "now-playing") {
                NowPlayingCard(song = nowPlaying, isPlaying = playback.isPlaying, ticks = viewModel.ticks)
            }
        }

        if (queued.isNotEmpty()) {
            item(key = "eyebrow") {
                Text(
                    text = "QUEUED · ${queued.size}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    modifier = Modifier.padding(
                        start = ScreenPadding,
                        end = ScreenPadding,
                        top = 24.dp,
                        bottom = 12.dp,
                    ),
                )
            }
        }

        itemsIndexed(queued, key = { _, song -> song.id }) { queuedIndex, song ->
            val index = firstDraggableIndex + queuedIndex
            val isDragging = index == draggingIndex
            val scale by animateFloatAsState(
                targetValue = if (isDragging) 1.03f else 1f,
                animationSpec = ReorderSpring,
                label = "queueRowScale",
            )
            QueueRow(
                song = song,
                showDivider = queuedIndex < queued.lastIndex,
                modifier = Modifier
                    .fillMaxWidth()
                    .zIndex(if (isDragging) 1f else 0f)
                    .graphicsLayer {
                        translationY = if (isDragging) dragOffsetY else 0f
                        scaleX = scale
                        scaleY = scale
                        shadowElevation = if (isDragging) 12.dp.toPx() else 0f
                        shape = RoundedCornerShape(RadiusSm)
                    }
                    .then(
                        if (!isDragging) {
                            // Non-dragged rows displace around the dragged one with the
                            // shared reorder spring (spec §6: spring(400, 0.9)).
                            Modifier.animateItem(placementSpec = ReorderPlacementSpring)
                        } else {
                            Modifier
                        },
                    ),
                onDragStart = {
                    draggingIndex = index
                    dragOffsetY = 0f
                },
                onDrag = { deltaY ->
                    // Clamp the running offset to the pixel span between the dragged row's
                    // current index and the top/bottom of the *draggable* region. Without
                    // this, dragging past an edge (or a single-item queue, where there's
                    // nowhere to move to) lets dragOffsetY grow without bound since the
                    // reorder branch below never fires to reset it -- the row would keep
                    // sliding under the finger far past the list bounds instead of stopping
                    // at the edge. The lower bound is `firstDraggableIndex` rather than 0 so
                    // a row can never be dragged above the pinned now-playing track.
                    val maxOffsetAbove = -(draggingIndex - firstDraggableIndex) * rowHeightPx
                    val maxOffsetBelow = (items.lastIndex - draggingIndex) * rowHeightPx
                    dragOffsetY = (dragOffsetY + deltaY).coerceIn(maxOffsetAbove, maxOffsetBelow)
                    // roundToInt (rather than a fixed +/-1 step) means a single fast-drag
                    // callback that spans several row heights jumps the item straight to its
                    // new index in one go instead of lagging behind the finger.
                    val moveBy = (dragOffsetY / rowHeightPx).roundToInt()
                    if (moveBy != 0 && draggingIndex != -1) {
                        val targetIndex = (draggingIndex + moveBy)
                            .coerceIn(firstDraggableIndex, items.lastIndex)
                        if (targetIndex != draggingIndex) {
                            items = items.toMutableList().apply {
                                add(targetIndex, removeAt(draggingIndex))
                            }
                            dragOffsetY -= moveBy * rowHeightPx
                            draggingIndex = targetIndex
                        }
                    }
                },
                onDragEnd = {
                    draggingIndex = -1
                    dragOffsetY = 0f
                    viewModel.onReorder(items)
                },
            )
        }
    }
}

@Composable
private fun ScreenTitle() {
    Text(
        text = "Up Next",
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(
            start = ScreenPadding,
            end = ScreenPadding,
            top = 26.dp,
            bottom = 20.dp,
        ),
    )
}

/**
 * The pinned current track. Ember-tinted glass rather than an opaque card: `primary` at 10%
 * over the background with a 35% hairline, so it reads as "live" without stacking a second
 * solid surface onto the screen.
 */
@Composable
private fun NowPlayingCard(song: Song, isPlaying: Boolean, ticks: SharedFlow<HapticEvent>) {
    val primary = MaterialTheme.colorScheme.primary
    val cardShape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding)
            .clip(cardShape)
            .background(primary.copy(alpha = 0.10f))
            .border(1.dp, primary.copy(alpha = 0.35f), cardShape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(song = song, size = 50.dp)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
        ) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        LiveEqualizer(isPlaying = isPlaying, ticks = ticks)
    }
}

/**
 * Three ember bars on the now-playing card, driven by the real haptic tick flow (mirrored off
 * [QueueViewModel.ticks]) rather than a decorative timer -- per spec §9, visual pulses must
 * mirror actual haptic events. Each tick snaps every bar to full height together; between
 * ticks they settle back down, same shape as `MiniEqualizer` on the Player screen.
 */
@Composable
private fun LiveEqualizer(isPlaying: Boolean, ticks: SharedFlow<HapticEvent>) {
    var beat by remember { mutableStateOf(false) }
    LaunchedEffect(ticks) {
        ticks.collect {
            beat = true
            delay(80)
            beat = false
        }
    }

    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.height(16.dp),
    ) {
        repeat(3) { index ->
            val target = if (isPlaying) {
                if (beat) 1f else 0.30f
            } else {
                0.22f
            }
            val fraction by animateFloatAsState(
                targetValue = target,
                animationSpec = if (isPlaying) {
                    spring(dampingRatio = 0.5f, stiffness = 900f)
                } else {
                    tween(200)
                },
                label = "queueEqBar$index",
            )
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(fraction.coerceIn(0.15f, 1f))
                    .clip(RoundedCornerShape(percent = RadiusFullPercent))
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}

@Composable
private fun QueueRow(
    song: Song,
    showDivider: Boolean,
    modifier: Modifier = Modifier,
    onDragStart: () -> Unit,
    onDrag: (Float) -> Unit,
    onDragEnd: () -> Unit,
) {
    // The divider is drawn *inside* the row's fixed height rather than as a sibling, so every
    // queued item measures exactly QueueRowHeight -- the drag math converts pixels to indices
    // by dividing by that constant, so extra per-item height would drift the mapping.
    Box(modifier = modifier.height(QueueRowHeight)) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = ScreenPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverArt(song = song, size = 44.dp)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Icon(
                imageVector = Icons.Filled.DragHandle,
                contentDescription = "Drag to reorder",
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                modifier = Modifier
                    .size(24.dp)
                    .pointerInput(song.id) {
                        detectDragGestures(
                            onDragStart = { onDragStart() },
                            onDragEnd = { onDragEnd() },
                            onDragCancel = { onDragEnd() },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                onDrag(dragAmount.y)
                            },
                        )
                    },
            )
        }

        if (showDivider) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = ScreenPadding)
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)),
            )
        }
    }
}

@Composable
private fun CoverArt(song: Song, size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(RadiusSm))
            .background(gradientArtBrush(song.id)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.35f),
            modifier = Modifier.size(size * 0.36f),
        )
    }
}

@Composable
private fun EmptyQueueState(onBrowseLibrary: () -> Unit) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = ScreenPadding),
        ) {
            Text(
                text = "Nothing queued",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "The beat goes where you point it.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
            )
            Spacer(modifier = Modifier.height(12.dp))
            TextButton(onClick = onBrowseLibrary) {
                Text(
                    text = "Browse Library",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

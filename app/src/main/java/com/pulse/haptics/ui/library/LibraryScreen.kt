package com.pulse.haptics.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulse.haptics.data.model.Song
import com.pulse.haptics.ui.components.IslandContentBottomPadding
import com.pulse.haptics.ui.player.PlayerViewModel
import com.pulse.haptics.ui.theme.ListEntranceSpring
import com.pulse.haptics.ui.theme.ListStaggerMs
import com.pulse.haptics.ui.theme.RadiusFullPercent
import com.pulse.haptics.ui.theme.RadiusMd
import com.pulse.haptics.ui.theme.gradientArt
import kotlinx.coroutines.delay

/** Horizontal inset for every screen in the Analog Heat system. */
private val ScreenPadding = 24.dp

/** Gutter between grid cells (both axes). */
private val GridGutter = 16.dp

/** Which of the three mutually-exclusive empty states the library is currently in. */
private enum class LibraryEmptyState { NO_FOLDER, SCANNING, FOLDER_EMPTY }

/**
 * The library home: a title, a sort chip row and a two-column grid of procedurally
 * generated covers, with no app bar — the header is just content, and the grid scrolls
 * under the floating island.
 */
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    onOpenPlayer: () -> Unit,
    onOpenSearch: () -> Unit = {},
) {
    val ui by viewModel.ui.collectAsState()
    val analyzedIds by viewModel.analyzedSongIds.collectAsState()

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> uri?.let(viewModel::onFolderPicked) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding(),
    ) {
        LibraryHeader(onOpenSearch = onOpenSearch)

        if (ui.songs.isEmpty()) {
            val state = when {
                ui.isScanning -> LibraryEmptyState.SCANNING
                ui.hasFolder -> LibraryEmptyState.FOLDER_EMPTY
                else -> LibraryEmptyState.NO_FOLDER
            }
            Crossfade(
                targetState = state,
                animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
                label = "libraryEmptyState",
                modifier = Modifier.fillMaxSize(),
            ) { target ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = ScreenPadding)
                        .padding(bottom = IslandContentBottomPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    when (target) {
                        LibraryEmptyState.NO_FOLDER ->
                            NoFolderEmptyState(onPickFolder = { folderPicker.launch(null) })
                        LibraryEmptyState.SCANNING -> ScanningEmptyState()
                        LibraryEmptyState.FOLDER_EMPTY ->
                            FolderEmptyState(onPickFolder = { folderPicker.launch(null) })
                    }
                }
            }
        } else {
            SortChipRow(
                selected = ui.sortMode,
                onSelected = viewModel::onSortModeSelected,
            )
            val displayedSongs = ui.displayedSongs
            Box(modifier = Modifier.fillMaxSize()) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    // Content scrolls under the floating island, so the last row needs
                    // clearance beyond the normal grid inset.
                    contentPadding = PaddingValues(
                        start = ScreenPadding,
                        end = ScreenPadding,
                        top = GridGutter,
                        bottom = IslandContentBottomPadding,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(GridGutter),
                    verticalArrangement = Arrangement.spacedBy(GridGutter),
                ) {
                    itemsIndexed(displayedSongs, key = { _, song -> song.id }) { index, song ->
                        SongCard(
                            song = song,
                            index = index,
                            analyzed = song.id in analyzedIds,
                            onClick = {
                                playerViewModel.playQueue(displayedSongs, index)
                                onOpenPlayer()
                            },
                        )
                    }
                }
                // The grid runs under the island; a soft scrim keeps covers from colliding
                // with the glass pill without introducing a second opaque surface.
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(IslandContentBottomPadding)
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Transparent,
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.9f),
                                ),
                            ),
                        ),
                )
            }
        }
    }
}

@Composable
private fun LibraryHeader(onOpenSearch: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding)
            .padding(top = 26.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Library",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
        Surface(
            onClick = onOpenSearch,
            shape = RoundedCornerShape(percent = RadiusFullPercent),
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = "Search",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun SortChipRow(
    selected: LibrarySortMode,
    onSelected: (LibrarySortMode) -> Unit,
) {
    val chips = remember {
        listOf(
            LibrarySortMode.ALL to "All",
            LibrarySortMode.RECENTLY_ADDED to "Recent",
            LibrarySortMode.A_Z to "A–Z",
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ScreenPadding)
            .padding(top = 12.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        chips.forEach { (mode, label) ->
            SortChip(
                label = label,
                selected = selected == mode,
                onClick = { onSelected(mode) },
            )
        }
    }
}

@Composable
private fun SortChip(label: String, selected: Boolean, onClick: () -> Unit) {
    // Colour, not layout, carries the selection here: cream fill for the active sort,
    // a barely-there tint for the rest, so the row reads as one continuous control.
    val container by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onBackground
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        },
        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        label = "sortChipContainer",
    )
    val content by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.background
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
        },
        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        label = "sortChipContent",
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
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
        )
    }
}

// ---- Empty states -----------------------------------------------------------

@Composable
private fun NoFolderEmptyState(onPickFolder: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        DashedRing()
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "Nothing to feel yet",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Pick the folder where your music lives and Pulse will find the beat in every track.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        // Cream, not ember: the primary colour is reserved for haptic/live UI, so the
        // biggest button on the screen deliberately isn't primary-filled.
        Surface(
            onClick = onPickFolder,
            shape = RoundedCornerShape(percent = RadiusFullPercent),
            color = MaterialTheme.colorScheme.onBackground,
            contentColor = MaterialTheme.colorScheme.background,
        ) {
            Text(
                text = "Choose folder",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(horizontal = 28.dp, vertical = 16.dp),
            )
        }
    }
}

@Composable
private fun DashedRing() {
    val dash = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
    val fill = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
    Box(
        modifier = Modifier
            .size(64.dp)
            .drawBehind {
                val radius = size.minDimension / 2f
                drawCircle(color = fill, radius = radius)
                drawCircle(
                    color = dash,
                    radius = radius - 1.dp.toPx(),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(
                            floatArrayOf(6.dp.toPx(), 5.dp.toPx()),
                            0f,
                        ),
                    ),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun ScanningEmptyState() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        EqualizerBars()
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "Listening through your library…",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        // The mockup shows a live "N SONGS FOUND" counter, but LibraryUiState exposes no
        // incremental scan progress (songs land in one batch when the scan completes), so
        // the counter is omitted rather than faked. Add it here if the scanner ever emits one.
    }
}

/** Four ember bars bouncing out of phase — the visual stand-in for "we're listening". */
@Composable
private fun EqualizerBars() {
    val transition = rememberInfiniteTransition(label = "scanEqualizer")
    val barColor = MaterialTheme.colorScheme.primary
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(26.dp),
    ) {
        repeat(4) { index ->
            val fraction by transition.animateFloat(
                initialValue = 0.3f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 800, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                    initialStartOffset = StartOffset(index * 130),
                ),
                label = "scanBar$index",
            )
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .height(26.dp * fraction)
                    .clip(RoundedCornerShape(percent = RadiusFullPercent))
                    .background(barColor),
            )
        }
    }
}

@Composable
private fun FolderEmptyState(onPickFolder: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = "◌",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "This folder is silent",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "No audio files in the folder you picked.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(12.dp))
        TextButton(onClick = onPickFolder) {
            Text(
                text = "Pick a different folder",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

// ---- Grid ------------------------------------------------------------------

@Composable
private fun SongCard(song: Song, index: Int, analyzed: Boolean, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    // Entrance: fade + 12dp slide-up, staggered per item. The stagger is capped because
    // items further down only compose once scrolled into view, where a long delay would
    // read as a stall rather than a cascade.
    val entrance = remember(song.id) { Animatable(0f) }
    LaunchedEffect(song.id) {
        delay((minOf(index, 8) * ListStaggerMs).toLong())
        entrance.animateTo(1f, animationSpec = ListEntranceSpring)
    }

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = ListEntranceSpring,
        label = "songCardScale",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = entrance.value
                translationY = (1f - entrance.value) * 12.dp.toPx()
                scaleX = pressScale
                scaleY = pressScale
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(RadiusMd))
                .gradientArt(song.id),
        ) {
            AnalysisPendingDot(
                analyzed = analyzed,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = song.title.ifBlank { "Untitled" },
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song.artist.ifBlank { "Unknown artist" },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * A small ember dot that breathes on covers whose haptic timeline is still being pre-warmed
 * in the background, then fades away once the cached analysis lands. Turns the invisible
 * background work into a quiet promise: no dot means this song's haptics start instantly.
 */
@Composable
private fun AnalysisPendingDot(analyzed: Boolean, modifier: Modifier = Modifier) {
    val visibility by animateFloatAsState(
        targetValue = if (analyzed) 0f else 1f,
        animationSpec = tween(durationMillis = 600),
        label = "analysisDotVisibility",
    )
    if (visibility <= 0.01f) return

    val breathe = rememberInfiniteTransition(label = "analysisDotBreathe")
    val glow by breathe.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "analysisDotGlow",
    )

    val ember = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .size(8.dp)
            .graphicsLayer { alpha = visibility }
            .drawBehind {
                // Halo first, core on top -- reads as a warming coal, not a status LED.
                drawCircle(color = ember.copy(alpha = 0.35f * glow), radius = size.minDimension)
                drawCircle(color = ember.copy(alpha = 0.55f + 0.45f * glow))
            },
    )
}

package com.pulse.haptics.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulse.haptics.R
import com.pulse.haptics.data.model.Song
import com.pulse.haptics.ui.components.MiniPlayer
import com.pulse.haptics.ui.player.PlayerViewModel
import kotlin.math.absoluteValue

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    playerViewModel: PlayerViewModel,
    onOpenPlayer: () -> Unit,
) {
    val ui by viewModel.ui.collectAsState()
    val playback by playerViewModel.playbackState.collectAsState()

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> uri?.let(viewModel::onFolderPicked) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.library_title)) },
                actions = {
                    IconButton(
                        onClick = { /* TODO(coordinator): navigate to Search screen once merged */ },
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = "Search")
                    }
                },
            )
        },
        bottomBar = {
            if (playback.currentSong != null) {
                MiniPlayer(
                    state = playback,
                    onTogglePlayPause = playerViewModel::togglePlayPause,
                    onClick = onOpenPlayer,
                )
            }
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (ui.songs.isEmpty()) {
                EmptyState(
                    isScanning = ui.isScanning,
                    onPickFolder = { folderPicker.launch(null) },
                )
            } else {
                SortChipRow(
                    selected = ui.sortMode,
                    onSelected = viewModel::onSortModeSelected,
                )
                val displayedSongs = ui.displayedSongs
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(displayedSongs, key = { it.id }) { song ->
                        SongCard(
                            song = song,
                            onClick = {
                                val index = displayedSongs.indexOf(song)
                                playerViewModel.playQueue(displayedSongs, index)
                                onOpenPlayer()
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortChipRow(
    selected: LibrarySortMode,
    onSelected: (LibrarySortMode) -> Unit,
) {
    val chips = remember {
        listOf(
            LibrarySortMode.ALL to "All",
            LibrarySortMode.RECENTLY_ADDED to "Recently Added",
            LibrarySortMode.A_Z to "A-Z",
        )
    }
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(chips, key = { it.first }) { (mode, label) ->
            FilterChip(
                selected = selected == mode,
                onClick = { onSelected(mode) },
                label = { Text(label) },
            )
        }
    }
}

@Composable
private fun EmptyState(isScanning: Boolean, onPickFolder: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (isScanning) {
                CircularProgressIndicator()
                Text(stringResource(R.string.haptics_analyzing))
            } else {
                Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.padding(bottom = 8.dp))
                Text(
                    text = stringResource(R.string.no_songs),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Button(onClick = onPickFolder) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null)
                    Text(text = "  " + stringResource(R.string.pick_folder))
                }
            }
        }
    }
}

@Composable
private fun SongCard(song: Song, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "songCardScale",
    )

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale },
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp, pressedElevation = 6.dp),
        interactionSource = interactionSource,
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(songCoverBrush(song)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.aspectRatio(1f).padding(32.dp),
                )
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Curated purple/teal/tertiary-accent palette used to derive deterministic per-song "cover art." */
private val CoverPalette = listOf(
    Color(0xFF7C5CFF),
    Color(0xFF00D3B4),
    Color(0xFFB967FF),
    Color(0xFFFF6F91),
    Color(0xFF5CC8FF),
    Color(0xFFFFC145),
    Color(0xFF4ADE80),
    Color(0xFFFF9D5C),
)

/**
 * Deterministically derives a linear gradient "cover" from a hash of the song's id so the same
 * track always renders the same artwork without any image loading library or network access.
 */
private fun songCoverBrush(song: Song): Brush {
    val hash = song.id.hashCode().absoluteValue
    val startIndex = hash % CoverPalette.size
    var endIndex = (hash / CoverPalette.size) % CoverPalette.size
    if (endIndex == startIndex) {
        endIndex = (endIndex + 1) % CoverPalette.size
    }
    return Brush.linearGradient(
        colors = listOf(CoverPalette[startIndex], CoverPalette[endIndex]),
        start = Offset.Zero,
        end = Offset.Infinite,
    )
}

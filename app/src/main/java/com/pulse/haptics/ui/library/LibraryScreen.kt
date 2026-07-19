package com.pulse.haptics.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pulse.haptics.R
import com.pulse.haptics.data.model.Song
import com.pulse.haptics.ui.components.MiniPlayer
import com.pulse.haptics.ui.player.PlayerViewModel

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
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
        topBar = { TopAppBar(title = { Text(stringResource(R.string.library_title)) }) },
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
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(ui.songs, key = { it.id }) { song ->
                        SongRow(
                            song = song,
                            onClick = {
                                val index = ui.songs.indexOf(song)
                                playerViewModel.playQueue(ui.songs, index)
                                onOpenPlayer()
                            },
                        )
                    }
                }
            }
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
private fun SongRow(song: Song, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(song.title) },
        supportingContent = { Text(song.artist) },
        leadingContent = { Icon(Icons.Filled.MusicNote, contentDescription = null) },
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    )
}

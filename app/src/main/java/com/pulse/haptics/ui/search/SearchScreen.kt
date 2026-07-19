package com.pulse.haptics.ui.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pulse.haptics.data.model.Song

/**
 * Curated palette pairs used to derive a deterministic gradient "cover" for a
 * song when no artwork is available -- matches the visual weight of the
 * album-art treatment used elsewhere without pulling in an image loader.
 */
private val gradientPalette = listOf(
    Color(0xFF6A11CB) to Color(0xFF2575FC),
    Color(0xFFEE0979) to Color(0xFFFF6A00),
    Color(0xFF11998E) to Color(0xFF38EF7D),
    Color(0xFFF7971E) to Color(0xFFFFD200),
    Color(0xFF8E2DE2) to Color(0xFF4A00E0),
    Color(0xFF16222A) to Color(0xFF3A6073),
    Color(0xFFFF416C) to Color(0xFFFF4B2B),
    Color(0xFF00C6FF) to Color(0xFF0072FF),
)

/** Deterministic hash of a song's identity -> a brush from [gradientPalette]. */
private fun songGradient(song: Song): Brush {
    val key = song.id.ifBlank { song.title }
    val hash = key.fold(0) { acc, c -> acc * 31 + c.code }
    val index = Math.floorMod(hash, gradientPalette.size)
    val (start, end) = gradientPalette[index]
    return Brush.linearGradient(
        colors = listOf(start, end),
        start = Offset(0f, 0f),
        end = Offset(1f, 1f),
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onSongClick: (Song) -> Unit,
    onBack: () -> Unit,
) {
    val query by viewModel.query.collectAsState()
    val results by viewModel.results.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TextField(
                value = query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                singleLine = true,
                placeholder = { Text("Search songs and artists") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setQuery("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = null)
                        }
                    }
                },
            )

            when {
                query.isBlank() -> SearchEmptyState(text = "Search your library by title or artist")
                results.isEmpty() -> SearchEmptyState(text = "No songs match \"$query\"")
                else -> {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        items(results, key = { it.id }) { song ->
                            SearchResultRow(song = song, onClick = { onSongClick(song) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchEmptyState(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SearchResultRow(song: Song, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = { Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingContent = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(songGradient(song)),
            )
        },
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    )
}

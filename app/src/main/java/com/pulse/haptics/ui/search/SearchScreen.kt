package com.pulse.haptics.ui.search

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.pulse.haptics.data.model.Song
import com.pulse.haptics.ui.components.IslandContentBottomPadding
import com.pulse.haptics.ui.theme.ListEntranceSpring
import com.pulse.haptics.ui.theme.ListStaggerMs
import com.pulse.haptics.ui.theme.RadiusFullPercent
import com.pulse.haptics.ui.theme.gradientArtBrush
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val ScreenPadding = 24.dp

/**
 * Search — "Analog Heat" §8.3.
 *
 * No app bar: the field *is* the header. Matched substrings in both title and artist are
 * tinted ember so the eye lands on *why* a row matched, not just that it did. Navigation
 * lives in the Island, which floats over this screen; [onBack] is kept for callers that
 * still drive a back action programmatically.
 */
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onSongClick: (Song) -> Unit,
    @Suppress("UNUSED_PARAMETER") onBack: () -> Unit,
) {
    val query by viewModel.query.collectAsState()
    val results by viewModel.results.collectAsState()

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .imePadding()
            .padding(horizontal = ScreenPadding),
    ) {
        Spacer(Modifier.height(26.dp))

        SearchField(
            query = query,
            onQueryChange = viewModel::setQuery,
            focusRequester = focusRequester,
        )

        Spacer(Modifier.height(20.dp))

        when {
            query.isBlank() -> SearchPlaceholderState(
                title = null,
                body = "Search covers titles and artists.",
            )

            results.isEmpty() -> SearchPlaceholderState(
                title = "No matches for \"$query\"",
                body = "Try a shorter word — search covers titles and artists.",
            )

            else -> {
                Text(
                    text = if (results.size == 1) "1 MATCH" else "${results.size} MATCHES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = IslandContentBottomPadding),
                ) {
                    itemsIndexed(results, key = { _, song -> song.id }) { index, song ->
                        SearchResultRow(
                            song = song,
                            query = query,
                            index = index,
                            showDivider = index > 0,
                            onClick = { onSongClick(song) },
                        )
                    }
                }
            }
        }
    }
}

/** 56dp pill: onSurface 8% fill, 12% hairline, ⌕ prefix, ember cursor. */
@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val pill = RoundedCornerShape(percent = RadiusFullPercent)

    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(pill)
            .background(onSurface.copy(alpha = 0.08f))
            .border(1.dp, onSurface.copy(alpha = 0.12f), pill)
            .focusRequester(focusRequester),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = onSurface.copy(alpha = 0.55f),
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(12.dp))
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Search songs and artists",
                            style = MaterialTheme.typography.bodyLarge,
                            color = onSurface.copy(alpha = 0.45f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            }
        },
    )
}

/** Blank-query prompt and the no-results state share one layout; [title] is omitted when blank. */
@Composable
private fun SearchPlaceholderState(title: String?, body: String) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = IslandContentBottomPadding),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = onSurface.copy(alpha = 0.45f),
                modifier = Modifier.size(32.dp),
            )
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = onSurface.copy(alpha = 0.55f),
            )
        }
    }
}

@Composable
private fun SearchResultRow(
    song: Song,
    query: String,
    index: Int,
    showDivider: Boolean,
    onClick: () -> Unit,
) {
    val onSurface = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary

    // Staggered entrance: 25ms/item, fade + 12dp slide-up.
    var shown by remember(song.id) { mutableStateOf(false) }
    LaunchedEffect(song.id) {
        delay(index.toLong() * ListStaggerMs)
        shown = true
    }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = ListEntranceSpring,
        label = "searchRowEntrance",
    )
    val slidePx = with(LocalDensity.current) { 12.dp.toPx() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(progress.coerceIn(0f, 1f))
            .offset { IntOffset(0, ((1f - progress) * slidePx).roundToInt()) },
    ) {
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(onSurface.copy(alpha = 0.07f)),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(gradientArtBrush(song.id.ifBlank { song.title })),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = highlightMatch(song.title, query, primary),
                    style = MaterialTheme.typography.titleMedium,
                    color = onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = buildMeta(song, query, primary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = onSurface.copy(alpha = 0.55f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = onSurface.copy(alpha = 0.40f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** "artist · 3:41" — the artist half keeps its ember highlight, the duration never matches. */
private fun buildMeta(
    song: Song,
    query: String,
    highlight: Color,
): AnnotatedString {
    val duration = formatDuration(song.durationMs)
    return buildAnnotatedString {
        if (song.artist.isNotBlank()) {
            append(highlightMatch(song.artist, query, highlight))
            if (duration != null) append(" · ")
        }
        if (duration != null) append(duration)
    }
}

/** Case-insensitive: tints every occurrence of [query] inside [text] with [highlight]. */
private fun highlightMatch(
    text: String,
    query: String,
    highlight: Color,
): AnnotatedString = buildAnnotatedString {
    // Match the raw query, not a trimmed one, so the highlight always reflects exactly
    // what SearchViewModel filtered on.
    val needle = query
    if (needle.isEmpty()) {
        append(text)
        return@buildAnnotatedString
    }
    var cursor = 0
    while (cursor <= text.length - needle.length) {
        val hit = text.indexOf(needle, startIndex = cursor, ignoreCase = true)
        if (hit < 0) break
        append(text.substring(cursor, hit))
        withStyle(SpanStyle(color = highlight)) {
            append(text.substring(hit, hit + needle.length))
        }
        cursor = hit + needle.length
    }
    if (cursor < text.length) append(text.substring(cursor))
}

private fun formatDuration(durationMs: Long): String? {
    if (durationMs <= 0L) return null
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

package com.pulse.haptics.ui.search

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.haptics.PulseApplication
import com.pulse.haptics.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Search over the current music library. [MusicLibraryRepository] does not
 * keep a live song list of its own (it just performs one-shot SAF scans), so
 * -- mirroring how [com.pulse.haptics.ui.library.LibraryViewModel] turns the
 * persisted folder URI into a song list -- this ViewModel re-scans the saved
 * folder itself and filters the result locally.
 */
class SearchViewModel(application: Application) : AndroidViewModel(application) {

    private val locator = (application as PulseApplication).locator

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _songs = MutableStateFlow<List<Song>>(emptyList())

    val results: StateFlow<List<Song>> =
        combine(_query, _songs) { query, songs ->
            if (query.isBlank()) {
                emptyList()
            } else {
                songs.filter { song ->
                    song.title.contains(query, ignoreCase = true) ||
                        song.artist.contains(query, ignoreCase = true)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            locator.preferences.folderUri.collectLatest { uriString ->
                if (uriString != null) {
                    _songs.value = locator.musicLibraryRepository.scan(Uri.parse(uriString))
                }
            }
        }
    }

    fun setQuery(q: String) {
        _query.value = q
    }
}

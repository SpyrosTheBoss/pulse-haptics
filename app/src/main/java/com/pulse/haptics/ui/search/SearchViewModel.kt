package com.pulse.haptics.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.haptics.PulseApplication
import com.pulse.haptics.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/**
 * Search over the current music library. The song list itself is scanned and
 * owned by [com.pulse.haptics.ui.library.LibraryViewModel], which publishes
 * results into [com.pulse.haptics.di.ServiceLocator.librarySongs] after each
 * SAF scan. This ViewModel just collects that shared flow and filters it
 * locally, rather than re-walking the folder tree (and re-running
 * MediaMetadataRetriever per file) itself.
 */
class SearchViewModel(application: Application) : AndroidViewModel(application) {

    private val locator = (application as PulseApplication).locator

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val results: StateFlow<List<Song>> =
        combine(_query, locator.librarySongs) { query, songs ->
            if (query.isBlank()) {
                emptyList()
            } else {
                songs.filter { song ->
                    song.title.contains(query, ignoreCase = true) ||
                        song.artist.contains(query, ignoreCase = true)
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setQuery(q: String) {
        _query.value = q
    }
}

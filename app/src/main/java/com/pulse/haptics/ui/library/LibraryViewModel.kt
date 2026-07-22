package com.pulse.haptics.ui.library

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.pulse.haptics.PulseApplication
import com.pulse.haptics.audio.HapticAnalysisWorker
import com.pulse.haptics.data.model.Song
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Client-side sort/filter applied to the library grid; no persistence required. */
enum class LibrarySortMode {
    ALL,
    RECENTLY_ADDED,
    A_Z,
}

data class LibraryUiState(
    val songs: List<Song> = emptyList(),
    val isScanning: Boolean = false,
    val hasFolder: Boolean = false,
    val sortMode: LibrarySortMode = LibrarySortMode.ALL,
) {
    /** [songs] arranged according to [sortMode]; computed here so the screen stays dumb. */
    val displayedSongs: List<Song>
        get() = when (sortMode) {
            LibrarySortMode.ALL -> songs
            LibrarySortMode.RECENTLY_ADDED -> songs.sortedByDescending { it.lastModified }
            LibrarySortMode.A_Z -> songs.sortedBy { it.title.lowercase() }
        }
}

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val locator = (application as PulseApplication).locator

    private val _ui = MutableStateFlow(LibraryUiState())
    val ui: StateFlow<LibraryUiState> = _ui.asStateFlow()

    /**
     * Song ids whose haptic timeline is already cached. Every scanned song is enqueued for
     * pre-analysis, so a song absent from this set is pending, not skipped -- which is what
     * lets the grid render "still working on this one" without a separate progress channel.
     */
    val analyzedSongIds: StateFlow<Set<String>> = locator.hapticTimelineRepository
        .analyzedSongIds()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    init {
        viewModelScope.launch {
            locator.preferences.folderUri.collectLatest { uriString ->
                if (uriString != null) rescan(Uri.parse(uriString))
            }
        }
    }

    fun onSortModeSelected(mode: LibrarySortMode) {
        _ui.value = _ui.value.copy(sortMode = mode)
    }

    fun onFolderPicked(uri: Uri) {
        viewModelScope.launch {
            locator.musicLibraryRepository.takePersistablePermission(uri)
            locator.preferences.setFolderUri(uri.toString())
            rescan(uri)
        }
    }

    private suspend fun rescan(uri: Uri) {
        _ui.value = _ui.value.copy(isScanning = true, hasFolder = true)
        val songs = locator.musicLibraryRepository.scan(uri)
        _ui.value = _ui.value.copy(songs = songs, isScanning = false)
        locator.updateLibrarySongs(songs)
        enqueuePreAnalysis(songs)
    }

    /**
     * Warms the haptic cache for the whole library in the background so playback rarely hits
     * the fallback path.
     *
     * Only songs without a current cached timeline are enqueued. Enqueuing everything (the
     * previous behavior) starved the tail of the sorted library: each play cancels the whole
     * prewarm queue (see TAG_PREWARM), it only refills on the next rescan, and every refill
     * spent its short pre-cancellation life re-churning through 100+ cache-hit no-op jobs
     * before reaching the songs that actually needed work -- so titles late in the sort
     * order never got analyzed. Skipping cached songs up front means each refill starts at
     * the real work. (A song whose *file changed* since caching is also skipped here; the
     * foreground analysis on first play still catches that case via its lastModified check.)
     */
    private suspend fun enqueuePreAnalysis(songs: List<Song>) {
        val analyzed = locator.hapticTimelineRepository.analyzedSongIds().first()
        val workManager = WorkManager.getInstance(getApplication())
        songs.filter { it.id !in analyzed }.forEach { song ->
            val request = OneTimeWorkRequestBuilder<HapticAnalysisWorker>()
                .setInputData(HapticAnalysisWorker.inputData(song))
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .addTag(TAG_PREWARM)
                .build()
            workManager.enqueueUniqueWork("analyze_${song.id}", ExistingWorkPolicy.KEEP, request)
        }
    }

    companion object {
        /** Tag used to cancel bulk library pre-warming the instant something is actively playing. */
        const val TAG_PREWARM = "haptic_prewarm"
    }
}

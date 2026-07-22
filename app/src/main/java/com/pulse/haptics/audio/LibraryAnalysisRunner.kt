package com.pulse.haptics.audio

import com.pulse.haptics.data.model.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The Experimental zone's "analyze everything now" engine: an explicit, user-initiated
 * sweep that walks every not-yet-analyzed song through [HapticTimelineRepository.analyzeAndCache]
 * back to back.
 *
 * Deliberately *not* WorkManager: the regular pre-warm queue is polite by design -- it waits
 * for battery headroom and is cancelled outright the moment a song starts playing. This
 * sweep is the opposite contract: the user pressed the button, so it runs now and keeps
 * running while they browse or play. It processes one song at a time (each decode is already
 * internally parallel across cores), which bounds memory to a single decoded song and leaves
 * scheduling headroom for an actively-playing track. Process-scoped, not durable: if the app
 * dies mid-sweep, finished songs are cached and the polite queue eventually covers the rest.
 */
class LibraryAnalysisRunner(
    private val repository: HapticTimelineRepository,
    private val librarySongs: StateFlow<List<Song>>,
    private val scope: CoroutineScope,
) {
    sealed interface State {
        data object Idle : State

        /** Button was pressed before the library scan finished; waiting for songs to land. */
        data object Preparing : State

        /** [done] counts songs finished *by this sweep*; [total] is what the sweep set out to do. */
        data class Running(val done: Int, val total: Int, val currentTitle: String) : State

        /** [analyzed] of [attempted] succeeded; the difference is undecodable/corrupt files. */
        data class Finished(val analyzed: Int, val attempted: Int) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private var job: Job? = null

    /** Starts a sweep over whatever isn't cached yet. No-op while one is running. */
    fun start() {
        if (job?.isActive == true) return
        job = scope.launch {
            // The library list is populated by an async SAF scan on app start. Pressing the
            // button before that scan lands used to read an empty list and conclude
            // "everything is analyzed" -- so wait for a non-empty scan instead of trusting
            // a snapshot. (Cancellable via the same Stop button if there's truly no folder.)
            _state.value = State.Preparing
            val songs = librarySongs.first { it.isNotEmpty() }
            val analyzed = repository.analyzedSongIds().first()
            val pending = songs.filter { it.id !in analyzed }
            if (pending.isEmpty()) {
                _state.value = State.Finished(analyzed = 0, attempted = 0)
                return@launch
            }
            var succeeded = 0
            try {
                pending.forEachIndexed { index, song ->
                    _state.value = State.Running(
                        done = index,
                        total = pending.size,
                        currentTitle = song.title.ifBlank { "Untitled" },
                    )
                    if (repository.analyzeAndCache(song) != null) succeeded++
                }
                _state.value = State.Finished(analyzed = succeeded, attempted = pending.size)
            } catch (e: CancellationException) {
                _state.value = State.Idle
                throw e
            }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _state.value = State.Idle
    }
}

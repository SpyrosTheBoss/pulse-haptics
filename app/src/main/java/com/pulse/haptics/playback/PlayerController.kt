package com.pulse.haptics.playback

import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import androidx.annotation.MainThread
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.pulse.haptics.data.model.Song
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class PlaybackUiState(
    val currentSong: Song? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

/**
 * Thin coroutine-friendly wrapper around a [MediaController] bound to
 * [PlaybackService]. Owns the queue (as a list of [Song]) so the UI and the
 * haptic engine can both key off [Song.id] rather than raw media items.
 */
class PlayerController(private val context: Context) {

    private var controller: MediaController? = null
    private var queue: List<Song> = emptyList()

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    // Read-only view of the queue for screens (e.g. the Queue screen) that need to observe it;
    // kept in sync wherever the private `queue` var above is assigned.
    private val _queueState = MutableStateFlow<List<Song>>(emptyList())
    val queueState: StateFlow<List<Song>> = _queueState.asStateFlow()

    // Silent ("feel only") mode: remembered here so it survives reconnects -- a fresh
    // MediaController starts at full volume, so connect() re-applies it.
    private var muted = false

    // MediaController enforces that every call happens on the thread that created it (the app's
    // main thread), so the haptic engine's background polling loop can't touch it directly. These
    // volatiles are written only from the main thread and extrapolated so a background reader gets
    // an accurate position between the periodic refreshes rather than a stale snapshot.
    @Volatile private var cachedPositionMs: Long = 0L
    @Volatile private var cachedAtElapsedRealtimeMs: Long = SystemClock.elapsedRealtime()
    @Volatile private var cachedIsPlaying: Boolean = false

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            cachedIsPlaying = isPlaying
            _state.value = _state.value.copy(isPlaying = isPlaying)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val song = queue.find { it.id == mediaItem?.mediaId }
            // A new media item always begins at position 0 (auto-advance or user skip). Reset
            // the cached position immediately so a reader between now and the next periodic
            // refresh -- notably PlayerViewModel seeding the haptic engine's seek on song
            // change -- doesn't see the *previous* track's position and skip the new song's
            // early beats. Without this, skipping a few seconds into a track delayed its
            // haptics by exactly how far the previous one had played.
            cachePosition(0L)
            _state.value = _state.value.copy(
                currentSong = song,
                durationMs = song?.durationMs ?: 0L,
                positionMs = 0L,
            )
        }
    }

    /**
     * Must be called from the thread that created it (the app's main thread) -- see the
     * thread-confinement comment above; [MediaController] enforces this itself.
     */
    @MainThread
    suspend fun connect() {
        if (controller != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        val mediaController = suspendCancellableCoroutine { cont ->
            future.addListener(
                {
                    try {
                        cont.resume(future.get())
                    } catch (e: Exception) {
                        cont.resumeWithException(e)
                    }
                },
                MoreExecutorsCompat.directExecutor(),
            )
            cont.invokeOnCancellation { future.cancel(true) }
        }
        mediaController.addListener(listener)
        mediaController.volume = if (muted) 0f else 1f
        controller = mediaController
    }

    /**
     * Silent ("feel only") playback: mutes the player's own output without pausing it, so
     * position keeps advancing and the haptic engine keeps firing on the real beat grid.
     * Must be called from the thread that created it (the app's main thread).
     */
    @MainThread
    fun setMuted(muted: Boolean) {
        this.muted = muted
        controller?.volume = if (muted) 0f else 1f
    }

    /** Must be called from the thread that created it (the app's main thread). */
    @MainThread
    fun disconnect() {
        controller?.removeListener(listener)
        controller?.release()
        controller = null
    }

    /** Safe to call from any thread -- see the cached-state comment above. */
    fun currentPositionMs(): Long =
        if (cachedIsPlaying) {
            cachedPositionMs + (SystemClock.elapsedRealtime() - cachedAtElapsedRealtimeMs)
        } else {
            cachedPositionMs
        }

    /** Safe to call from any thread -- see the cached-state comment above. */
    fun isPlayingNow(): Boolean = cachedIsPlaying

    /** Must be called from the thread that created it (the app's main thread). */
    @MainThread
    fun playQueue(songs: List<Song>, startIndex: Int) {
        val c = controller ?: return
        queue = songs
        _queueState.value = songs
        val items = songs.map { toMediaItem(it) }
        c.setMediaItems(items, startIndex, 0L)
        c.prepare()
        c.play()
        cachePosition(0L)
        _state.value = _state.value.copy(
            currentSong = songs.getOrNull(startIndex),
            durationMs = songs.getOrNull(startIndex)?.durationMs ?: 0L,
        )
    }

    /** Must be called from the thread that created it (the app's main thread). */
    @MainThread
    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    /** Must be called from the thread that created it (the app's main thread). */
    @MainThread
    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
        cachePosition(positionMs)
        _state.value = _state.value.copy(positionMs = positionMs)
    }

    /** Must be called from the thread that created it (the app's main thread). */
    @MainThread
    fun skipNext() {
        controller?.seekToNextMediaItem()
    }

    /** Must be called from the thread that created it (the app's main thread). */
    @MainThread
    fun skipPrevious() {
        controller?.seekToPreviousMediaItem()
    }

    /**
     * Reorders the queue to [newOrder] (must be a permutation of the current queue). Updates both
     * the local queue state and the underlying [MediaController] so playback order stays in sync.
     * Additive helper for the Queue screen's drag-to-reorder; does not otherwise affect playback.
     *
     * Must be called from the thread that created it (the app's main thread).
     *
     * If [newOrder] is not a permutation of the current queue -- e.g. because the queue changed
     * underneath an in-flight drag gesture (a new [playQueue] landed, or another reorder was
     * applied, while the Queue screen's drag was still being resolved) -- this is a no-op rather
     * than applying a stale/partial reorder, since doing so could desync the local queue state
     * from the underlying [MediaController] items or ask [MediaController] to move an item to an
     * index it can't satisfy.
     */
    @MainThread
    fun reorderQueue(newOrder: List<Song>) {
        val oldOrder = queue
        if (oldOrder.size <= 1) return
        if (newOrder.map { it.id }.sorted() != oldOrder.map { it.id }.sorted()) return
        val c = controller
        queue = newOrder
        _queueState.value = newOrder
        if (c == null) return
        // Translate the new song order into a sequence of single-item moves against the
        // MediaController's item list, matching by media id so we don't depend on index math
        // in `oldOrder` staying valid across moves.
        val currentIds = oldOrder.map { it.id }.toMutableList()
        newOrder.forEachIndexed { targetIndex, song ->
            val fromIndex = currentIds.indexOf(song.id)
            if (fromIndex == -1 || fromIndex == targetIndex) return@forEachIndexed
            c.moveMediaItem(fromIndex, targetIndex)
            currentIds.add(targetIndex, currentIds.removeAt(fromIndex))
        }
    }

    /** Must be called from the thread that created it (the app's main thread). */
    @MainThread
    fun refreshPosition() {
        val c = controller ?: return
        cachePosition(c.currentPosition)
        cachedIsPlaying = c.isPlaying
        _state.value = _state.value.copy(positionMs = c.currentPosition)
    }

    private fun cachePosition(positionMs: Long) {
        cachedPositionMs = positionMs
        cachedAtElapsedRealtimeMs = SystemClock.elapsedRealtime()
    }

    private fun toMediaItem(song: Song): MediaItem =
        MediaItem.Builder()
            .setMediaId(song.id)
            .setUri(song.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artist)
                    .build(),
            )
            .build()
}

private object MoreExecutorsCompat {
    fun directExecutor(): Executor = Executor { it.run() }
}

package com.pulse.haptics.playback

import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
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
            _state.value = _state.value.copy(
                currentSong = song,
                durationMs = song?.durationMs ?: 0L,
            )
        }
    }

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
        controller = mediaController
    }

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

    fun playQueue(songs: List<Song>, startIndex: Int) {
        val c = controller ?: return
        queue = songs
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

    fun togglePlayPause() {
        val c = controller ?: return
        if (c.isPlaying) c.pause() else c.play()
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs)
        cachePosition(positionMs)
        _state.value = _state.value.copy(positionMs = positionMs)
    }

    fun skipNext() {
        controller?.seekToNextMediaItem()
    }

    fun skipPrevious() {
        controller?.seekToPreviousMediaItem()
    }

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

package com.pulse.haptics.audio

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import com.pulse.haptics.data.db.PulseDatabase
import com.pulse.haptics.data.model.Song
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Pre-analyzes one song in the background so its haptic timeline is already
 * cached by the time the user taps play. Enqueued once per song after a
 * library scan; playback itself never depends on this finishing.
 */
class HapticAnalysisWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = prewarmDecodeLimiter.withPermit {
        val songId = inputData.getString(KEY_SONG_ID) ?: return@withPermit Result.failure()
        val uri = inputData.getString(KEY_SONG_URI) ?: return@withPermit Result.failure()
        val title = inputData.getString(KEY_SONG_TITLE) ?: ""
        val artist = inputData.getString(KEY_SONG_ARTIST) ?: ""
        val durationMs = inputData.getLong(KEY_SONG_DURATION_MS, 0L)
        val lastModified = inputData.getLong(KEY_SONG_LAST_MODIFIED, 0L)

        val dao = PulseDatabase.get(applicationContext).hapticTimelineDao()
        val repo = HapticTimelineRepository(applicationContext, dao)
        val song = Song(songId, uri, title, artist, durationMs, 0L, lastModified)

        if (repo.analyzeAndCache(song) != null) Result.success() else Result.failure()
    }

    companion object {
        // CoroutineWorker.doWork() runs on its own coroutineContext (Dispatchers.Default by
        // default), NOT on the single-thread executor PulseApplication configures via
        // Configuration.Provider -- that executor only governs WorkManager's internal
        // dispatch bookkeeping, not the concurrent execution of enqueued workers' suspend
        // bodies. Since AudioDecoder.decode() now hops to Dispatchers.IO (a much larger
        // thread pool than Default, intentionally so the actively-playing song's decode
        // isn't starved), nothing was actually stopping every song in the library from
        // decoding concurrently here -- each allocating a multi-MB buffer for the full
        // song -- which is exactly what caused the OutOfMemoryError crash storm. This
        // semaphore is the real, dispatcher-independent cap: only one background pre-warm
        // decode runs at a time. It does NOT apply to the actively-playing song's own
        // analysis (PlayerViewModel calls HapticTimelineRepository directly, bypassing
        // this worker and this limiter entirely), so foreground latency is unaffected.
        private val prewarmDecodeLimiter = Semaphore(1)

        const val KEY_SONG_ID = "song_id"
        const val KEY_SONG_URI = "song_uri"
        const val KEY_SONG_TITLE = "song_title"
        const val KEY_SONG_ARTIST = "song_artist"
        const val KEY_SONG_DURATION_MS = "song_duration_ms"
        const val KEY_SONG_LAST_MODIFIED = "song_last_modified"

        fun inputData(song: Song): Data = Data.Builder()
            .putString(KEY_SONG_ID, song.id)
            .putString(KEY_SONG_URI, song.uri)
            .putString(KEY_SONG_TITLE, song.title)
            .putString(KEY_SONG_ARTIST, song.artist)
            .putLong(KEY_SONG_DURATION_MS, song.durationMs)
            .putLong(KEY_SONG_LAST_MODIFIED, song.lastModified)
            .build()
    }
}

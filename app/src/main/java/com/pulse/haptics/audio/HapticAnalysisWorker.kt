package com.pulse.haptics.audio

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import com.pulse.haptics.data.db.PulseDatabase
import com.pulse.haptics.data.model.Song

/**
 * Pre-analyzes one song in the background so its haptic timeline is already
 * cached by the time the user taps play. Enqueued once per song after a
 * library scan; playback itself never depends on this finishing.
 */
class HapticAnalysisWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val songId = inputData.getString(KEY_SONG_ID) ?: return Result.failure()
        val uri = inputData.getString(KEY_SONG_URI) ?: return Result.failure()
        val title = inputData.getString(KEY_SONG_TITLE) ?: ""
        val artist = inputData.getString(KEY_SONG_ARTIST) ?: ""
        val durationMs = inputData.getLong(KEY_SONG_DURATION_MS, 0L)
        val lastModified = inputData.getLong(KEY_SONG_LAST_MODIFIED, 0L)

        val dao = PulseDatabase.get(applicationContext).hapticTimelineDao()
        val repo = HapticTimelineRepository(applicationContext, dao)
        val song = Song(songId, uri, title, artist, durationMs, 0L, lastModified)

        return if (repo.analyzeAndCache(song) != null) Result.success() else Result.failure()
    }

    companion object {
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

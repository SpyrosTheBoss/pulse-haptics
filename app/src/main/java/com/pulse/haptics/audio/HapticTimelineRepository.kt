package com.pulse.haptics.audio

import android.content.Context
import android.net.Uri
import com.pulse.haptics.data.db.HapticTimelineDao
import com.pulse.haptics.data.db.HapticTimelineEntity
import com.pulse.haptics.data.model.HapticEvent
import com.pulse.haptics.data.model.HapticTimeline
import com.pulse.haptics.data.model.Song
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Orchestrates precisely-analyzed haptics: a cached timeline is used when available;
 * otherwise the song plays silently (haptically) while full analysis runs in the
 * background, and the player picks up the real timeline the moment it's ready. No
 * synthetic pulse stands in for it in the meantime -- an estimate that doesn't match
 * the song is worse than no haptics at all.
 */
class HapticTimelineRepository(
    private val context: Context,
    private val dao: HapticTimelineDao,
) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Emits the precise timeline once analysis (or a cache hit) produces one. */
    fun timelineFlow(song: Song): Flow<HapticTimeline> = flow {
        val precise = analyzeAndCache(song)
        if (precise != null) emit(precise)
    }.flowOn(Dispatchers.Default)

    /** Live set of song ids whose cached analysis is current -- drives the Library's felt-ready indicator. */
    fun analyzedSongIds(): Flow<Set<String>> =
        dao.analyzedSongIds(BeatAnalyzer.ANALYSIS_VERSION).map { it.toSet() }

    /** Live tempo per analyzed song id -- drives workout-mode cadence matching. */
    fun songBpms(): Flow<Map<String, Float>> =
        dao.songBpms(BeatAnalyzer.ANALYSIS_VERSION).map { rows -> rows.associate { it.songId to it.bpm } }

    /**
     * Decodes, analyzes, and caches the precise timeline for [song].
     *
     * Callers can race here: [HapticAnalysisWorker] pre-warms the cache in the background
     * while [timelineFlow] also calls this for the foreground/actively-playing song, and
     * WorkManager's cancellation of the background job is cooperative (not instant), so both
     * can end up mid-decode for the same song at once. [analysisLocks] serializes concurrent
     * callers per songId so only one decode+analysis pass runs at a time; a caller that had
     * to wait re-checks the cache before decoding, since the winner has likely already cached
     * a fresh result by the time the lock is released.
     */
    suspend fun analyzeAndCache(song: Song): HapticTimeline? {
        val lock = analysisLocks.computeIfAbsent(song.id) { Mutex() }
        return lock.withLock {
            val cached = dao.get(song.id)
            if (cached != null &&
                cached.sourceLastModified == song.lastModified &&
                cached.analysisVersion == BeatAnalyzer.ANALYSIS_VERSION
            ) {
                return@withLock fromEntity(song.id, cached)
            }

            val decoded = withContext(Dispatchers.IO) {
                AudioDecoder.decode(context, Uri.parse(song.uri), songDurationMs = song.durationMs)
            } ?: return@withLock null
            if (decoded.mono.isEmpty()) return@withLock null
            val timeline = BeatAnalyzer.analyze(decoded.sampleRate, decoded.mono).copy(songId = song.id)
            dao.upsert(
                HapticTimelineEntity(
                    songId = song.id,
                    bpm = timeline.bpm,
                    eventsJson = json.encodeToString(timeline.events),
                    generatedAtMs = System.currentTimeMillis(),
                    sourceLastModified = song.lastModified,
                    analysisVersion = BeatAnalyzer.ANALYSIS_VERSION,
                ),
            )
            timeline
        }
    }

    private fun fromEntity(songId: String, entity: HapticTimelineEntity): HapticTimeline =
        HapticTimeline(
            songId = songId,
            bpm = entity.bpm,
            precise = true,
            events = json.decodeFromString(
                kotlinx.serialization.builtins.ListSerializer(HapticEvent.serializer()),
                entity.eventsJson,
            ),
        )

    companion object {
        // Keyed by songId and shared across every HapticTimelineRepository instance in the
        // process -- HapticAnalysisWorker constructs a fresh instance per doWork() call, while
        // PlayerViewModel goes through ServiceLocator's singleton instance, so a per-instance
        // guard would never actually observe both sides of the race. Left unevicted: entries
        // are one small Mutex per song ever analyzed this process lifetime, bounded by library
        // size, which is negligible for an on-device music library.
        private val analysisLocks = ConcurrentHashMap<String, Mutex>()
    }
}

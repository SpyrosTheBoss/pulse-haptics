package com.pulse.haptics.audio

import android.content.Context
import android.net.Uri
import com.pulse.haptics.data.db.HapticTimelineDao
import com.pulse.haptics.data.db.HapticTimelineEntity
import com.pulse.haptics.data.model.HapticBand
import com.pulse.haptics.data.model.HapticEvent
import com.pulse.haptics.data.model.HapticTimeline
import com.pulse.haptics.data.model.Song
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Orchestrates "pre-processed with real-time fallback" haptics: a cached,
 * precisely-analyzed timeline is used when available; otherwise playback
 * starts immediately on a coarse steady-pulse estimate while full analysis
 * runs in the background and the player hot-swaps to it once ready.
 */
class HapticTimelineRepository(
    private val context: Context,
    private val dao: HapticTimelineDao,
) {
    private val json = Json { ignoreUnknownKeys = true }

    /** Emits a quick fallback (if no fresh cache exists) followed by the precise timeline. */
    fun timelineFlow(song: Song): Flow<HapticTimeline> = flow {
        val cached = dao.get(song.id)
        if (cached != null &&
            cached.sourceLastModified == song.lastModified &&
            cached.analysisVersion == BeatAnalyzer.ANALYSIS_VERSION
        ) {
            emit(fromEntity(song.id, cached))
            return@flow
        }

        // Run the coarse prefix estimate and the full-song analysis on separate threads at once
        // (Dispatchers.Default is backed by a pool sized to the CPU core count, so on an 8-core
        // Pixel/S23 these genuinely run in parallel) instead of decoding the same opening seconds
        // twice back-to-back. Only surface the coarse result if precise analysis hasn't already
        // beaten it to the punch, so the UI never regresses from READY back to ANALYZING.
        coroutineScope {
            val quickDeferred = async { quickFallback(song) }
            val preciseDeferred = async { analyzeAndCache(song) }

            val quick = quickDeferred.await()
            if (!preciseDeferred.isCompleted) emit(quick)

            val precise = preciseDeferred.await()
            if (precise != null) emit(precise)
        }
    }.flowOn(Dispatchers.Default)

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
                AudioDecoder.decode(context, Uri.parse(song.uri))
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

    private suspend fun quickFallback(song: Song): HapticTimeline {
        val decoded = withContext(Dispatchers.IO) {
            AudioDecoder.decode(context, Uri.parse(song.uri), maxDurationMs = 8_000)
        }
        val bpm = if (decoded != null && decoded.mono.isNotEmpty()) {
            BeatAnalyzer.quickBpm(decoded.sampleRate, decoded.mono)
        } else {
            120f
        }
        return HapticTimeline(
            songId = song.id,
            bpm = bpm,
            precise = false,
            events = syntheticPulse(bpm, song.durationMs),
        )
    }

    /**
     * Builds the REFINING-state pulse. Rather than a flat steady beat for the whole time the
     * precise timeline is still cooking, the pulse period ramps down (and strength ramps up)
     * over [REFINE_RAMP_MS] -- a window matched to how long full-song decode+analysis usually
     * takes. The vibrations noticeably tighten up as playback approaches that point, giving a
     * physical sense of "closing in on the real beat" instead of a static, uninformative pulse
     * that gives no cue about progress. If precise analysis genuinely takes longer (a long or
     * slow-to-decode file), the ramp simply holds at its fastest/strongest point rather than
     * over/under-shooting -- it's a proxy for progress, not a literal one.
     */
    private fun syntheticPulse(bpm: Float, durationMs: Long): List<HapticEvent> {
        val basePeriodMs = (60_000f / bpm).coerceAtLeast(200f)
        val events = mutableListOf<HapticEvent>()
        var t = 0L
        var beatIndex = 0
        while (t < durationMs) {
            val rampFraction = (t.toFloat() / REFINE_RAMP_MS).coerceIn(0f, 1f)
            events.add(
                HapticEvent(
                    timeMs = t,
                    band = HapticBand.BASS,
                    strength = REFINE_START_STRENGTH + rampFraction * (REFINE_END_STRENGTH - REFINE_START_STRENGTH),
                    isDownbeat = beatIndex % 4 == 0,
                ),
            )
            val periodMs = (basePeriodMs * (1f - rampFraction * (1f - REFINE_MIN_PERIOD_SCALE)))
                .toLong()
                .coerceAtLeast(MIN_PULSE_PERIOD_MS)
            t += periodMs
            beatIndex++
        }
        return events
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

        // Window the quick-fallback pulse ramps across -- see syntheticPulse() doc.
        private const val REFINE_RAMP_MS = 4_000f
        private const val REFINE_MIN_PERIOD_SCALE = 0.45f
        private const val REFINE_START_STRENGTH = 0.5f
        private const val REFINE_END_STRENGTH = 0.8f
        private const val MIN_PULSE_PERIOD_MS = 120L
    }
}

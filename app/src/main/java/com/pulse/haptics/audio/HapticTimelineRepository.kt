package com.pulse.haptics.audio

import android.content.Context
import android.net.Uri
import com.pulse.haptics.data.db.HapticTimelineDao
import com.pulse.haptics.data.db.HapticTimelineEntity
import com.pulse.haptics.data.model.HapticBand
import com.pulse.haptics.data.model.HapticEvent
import com.pulse.haptics.data.model.HapticTimeline
import com.pulse.haptics.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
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

    suspend fun analyzeAndCache(song: Song): HapticTimeline? {
        val decoded = withContext(Dispatchers.IO) {
            AudioDecoder.decode(context, Uri.parse(song.uri))
        } ?: return null
        if (decoded.mono.isEmpty()) return null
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
        return timeline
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

    private fun syntheticPulse(bpm: Float, durationMs: Long): List<HapticEvent> {
        val periodMs = (60_000f / bpm).toLong().coerceAtLeast(200L)
        val events = mutableListOf<HapticEvent>()
        var t = 0L
        var beatIndex = 0
        while (t < durationMs) {
            events.add(
                HapticEvent(
                    timeMs = t,
                    band = HapticBand.BASS,
                    strength = 0.6f,
                    isDownbeat = beatIndex % 4 == 0,
                ),
            )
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
}

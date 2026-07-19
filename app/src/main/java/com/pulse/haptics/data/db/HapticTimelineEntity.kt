package com.pulse.haptics.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Cached, fully-analyzed haptic timeline for a song, keyed by [songId].
 * [eventsJson] holds the serialized List<HapticEvent> (see Converters).
 *
 * [analysisVersion] must be bumped ([BeatAnalyzer.ANALYSIS_VERSION]) any time the
 * detection algorithm changes, so stale rows produced by an older, differently-tuned
 * analyzer get treated as a cache miss and re-analyzed instead of silently reused.
 */
@Entity(tableName = "haptic_timelines")
data class HapticTimelineEntity(
    @PrimaryKey val songId: String,
    val bpm: Float,
    val eventsJson: String,
    val generatedAtMs: Long,
    val sourceLastModified: Long,
    val analysisVersion: Int,
)

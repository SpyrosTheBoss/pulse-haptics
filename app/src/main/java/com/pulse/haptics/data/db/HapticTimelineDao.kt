package com.pulse.haptics.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** Projection of just the identity+tempo columns, for screens that don't need the events blob. */
data class SongBpmRow(
    val songId: String,
    val bpm: Float,
)

/** Cache-validity key: a cached timeline is current iff both columns still match the song. */
data class TimelineKey(
    val songId: String,
    val sourceLastModified: Long,
)

@Dao
interface HapticTimelineDao {
    @Query("SELECT * FROM haptic_timelines WHERE songId = :songId LIMIT 1")
    suspend fun get(songId: String): HapticTimelineEntity?

    /**
     * Live set of songs whose cached analysis is current. Version-filtered so rows written by
     * an older analyzer (which analyzeAndCache treats as a cache miss) don't read as "done".
     */
    @Query("SELECT songId FROM haptic_timelines WHERE analysisVersion = :version")
    fun analyzedSongIds(version: Int): Flow<List<String>>

    /** Live tempo per analyzed song, without deserializing the (large) events JSON. */
    @Query("SELECT songId, bpm FROM haptic_timelines WHERE analysisVersion = :version")
    fun songBpms(version: Int): Flow<List<SongBpmRow>>

    /**
     * One-shot cache-validity keys for songs analyzed at [version]. Callers pair each
     * songId with its cached sourceLastModified to skip only songs whose file is unchanged,
     * so a replaced file (same id, new lastModified) still gets re-analyzed.
     */
    @Query("SELECT songId, sourceLastModified FROM haptic_timelines WHERE analysisVersion = :version")
    suspend fun currentKeys(version: Int): List<TimelineKey>

    @Upsert
    suspend fun upsert(entity: HapticTimelineEntity)

    @Query("DELETE FROM haptic_timelines WHERE songId = :songId")
    suspend fun delete(songId: String)
}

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

    @Upsert
    suspend fun upsert(entity: HapticTimelineEntity)

    @Query("DELETE FROM haptic_timelines WHERE songId = :songId")
    suspend fun delete(songId: String)
}

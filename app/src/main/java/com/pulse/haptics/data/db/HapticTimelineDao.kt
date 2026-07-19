package com.pulse.haptics.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface HapticTimelineDao {
    @Query("SELECT * FROM haptic_timelines WHERE songId = :songId LIMIT 1")
    suspend fun get(songId: String): HapticTimelineEntity?

    @Upsert
    suspend fun upsert(entity: HapticTimelineEntity)

    @Query("DELETE FROM haptic_timelines WHERE songId = :songId")
    suspend fun delete(songId: String)
}

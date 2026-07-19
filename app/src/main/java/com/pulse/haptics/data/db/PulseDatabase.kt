package com.pulse.haptics.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [HapticTimelineEntity::class], version = 2, exportSchema = false)
abstract class PulseDatabase : RoomDatabase() {
    abstract fun hapticTimelineDao(): HapticTimelineDao

    companion object {
        @Volatile private var instance: PulseDatabase? = null

        fun get(context: Context): PulseDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PulseDatabase::class.java,
                    "pulse-haptics.db",
                )
                    // Cached haptic timelines are cheap to regenerate; no migration path needed.
                    .fallbackToDestructiveMigration()
                    .build().also { instance = it }
            }
    }
}

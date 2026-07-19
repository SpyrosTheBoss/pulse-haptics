package com.pulse.haptics.di

import android.content.Context
import com.pulse.haptics.audio.HapticTimelineRepository
import com.pulse.haptics.data.db.PulseDatabase
import com.pulse.haptics.data.library.MusicLibraryRepository
import com.pulse.haptics.data.prefs.PulsePreferences
import com.pulse.haptics.haptics.DeviceHapticProfile
import com.pulse.haptics.haptics.HapticComposer
import com.pulse.haptics.playback.PlayerController

/**
 * Small hand-rolled DI container. The app is one screen deep in real
 * dependencies (a database, a couple of repositories, the player), so a
 * Hilt/Dagger graph would be pure ceremony here -- plain lazily-built
 * singletons scoped to the application are enough.
 */
class ServiceLocator(context: Context) {
    private val appContext = context.applicationContext

    val preferences: PulsePreferences by lazy { PulsePreferences(appContext) }
    val musicLibraryRepository: MusicLibraryRepository by lazy { MusicLibraryRepository(appContext) }

    val hapticTimelineRepository: HapticTimelineRepository by lazy {
        HapticTimelineRepository(appContext, PulseDatabase.get(appContext).hapticTimelineDao())
    }

    val deviceHapticProfile: DeviceHapticProfile by lazy { DeviceHapticProfile(appContext) }
    val hapticComposer: HapticComposer by lazy { HapticComposer(deviceHapticProfile) }

    // One PlayerController per process; it owns the MediaController connection.
    val playerController: PlayerController by lazy { PlayerController(appContext) }
}

package com.pulse.haptics.di

import android.content.Context
import com.pulse.haptics.audio.HapticTimelineRepository
import com.pulse.haptics.audio.LibraryAnalysisRunner
import com.pulse.haptics.data.db.PulseDatabase
import com.pulse.haptics.data.library.MusicLibraryRepository
import com.pulse.haptics.data.model.Song
import com.pulse.haptics.data.prefs.PulsePreferences
import com.pulse.haptics.haptics.DeviceHapticProfile
import com.pulse.haptics.haptics.HapticComposer
import com.pulse.haptics.playback.PlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

    // Single source of truth for the current song list, populated by
    // LibraryViewModel after each SAF scan. Other screens (e.g. Search)
    // collect this instead of re-scanning the folder tree themselves --
    // scanning re-walks SAF and re-runs MediaMetadataRetriever per file, so
    // it is expensive enough to be worth sharing rather than duplicating.
    private val _librarySongs = MutableStateFlow<List<Song>>(emptyList())
    val librarySongs: StateFlow<List<Song>> = _librarySongs.asStateFlow()

    fun updateLibrarySongs(songs: List<Song>) {
        _librarySongs.value = songs
    }

    val hapticTimelineRepository: HapticTimelineRepository by lazy {
        HapticTimelineRepository(appContext, PulseDatabase.get(appContext).hapticTimelineDao())
    }

    // App-scoped (not a ViewModel's scope) so an in-flight full-library sweep survives
    // navigating away from the Settings screen that started it.
    val libraryAnalysisRunner: LibraryAnalysisRunner by lazy {
        LibraryAnalysisRunner(
            repository = hapticTimelineRepository,
            librarySongs = librarySongs,
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        )
    }

    val deviceHapticProfile: DeviceHapticProfile by lazy { DeviceHapticProfile(appContext) }
    val hapticComposer: HapticComposer by lazy { HapticComposer(deviceHapticProfile) }

    // One PlayerController per process; it owns the MediaController connection.
    val playerController: PlayerController by lazy { PlayerController(appContext) }
}

package com.pulse.haptics.ui.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.haptics.PulseApplication
import com.pulse.haptics.audio.LibraryAnalysisRunner
import com.pulse.haptics.data.model.HapticStyle
import com.pulse.haptics.data.prefs.ThemeMode
import com.pulse.haptics.haptics.DeviceHapticProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Mirrors the read/write pattern used by [com.pulse.haptics.ui.player.PlayerViewModel] for the
 * same two persisted haptic preferences, so this screen and the player screen stay in sync
 * whichever one the user last touched.
 */
class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val locator = (application as PulseApplication).locator

    val deviceHapticProfile: DeviceHapticProfile = locator.deviceHapticProfile

    private val _intensity = MutableStateFlow(0.8f)
    val intensity: StateFlow<Float> = _intensity.asStateFlow()

    private val _latencyOffsetMs = MutableStateFlow(-60)
    val latencyOffsetMs: StateFlow<Int> = _latencyOffsetMs.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _hapticStyle = MutableStateFlow(HapticStyle.FULL_GROOVE)
    val hapticStyle: StateFlow<HapticStyle> = _hapticStyle.asStateFlow()

    /** Live state of the Experimental zone's full-library analysis sweep. */
    val analysisRunnerState: StateFlow<LibraryAnalysisRunner.State> =
        locator.libraryAnalysisRunner.state

    /** Library-wide analysis coverage backing the Experimental card's progress readout. */
    val analysisCoverage: StateFlow<Pair<Int, Int>> = combine(
        locator.hapticTimelineRepository.analyzedSongIds(),
        locator.librarySongs,
    ) { analyzed, songs -> songs.count { it.id in analyzed } to songs.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0 to 0)

    init {
        viewModelScope.launch {
            locator.preferences.hapticStyle.collectLatest { _hapticStyle.value = it }
        }
        viewModelScope.launch {
            locator.preferences.hapticIntensity.collectLatest { _intensity.value = it }
        }
        viewModelScope.launch {
            locator.preferences.latencyOffsetMs.collectLatest { _latencyOffsetMs.value = it }
        }
        viewModelScope.launch {
            locator.preferences.themeMode.collectLatest { _themeMode.value = it }
        }
    }

    /**
     * Updates the in-memory value only, for live UI feedback while the intensity slider is being
     * dragged. Does not touch persisted preferences -- see [setIntensity] for the commit-on-release
     * write, which avoids hitting DataStore on every dragged pixel.
     */
    fun previewIntensity(value: Float) {
        _intensity.value = value
    }

    fun setIntensity(value: Float) {
        _intensity.value = value
        viewModelScope.launch { locator.preferences.setHapticIntensity(value) }
    }

    fun setLatencyOffsetMs(value: Int) {
        _latencyOffsetMs.value = value
        viewModelScope.launch { locator.preferences.setLatencyOffsetMs(value) }
    }

    /**
     * Persisted immediately (unlike the sliders): picking a theme is a single discrete tap, so
     * there's no drag stream to debounce. [com.pulse.haptics.MainActivity] collects the same
     * preference flow, so the whole app re-themes as soon as the write lands.
     */
    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        viewModelScope.launch { locator.preferences.setThemeMode(mode) }
    }

    /** Persisted immediately, like [setThemeMode]: a discrete tap, no drag stream to debounce. */
    fun setHapticStyle(style: HapticStyle) {
        _hapticStyle.value = style
        viewModelScope.launch { locator.preferences.setHapticStyle(style) }
    }

    fun startFullAnalysis() {
        locator.libraryAnalysisRunner.start(locator.librarySongs.value)
    }

    fun cancelFullAnalysis() {
        locator.libraryAnalysisRunner.cancel()
    }
}

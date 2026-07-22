package com.pulse.haptics.ui.player

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkManager
import com.pulse.haptics.PulseApplication
import com.pulse.haptics.data.model.HapticEvent
import com.pulse.haptics.data.model.HapticStyle
import com.pulse.haptics.data.model.Song
import com.pulse.haptics.haptics.HapticPlaybackController
import com.pulse.haptics.playback.PlaybackUiState
import com.pulse.haptics.ui.library.LibraryViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class HapticStatus { IDLE, ANALYZING, READY }

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val locator = (application as PulseApplication).locator
    private val player = locator.playerController

    private val hapticController = HapticPlaybackController(
        composer = locator.hapticComposer,
        vibrate = { effect -> locator.deviceHapticProfile.vibrator.vibrate(effect) },
        scope = viewModelScope,
    )

    val playbackState: StateFlow<PlaybackUiState> = player.state

    /** Fires exactly when a vibration is dispatched, so beat visuals stay in phase with what's felt. */
    val ticks: SharedFlow<HapticEvent> = hapticController.ticks

    private val _intensity = MutableStateFlow(0.8f)
    val intensity: StateFlow<Float> = _intensity.asStateFlow()

    private val _latencyOffsetMs = MutableStateFlow(-60)
    val latencyOffsetMs: StateFlow<Int> = _latencyOffsetMs.asStateFlow()

    private val _hapticStatus = MutableStateFlow(HapticStatus.IDLE)
    val hapticStatus: StateFlow<HapticStatus> = _hapticStatus.asStateFlow()

    private val _hapticStyle = MutableStateFlow(HapticStyle.FULL_GROOVE)
    val hapticStyle: StateFlow<HapticStyle> = _hapticStyle.asStateFlow()

    private val _silentMode = MutableStateFlow(false)
    val silentMode: StateFlow<Boolean> = _silentMode.asStateFlow()

    private var connected = false

    init {
        viewModelScope.launch {
            try {
                player.connect()
                connected = true
            } catch (_: Exception) {
                // Session binding can fail transiently (process not fully warmed up yet);
                // playQueue() retries the connection on first use.
            }
        }
        viewModelScope.launch {
            locator.preferences.hapticIntensity.collectLatest {
                _intensity.value = it
                hapticController.intensity = it
            }
        }
        viewModelScope.launch {
            locator.preferences.latencyOffsetMs.collectLatest {
                _latencyOffsetMs.value = it
                hapticController.latencyOffsetMs = it
            }
        }
        viewModelScope.launch {
            locator.preferences.hapticStyle.collectLatest {
                _hapticStyle.value = it
                hapticController.style = it
            }
        }
        viewModelScope.launch {
            locator.preferences.silentMode.collectLatest {
                _silentMode.value = it
                player.setMuted(it)
            }
        }
        viewModelScope.launch {
            playbackState.map { it.currentSong }.distinctUntilChanged().collectLatest { song ->
                hapticController.clearTimeline()
                if (song == null) {
                    _hapticStatus.value = HapticStatus.IDLE
                    return@collectLatest
                }
                // Give the actively playing track sole claim on the CPU/memory budget for
                // haptic analysis: bulk background pre-warming of the rest of the library
                // would otherwise compete with it and stall this song's own analysis.
                WorkManager.getInstance(getApplication()).cancelAllWorkByTag(LibraryViewModel.TAG_PREWARM)
                // No haptics fire at all until the precise, fully-analyzed timeline is ready --
                // the coarse quick-fallback estimate is good enough to show "still analyzing"
                // but not accurate enough to put on the actuator, so it's never handed to the
                // controller. ANALYZING covers that whole wait; READY only once the real
                // timeline lands and haptics actually start.
                _hapticStatus.value = HapticStatus.ANALYZING
                locator.hapticTimelineRepository.timelineFlow(song).collectLatest { timeline ->
                    if (!timeline.precise) return@collectLatest
                    hapticController.setTimeline(timeline, player.currentPositionMs())
                    _hapticStatus.value = HapticStatus.READY
                }
            }
        }
        hapticController.start({ player.currentPositionMs() }, { player.isPlayingNow() })
        viewModelScope.launch {
            while (isActive) {
                player.refreshPosition()
                delay(250)
            }
        }
    }

    fun playQueue(songs: List<Song>, startIndex: Int) {
        viewModelScope.launch {
            if (!connected) {
                player.connect()
                connected = true
            }
            player.playQueue(songs, startIndex)
        }
    }

    fun togglePlayPause() = player.togglePlayPause()

    fun seekTo(positionMs: Long) {
        player.seekTo(positionMs)
        hapticController.seek(positionMs)
    }

    fun skipNext() = player.skipNext()
    fun skipPrevious() = player.skipPrevious()

    fun setIntensity(value: Float) {
        _intensity.value = value
        hapticController.intensity = value
        viewModelScope.launch { locator.preferences.setHapticIntensity(value) }
    }

    fun setLatencyOffsetMs(value: Int) {
        _latencyOffsetMs.value = value
        hapticController.latencyOffsetMs = value
        viewModelScope.launch { locator.preferences.setLatencyOffsetMs(value) }
    }

    fun setHapticStyle(style: HapticStyle) {
        _hapticStyle.value = style
        hapticController.style = style
        viewModelScope.launch { locator.preferences.setHapticStyle(style) }
    }

    fun setSilentMode(enabled: Boolean) {
        _silentMode.value = enabled
        player.setMuted(enabled)
        viewModelScope.launch { locator.preferences.setSilentMode(enabled) }
    }

    override fun onCleared() {
        super.onCleared()
        hapticController.stop()
        player.disconnect()
    }
}

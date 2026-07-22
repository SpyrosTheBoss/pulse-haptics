package com.pulse.haptics.ui.queue

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pulse.haptics.PulseApplication
import com.pulse.haptics.data.model.HapticEvent
import com.pulse.haptics.data.model.Song
import com.pulse.haptics.haptics.HapticPlaybackController
import com.pulse.haptics.playback.PlaybackUiState
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Backs the Queue screen. Reads the live queue and current-playback state
 * straight off the shared [com.pulse.haptics.playback.PlayerController] singleton -- this
 * ViewModel does not own the MediaController connection, so it never connects/disconnects it;
 * that lifecycle belongs to [com.pulse.haptics.ui.player.PlayerViewModel].
 */
class QueueViewModel(application: Application) : AndroidViewModel(application) {

    private val locator = (application as PulseApplication).locator
    private val player = locator.playerController

    val queue: StateFlow<List<Song>> = player.queueState
    val playbackState: StateFlow<PlaybackUiState> = player.state

    // A second [HapticPlaybackController], mirroring the one [com.pulse.haptics.ui.player.
    // PlayerViewModel] privately owns, so this screen's now-playing equalizer can beat on real
    // ticks rather than a decorative timer. It is *not* the same instance -- PlayerViewModel's
    // controller isn't reachable from here without widening the ServiceLocator surface, which
    // is out of scope for this screen -- but it polls the same shared position
    // ([com.pulse.haptics.playback.PlayerController.currentPositionMs], kept fresh by
    // PlayerViewModel's own refresh loop regardless of which screen is visible) against the
    // same per-song timeline, so it composes the identical event stream and fires ticks in
    // lockstep with the vibrations the user actually feels. `vibrate` is a no-op here on
    // purpose: PlayerViewModel's controller is the one and only place that ever touches the
    // actuator, so this mirror can never double-buzz the device.
    private val hapticController = HapticPlaybackController(
        composer = locator.hapticComposer,
        vibrate = {},
        scope = viewModelScope,
    )

    /**
     * Fires exactly when the mirrored controller would have vibrated, so the now-playing
     * card's equalizer stays in phase with the beat the user actually feels.
     */
    val ticks: SharedFlow<HapticEvent> = hapticController.ticks

    init {
        // Mirror the user's haptic style too -- a style that drops events must drop the same
        // events here, or this screen's equalizer would imply beats that aren't being felt.
        viewModelScope.launch {
            locator.preferences.hapticStyle.collectLatest { hapticController.style = it }
        }
        viewModelScope.launch {
            playbackState.map { it.currentSong }.distinctUntilChanged().collectLatest { song ->
                hapticController.clearTimeline()
                if (song == null) return@collectLatest
                locator.hapticTimelineRepository.timelineFlow(song).collectLatest { timeline ->
                    if (!timeline.precise) return@collectLatest
                    hapticController.setTimeline(timeline, player.currentPositionMs())
                }
            }
        }
        hapticController.start({ player.currentPositionMs() }, { player.isPlayingNow() })
    }

    /** Called when the user finishes dragging a row to a new position. */
    fun onReorder(newOrder: List<Song>) {
        player.reorderQueue(newOrder)
    }

    override fun onCleared() {
        super.onCleared()
        hapticController.stop()
    }
}

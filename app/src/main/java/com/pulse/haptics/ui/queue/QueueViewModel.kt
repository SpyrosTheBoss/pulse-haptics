package com.pulse.haptics.ui.queue

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.pulse.haptics.PulseApplication
import com.pulse.haptics.data.model.Song
import com.pulse.haptics.playback.PlaybackUiState
import kotlinx.coroutines.flow.StateFlow

/**
 * Backs the (not-yet-wired-in) Queue screen. Reads the live queue and current-playback state
 * straight off the shared [com.pulse.haptics.playback.PlayerController] singleton -- this
 * ViewModel does not own the MediaController connection, so it never connects/disconnects it;
 * that lifecycle belongs to [com.pulse.haptics.ui.player.PlayerViewModel].
 */
class QueueViewModel(application: Application) : AndroidViewModel(application) {

    private val locator = (application as PulseApplication).locator
    private val player = locator.playerController

    val queue: StateFlow<List<Song>> = player.queueState
    val playbackState: StateFlow<PlaybackUiState> = player.state

    /** Called when the user finishes dragging a row to a new position. */
    fun onReorder(newOrder: List<Song>) {
        player.reorderQueue(newOrder)
    }
}

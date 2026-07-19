package com.pulse.haptics.haptics

import com.pulse.haptics.data.model.HapticTimeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val POLL_INTERVAL_MS = 4L // ~250Hz -- bounds worst-case scheduling jitter to 4ms

/**
 * Drives the vibrator in lockstep with playback position. Polls the current
 * position at ~250Hz and fires any [HapticEvent]s whose timestamp has been
 * crossed, offsetting the check by [latencyOffsetMs] to compensate for
 * actuator start-up lag: negative fires early, positive fires late. Runs on
 * [Dispatchers.Default] rather than the caller's dispatcher so UI jank on the
 * main thread can't add jitter to vibration timing. The active timeline can
 * be hot-swapped mid-playback (quick fallback -> precise cache) without
 * losing sync.
 */
class HapticPlaybackController(
    private val composer: HapticComposer,
    private val vibrate: (android.os.VibrationEffect) -> Unit,
    private val scope: CoroutineScope,
) {
    private var job: Job? = null
    private var timeline: HapticTimeline? = null
    private var nextEventIndex = 0

    @Volatile var intensity: Float = 0.8f
    @Volatile var latencyOffsetMs: Int = -60

    fun setTimeline(timeline: HapticTimeline, currentPositionMs: Long) {
        this.timeline = timeline
        seek(currentPositionMs)
    }

    fun seek(positionMs: Long) {
        val events = timeline?.events ?: return
        nextEventIndex = events.indexOfFirst { it.timeMs >= positionMs }
            .let { if (it < 0) events.size else it }
    }

    fun clearTimeline() {
        timeline = null
        nextEventIndex = 0
    }

    fun start(positionMsProvider: () -> Long, isPlayingProvider: () -> Boolean) {
        job?.cancel()
        job = scope.launch(Dispatchers.Default) {
            while (isActive) {
                val tl = timeline
                if (tl != null && isPlayingProvider()) {
                    // event fires when positionMs >= event.timeMs + latencyOffsetMs, i.e. once
                    // positionMs - latencyOffsetMs has reached the event's timestamp.
                    val effectivePos = positionMsProvider() - latencyOffsetMs
                    val events = tl.events
                    while (nextEventIndex < events.size && events[nextEventIndex].timeMs <= effectivePos) {
                        val effect = composer.compose(events[nextEventIndex], intensity)
                        if (effect != null) vibrate(effect)
                        nextEventIndex++
                    }
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }
}

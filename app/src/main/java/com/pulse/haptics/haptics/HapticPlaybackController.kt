package com.pulse.haptics.haptics

import com.pulse.haptics.data.model.HapticEvent
import com.pulse.haptics.data.model.HapticStyle
import com.pulse.haptics.data.model.HapticTimeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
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

    // Guards `timeline` and `nextEventIndex`. Both are written from the main thread via
    // setTimeline()/seek()/clearTimeline() (driven by PlayerViewModel on song-change or
    // user seek) and are also read *and* mutated (nextEventIndex++) from the polling loop
    // in start(), which runs on Dispatchers.Default -- a different thread. A plain
    // AtomicInteger for nextEventIndex would not be enough on its own: the loop does a
    // check-then-act (`nextEventIndex < events.size` then `nextEventIndex++`) that must be
    // atomic *together with* timeline's swap, otherwise a seek() landing between the check
    // and the increment can have its new index silently clobbered by the loop's stale
    // increment, or the loop can read an index that no longer matches the just-swapped
    // timeline. A plain JVM monitor (rather than a suspending Mutex) is used because
    // seek()/setTimeline()/clearTimeline() are invoked synchronously from the main thread
    // outside of any coroutine (see PlayerViewModel.seekTo()), and every critical section
    // below is a handful of field reads/writes with no suspension inside it -- cheap to
    // hold and uncontended almost all of the time.
    private val timelineLock = Any()
    private var timeline: HapticTimeline? = null
    private var nextEventIndex = 0

    @Volatile var intensity: Float = 0.8f
    @Volatile var latencyOffsetMs: Int = -60

    // Applied per event at fire time (not by pre-filtering the timeline), so a style change
    // mid-song takes effect on the very next beat without touching the timeline or index.
    @Volatile var style: HapticStyle = HapticStyle.FULL_GROOVE

    // Emitted the instant a vibration is actually dispatched to the actuator, so UI that
    // visualizes the beat rides the same event the user feels rather than an independent
    // animation loop that would drift out of phase with it. DROP_OLDEST because a UI that
    // fell behind should show the *current* beat, not replay a stale one -- and because
    // nothing here may ever block the timing-critical polling loop.
    private val _ticks = MutableSharedFlow<HapticEvent>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val ticks: SharedFlow<HapticEvent> = _ticks

    fun setTimeline(timeline: HapticTimeline, currentPositionMs: Long) {
        synchronized(timelineLock) {
            this.timeline = timeline
            seekLocked(currentPositionMs)
        }
    }

    fun seek(positionMs: Long) {
        synchronized(timelineLock) {
            seekLocked(positionMs)
        }
    }

    private fun seekLocked(positionMs: Long) {
        val events = timeline?.events ?: return
        nextEventIndex = events.indexOfFirst { it.timeMs >= positionMs }
            .let { if (it < 0) events.size else it }
    }

    fun clearTimeline() {
        synchronized(timelineLock) {
            timeline = null
            nextEventIndex = 0
        }
    }

    fun start(positionMsProvider: () -> Long, isPlayingProvider: () -> Boolean) {
        job?.cancel()
        job = scope.launch(Dispatchers.Default) {
            while (isActive) {
                if (isPlayingProvider()) {
                    // event fires when positionMs >= event.timeMs + latencyOffsetMs, i.e. once
                    // positionMs - latencyOffsetMs has reached the event's timestamp.
                    val effectivePos = positionMsProvider() - latencyOffsetMs
                    // Keep the locked section limited to the shared-state check/advance --
                    // composing and firing the effects happens outside the lock so a
                    // concurrent seek()/setTimeline() from the main thread never has to wait
                    // on vibrator/composer work, and the common case (no event due this
                    // tick) does no allocation at all.
                    var dueEvents: MutableList<HapticEvent>? = null
                    synchronized(timelineLock) {
                        val events = timeline?.events ?: return@synchronized
                        while (nextEventIndex < events.size && events[nextEventIndex].timeMs <= effectivePos) {
                            (dueEvents ?: mutableListOf<HapticEvent>().also { dueEvents = it })
                                .add(events[nextEventIndex])
                            nextEventIndex++
                        }
                    }
                    dueEvents?.forEach { event ->
                        // Style-dropped events emit no tick either: visuals riding the tick
                        // flow must only ever imply a vibration that actually happened.
                        val rendered = style.render(event) ?: return@forEach
                        val effect = composer.compose(rendered, intensity)
                        if (effect != null) {
                            vibrate(effect)
                            _ticks.tryEmit(rendered)
                        }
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

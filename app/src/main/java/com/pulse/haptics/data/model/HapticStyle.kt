package com.pulse.haptics.data.model

/**
 * How a precise timeline is rendered on the actuator. The analysis always produces the
 * full event stream; a style is a per-event render filter applied at fire time, so
 * switching styles mid-song takes effect instantly and never requires re-analysis.
 */
enum class HapticStyle {
    /** Everything the analyzer found: bass and treble onsets, accented downbeats. */
    FULL_GROOVE,

    /** Downbeats only, rendered softer -- a calm once-a-bar thump, like a pulse. */
    HEARTBEAT,

    /** Bass-band events only -- ride the low end, no treble ticks. */
    BASSLINE;

    /** The event as this style renders it, or null when this style drops it entirely. */
    fun render(event: HapticEvent): HapticEvent? = when (this) {
        FULL_GROOVE -> event
        HEARTBEAT -> if (event.isDownbeat) event.copy(strength = event.strength * 0.65f) else null
        BASSLINE -> if (event.band == HapticBand.BASS) event else null
    }
}

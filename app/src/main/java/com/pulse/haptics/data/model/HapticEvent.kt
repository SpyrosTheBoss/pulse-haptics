package com.pulse.haptics.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class HapticBand { BASS, MID, TREBLE }

/**
 * A single haptic pulse scheduled at [timeMs] into the track.
 * [strength] is normalized energy in [0,1]; [isDownbeat] marks events that
 * should render as a stronger, more percussive primitive (e.g. bar starts).
 */
@Serializable
data class HapticEvent(
    val timeMs: Long,
    val band: HapticBand,
    val strength: Float,
    val isDownbeat: Boolean = false,
)

@Serializable
data class HapticTimeline(
    val songId: String,
    val bpm: Float,
    val precise: Boolean,
    val events: List<HapticEvent>,
)

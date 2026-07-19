package com.pulse.haptics.haptics

import android.os.Build
import android.os.VibrationEffect
import com.pulse.haptics.data.model.HapticBand
import com.pulse.haptics.data.model.HapticEvent

/**
 * Turns one [HapticEvent] into a concrete [VibrationEffect], picking the
 * richest representation the connected [DeviceHapticProfile] supports:
 * composition primitives on Pixel/Galaxy-class hardware, amplitude waveforms
 * on older-but-capable devices, or plain on/off as a last resort.
 */
class HapticComposer(private val profile: DeviceHapticProfile) {

    /** Returns null when the event is too weak to render meaningfully on this device's tier. */
    fun compose(event: HapticEvent, userIntensity: Float): VibrationEffect? {
        val scale = (event.strength * userIntensity).coerceIn(0f, 1f)
        if (scale < 0.05f) return null
        return when (profile.tier) {
            HapticTier.RICH_COMPOSITION -> composeRich(event, scale)
            HapticTier.AMPLITUDE_WAVEFORM -> composeAmplitude(event, scale)
            HapticTier.BASIC -> if (scale >= 0.35f) composeBasic(event, scale) else null
        }
    }

    private fun composeRich(event: HapticEvent, scale: Float): VibrationEffect {
        val primitive = primitiveFor(event)
        val composition = VibrationEffect.startComposition()
        composition.addPrimitive(primitive, scale)
        if (event.isDownbeat && event.band == HapticBand.BASS && profile.supportsPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE)) {
            // Layer a quick-rise just before the thud on downbeats for a more percussive "hit".
            composition.addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, scale * 0.5f, 0)
        }
        return composition.compose()
    }

    private fun primitiveFor(event: HapticEvent): Int {
        val preferred = when (event.band) {
            HapticBand.BASS -> VibrationEffect.Composition.PRIMITIVE_THUD
            HapticBand.MID -> VibrationEffect.Composition.PRIMITIVE_CLICK
            HapticBand.TREBLE -> VibrationEffect.Composition.PRIMITIVE_TICK
        }
        if (profile.supportsPrimitive(preferred)) return preferred
        // THUD isn't universal; CLICK is the broadest-supported primitive on Android 12+.
        return VibrationEffect.Composition.PRIMITIVE_CLICK
    }

    private fun composeAmplitude(event: HapticEvent, scale: Float): VibrationEffect {
        val durationMs = when (event.band) {
            HapticBand.BASS -> 65L
            HapticBand.MID -> 38L
            HapticBand.TREBLE -> 22L
        }
        val amplitude = (scale * 255).toInt().coerceIn(1, 255)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            VibrationEffect.createOneShot(durationMs, amplitude)
        } else {
            @Suppress("DEPRECATION")
            VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
        }
    }

    private fun composeBasic(event: HapticEvent, scale: Float): VibrationEffect {
        // No amplitude control: only render events strong enough to matter, keep it short.
        val durationMs = if (event.band == HapticBand.BASS) 40L else 20L
        return VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
    }
}

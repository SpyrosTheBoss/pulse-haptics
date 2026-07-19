package com.pulse.haptics.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class HapticTier {
    /** Android 12+ "rich haptics": VibrationEffect.Composition primitives (Pixel 6+, Galaxy S23 all support this). */
    RICH_COMPOSITION,
    /** Amplitude-controllable waveform, no composition primitives (most API 26-30 devices). */
    AMPLITUDE_WAVEFORM,
    /** On/off vibrator only. */
    BASIC,
}

/**
 * Probes what the physical vibrator on this device actually supports, so
 * [HapticComposer] can pick the richest available representation instead of
 * hardcoding for one chipset. Both Pixel (6 and later) and Galaxy S23 report
 * RICH_COMPOSITION with CLICK/TICK/THUD all supported.
 */
class DeviceHapticProfile(context: Context) {

    val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(VibratorManager::class.java)
        manager.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }

    val hasVibrator: Boolean = vibrator.hasVibrator()
    val hasAmplitudeControl: Boolean = hasVibrator && vibrator.hasAmplitudeControl()

    private val supportedPrimitives: Set<Int> = if (hasVibrator && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val candidates = intArrayOf(
            VibrationEffect.Composition.PRIMITIVE_CLICK,
            VibrationEffect.Composition.PRIMITIVE_TICK,
            VibrationEffect.Composition.PRIMITIVE_THUD,
            VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
        )
        candidates.filter { vibrator.areAllPrimitivesSupported(it) }.toSet()
    } else {
        emptySet()
    }

    val tier: HapticTier = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            supportedPrimitives.contains(VibrationEffect.Composition.PRIMITIVE_CLICK) -> HapticTier.RICH_COMPOSITION
        hasAmplitudeControl -> HapticTier.AMPLITUDE_WAVEFORM
        hasVibrator -> HapticTier.BASIC
        else -> HapticTier.BASIC
    }

    fun supportsPrimitive(primitiveId: Int) = primitiveId in supportedPrimitives
}

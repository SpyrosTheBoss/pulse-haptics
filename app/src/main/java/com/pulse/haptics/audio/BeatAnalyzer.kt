package com.pulse.haptics.audio

import com.pulse.haptics.data.model.HapticBand
import com.pulse.haptics.data.model.HapticEvent
import com.pulse.haptics.data.model.HapticTimeline
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * On-device beat/onset detector. Filters the signal down to the bass band
 * (RBJ-cookbook low-pass), applies the classic instant-energy-vs-local-average
 * onset technique (Patin, 2003) to flag kick/bass hits, and uses
 * autocorrelation on the same energy envelope to estimate tempo.
 *
 * Only the bass band feeds haptics: mid/treble onsets (hi-hats, vocals,
 * general transients) fire far too often to read as "on the beat" -- they
 * make the output feel like constant buzz rather than a handful of felt
 * hits per bar, the way Apple Music's haptics behave. The bass-onset
 * refractory period is also tied to the detected tempo (roughly half a beat)
 * so at most one pulse lands per beat, not one per transient.
 *
 * No FFT or external DSP library required -- everything here is a handful
 * of second-order IIR filters and a sliding-window energy comparison, cheap
 * enough to run as a one-shot background analysis pass.
 */
object BeatAnalyzer {

    /** Bump whenever detection tuning changes, so cached timelines from an older version are re-analyzed. */
    const val ANALYSIS_VERSION = 3

    private const val WINDOW_MS = 23f // ~1024 samples at 44.1kHz
    private const val HISTORY_WINDOWS = 43 // ~1s of history for the local-average baseline
    private const val MIN_BASS_REFRACTORY_MS = 180L

    fun analyze(sampleRate: Int, mono: FloatArray): HapticTimeline {
        val windowSize = max(256, (sampleRate * WINDOW_MS / 1000f).toInt())

        val bass = Biquad.lowPass(sampleRate, cutoffHz = 150f, q = 0.9f).process(mono)
        val bassEnergies = windowEnergies(bass, windowSize)

        val bpm = estimateBpm(bassEnergies, windowSize, sampleRate)
        // Roughly half a beat: sparse enough to read as "on the beat", not a buzz,
        // while still allowing back-to-back eighth-note kicks on faster tracks.
        val refractoryMs = ((60_000f / bpm) * 0.5f).toLong().coerceAtLeast(MIN_BASS_REFRACTORY_MS)

        val events = detectOnsets(bassEnergies, windowSize, sampleRate, HapticBand.BASS, refractoryMs).toMutableList()
        markDownbeats(events)

        return HapticTimeline(
            songId = "",
            bpm = bpm,
            precise = true,
            events = events.sortedBy { it.timeMs },
        )
    }

    /** Fast, coarse tempo estimate from a short prefix, for the real-time fallback timeline. */
    fun quickBpm(sampleRate: Int, mono: FloatArray): Float {
        val windowSize = max(256, (sampleRate * WINDOW_MS / 1000f).toInt())
        val bass = Biquad.lowPass(sampleRate, cutoffHz = 150f, q = 0.9f).process(mono)
        return estimateBpm(windowEnergies(bass, windowSize), windowSize, sampleRate)
    }

    private fun windowEnergies(signal: FloatArray, windowSize: Int): FloatArray {
        val count = signal.size / windowSize
        val energies = FloatArray(count)
        for (w in 0 until count) {
            var sum = 0f
            val base = w * windowSize
            for (i in 0 until windowSize) {
                val s = signal[base + i]
                sum += s * s
            }
            energies[w] = sum / windowSize
        }
        return energies
    }

    private fun detectOnsets(
        energies: FloatArray,
        windowSize: Int,
        sampleRate: Int,
        band: HapticBand,
        refractoryMs: Long,
    ): List<HapticEvent> {
        if (energies.isEmpty()) return emptyList()
        val events = mutableListOf<HapticEvent>()
        val history = ArrayDeque<Float>()
        var lastEventMs = Long.MIN_VALUE / 2

        for (w in energies.indices) {
            val e = energies[w]

            if (history.size >= HISTORY_WINDOWS) {
                val avg = history.average().toFloat()
                val variance = history.fold(0f) { acc, v -> acc + (v - avg) * (v - avg) } / history.size
                // Patin's sensitivity constant: higher variance (dynamic passages) -> higher threshold.
                // Floor raised from the textbook 1.05 to 1.3 so only clearly-accented hits fire,
                // not every minor energy ripple.
                val sensitivity = (-0.0025714f * variance) + 1.5142857f
                val threshold = avg * sensitivity.coerceIn(1.3f, 3f)

                if (e > threshold && avg > 1e-8f) {
                    val timeMs = (w.toLong() * windowSize * 1000L) / sampleRate
                    if (timeMs - lastEventMs >= refractoryMs) {
                        // Strength relative to how far this hit cleared its *local* threshold, not
                        // the loudest moment in the whole song -- a kick in a quiet bridge should feel
                        // just as strong as one in the loud chorus. Every accepted onset is a clearly
                        // accented hit by definition, so it gets a firm floor (0.55) and scales up to
                        // 1.0 as it exceeds the threshold by 2x or more.
                        val overshoot = (e / threshold) - 1f
                        val strength = (0.55f + 0.45f * min(1f, overshoot)).coerceIn(0.55f, 1f)
                        events.add(HapticEvent(timeMs = timeMs, band = band, strength = strength))
                        lastEventMs = timeMs
                    }
                }
            }

            history.addLast(e)
            if (history.size > HISTORY_WINDOWS) history.removeFirst()
        }
        return events
    }

    private fun estimateBpm(bassEnergies: FloatArray, windowSize: Int, sampleRate: Int): Float {
        if (bassEnergies.size < HISTORY_WINDOWS * 2) return 120f
        val windowsPerSecond = sampleRate.toFloat() / windowSize
        val minLag = (windowsPerSecond * 60f / 190f).toInt().coerceAtLeast(1) // 190 BPM upper bound
        val maxLag = (windowsPerSecond * 60f / 60f).toInt().coerceAtMost(bassEnergies.size - 1) // 60 BPM lower bound
        if (maxLag <= minLag) return 120f

        val mean = bassEnergies.average().toFloat()
        var bestLag = minLag
        var bestScore = Float.NEGATIVE_INFINITY
        for (lag in minLag..maxLag) {
            var score = 0f
            var n = 0
            var i = 0
            while (i + lag < bassEnergies.size) {
                score += (bassEnergies[i] - mean) * (bassEnergies[i + lag] - mean)
                n++
                i++
            }
            if (n > 0) score /= n
            if (score > bestScore) {
                bestScore = score
                bestLag = lag
            }
        }
        val bpm = 60f * windowsPerSecond / bestLag
        return bpm.coerceIn(60f, 190f)
    }

    private fun markDownbeats(events: MutableList<HapticEvent>) {
        val bassIndices = events.indices.filter { events[it].band == HapticBand.BASS }
            .sortedBy { events[it].timeMs }
        bassIndices.forEachIndexed { i, idx ->
            if (i % 4 == 0) events[idx] = events[idx].copy(isDownbeat = true)
        }
    }
}

/** Direct-form II transposed biquad filter, coefficients per the RBJ Audio EQ Cookbook. */
private class Biquad(
    private val b0: Float, private val b1: Float, private val b2: Float,
    private val a1: Float, private val a2: Float,
) {
    fun process(input: FloatArray): FloatArray {
        val out = FloatArray(input.size)
        var z1 = 0f
        var z2 = 0f
        for (i in input.indices) {
            val x = input[i]
            val y = b0 * x + z1
            z1 = b1 * x + z2 - a1 * y
            z2 = b2 * x - a2 * y
            out[i] = y
        }
        return out
    }

    companion object {
        fun lowPass(sampleRate: Int, cutoffHz: Float, q: Float): Biquad {
            val (w0, alpha) = omegaAlpha(sampleRate, cutoffHz, q)
            val cosw0 = cos(w0)
            val b0 = (1 - cosw0) / 2
            val b1 = 1 - cosw0
            val b2 = (1 - cosw0) / 2
            val a0 = 1 + alpha
            val a1 = -2 * cosw0
            val a2 = 1 - alpha
            return normalized(b0, b1, b2, a0, a1, a2)
        }

        fun highPass(sampleRate: Int, cutoffHz: Float, q: Float): Biquad {
            val (w0, alpha) = omegaAlpha(sampleRate, cutoffHz, q)
            val cosw0 = cos(w0)
            val b0 = (1 + cosw0) / 2
            val b1 = -(1 + cosw0)
            val b2 = (1 + cosw0) / 2
            val a0 = 1 + alpha
            val a1 = -2 * cosw0
            val a2 = 1 - alpha
            return normalized(b0, b1, b2, a0, a1, a2)
        }

        fun bandPass(sampleRate: Int, centerHz: Float, q: Float): Biquad {
            val (w0, alpha) = omegaAlpha(sampleRate, centerHz, q)
            val cosw0 = cos(w0)
            val b0 = alpha
            val b1 = 0f
            val b2 = -alpha
            val a0 = 1 + alpha
            val a1 = -2 * cosw0
            val a2 = 1 - alpha
            return normalized(b0, b1, b2, a0, a1, a2)
        }

        private fun omegaAlpha(sampleRate: Int, freqHz: Float, q: Float): Pair<Float, Float> {
            val w0 = (2 * PI * freqHz / sampleRate).toFloat()
            val alpha = (sin(w0) / (2 * q))
            return w0 to alpha
        }

        private fun normalized(b0: Float, b1: Float, b2: Float, a0: Float, a1: Float, a2: Float): Biquad =
            Biquad(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
    }
}

package com.pulse.haptics.audio

import com.pulse.haptics.data.model.HapticBand
import com.pulse.haptics.data.model.HapticEvent
import com.pulse.haptics.data.model.HapticTimeline
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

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
 * v4: the "no mid/treble" rule above was about the *naive* approach of
 * reusing bass-band tuning on unfiltered mid/treble content, which is what
 * actually caused the buzz. A second channel, tuned on its own terms, is
 * different: it isolates just the 2-6kHz snare/hi-hat transient band (well
 * above bass, well below the noise floor of cymbal wash) and runs onset
 * detection with a much shorter refractory and higher sensitivity floor, so
 * it only reports the handful of hits per bar that read as *articulation*
 * (the "and" of a hi-hat pattern, a snare backbeat) rather than every
 * transient in the mix. These are emitted as their own, lighter-weight
 * TREBLE event stream layered under the bass pulses, not merged into them.
 *
 * No FFT or external DSP library required -- everything here is a handful
 * of second-order IIR filters and a sliding-window energy comparison, cheap
 * enough to run as a one-shot background analysis pass.
 *
 * v5: two additions on top of v4's bass+treble channels, aimed at the "premium,
 * locked-in" feel rather than a "reactive" one:
 *
 *  1. Beat-grid quantization. Raw onset acceptance (energy crosses threshold) always
 *     has a few milliseconds of jitter relative to the "true" beat -- a kick that's
 *     detected 20ms early or late because of where analysis windows happened to fall.
 *     Humans read that jitter as the haptics *reacting* to the music a beat behind,
 *     rather than *being* the beat. Once tempo is known, bass onsets (the primary
 *     pulse -- see quantizeToBeatGrid/estimateBeatGridPhase below) are snapped onto a
 *     regular beat-period grid, but only when (a) a confident grid phase could be
 *     established at all, and (b) the individual onset is close enough to a grid line
 *     that snapping it there is obviously "the same beat, mistimed" rather than "a
 *     different, syncopated hit that doesn't belong on this grid line."
 *  2. Downbeat selection now uses that same grid (with a graceful fallback) instead of
 *     blindly flagging every 4th detected onset -- see markDownbeats.
 *
 * Deliberately scoped to the bass channel only: treble's hits are a faster subdivision
 * layer (hi-hats/snare articulation, not once-per-bar downbeats), so a beat-period grid
 * isn't the right grid for them, and forcing one on would risk undoing v4's carefully
 * separate treble tuning for no benefit.
 */
object BeatAnalyzer {

    /** Bump whenever detection tuning changes, so cached timelines from an older version are re-analyzed. */
    const val ANALYSIS_VERSION = 5

    private const val WINDOW_MS = 23f // ~1024 samples at 44.1kHz
    private const val HISTORY_WINDOWS = 43 // ~1s of history for the local-average baseline
    // v5 edge-case check (no change made -- documenting why): at the 60 BPM ballad floor the
    // half-beat refractory computed in `analyze()` is 500ms, far above this 180ms floor, so the
    // floor never engages there and a legitimate secondary hit up to ~500ms after the last one
    // still gets through -- that's just the ordinary half-beat rule at any tempo, nothing
    // ballad-specific to fix. At the 190 BPM fast-electronic ceiling, half a beat is ~157.9ms,
    // *below* this floor, so the floor does engage and lengthens the refractory to 180ms. That
    // sounds like it could choke rapid kicks, but 180ms sits *between* the 16th-note (~78.9ms)
    // and 8th-note (~157.9ms) intervals at that tempo -- so straight 8th-note kick patterns
    // (common in trance/hardstyle four-on-the-floor at this range) get cleanly decimated to a
    // steady quarter-note pulse rather than dropped erratically. That's exactly the "sparse,
    // on-the-beat, not a buzz" outcome this floor was tuned for in v1, so it's left unchanged.
    private const val MIN_BASS_REFRACTORY_MS = 180L

    // v4: upper-band (snare/hi-hat) channel. Centered at 3.5kHz with a fairly
    // wide Q so it captures the 2-6kHz transient energy of sticks/hats/snare
    // crack without needing a second cascaded filter -- a single band-pass
    // biquad here is plenty since we only care about *relative* energy jumps,
    // not a clean spectral cut.
    private const val TREBLE_CENTER_HZ = 3500f
    private const val TREBLE_Q = 0.7f
    // Hi-hats/snares repeat much faster than kicks (16th-note hats are common
    // even in mid-tempo tracks), so the refractory has to be far shorter than
    // bass's half-beat rule or it would silently drop most of the pattern.
    // A fraction of a beat (capped with a low absolute floor) lets 16th notes
    // through at typical tempos while still deduping a single transient's
    // ringout across consecutive analysis windows.
    private const val MIN_TREBLE_REFRACTORY_MS = 70L
    // v5: this used to be a flat 0.25 (one quarter-beat). That's *exactly* the
    // mathematical spacing of a 16th note (4 per beat), which sounds right in theory but
    // is a bad number in practice: at the fastest supported tempo (190 BPM, the densest
    // "electronic/16th-note hi-hat" case the tuning brief called out), a real 16th-note
    // pattern is spaced ~78.9ms apart, and 0.25 * beatPeriod computes to that same ~78.9ms
    // -- i.e. the refractory sits exactly on top of the interval it's supposed to be
    // shorter than. Window quantization (~23ms buckets, see WINDOW_MS) and ordinary timing
    // jitter mean real onsets land randomly on either side of that knife-edge, so every
    // other 16th note flickers in and out unpredictably instead of reading as a clean,
    // consistent pattern. Dropping to 0.2 (a fifth of a beat, ~63.2ms at 190 BPM) gives
    // ~20% headroom below the exact 16th-note boundary at any tempo in range, so genuine
    // 16th-note hits pass consistently, while staying comfortably above a single
    // transient's ringout duration -- it doesn't reopen the buzz problem the band-pass
    // filter and sensitivity floor were tuned to fix.
    private const val TREBLE_REFRACTORY_BEAT_FRACTION = 0.2f
    // Cymbal wash and vocal sibilance sit in/near this band too, so the
    // treble channel needs a stricter (higher) sensitivity floor than bass's
    // 1.3 -- otherwise it fires on every bit of shimmer instead of just the
    // articulated hits. It's still allowed to relax on very dynamic passages
    // the same way bass does, just from a higher starting point.
    private const val TREBLE_SENSITIVITY_MIN = 1.7f
    private const val TREBLE_SENSITIVITY_MAX = 3.4f
    // Treble hits are a secondary, textural layer -- they should always read
    // as lighter than a bass pulse, so their whole range is capped below the
    // bass strength floor (0.55) rather than sharing or overlapping it.
    private const val TREBLE_STRENGTH_MIN = 0.25f
    private const val TREBLE_STRENGTH_MAX = 0.5f

    // v5: beat-grid quantization tuning (see estimateBeatGridPhase / quantizeToBeatGrid).
    // Bounded snap distance: only pull an onset onto the grid if it's already close to it.
    // 15% of a beat period is generous enough to absorb real detection jitter (a handful of
    // milliseconds to a few tens of ms, depending on tempo) but tight enough that a hit
    // genuinely placed on an off-beat 8th/16th subdivision -- which sits ~25-50% of a beat
    // away from the nearest quarter-beat grid line -- is left alone rather than getting
    // dragged onto the wrong beat and distorting the rhythm.
    private const val GRID_SNAP_MAX_FRACTION = 0.15f
    // Minimum circular-mean resultant length (0..1) required before trusting an estimated
    // grid phase at all. 1.0 means every onset landed on the exact same phase (a tight,
    // mechanically consistent groove); 0.0 means onset phases are uniformly scattered across
    // the beat period (no discernible grid -- free-tempo, ambient, or too few onsets to tell).
    // 0.5 is a deliberately conservative bar: below it we'd be locking onto a grid the onsets
    // themselves don't actually agree on, which would make quantization actively *worse* than
    // leaving the raw (jittery but honest) onset times alone.
    private const val GRID_PHASE_CONCENTRATION_MIN = 0.5f

    // Parallelized bass/treble analysis: DSP compute isn't the dominant cost here (decode
    // is), but the bass and treble chains only share the input `mono` array -- they don't
    // read or write any shared mutable state -- so running them concurrently is a free,
    // zero-risk win. The split is deliberately asymmetric rather than "kick off two asyncs,
    // await both":
    //  - Bass's whole pipeline (filter -> energies -> estimateBpmWithDrift -> detectOnsets)
    //    depends only on `mono`, never on anything from treble, so it runs start-to-finish
    //    inside one `async`.
    //  - Treble's filter + energy computation (`treble` -> `trebleEnergies`) is likewise
    //    independent of `mono` alone and doesn't need `bpm`, so it also runs inside its own
    //    `async`, concurrently with the bass one.
    //  - Treble's `detectOnsets` call is the one piece that isn't independent: its
    //    refractory period (`trebleRefractoryMs`) is derived from bass's `bpm`. It therefore
    //    can't start until the bass async has produced `bpm`, so it is intentionally left
    //    *outside* of the treble async and run after both `await()`s complete instead of
    //    being folded into either concurrent block -- putting it in its own `async` would
    //    just add scheduling overhead for work that has nothing left to overlap with.
    suspend fun analyze(sampleRate: Int, mono: FloatArray): HapticTimeline = coroutineScope {
        val windowSize = max(256, (sampleRate * WINDOW_MS / 1000f).toInt())

        val bassDeferred = async {
            val bass = Biquad.lowPass(sampleRate, cutoffHz = 150f, q = 0.9f).process(mono)
            val bassEnergies = windowEnergies(bass, windowSize)

            // v4: rather than one static autocorrelation over the whole track, split into a
            // couple of large overlapping chunks and re-estimate per chunk, then take the
            // median. This tracks gradual tempo drift (a live-feel recording, a DJ-style
            // outro ramp) far better than a single global estimate, without the complexity
            // of a full beat-tracking state machine -- it's still just autocorrelation, run
            // a few extra times over windows of the same signal.
            val bpm = estimateBpmWithDrift(bassEnergies, windowSize, sampleRate)
            // Roughly half a beat: sparse enough to read as "on the beat", not a buzz,
            // while still allowing back-to-back eighth-note kicks on faster tracks.
            val refractoryMs = ((60_000f / bpm) * 0.5f).toLong().coerceAtLeast(MIN_BASS_REFRACTORY_MS)

            val bassEvents = detectOnsets(
                energies = bassEnergies,
                windowSize = windowSize,
                sampleRate = sampleRate,
                band = HapticBand.BASS,
                refractoryMs = refractoryMs,
                sensitivityMin = 1.3f,
                sensitivityMax = 3f,
                strengthMin = 0.55f,
                strengthMax = 1f,
            )

            // v5: snap the primary bass pulse onto a beat-synchronous grid so the haptics feel
            // "locked in" rather than reactive -- see quantizeToBeatGrid for the full reasoning.
            // Runs inside the same async as everything else it depends on (bpm, bassEvents),
            // so it doesn't add any extra synchronization to the existing parallel split above.
            val (quantizedBassEvents, beatGridPhase) = quantizeToBeatGrid(bassEvents, bpm)
            Triple(bpm, quantizedBassEvents, beatGridPhase)
        }

        // v4: second, lighter channel on the snare/hi-hat transient band. Same
        // onset-detection machinery as bass, just band-swapped and independently tuned
        // (see the TREBLE_* constants above for why the numbers differ from bass). Only
        // the filter + energy computation runs here -- see the function-level comment for
        // why the onset-detection call itself waits outside this async.
        val trebleEnergiesDeferred = async {
            val treble = Biquad.bandPass(sampleRate, centerHz = TREBLE_CENTER_HZ, q = TREBLE_Q).process(mono)
            windowEnergies(treble, windowSize)
        }

        val (bpm, bassEvents, beatGridPhase) = bassDeferred.await()
        val trebleEnergies = trebleEnergiesDeferred.await()

        val trebleRefractoryMs = ((60_000f / bpm) * TREBLE_REFRACTORY_BEAT_FRACTION)
            .toLong().coerceAtLeast(MIN_TREBLE_REFRACTORY_MS)
        val trebleEvents = detectOnsets(
            energies = trebleEnergies,
            windowSize = windowSize,
            sampleRate = sampleRate,
            band = HapticBand.TREBLE,
            refractoryMs = trebleRefractoryMs,
            sensitivityMin = TREBLE_SENSITIVITY_MIN,
            sensitivityMax = TREBLE_SENSITIVITY_MAX,
            strengthMin = TREBLE_STRENGTH_MIN,
            strengthMax = TREBLE_STRENGTH_MAX,
        )

        // Bass onsets remain the primary pulses (downbeats are only ever derived from
        // them, unchanged from v3); treble onsets are fused in as a lighter secondary
        // layer, sorted together into a single timeline.
        val events = (bassEvents + trebleEvents).toMutableList()
        markDownbeats(events, beatPeriodMs = 60_000f / bpm, phase = beatGridPhase)

        HapticTimeline(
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

    // v4: signature extended with per-channel sensitivity/strength bounds so the same
    // Patin-style logic can drive both the bass channel (original tuning, unchanged
    // behavior) and the new treble channel (its own tuning) without duplicating the
    // whole function. The *shape* of the adaptive-sensitivity curve and the
    // overshoot-based strength curve are shared; only the clamps differ per band.
    private fun detectOnsets(
        energies: FloatArray,
        windowSize: Int,
        sampleRate: Int,
        band: HapticBand,
        refractoryMs: Long,
        sensitivityMin: Float,
        sensitivityMax: Float,
        strengthMin: Float,
        strengthMax: Float,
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
                // Floor raised from the textbook 1.05 to 1.3 (bass) / higher still for treble (see
                // TREBLE_SENSITIVITY_MIN) so only clearly-accented hits fire, not every minor energy ripple.
                val sensitivity = (-0.0025714f * variance) + 1.5142857f
                val threshold = avg * sensitivity.coerceIn(sensitivityMin, sensitivityMax)

                if (e > threshold && avg > 1e-8f) {
                    val timeMs = (w.toLong() * windowSize * 1000L) / sampleRate
                    if (timeMs - lastEventMs >= refractoryMs) {
                        // Strength relative to how far this hit cleared its *local* threshold, not
                        // the loudest moment in the whole song -- a kick in a quiet bridge should feel
                        // just as strong as one in the loud chorus. Every accepted onset is a clearly
                        // accented hit by definition, so it gets a firm floor and scales up to the
                        // band's max as it exceeds the threshold by 2x or more.
                        val overshoot = (e / threshold) - 1f
                        val strength = (strengthMin + (strengthMax - strengthMin) * min(1f, overshoot))
                            .coerceIn(strengthMin, strengthMax)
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

    // v4: light tempo-drift handling. A single autocorrelation over the whole song
    // assumes a perfectly constant tempo, which real recordings (especially live takes
    // or DJ-style intros/outros) don't always have. Instead of a full beat-tracking
    // state machine, split the energy series into a few large overlapping chunks
    // (~30s each, 50% overlap), estimate BPM independently per chunk with the existing
    // autocorrelation, and take the median across chunks. The median (not mean) avoids
    // one bad/ambiguous chunk -- e.g. a sparse intro with weak bass -- from dragging the
    // whole-track estimate off; it settles on whatever tempo the majority of the song
    // actually agrees on. Falls back to the original single-pass estimate for short
    // tracks where chunking wouldn't add signal.
    private fun estimateBpmWithDrift(bassEnergies: FloatArray, windowSize: Int, sampleRate: Int): Float {
        val windowsPerSecond = sampleRate.toFloat() / windowSize
        val chunkWindows = (windowsPerSecond * 30f).toInt() // ~30s per chunk
        val minChunkWindows = HISTORY_WINDOWS * 2

        if (chunkWindows < minChunkWindows || bassEnergies.size < chunkWindows * 2) {
            // Too short to usefully chunk -- one global estimate is all the signal there is.
            return estimateBpm(bassEnergies, windowSize, sampleRate)
        }

        val stepWindows = max(1, chunkWindows / 2) // 50% overlap between chunks
        val estimates = mutableListOf<Float>()
        var start = 0
        while (start + minChunkWindows <= bassEnergies.size) {
            val end = min(bassEnergies.size, start + chunkWindows)
            val chunk = bassEnergies.copyOfRange(start, end)
            estimates.add(estimateBpm(chunk, windowSize, sampleRate))
            if (end == bassEnergies.size) break
            start += stepWindows
        }

        if (estimates.isEmpty()) return estimateBpm(bassEnergies, windowSize, sampleRate)
        val sorted = estimates.sorted()
        val mid = sorted.size / 2
        val median = if (sorted.size % 2 == 0) (sorted[mid - 1] + sorted[mid]) / 2f else sorted[mid]
        return median.coerceIn(60f, 190f)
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

    // v5: replaces v4's `i % 4 == 0` with two strategies, preferring the grid-aware one:
    //  - When a beat-grid phase was established (see estimateBeatGridPhase), every bass
    //    onset's absolute beat index is known: round((t - phase) / beatPeriodMs). Bucketing
    //    onsets by beatIndex % 4 gives four residue classes, one of which is "beat 1 of the
    //    bar" for the *whole track*. In real 4/4 material the kick pattern accents the
    //    downbeat far more consistently than beats 2/3/4, so summing onset strength per
    //    residue class and picking the strongest class is a genuine proxy for which class is
    //    actually bar-1 -- and it's applied uniformly for the whole song, rather than
    //    restarting the count at whatever onset happened to be detected first. That's what
    //    made v4's naive modulo fragile: a pickup note before the first full bar, or a single
    //    missed onset anywhere earlier in the track, silently shifted every downbeat after it
    //    by one position.
    //  - When no reliable phase could be established (sparse, syncopated, rubato, or simply
    //    too few onsets -- see the concentration check in estimateBeatGridPhase), fall back to
    //    positional grouping like v4, but still pick the *strongest* onset within each group of
    //    4 instead of blindly the first. That's a strictly better approximation than v4 even
    //    without a grid, and a safe degrade path for material the grid logic can't help with.
    private fun markDownbeats(events: MutableList<HapticEvent>, beatPeriodMs: Float, phase: Float?) {
        val bassIndices = events.indices.filter { events[it].band == HapticBand.BASS }
            .sortedBy { events[it].timeMs }
        if (bassIndices.isEmpty()) return

        if (phase != null && beatPeriodMs > 0f) {
            val classStrength = FloatArray(4)
            val classMembers = Array(4) { mutableListOf<Int>() }
            for (idx in bassIndices) {
                val beatIndex = round((events[idx].timeMs - phase) / beatPeriodMs).toInt()
                // Kotlin's `%` keeps the sign of the dividend, so a negative beatIndex (an
                // onset that landed before the grid's phase-0 reference point) needs the
                // extra `+ 4) % 4` to fold back into [0, 3] instead of yielding -1..-3.
                val residue = ((beatIndex % 4) + 4) % 4
                classStrength[residue] += events[idx].strength
                classMembers[residue].add(idx)
            }
            val downbeatClass = (0..3).maxByOrNull { classStrength[it] } ?: 0
            for (idx in classMembers[downbeatClass]) {
                events[idx] = events[idx].copy(isDownbeat = true)
            }
        } else {
            var i = 0
            while (i < bassIndices.size) {
                val group = bassIndices.subList(i, min(i + 4, bassIndices.size))
                val strongestIdx = group.maxByOrNull { events[it].strength } ?: group.first()
                events[strongestIdx] = events[strongestIdx].copy(isDownbeat = true)
                i += 4
            }
        }
    }

    // v5: establishes *where* the beat grid sits in time, not just how long a beat is.
    // Autocorrelation (estimateBpm/estimateBpmWithDrift) only gives the period; it's phase-blind
    // by construction (it correlates the signal with a *shifted copy of itself*, so any
    // consistent phase offset cancels out). To quantize onsets onto a grid we also need the
    // offset -- the actual point in time a "beat" grid line falls on.
    //
    // Approach: fold every onset's timestamp into its residual position within one beat period
    // (timeMs mod beatPeriodMs), which is a value on a *circle* (0 and beatPeriodMs are the same
    // point, wrapping around) -- so a plain arithmetic mean would be wrong (e.g. residuals
    // clustered right around the wraparound point, like 2ms and 998ms out of a 1000ms period,
    // average to 500ms, exactly the wrong answer). Circular statistics handle this correctly:
    // map each residual onto the unit circle as an angle, take the (strength-weighted) mean of
    // those unit vectors, and convert the resulting angle back into a time offset. The strongest,
    // most rhythmically consistent onsets dominate the estimate, which is exactly "the
    // strongest/most consistent onset cluster's phase" the grid should be built from.
    private fun estimateBeatGridPhase(events: List<HapticEvent>, beatPeriodMs: Float): Float? {
        if (events.isEmpty() || beatPeriodMs <= 0f) return null
        var sumCos = 0.0
        var sumSin = 0.0
        var totalWeight = 0.0
        for (ev in events) {
            val residual = ev.timeMs.toFloat() % beatPeriodMs
            val theta = 2.0 * PI * (residual / beatPeriodMs)
            // Louder hits are more reliable indicators of true beat placement than quiet ones
            // that barely cleared the onset threshold, so weight the circular mean by strength.
            // The coerceAtLeast keeps every onset contributing at least a small amount (avoids a
            // zero-weight point silently vanishing from the estimate if strength were ever 0).
            val weight = ev.strength.toDouble().coerceAtLeast(0.01)
            sumCos += weight * cos(theta)
            sumSin += weight * sin(theta)
            totalWeight += weight
        }
        if (totalWeight <= 0.0) return null

        val meanCos = sumCos / totalWeight
        val meanSin = sumSin / totalWeight
        // Resultant vector length: 1.0 = every onset lands on the same phase (a tight,
        // mechanically consistent groove); 0.0 = phases are uniformly scattered around the
        // circle (no discernible grid -- free-tempo or too little material to tell). Below
        // GRID_PHASE_CONCENTRATION_MIN we deliberately refuse to guess a phase rather than lock
        // onto one the onsets themselves don't actually agree on.
        val concentration = sqrt(meanCos * meanCos + meanSin * meanSin)
        if (concentration < GRID_PHASE_CONCENTRATION_MIN) return null

        var phaseAngle = atan2(meanSin, meanCos)
        if (phaseAngle < 0.0) phaseAngle += 2.0 * PI
        return (phaseAngle / (2.0 * PI) * beatPeriodMs).toFloat()
    }

    // v5: snaps each bass onset onto the nearest beat-grid line established by
    // estimateBeatGridPhase, bounded so a genuinely syncopated hit isn't dragged onto the wrong
    // beat. Returns the (possibly unchanged) event list alongside the phase that was used, so
    // markDownbeats can reuse the same grid rather than re-deriving it.
    private fun quantizeToBeatGrid(bassEvents: List<HapticEvent>, bpm: Float): Pair<List<HapticEvent>, Float?> {
        if (bassEvents.isEmpty()) return bassEvents to null
        val beatPeriodMs = 60_000f / bpm
        val phase = estimateBeatGridPhase(bassEvents, beatPeriodMs) ?: return bassEvents to null

        val maxSnapMs = beatPeriodMs * GRID_SNAP_MAX_FRACTION
        val snapped = bassEvents.map { ev ->
            val periodsFromPhase = (ev.timeMs - phase) / beatPeriodMs
            val nearestGridTimeMs = phase + round(periodsFromPhase) * beatPeriodMs
            val delta = nearestGridTimeMs - ev.timeMs
            if (abs(delta) <= maxSnapMs) {
                // coerceAtLeast(0f): a very early onset snapping to a grid line that lands
                // slightly before t=0 (possible only when the onset itself is within
                // maxSnapMs of the start of the track) must not produce a negative timestamp.
                ev.copy(timeMs = nearestGridTimeMs.coerceAtLeast(0f).toLong())
            } else {
                // Outside the snap window -- treat as a real, deliberately syncopated hit and
                // leave its original (jittery but honest) timestamp alone.
                ev
            }
        }
        return snapped to phase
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

package com.pulse.haptics.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlin.coroutines.coroutineContext
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class DecodedAudio(val sampleRate: Int, val mono: FloatArray)

/**
 * Fully decodes an audio [Uri] to mono float PCM in [-1, 1] using the
 * platform MediaExtractor/MediaCodec, for offline beat analysis. This is
 * intentionally separate from the ExoPlayer pipeline used for actual
 * playback -- it runs once (then gets cached), not per-frame.
 *
 * The DSP that consumes this (see [BeatAnalyzer]) is cheap -- tens of
 * milliseconds even for a long song -- so decode is the real cost of
 * analysis, and it's CPU-bound software codec work. When [parallel] is set and
 * the song is longer than [MIN_SEGMENT_SONG_MS], it's split into a handful of
 * time-ranges and decoded concurrently on separate [MediaExtractor]/[MediaCodec]
 * instances (one per core, capped at [MAX_SEGMENTS]) instead of one long
 * sequential pass on a single core. Standard audio frames (AAC/MP3) are
 * independently decodable at any boundary, so this only changes how fast the
 * PCM is produced -- [BeatAnalyzer] itself, and therefore detection quality, is
 * untouched.
 *
 * [parallel] is left false for background/bulk callers (pre-warm worker, the
 * Experimental full-library sweep): several concurrent [MediaCodec] instances
 * would compete for the device's limited codec pool with the one ExoPlayer
 * needs for actual playback, stalling the song the user is trying to hear.
 * Only the foreground path -- where time-to-first-haptic is what's felt -- asks
 * for the parallel decode.
 */
object AudioDecoder {

    // Below this, splitting into concurrent segments costs more in codec-instance startup
    // overhead than it saves -- short clips already decode fast sequentially.
    private const val MIN_SEGMENT_SONG_MS = 20_000L

    // Comfortably covers seek-rounding to the previous sync frame plus any codec priming --
    // generous headroom, not a hard requirement, since audio frames are independently
    // decodable. Far larger than the onset detector's own timing tolerances (180ms bass
    // refractory, a 15%-of-beat-period grid-snap window), so any seam here is invisible
    // downstream.
    private const val SEGMENT_OVERLAP_MS = 300L
    private const val MAX_SEGMENTS = 4

    /**
     * Fully decodes [uri] to mono PCM. [songDurationMs] is the already-known song length
     * (from the library scan), used to plan concurrent segments without a second format
     * probe. [parallel] enables the concurrent multi-segment decode (see the class doc for
     * why it defaults off).
     *
     * Suspends (rather than blocking outright) so that a cancelled parent coroutine -- e.g.
     * the user skipping to the next song mid-analysis -- can interrupt the decode loop
     * promptly instead of always running to completion.
     */
    suspend fun decode(
        context: Context,
        uri: Uri,
        songDurationMs: Long,
        parallel: Boolean = false,
    ): DecodedAudio? {
        val segmentCount = when {
            !parallel -> 1
            songDurationMs < MIN_SEGMENT_SONG_MS -> 1
            else -> min(MAX_SEGMENTS, Runtime.getRuntime().availableProcessors())
        }

        if (segmentCount <= 1) {
            return decodeRange(context, uri, seekStartMs = 0L, trimStartMs = 0L, trimEndMs = null)
        }

        return coroutineScope {
            val segmentDurationMs = songDurationMs / segmentCount
            val deferreds = (0 until segmentCount).map { i ->
                val trimStartMs = i * segmentDurationMs
                val trimEndMs = if (i == segmentCount - 1) null else (i + 1) * segmentDurationMs
                // First segment starts exactly at 0 -- no seek needed, and no overlap to trim.
                val seekStartMs = if (i == 0) 0L else (trimStartMs - SEGMENT_OVERLAP_MS).coerceAtLeast(0L)
                async(Dispatchers.Default) {
                    decodeRange(context, uri, seekStartMs, trimStartMs, trimEndMs)
                }
            }
            val results = deferreds.awaitAll()
            if (results.any { it == null }) return@coroutineScope null

            val parts = results.filterNotNull()
            val sampleRate = parts.first().sampleRate
            val merged = FloatArray(parts.sumOf { it.mono.size })
            var offset = 0
            for (part in parts) {
                part.mono.copyInto(merged, offset)
                offset += part.mono.size
            }
            DecodedAudio(sampleRate, merged)
        }
    }

    /**
     * Decodes one time-range of [uri]: seeks to [seekStartMs] (0 = no seek), then emits only
     * the samples in [[trimStartMs], [trimEndMs]) -- the gap between [seekStartMs] and
     * [trimStartMs] is overlap decoded and discarded purely to let the codec settle past any
     * seek-rounding/priming artifact before the range we actually want starts. `trimEndMs ==
     * null` means decode to genuine end-of-stream (used for the whole-file and last-segment
     * cases, so the tail of a song is never truncated by a duration estimate that's slightly
     * off).
     */
    private suspend fun decodeRange(
        context: Context,
        uri: Uri,
        seekStartMs: Long,
        trimStartMs: Long,
        trimEndMs: Long?,
    ): DecodedAudio? {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            val trackIndex = selectAudioTrack(extractor) ?: return null
            val format = extractor.getTrackFormat(trackIndex)
            extractor.selectTrack(trackIndex)
            if (seekStartMs > 0L) {
                // PREVIOUS_SYNC (not CLOSEST_SYNC): guarantees landing at or before the seek
                // target, so the overlap window is never eaten by a seek that rounds *past*
                // trimStart. CLOSEST_SYNC could round up to a sync frame after trimStart when
                // sync frames are sparser than SEGMENT_OVERLAP_MS, leaving the gap between the
                // previous segment's end and this segment's first emitted frame undecoded.
                extractor.seekTo(seekStartMs * 1000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            }

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val trimStartUs = trimStartMs * 1000L
            val trimEndUs = trimEndMs?.let { it * 1000L }

            val codec = MediaCodec.createDecoderByType(mime)
            try {
                codec.configure(format, null, null, 0)
                codec.start()

                val output = FloatList()
                val bufferInfo = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false

                while (!outputDone) {
                    // Cooperative cancellation: each outer pass already costs up to ~20ms
                    // (two 10ms dequeue timeouts), so checking here is cheap relative to the
                    // loop body but still catches a cancelled parent (e.g. song-skip) quickly
                    // instead of decoding the rest of a range nobody wants anymore.
                    coroutineContext.ensureActive()

                    if (!inputDone) {
                        val inIndex = codec.dequeueInputBuffer(10_000)
                        if (inIndex >= 0) {
                            val inBuffer = codec.getInputBuffer(inIndex)!!
                            val sampleSize = extractor.readSampleData(inBuffer, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIndex, 0, sampleSize, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }

                    var outIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                    while (outIndex >= 0) {
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                        if (bufferInfo.size > 0) {
                            val outBuffer = codec.getOutputBuffer(outIndex)!!
                            outBuffer.order(ByteOrder.LITTLE_ENDIAN)
                            outBuffer.position(bufferInfo.offset)
                            outBuffer.limit(bufferInfo.offset + bufferInfo.size)
                            val reachedTrimEnd = appendPcm16ToMono(
                                buffer = outBuffer,
                                channelCount = channelCount,
                                sampleRate = sampleRate,
                                bufferStartUs = bufferInfo.presentationTimeUs,
                                trimStartUs = trimStartUs,
                                trimEndUs = trimEndUs,
                                out = output,
                            )
                            if (reachedTrimEnd) outputDone = true
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if (outputDone) break
                        outIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000)
                    }
                }

                return DecodedAudio(sampleRate, output.toFloatArray())
            } finally {
                try { codec.stop() } catch (_: Exception) { /* not started, or already in error state */ }
                codec.release()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        } finally {
            extractor.release()
        }
    }

    private fun selectAudioTrack(extractor: MediaExtractor): Int? {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME)
            if (mime?.startsWith("audio/") == true) return i
        }
        return null
    }

    /**
     * Converts one decoded buffer to mono float samples, keeping only samples whose
     * timestamp falls in [[trimStartUs], [trimEndUs]). Returns true once a sample at or past
     * [trimEndUs] is reached (signaling the caller to stop decoding this range) -- false if
     * the whole buffer was consumed without reaching it (including when [trimEndUs] is null).
     */
    private fun appendPcm16ToMono(
        buffer: ByteBuffer,
        channelCount: Int,
        sampleRate: Int,
        bufferStartUs: Long,
        trimStartUs: Long,
        trimEndUs: Long?,
        out: FloatList,
    ): Boolean {
        val shortBuffer = buffer.asShortBuffer()
        val frameCount = shortBuffer.remaining() / channelCount
        val usPerFrame = 1_000_000.0 / sampleRate
        for (i in 0 until frameCount) {
            val frameTimeUs = bufferStartUs + (i * usPerFrame).toLong()
            if (frameTimeUs < trimStartUs) continue
            if (trimEndUs != null && frameTimeUs >= trimEndUs) return true
            var sum = 0
            for (c in 0 until channelCount) sum += shortBuffer.get(i * channelCount + c)
            out.add((sum / channelCount) / 32768f)
        }
        return false
    }
}

/** Minimal growable float buffer -- avoids boxing overhead of ArrayList<Float> for long tracks. */
private class FloatList(initialCapacity: Int = 1 shl 20) {
    private var data = FloatArray(initialCapacity)
    var size = 0
        private set

    fun add(value: Float) {
        if (size == data.size) data = data.copyOf(data.size * 2)
        data[size++] = value
    }

    fun toFloatArray(): FloatArray = data.copyOf(size)
}

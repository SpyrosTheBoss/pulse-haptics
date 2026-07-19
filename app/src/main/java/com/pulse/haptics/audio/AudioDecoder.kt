package com.pulse.haptics.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class DecodedAudio(val sampleRate: Int, val mono: FloatArray)

/**
 * Fully decodes an audio [Uri] to mono float PCM in [-1, 1] using the
 * platform MediaExtractor/MediaCodec, for offline beat analysis. This is
 * intentionally separate from the ExoPlayer pipeline used for actual
 * playback -- it runs once (then gets cached), not per-frame.
 */
object AudioDecoder {

    /**
     * Decodes at most [maxDurationMs] of audio (0 = whole file).
     *
     * Suspends (rather than blocking outright) so that a cancelled parent
     * coroutine -- e.g. the user skipping to the next song mid-analysis --
     * can interrupt the decode loop promptly instead of always running to
     * completion. Callers already invoke this from a suspend context
     * (`withContext(Dispatchers.IO) { ... }`), so the call syntax is unchanged.
     */
    suspend fun decode(context: Context, uri: Uri, maxDurationMs: Long = 0L): DecodedAudio? {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            val trackIndex = selectAudioTrack(extractor) ?: return null
            val format = extractor.getTrackFormat(trackIndex)
            extractor.selectTrack(trackIndex)

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val maxSamples = if (maxDurationMs > 0) {
                (sampleRate.toLong() * maxDurationMs / 1000L).toInt()
            } else {
                Int.MAX_VALUE
            }

            val codec = MediaCodec.createDecoderByType(mime)
            try {
                codec.configure(format, null, null, 0)
                codec.start()

                val output = FloatList()
                val bufferInfo = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false

                while (!outputDone && output.size < maxSamples) {
                    // Cooperative cancellation: each outer pass already costs up to ~20ms
                    // (two 10ms dequeue timeouts), so checking here is cheap relative to the
                    // loop body but still catches a cancelled parent (e.g. song-skip) quickly
                    // instead of decoding the rest of a file nobody wants anymore.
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
                            appendPcm16ToMono(outBuffer, channelCount, output, maxSamples)
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if (outputDone || output.size >= maxSamples) break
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

    private fun appendPcm16ToMono(buffer: ByteBuffer, channelCount: Int, out: FloatList, cap: Int) {
        val shortBuffer = buffer.asShortBuffer()
        val frameCount = shortBuffer.remaining() / channelCount
        var i = 0
        while (i < frameCount && out.size < cap) {
            var sum = 0
            for (c in 0 until channelCount) sum += shortBuffer.get(i * channelCount + c)
            out.add((sum / channelCount) / 32768f)
            i++
        }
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

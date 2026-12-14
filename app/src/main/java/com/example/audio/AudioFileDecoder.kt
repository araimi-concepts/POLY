package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.Log
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.roundToInt

private const val TAG = "AudioFileDecoder"

data class DecodedAudioResult(
    val samples: FloatArray,
    val sampleRate: Int,
    val durationMs: Long,
    val peaks: List<Float>
)

object AudioFileDecoder {

    fun decodeUri(context: Context, uri: Uri): DecodedAudioResult? {
        return try {
            val mime = context.contentResolver.getType(uri).orEmpty()
            if (mime.contains("wav", ignoreCase = true) || uri.toString().endsWith(".wav", ignoreCase = true)) {
                decodeWav(context, uri) ?: decodeWithMediaCodec(context, uri)
            } else {
                decodeWithMediaCodec(context, uri)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode audio URI: $uri", e)
            null
        }
    }

    private fun decodeWav(context: Context, uri: Uri): DecodedAudioResult? {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        if (bytes.size < 44) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        if (bytes[0].toInt().toChar() != 'R' || bytes[1].toInt().toChar() != 'I') return null

        var offset = 12
        var channels = 1
        var sr = 44100
        var bitsPerSample = 16
        var dataStart = -1
        var dataSize = 0

        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val chunkSize = buf.getInt(offset + 4)
            if (chunkId == "fmt ") {
                channels = buf.getShort(offset + 10).toInt().coerceAtLeast(1)
                sr = buf.getInt(offset + 12).coerceAtLeast(8000)
                bitsPerSample = buf.getShort(offset + 22).toInt()
            } else if (chunkId == "data") {
                dataStart = offset + 8
                dataSize = chunkSize.coerceAtMost(bytes.size - dataStart)
                break
            }
            offset += 8 + chunkSize + (chunkSize and 1)
        }
        if (dataStart < 0 || dataSize <= 0) return null

        val bytesPerFrame = (bitsPerSample / 8) * channels
        if (bytesPerFrame <= 0) return null
        val frameCount = (dataSize / bytesPerFrame).coerceAtMost(sr * 30) // max 30s loop
        val mono = FloatArray(frameCount)

        for (i in 0 until frameCount) {
            var sum = 0f
            for (c in 0 until channels) {
                val pos = dataStart + i * bytesPerFrame + c * (bitsPerSample / 8)
                val sample = when (bitsPerSample) {
                    8 -> ((bytes[pos].toInt() and 0xFF) - 128) / 128f
                    16 -> buf.getShort(pos) / 32768f
                    24 -> {
                        val b0 = bytes[pos].toInt() and 0xFF
                        val b1 = bytes[pos + 1].toInt() and 0xFF
                        val b2 = bytes[pos + 2].toInt()
                        ((b2 shl 16) or (b1 shl 8) or b0) / 8388608f
                    }
                    32 -> buf.getInt(pos) / 2147483648f
                    else -> 0f
                }
                sum += sample
            }
            mono[i] = (sum / channels).coerceIn(-1f, 1f)
        }

        val resampled = resampleTo44100(mono, sr)
        val durationMs = (resampled.size * 1000L) / SampleBufferStore.BASE_SAMPLE_RATE
        return DecodedAudioResult(
            samples = resampled,
            sampleRate = SampleBufferStore.BASE_SAMPLE_RATE,
            durationMs = durationMs,
            peaks = SampleBufferStore.computeWaveformPeaks(resampled, 64)
        )
    }

    private fun decodeWithMediaCodec(context: Context, uri: Uri): DecodedAudioResult? {
        val extractor = MediaExtractor()
        extractor.setDataSource(context, uri, null)
        var trackIndex = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio/")) {
                trackIndex = i
                format = f
                break
            }
        }
        if (trackIndex < 0 || format == null) {
            extractor.release()
            return null
        }

        extractor.selectTrack(trackIndex)
        val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
        val srcSampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) format.getInteger(MediaFormat.KEY_SAMPLE_RATE) else 44100
        val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(MediaFormat.KEY_CHANNEL_COUNT) else 1

        val codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        val pcmBytes = ByteArrayOutputStream()
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        val maxBytes = srcSampleRate * channels * 2 * 25 // up to 25 seconds

        while (!outputDone && pcmBytes.size() < maxBytes) {
            if (!inputDone) {
                val inIdx = codec.dequeueInputBuffer(5000)
                if (inIdx >= 0) {
                    val inBuf = codec.getInputBuffer(inIdx)
                    if (inBuf != null) {
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
            }

            val outIdx = codec.dequeueOutputBuffer(info, 5000)
            if (outIdx >= 0) {
                val outBuf = codec.getOutputBuffer(outIdx)
                if (outBuf != null && info.size > 0) {
                    val chunk = ByteArray(info.size)
                    outBuf.position(info.offset)
                    outBuf.get(chunk)
                    pcmBytes.write(chunk)
                }
                codec.releaseOutputBuffer(outIdx, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    outputDone = true
                }
            }
        }

        codec.stop()
        codec.release()
        extractor.release()

        val raw = pcmBytes.toByteArray()
        if (raw.isEmpty()) return null
        val shortBuf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val totalShorts = shortBuf.remaining()
        val frameCount = totalShorts / channels.coerceAtLeast(1)
        val mono = FloatArray(frameCount)
        for (i in 0 until frameCount) {
            var sum = 0f
            for (c in 0 until channels) {
                sum += shortBuf.get(i * channels + c) / 32768f
            }
            mono[i] = (sum / channels).coerceIn(-1f, 1f)
        }

        val resampled = resampleTo44100(mono, srcSampleRate)
        val durationMs = (resampled.size * 1000L) / SampleBufferStore.BASE_SAMPLE_RATE
        return DecodedAudioResult(
            samples = resampled,
            sampleRate = SampleBufferStore.BASE_SAMPLE_RATE,
            durationMs = durationMs,
            peaks = SampleBufferStore.computeWaveformPeaks(resampled, 64)
        )
    }

    private fun resampleTo44100(input: FloatArray, srcRate: Int): FloatArray {
        if (srcRate == SampleBufferStore.BASE_SAMPLE_RATE || input.isEmpty()) return input
        val ratio = srcRate.toDouble() / SampleBufferStore.BASE_SAMPLE_RATE.toDouble()
        val outLen = (input.size / ratio).roundToInt().coerceAtLeast(1)
        return FloatArray(outLen) { i ->
            val srcPos = i * ratio
            val idx0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val idx1 = (idx0 + 1).coerceIn(0, input.lastIndex)
            val frac = (srcPos - idx0).toFloat()
            input[idx0] * (1f - frac) + input[idx1] * frac
        }
    }
}

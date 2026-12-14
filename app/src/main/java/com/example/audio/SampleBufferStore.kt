package com.example.audio

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Thread-safe in-memory PCM sample buffer store (mono FloatArray at 44100 Hz).
 * Holds imported WAV/MP3 samples and microphone-recorded loops.
 */
object SampleBufferStore {
    const val BASE_SAMPLE_RATE = 44100
    private val buffers = ConcurrentHashMap<String, FloatArray>()

    fun putSample(id: String, samples: FloatArray) {
        buffers[id] = samples
    }

    fun getSample(id: String?): FloatArray? {
        if (id == null) return null
        return buffers[id]
    }

    fun removeSample(id: String) {
        buffers.remove(id)
    }

    fun clearAll() {
        buffers.clear()
    }

    fun computeWaveformPeaks(samples: FloatArray, binCount: Int = 64): List<Float> {
        if (samples.isEmpty() || binCount <= 0) return List(binCount.coerceAtLeast(1)) { 0.1f }
        val step = (samples.size / binCount).coerceAtLeast(1)
        val peaks = MutableList(binCount) { 0f }
        var maxPeak = 0.001f
        for (b in 0 until binCount) {
            val start = b * step
            val end = ((b + 1) * step).coerceAtMost(samples.size)
            var peak = 0f
            for (i in start until end) {
                val a = abs(samples[i])
                if (a > peak) peak = a
            }
            peaks[b] = peak
            if (peak > maxPeak) maxPeak = peak
        }
        return peaks.map { (it / maxPeak).coerceIn(0.08f, 1f) }
    }
}

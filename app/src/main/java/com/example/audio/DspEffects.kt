package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

class BiquadFilter {
    private var b0 = 1f
    private var b1 = 0f
    private var b2 = 0f
    private var a1 = 0f
    private var a2 = 0f

    private var x1L = 0f
    private var x2L = 0f
    private var y1L = 0f
    private var y2L = 0f

    private var x1R = 0f
    private var x2R = 0f
    private var y1R = 0f
    private var y2R = 0f

    fun setLowPass(sampleRate: Float, cutoffHz: Float, q: Float = 0.707f) {
        val freq = cutoffHz.coerceIn(30f, sampleRate * 0.45f)
        val omega = (2.0 * PI * freq / sampleRate).toFloat()
        val sn = sin(omega)
        val cs = cos(omega)
        val alpha = sn / (2f * q.coerceIn(0.3f, 8f))
        val a0 = 1f + alpha
        b0 = ((1f - cs) * 0.5f) / a0
        b1 = (1f - cs) / a0
        b2 = b0
        a1 = (-2f * cs) / a0
        a2 = (1f - alpha) / a0
    }

    fun setLowShelf(sampleRate: Float, freqHz: Float, gainDb: Float) {
        if (abs(gainDb) < 0.1f) {
            setBypass()
            return
        }
        val a = 10f.pow(gainDb / 40f)
        val omega = (2.0 * PI * freqHz / sampleRate).toFloat()
        val sn = sin(omega)
        val cs = cos(omega)
        val beta = sqrt(a) * 1.4142f
        val a0 = (a + 1f) + (a - 1f) * cs + beta * sn
        b0 = (a * ((a + 1f) - (a - 1f) * cs + beta * sn)) / a0
        b1 = (2f * a * ((a - 1f) - (a + 1f) * cs)) / a0
        b2 = (a * ((a + 1f) - (a - 1f) * cs - beta * sn)) / a0
        a1 = (-2f * ((a - 1f) + (a + 1f) * cs)) / a0
        a2 = ((a + 1f) + (a - 1f) * cs - beta * sn) / a0
    }

    fun setHighShelf(sampleRate: Float, freqHz: Float, gainDb: Float) {
        if (abs(gainDb) < 0.1f) {
            setBypass()
            return
        }
        val a = 10f.pow(gainDb / 40f)
        val omega = (2.0 * PI * freqHz / sampleRate).toFloat()
        val sn = sin(omega)
        val cs = cos(omega)
        val beta = sqrt(a) * 1.4142f
        val a0 = (a + 1f) - (a - 1f) * cs + beta * sn
        b0 = (a * ((a + 1f) + (a - 1f) * cs + beta * sn)) / a0
        b1 = (-2f * a * ((a - 1f) + (a + 1f) * cs)) / a0
        b2 = (a * ((a + 1f) + (a - 1f) * cs - beta * sn)) / a0
        a1 = (2f * ((a - 1f) - (a + 1f) * cs)) / a0
        a2 = ((a + 1f) - (a - 1f) * cs - beta * sn) / a0
    }

    fun setPeakingEq(sampleRate: Float, freqHz: Float, gainDb: Float, q: Float = 1.0f) {
        if (abs(gainDb) < 0.1f) {
            setBypass()
            return
        }
        val a = 10f.pow(gainDb / 40f)
        val omega = (2.0 * PI * freqHz / sampleRate).toFloat()
        val sn = sin(omega)
        val cs = cos(omega)
        val alpha = sn / (2f * q)
        val a0 = 1f + alpha / a
        b0 = (1f + alpha * a) / a0
        b1 = (-2f * cs) / a0
        b2 = (1f - alpha * a) / a0
        a1 = (-2f * cs) / a0
        a2 = (1f - alpha / a) / a0
    }

    fun setBypass() {
        b0 = 1f; b1 = 0f; b2 = 0f; a1 = 0f; a2 = 0f
    }

    fun processLeft(x: Float): Float {
        val y = b0 * x + b1 * x1L + b2 * x2L - a1 * y1L - a2 * y2L
        x2L = x1L; x1L = x; y2L = y1L; y1L = y
        return y
    }

    fun processRight(x: Float): Float {
        val y = b0 * x + b1 * x1R + b2 * x2R - a1 * y1R - a2 * y2R
        x2R = x1R; x1R = x; y2R = y1R; y1R = y
        return y
    }
}

class ThreeBandEq(private val sampleRate: Float) {
    private val lowShelf = BiquadFilter()
    private val midPeak = BiquadFilter()
    private val highShelf = BiquadFilter()
    private var lastLow = Float.NaN
    private var lastMid = Float.NaN
    private var lastHigh = Float.NaN
    private var isBypassed = true

    fun update(lowDb: Float, midDb: Float, highDb: Float) {
        if (lowDb == lastLow && midDb == lastMid && highDb == lastHigh) return
        if (abs(lowDb) < 0.1f && abs(midDb) < 0.1f && abs(highDb) < 0.1f) {
            isBypassed = true
            lastLow = lowDb; lastMid = midDb; lastHigh = highDb
            return
        }
        isBypassed = false
        if (lowDb != lastLow) {
            lowShelf.setLowShelf(sampleRate, 140f, lowDb)
            lastLow = lowDb
        }
        if (midDb != lastMid) {
            midPeak.setPeakingEq(sampleRate, 1100f, midDb, 0.9f)
            lastMid = midDb
        }
        if (highDb != lastHigh) {
            highShelf.setHighShelf(sampleRate, 6200f, highDb)
            lastHigh = highDb
        }
    }

    fun processLeft(input: Float): Float {
        if (isBypassed) return input
        var s = lowShelf.processLeft(input)
        s = midPeak.processLeft(s)
        return highShelf.processLeft(s)
    }

    fun processRight(input: Float): Float {
        if (isBypassed) return input
        var s = lowShelf.processRight(input)
        s = midPeak.processRight(s)
        return highShelf.processRight(s)
    }
}

class StereoDelay(sampleRate: Float) {
    private val maxSamples = (sampleRate * 2.0f).toInt()
    private val bufferL = FloatArray(maxSamples)
    private val bufferR = FloatArray(maxSamples)
    private var writeIdx = 0

    var outL = 0f
        private set
    var outR = 0f
        private set

    fun processInPlace(inL: Float, inR: Float, delaySamples: Int, feedback: Float, mix: Float) {
        if (mix <= 0.005f) {
            outL = inL
            outR = inR
            return
        }
        val d = delaySamples.coerceIn(64, maxSamples - 1)
        var readIdxL = writeIdx - d
        if (readIdxL < 0) readIdxL += maxSamples
        val dR = (d * 3 shr 2).coerceIn(64, maxSamples - 1)
        var readIdxR = writeIdx - dR
        if (readIdxR < 0) readIdxR += maxSamples

        val delayedL = bufferL[readIdxL]
        val delayedR = bufferR[readIdxR]

        val fb = feedback.coerceIn(0f, 0.72f)
        bufferL[writeIdx] = (inL + delayedR * fb).coerceIn(-2f, 2f)
        bufferR[writeIdx] = (inR + delayedL * fb).coerceIn(-2f, 2f)

        var nextWrite = writeIdx + 1
        if (nextWrite >= maxSamples) nextWrite = 0
        writeIdx = nextWrite
        val wet = mix.coerceIn(0f, 1f)
        outL = inL + delayedL * wet
        outR = inR + delayedR * wet
    }

    fun process(inL: Float, inR: Float, delaySamples: Int, feedback: Float, mix: Float): Pair<Float, Float> {
        processInPlace(inL, inR, delaySamples, feedback, mix)
        return Pair(outL, outR)
    }
}

class StereoReverb(sampleRate: Float) {
    private val scale = sampleRate / 44100f
    private val combDelaysL = intArrayOf(1116, 1188, 1277, 1356).map { (it * scale).toInt().coerceAtLeast(32) }
    private val combDelaysR = intArrayOf(1139, 1211, 1300, 1379).map { (it * scale).toInt().coerceAtLeast(32) }
    private val combsL = Array(4) { i -> FloatArray(combDelaysL[i]) }
    private val combsR = Array(4) { i -> FloatArray(combDelaysR[i]) }
    private val combSizesL = IntArray(4) { i -> combsL[i].size }
    private val combSizesR = IntArray(4) { i -> combsR[i].size }
    private val combIdxL = IntArray(4)
    private val combIdxR = IntArray(4)
    private val dampStateL = FloatArray(4)
    private val dampStateR = FloatArray(4)

    private val allpassL = FloatArray((556 * scale).toInt().coerceAtLeast(32))
    private val allpassR = FloatArray((579 * scale).toInt().coerceAtLeast(32))
    private val apSizeL = allpassL.size
    private val apSizeR = allpassR.size
    private var apIdxL = 0
    private var apIdxR = 0

    var outL = 0f
        private set
    var outR = 0f
        private set

    fun processInPlace(inL: Float, inR: Float, mix: Float) {
        if (mix <= 0.005f) {
            outL = inL
            outR = inR
            return
        }
        val input = (inL + inR) * 0.18f
        var accL = 0f
        var accR = 0f
        val feedback = 0.80f
        val damp = 0.28f

        for (i in 0 until 4) {
            val bufL = combsL[i]
            val idxL = combIdxL[i]
            val yL = bufL[idxL]
            val dsL = yL * 0.72f + dampStateL[i] * damp
            dampStateL[i] = dsL
            bufL[idxL] = input + dsL * feedback
            var nextL = idxL + 1
            if (nextL >= combSizesL[i]) nextL = 0
            combIdxL[i] = nextL
            accL += yL

            val bufR = combsR[i]
            val idxR = combIdxR[i]
            val yR = bufR[idxR]
            val dsR = yR * 0.72f + dampStateR[i] * damp
            dampStateR[i] = dsR
            bufR[idxR] = input + dsR * feedback
            var nextR = idxR + 1
            if (nextR >= combSizesR[i]) nextR = 0
            combIdxR[i] = nextR
            accR += yR
        }

        val apOutL = allpassL[apIdxL] - accL * 0.5f
        allpassL[apIdxL] = accL + apOutL * 0.5f
        var nApL = apIdxL + 1
        if (nApL >= apSizeL) nApL = 0
        apIdxL = nApL

        val apOutR = allpassR[apIdxR] - accR * 0.5f
        allpassR[apIdxR] = accR + apOutR * 0.5f
        var nApR = apIdxR + 1
        if (nApR >= apSizeR) nApR = 0
        apIdxR = nApR

        val wet = mix.coerceIn(0f, 1f) * 0.45f
        outL = inL + apOutL * wet
        outR = inR + apOutR * wet
    }

    fun process(inL: Float, inR: Float, mix: Float): Pair<Float, Float> {
        processInPlace(inL, inR, mix)
        return Pair(outL, outR)
    }
}

class StereoChorus(private val sampleRate: Float) {
    private val bufSize = (sampleRate * 0.05f).toInt().coerceAtLeast(256)
    private val bufL = FloatArray(bufSize)
    private val bufR = FloatArray(bufSize)
    private var writeIdx = 0
    private var lfoPhase = 0f

    var outL = 0f
        private set
    var outR = 0f
        private set

    fun processInPlace(inL: Float, inR: Float, mix: Float) {
        if (mix <= 0.01f) {
            outL = inL
            outR = inR
            return
        }
        bufL[writeIdx] = inL
        bufR[writeIdx] = inR

        lfoPhase += (1.1f / sampleRate)
        if (lfoPhase >= 1f) lfoPhase -= 1f

        val modL = 0.008f + 0.004f * sin(2f * PI.toFloat() * lfoPhase)
        val modR = 0.008f + 0.004f * cos(2f * PI.toFloat() * lfoPhase)

        val dL = (modL * sampleRate).toInt().coerceIn(2, bufSize - 2)
        val dR = (modR * sampleRate).toInt().coerceIn(2, bufSize - 2)

        var rIdxL = writeIdx - dL
        if (rIdxL < 0) rIdxL += bufSize
        var rIdxR = writeIdx - dR
        if (rIdxR < 0) rIdxR += bufSize

        val wetL = bufL[rIdxL]
        val wetR = bufR[rIdxR]

        var nextW = writeIdx + 1
        if (nextW >= bufSize) nextW = 0
        writeIdx = nextW
        val m = mix.coerceIn(0f, 0.8f) * 0.5f
        outL = inL * (1f - m * 0.4f) + wetL * m
        outR = inR * (1f - m * 0.4f) + wetR * m
    }

    fun process(inL: Float, inR: Float, mix: Float): Pair<Float, Float> {
        processInPlace(inL, inR, mix)
        return Pair(outL, outR)
    }
}

fun softClip(sample: Float, drive: Float): Float {
    if (drive <= 0.01f) return sample
    val gain = 1f + drive * 4.5f
    return tanh(sample * gain) / tanh(gain)
}

fun masterLimitSample(sample: Float, enabled: Boolean): Float {
    if (!enabled) return sample.coerceIn(-1f, 1f)
    val a = abs(sample)
    if (a <= 0.82f) return sample
    val sign = if (sample >= 0f) 1f else -1f
    return (sign * (0.82f + 0.16f * tanh((a - 0.82f) * 4.5f))).coerceIn(-0.98f, 0.98f)
}

fun masterLimit(sample: Float, enabled: Boolean): Pair<Float, Boolean> {
    val clipped = abs(sample) > 0.99f
    return Pair(masterLimitSample(sample, enabled), if (enabled) abs(sample) > 1.15f else clipped)
}

package com.example.audio

import com.example.model.DrumLane
import com.example.model.MelodicPreset
import com.example.model.SynthParams
import com.example.model.SynthWaveform
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

private const val TWO_PI = (2.0 * PI).toFloat()

fun midiToFreq(midi: Int): Float = 440f * 2f.pow((midi - 69) / 12f)

class ActiveSynthVoice(
    val trackId: String,
    val trackIndex: Int,
    val midiNote: Int,
    val velocity: Float,
    val durationSamples: Int,
    val sampleRate: Float,
    val params: SynthParams,
    val melodicPreset: MelodicPreset?,
    val pan: Float
) {
    private var ageSamples = 0
    private var phase1 = 0f
    private var phase2 = 0f
    private var modPhase = 0f
    private var lfoPhase = 0f
    private val baseFreq = midiToFreq(midiNote)
    private val detuneRatio = 2f.pow(params.detuneCents / 1200f)
    private val filter = BiquadFilter()
    private val attackSamples = ((params.attackMs / 1000f) * sampleRate).toInt().coerceAtLeast(32)
    private val decaySamples = ((params.decayMs / 1000f) * sampleRate).toInt().coerceAtLeast(64)
    private val releaseSamples = ((params.releaseMs / 1000f) * sampleRate).toInt().coerceAtLeast(128)
    private val totalSamples = durationSamples + releaseSamples
    private val leftGain = ((1f - pan).coerceIn(0f, 2f) * 0.5f).coerceAtLeast(0.15f)
    private val rightGain = ((1f + pan).coerceIn(0f, 2f) * 0.5f).coerceAtLeast(0.15f)

    var outL = 0f
        private set
    var outR = 0f
        private set
    var isFinished = false
        private set

    init {
        filter.setLowPass(sampleRate, params.cutoffHz, 0.7f + params.resonance * 3.5f)
    }

    fun renderInPlace() {
        if (isFinished || ageSamples >= totalSamples) {
            isFinished = true
            outL = 0f
            outR = 0f
            return
        }

        val env = when {
            ageSamples < attackSamples -> ageSamples.toFloat() / attackSamples
            ageSamples < durationSamples -> {
                val dProgress = (ageSamples - attackSamples).toFloat() / decaySamples
                if (dProgress >= 1f) params.sustain
                else 1f - (1f - params.sustain) * dProgress
            }
            else -> {
                val rProgress = (ageSamples - durationSamples).toFloat() / releaseSamples
                val levelAtRelease = if (durationSamples < attackSamples) {
                    durationSamples.toFloat() / attackSamples
                } else {
                    val dProgress = ((durationSamples - attackSamples).toFloat() / decaySamples).coerceAtMost(1f)
                    1f - (1f - params.sustain) * dProgress
                }
                (levelAtRelease * (1f - rProgress)).coerceAtLeast(0f)
            }
        }

        lfoPhase += params.lfoRateHz / sampleRate
        if (lfoPhase >= 1f) lfoPhase -= 1f
        val lfoVal = sin(TWO_PI * lfoPhase)
        val pitchMod = 1f + lfoVal * params.lfoDepth * 0.015f

        val f1 = baseFreq * pitchMod
        val f2 = baseFreq * detuneRatio * pitchMod

        phase1 += f1 / sampleRate
        if (phase1 >= 1f) phase1 -= 1f
        phase2 += f2 / sampleRate
        if (phase2 >= 1f) phase2 -= 1f

        val controlUpdate = (ageSamples and 31) == 0

        val raw = when (melodicPreset) {
            MelodicPreset.ELECTRIC_PIANO -> {
                val tSec = ageSamples / sampleRate
                modPhase += (f1 * 3f) / sampleRate
                if (modPhase >= 1f) modPhase -= 1f
                val bellDecay = exp(-tSec * 9.5f)
                val carrier = sin(TWO_PI * phase1 + 1.35f * bellDecay * sin(TWO_PI * modPhase))
                val warmth = sin(TWO_PI * phase1) * 0.45f
                val trem = 0.9f + 0.1f * lfoVal
                (carrier * 0.65f + warmth) * trem
            }
            MelodicPreset.GROOVY_BASS, MelodicPreset.SUB_BASS -> {
                val sub = sin(TWO_PI * phase1)
                val harm = sin(TWO_PI * phase1 * 2f) * 0.35f + (2f * phase1 - 1f) * 0.18f
                if (controlUpdate) {
                    val cutoff = if (melodicPreset == MelodicPreset.SUB_BASS) 420f else 1100f
                    filter.setLowPass(sampleRate, cutoff + env * 750f, 1.2f)
                }
                filter.processLeft(sub * 0.72f + harm)
            }
            MelodicPreset.ACOUSTIC_PIANO -> {
                val tSec = ageSamples / sampleRate
                val damp = exp(-tSec * 2.4f)
                sin(TWO_PI * phase1) * 0.6f +
                    sin(TWO_PI * phase1 * 2f) * 0.25f * damp +
                    sin(TWO_PI * phase1 * 3f) * 0.12f * exp(-tSec * 5f)
            }
            MelodicPreset.PLUCK_HARP, MelodicPreset.OUD_PLUCK -> {
                val tSec = ageSamples / sampleRate
                val brightness = exp(-tSec * 8f)
                val fundamental = sin(TWO_PI * phase1)
                val saw = (2f * phase1 - 1f)
                if (controlUpdate) {
                    filter.setLowPass(sampleRate, 600f + brightness * 3400f, 1.4f)
                }
                filter.processLeft(fundamental * 0.55f + saw * 0.45f * brightness)
            }
            MelodicPreset.ATMOSPHERIC_PAD -> {
                val v1 = sin(TWO_PI * phase1)
                val v2 = 2f * abs(2f * phase2 - 1f) - 1f
                if (controlUpdate) {
                    filter.setLowPass(sampleRate, params.cutoffHz + lfoVal * 320f, 0.8f)
                }
                filter.processLeft(v1 * 0.6f + v2 * 0.4f)
            }
            MelodicPreset.FUNK_CLAV, MelodicPreset.HOUSE_ORGAN -> {
                val organ = sin(TWO_PI * phase1) * 0.5f +
                    sin(TWO_PI * phase1 * 2f) * 0.3f +
                    sin(TWO_PI * phase1 * 4f) * 0.2f
                val snap = if (melodicPreset == MelodicPreset.FUNK_CLAV) (2f * phase1 - 1f) * 0.35f else 0f
                filter.processLeft(organ + snap)
            }
            MelodicPreset.SYNTHWAVE_BRASS -> {
                val saw1 = 2f * phase1 - 1f
                val saw2 = 2f * phase2 - 1f
                if (controlUpdate) {
                    filter.setLowPass(sampleRate, params.cutoffHz * (0.4f + 0.6f * env), 1.1f)
                }
                filter.processLeft((saw1 + saw2) * 0.5f)
            }
            else -> {
                val osc1 = oscSample(params.waveform, phase1)
                val osc2 = oscSample(params.waveform, phase2)
                if (controlUpdate) {
                    val dynCutoff = (params.cutoffHz * (0.45f + 0.55f * env) + lfoVal * params.lfoDepth * 900f)
                        .coerceIn(120f, 18000f)
                    filter.setLowPass(sampleRate, dynCutoff, 0.7f + params.resonance * 4f)
                }
                filter.processLeft((osc1 + osc2) * 0.5f)
            }
        }

        ageSamples++
        val out = tanh(raw * env * velocity * 0.42f)
        outL = out * leftGain
        outR = out * rightGain
    }

    fun renderSample(): Pair<Float, Float> {
        renderInPlace()
        return Pair(outL, outR)
    }

    private fun oscSample(waveform: SynthWaveform, phase: Float): Float = when (waveform) {
        SynthWaveform.SINE -> sin(TWO_PI * phase)
        SynthWaveform.TRIANGLE -> 2f * abs(2f * phase - 1f) - 1f
        SynthWaveform.SAW -> 2f * phase - 1f
        SynthWaveform.SQUARE -> if (phase < 0.5f) 0.7f else -0.7f
        SynthWaveform.FM_BELL -> {
            modPhase += (baseFreq * 2f) / sampleRate
            if (modPhase >= 1f) modPhase -= 1f
            sin(TWO_PI * phase + 0.9f * sin(TWO_PI * modPhase))
        }
    }
}

class ActiveDrumVoice(
    val trackId: String,
    val trackIndex: Int,
    val lane: DrumLane,
    val velocity: Float,
    val sampleRate: Float
) {
    private var ageSamples = 0
    private var phase = 0f
    private var phase2 = 0f
    private var hpPrevIn = 0f
    private var hpPrevOut = 0f
    var isFinished = false
        private set

    private val maxSamples = when (lane) {
        DrumLane.KICK -> (sampleRate * 0.36f).toInt()
        DrumLane.SNARE -> (sampleRate * 0.24f).toInt()
        DrumLane.CLAP -> (sampleRate * 0.28f).toInt()
        DrumLane.CLOSED_HAT -> (sampleRate * 0.08f).toInt()
        DrumLane.OPEN_HAT -> (sampleRate * 0.35f).toInt()
        DrumLane.PERC_1 -> (sampleRate * 0.25f).toInt()
        DrumLane.PERC_2 -> (sampleRate * 0.09f).toInt()
        DrumLane.CRASH -> (sampleRate * 0.95f).toInt()
    }

    fun renderSample(): Float {
        if (isFinished || ageSamples >= maxSamples) {
            isFinished = true
            return 0f
        }
        val t = ageSamples / sampleRate
        val noise = Random.nextFloat() * 2f - 1f
        val hpNoise = 0.85f * (hpPrevOut + noise - hpPrevIn)
        hpPrevIn = noise
        hpPrevOut = hpNoise

        val out = when (lane) {
            DrumLane.KICK -> {
                val freq = 48f + 125f * exp(-t * 36f)
                phase += freq / sampleRate
                val body = sin(TWO_PI * phase) * exp(-t * 9.5f)
                val click = noise * exp(-t * 180f) * 0.25f
                tanh((body * 1.15f + click) * 1.2f) * 0.85f
            }
            DrumLane.SNARE -> {
                val freq = 185f + 70f * exp(-t * 45f)
                phase += freq / sampleRate
                val tone = sin(TWO_PI * phase) * exp(-t * 20f) * 0.55f
                val snareNoise = hpNoise * exp(-t * 14f) * 0.65f
                (tone + snareNoise) * 0.72f
            }
            DrumLane.CLAP -> {
                val burst1 = if (t < 0.011f) 1f else 0f
                val burst2 = if (t in 0.011f..0.022f) 0.9f else 0f
                val burst3 = if (t in 0.022f..0.034f) 0.85f else 0f
                val tail = exp(-(t - 0.03f).coerceAtLeast(0f) * 14f)
                hpNoise * (burst1 + burst2 + burst3 + tail * 0.65f) * 0.52f
            }
            DrumLane.CLOSED_HAT -> {
                val env = exp(-t * 68f)
                hpNoise * env * 0.42f
            }
            DrumLane.OPEN_HAT -> {
                val env = exp(-t * 9.5f)
                phase += 420f / sampleRate
                val metallic = (if (phase % 1f < 0.5f) 1f else -1f) * 0.15f
                (hpNoise * 0.75f + metallic) * env * 0.42f
            }
            DrumLane.PERC_1 -> {
                val freq = 140f + 160f * exp(-t * 28f)
                phase += freq / sampleRate
                phase2 += (freq * 1.52f) / sampleRate
                val body = sin(TWO_PI * phase) * 0.7f + sin(TWO_PI * phase2) * 0.25f
                (body * exp(-t * 13f) + hpNoise * exp(-t * 90f) * 0.2f) * 0.65f
            }
            DrumLane.PERC_2 -> {
                phase += 680f / sampleRate
                (sin(TWO_PI * phase) * exp(-t * 52f) + hpNoise * exp(-t * 75f) * 0.35f) * 0.5f
            }
            DrumLane.CRASH -> {
                val env = exp(-t * 2.8f)
                (hpNoise * 0.85f + sin(TWO_PI * (ageSamples * 520f / sampleRate)) * 0.12f) * env * 0.45f
            }
        }
        ageSamples++
        return out * velocity
    }
}

class ActiveSampleVoice(
    val trackId: String,
    val trackIndex: Int,
    private val buffer: FloatArray,
    private val chopStart: Float,
    private val chopEnd: Float,
    private val pitchSemitones: Int,
    private val reversed: Boolean,
    private val velocity: Float,
    private val loop: Boolean = false
) {
    private val startIdx = (chopStart.coerceIn(0f, 0.95f) * buffer.size).toInt().coerceIn(0, (buffer.size - 1).coerceAtLeast(0))
    private val endIdx = (chopEnd.coerceIn(0.05f, 1f) * buffer.size).toInt().coerceIn(startIdx + 1, buffer.size)
    private var cursor = if (reversed) (endIdx - 1).toDouble() else startIdx.toDouble()
    private val rate = 2.0.pow(pitchSemitones / 12.0)
    var isFinished = false
        private set

    fun renderSample(): Float {
        if (isFinished || buffer.isEmpty() || endIdx <= startIdx) {
            isFinished = true
            return 0f
        }
        val idx0 = cursor.toInt().coerceIn(startIdx, endIdx - 1)
        val idx1 = (idx0 + 1).coerceIn(startIdx, endIdx - 1)
        val frac = (cursor - idx0).toFloat().coerceIn(0f, 1f)
        val s = buffer[idx0] * (1f - frac) + buffer[idx1] * frac

        if (reversed) {
            cursor -= rate
            if (cursor < startIdx) {
                if (loop) cursor = (endIdx - 1).toDouble() else isFinished = true
            }
        } else {
            cursor += rate
            if (cursor >= endIdx) {
                if (loop) cursor = startIdx.toDouble() else isFinished = true
            }
        }
        return s * velocity * 0.85f
    }
}

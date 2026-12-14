package com.example.audio

import com.example.model.DrumLane
import com.example.model.EffectParams
import com.example.model.InstrumentShape
import com.example.model.InstrumentTrack
import com.example.model.PolyProject
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

object OfflineAudioRenderer {

    fun renderProjectToWav(
        project: PolyProject,
        outputStream: OutputStream,
        sampleRate: Int = 44100,
        soloTrackId: String? = null,
        onProgress: (Float) -> Unit = {}
    ) {
        val totalBars = if (project.clips.isNotEmpty()) {
            project.clips.maxOf { it.startBar + it.lengthBars }.coerceIn(2, 32)
        } else {
            project.tracks.maxOfOrNull { it.loopBars }?.coerceIn(2, 16) ?: 4
        }

        val stepsPerBar = project.timeSignature.stepsPerBar
        val totalSteps = totalBars * stepsPerBar
        val bpm = project.bpm.coerceIn(40, 240)
        val baseSamplesPerStep = (sampleRate * 60.0) / (bpm * 4.0)
        val swingRatio = project.swing.coerceIn(0f, 0.75f)
        val totalSamples = (totalSteps * baseSamplesPerStep).toInt() + (sampleRate * 0.8f).toInt()

        val pcmBytes = renderPcmInterleaved(
            project = project,
            sampleRate = sampleRate,
            totalSteps = totalSteps,
            totalSamples = totalSamples,
            baseSamplesPerStep = baseSamplesPerStep,
            swingRatio = swingRatio,
            soloTrackId = soloTrackId,
            onProgress = onProgress
        )

        writeWavHeader(outputStream, pcmBytes.size, sampleRate, channels = 2, bitsPerSample = 16)
        outputStream.write(pcmBytes)
        outputStream.flush()
        onProgress(1f)
    }

    fun renderPcmInterleaved(
        project: PolyProject,
        sampleRate: Int,
        totalSteps: Int,
        totalSamples: Int,
        baseSamplesPerStep: Double,
        swingRatio: Float,
        soloTrackId: String? = null,
        onProgress: (Float) -> Unit = {}
    ): ByteArray {
        val synthVoices = mutableListOf<ActiveSynthVoice>()
        val drumVoices = mutableListOf<ActiveDrumVoice>()
        val sampleVoices = mutableListOf<ActiveSampleVoice>()
        val eqMap = HashMap<String, ThreeBandEq>()

        val reverb = StereoReverb(sampleRate.toFloat())
        val delay = StereoDelay(sampleRate.toFloat())
        val chorus = StereoChorus(sampleRate.toFloat())
        val masterFilter = BiquadFilter()
        val masterFx = project.tracks
            .firstOrNull { it.shape == InstrumentShape.HEXAGON && it.isPlaying && !it.mixer.muted }
            ?.effectParams ?: EffectParams(reverbMix = 0.22f, delayMix = 0.14f, chorusMix = 0.12f, driveAmount = 0.05f)
        masterFilter.setLowPass(sampleRate.toFloat(), masterFx.filterCutoffHz, 0.7f + masterFx.filterResonance * 2.5f)

        val stepsPerBar = project.timeSignature.stepsPerBar
        val anySoloed = soloTrackId != null || project.tracks.any { it.mixer.soloed && it.shape != InstrumentShape.HEXAGON }
        val out = ByteArrayOutputStream(totalSamples * 4)
        val frameBuf = ByteArray(4)

        var stepIdx = 0
        var nextStepSample = 0L

        for (samplePos in 0 until totalSamples) {
            if (stepIdx < totalSteps && samplePos >= nextStepSample) {
                val currentBar = stepIdx / stepsPerBar
                val stepInBar = stepIdx % stepsPerBar

                for (t in project.tracks) {
                    if (t.shape == InstrumentShape.HEXAGON) continue
                    if (soloTrackId != null && t.id != soloTrackId) continue
                    if (soloTrackId == null && !t.isPlaying) continue

                    var clipGain = 1f
                    if (project.clips.isNotEmpty() && soloTrackId == null) {
                        val clip = project.clips.firstOrNull {
                            it.trackId == t.id && currentBar >= it.startBar && currentBar < (it.startBar + it.lengthBars)
                        } ?: continue
                        val posInClip = currentBar - clip.startBar + stepInBar.toFloat() / stepsPerBar
                        val fadeIn = if (clip.fadeInBars > 0.05f && posInClip < clip.fadeInBars) (posInClip / clip.fadeInBars).coerceIn(0f, 1f) else 1f
                        val distFromEnd = clip.lengthBars - posInClip
                        val fadeOut = if (clip.fadeOutBars > 0.05f && distFromEnd < clip.fadeOutBars) (distFromEnd / clip.fadeOutBars).coerceIn(0f, 1f) else 1f
                        clipGain = fadeIn * fadeOut
                    }

                    when (t.shape) {
                        InstrumentShape.SQUARE -> {
                            val localStep = stepIdx % t.drumStepCount.coerceIn(1, 32)
                            t.drumSteps.filter { it.active && it.step == localStep }.forEach { ds ->
                                val lane = DrumLane.entries.getOrNull(ds.lane) ?: DrumLane.KICK
                                drumVoices.add(ActiveDrumVoice(t.id, 0, lane, (ds.velocity / 127f) * clipGain, sampleRate.toFloat()))
                            }
                        }
                        else -> {
                            val localStep = stepIdx % (t.loopBars.coerceIn(1, 16) * stepsPerBar)
                            val recBuf = SampleBufferStore.getSample(t.recordedSampleId ?: t.sampleParams.importedSampleId)
                            if (t.shape == InstrumentShape.CIRCLE && recBuf != null && localStep == 0) {
                                sampleVoices.add(
                                    ActiveSampleVoice(
                                        t.id, 0, recBuf, t.sampleParams.chopStart, t.sampleParams.chopEnd,
                                        t.sampleParams.pitchSemitones, t.sampleParams.reversed, clipGain
                                    )
                                )
                            } else {
                                t.notes.filter { it.startStep == localStep }.forEach { n ->
                                    val preset = if (t.shape != InstrumentShape.TRIANGLE) t.sampleParams.preset else null
                                    synthVoices.add(
                                        ActiveSynthVoice(
                                            t.id, 0, n.pitch, (n.velocity / 127f) * clipGain,
                                            (n.durationSteps.coerceAtLeast(1) * baseSamplesPerStep).toInt(),
                                            sampleRate.toFloat(), t.synthParams, preset, t.mixer.pan
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                stepIdx++
                val isOdd = (stepIdx % 2) == 1
                val stepDur = if (isOdd) baseSamplesPerStep * (1.0 + swingRatio * 0.45) else baseSamplesPerStep * (1.0 - swingRatio * 0.45)
                nextStepSample += stepDur.toLong().coerceAtLeast(128L)
            }

            val mixL = HashMap<String, Float>()
            val mixR = HashMap<String, Float>()

            val sIter = synthVoices.iterator()
            while (sIter.hasNext()) {
                val v = sIter.next()
                val (l, r) = v.renderSample()
                mixL[v.trackId] = (mixL[v.trackId] ?: 0f) + l
                mixR[v.trackId] = (mixR[v.trackId] ?: 0f) + r
                if (v.isFinished) sIter.remove()
            }
            val dIter = drumVoices.iterator()
            while (dIter.hasNext()) {
                val v = dIter.next()
                val s = v.renderSample()
                mixL[v.trackId] = (mixL[v.trackId] ?: 0f) + s
                mixR[v.trackId] = (mixR[v.trackId] ?: 0f) + s
                if (v.isFinished) dIter.remove()
            }
            val smpIter = sampleVoices.iterator()
            while (smpIter.hasNext()) {
                val v = smpIter.next()
                val s = v.renderSample()
                mixL[v.trackId] = (mixL[v.trackId] ?: 0f) + s
                mixR[v.trackId] = (mixR[v.trackId] ?: 0f) + s
                if (v.isFinished) smpIter.remove()
            }

            var dryL = 0f; var dryR = 0f
            var revL = 0f; var revR = 0f
            var delL = 0f; var delR = 0f

            for (t in project.tracks) {
                if (t.shape == InstrumentShape.HEXAGON) continue
                val inL = mixL[t.id] ?: 0f
                val inR = mixR[t.id] ?: 0f
                if (inL == 0f && inR == 0f) continue
                if (soloTrackId == null && (t.mixer.muted || (anySoloed && !t.mixer.soloed))) continue

                val eq = eqMap.getOrPut(t.id) { ThreeBandEq(sampleRate.toFloat()) }
                eq.update(t.mixer.eqLowDb, t.mixer.eqMidDb, t.mixer.eqHighDb)
                val pL = eq.processLeft(inL)
                val pR = eq.processRight(inR)
                val pan = t.mixer.pan.coerceIn(-1f, 1f)
                val outL = pL * t.mixer.volume * (1f - pan.coerceAtLeast(0f) * 0.7f)
                val outR = pR * t.mixer.volume * (1f + pan.coerceAtMost(0f) * 0.7f)
                dryL += outL; dryR += outR
                revL += outL * t.mixer.reverbSend; revR += outR * t.mixer.reverbSend
                delL += outL * t.mixer.delaySend; delR += outR * t.mixer.delaySend
            }

            var bL = softClip(dryL, masterFx.driveAmount)
            var bR = softClip(dryR, masterFx.driveAmount)
            val (cL, cR) = chorus.process(bL, bR, masterFx.chorusMix)
            val delaySamples = ((60f / project.bpm.coerceIn(40, 240)) * masterFx.delayBeats * sampleRate).toInt()
            val (dL, dR) = delay.process(cL + delL * 0.5f, cR + delR * 0.5f, delaySamples, 0.38f, masterFx.delayMix)
            val (rL, rR) = reverb.process(dL + revL * 0.65f, dR + revR * 0.65f, masterFx.reverbMix)
            bL = masterFilter.processLeft(rL) * project.masterVolume
            bR = masterFilter.processRight(rR) * project.masterVolume

            val (limL, _) = masterLimit(bL, project.masterLimiterEnabled)
            val (limR, _) = masterLimit(bR, project.masterLimiterEnabled)

            val sL = (limL * 32767f).toInt().coerceIn(-32768, 32767)
            val sR = (limR * 32767f).toInt().coerceIn(-32768, 32767)
            frameBuf[0] = (sL and 0xFF).toByte()
            frameBuf[1] = ((sL shr 8) and 0xFF).toByte()
            frameBuf[2] = (sR and 0xFF).toByte()
            frameBuf[3] = ((sR shr 8) and 0xFF).toByte()
            out.write(frameBuf)

            if (samplePos % 4096 == 0) {
                onProgress((samplePos.toFloat() / totalSamples).coerceIn(0f, 0.98f))
            }
        }
        return out.toByteArray()
    }

    fun writeWavHeader(
        out: OutputStream,
        pcmDataSize: Int,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ) {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = (channels * bitsPerSample / 8).toShort()
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + pcmDataSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1) // PCM
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort(blockAlign)
        header.putShort(bitsPerSample.toShort())
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(pcmDataSize)
        out.write(header.array())
    }
}

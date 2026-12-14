package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.Process
import android.util.Log
import com.example.model.AudioTelemetrySnapshot
import com.example.model.DrumLane
import com.example.model.EffectParams
import com.example.model.InstrumentShape
import com.example.model.InstrumentTrack
import com.example.model.MelodicPreset
import com.example.model.PolyProject
import com.example.model.SoundLibraryItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

private const val TAG = "PolyAudioEngine"
private const val MAX_TRACKS = 32

class PolyAudioEngine {
    val sampleRate = 44100

    private val _telemetry = MutableStateFlow(AudioTelemetrySnapshot())
    val telemetry: StateFlow<AudioTelemetrySnapshot> = _telemetry.asStateFlow()

    @Volatile
    private var currentProject: PolyProject? = null

    @Volatile
    private var trackIndexMap: Map<String, Int> = emptyMap()

    @Volatile
    private var isPlaying = false

    @Volatile
    private var isRecording = false

    @Volatile
    private var arrangementPlaybackMode = false

    @Volatile
    private var audioLoopRunning = false

    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    // Sample-accurate transport state
    @Volatile
    private var totalTransportSamples: Long = 0L
    private var nextStepSamplePos: Long = 0L
    private var absoluteStepIndex: Long = 0L
    private var countInStepsRemaining: Int = 0

    @Volatile
    var onBarBoundary: (() -> Unit)? = null

    private sealed interface AuditionEvent {
        data class Note(val track: InstrumentTrack, val midi: Int, val durationSamples: Int) : AuditionEvent
        data class Drum(val track: InstrumentTrack, val lane: DrumLane) : AuditionEvent
    }

    private val auditionQueue = ConcurrentLinkedQueue<AuditionEvent>()

    private val synthVoices = ArrayList<ActiveSynthVoice>(48)
    private val drumVoices = ArrayList<ActiveDrumVoice>(32)
    private val sampleVoices = ArrayList<ActiveSampleVoice>(24)
    private var metronomeAge = -1
    private var metronomeAccent = false

    // Pre-allocated flat arrays for zero-allocation real-time audio mixing
    private val trackMixL = FloatArray(MAX_TRACKS)
    private val trackMixR = FloatArray(MAX_TRACKS)
    private val trackPeakAccum = FloatArray(MAX_TRACKS)
    private val trackEqArray = arrayOfNulls<ThreeBandEq>(MAX_TRACKS)

    private val trackEqMap = ConcurrentHashMap<String, ThreeBandEq>()
    private val masterReverb = StereoReverb(sampleRate.toFloat())
    private val masterDelay = StereoDelay(sampleRate.toFloat())
    private val masterChorus = StereoChorus(sampleRate.toFloat())
    private val masterFilter = BiquadFilter()
    private var lastFilterCutoff = -1f
    private var lastFilterRes = -1f

    @Volatile
    private var recordingThread: Thread? = null
    private var audioRecord: AudioRecord? = null

    fun updateProject(project: PolyProject) {
        currentProject = project
        val newMap = HashMap<String, Int>(project.tracks.size)
        project.tracks.forEachIndexed { idx, t ->
            if (idx < MAX_TRACKS) {
                newMap[t.id] = idx
                trackEqArray[idx] = trackEqMap.getOrPut(t.id) { ThreeBandEq(sampleRate.toFloat()) }
            }
        }
        trackIndexMap = newMap
        val activeIds = newMap.keys
        trackEqMap.keys.retainAll(activeIds)
    }

    fun startEngine() {
        if (audioLoopRunning) return
        audioLoopRunning = true
        audioThread = Thread({
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
            } catch (_: Throwable) {
            }
            runAudioLoop()
        }, "PolyAudioDSP").apply { start() }
    }

    fun stopEngine() {
        audioLoopRunning = false
        isPlaying = false
        stopRecordingInternal()
        try {
            audioThread?.join(400)
        } catch (_: InterruptedException) {
        }
        audioThread = null
        releaseAudioTrack()
    }

    fun togglePlay(withCountIn: Boolean = false) {
        if (isPlaying) stopTransport() else startTransport(withCountIn)
    }

    fun startTransport(withCountIn: Boolean = false) {
        val project = currentProject ?: return
        totalTransportSamples = 0L
        nextStepSamplePos = 0L
        absoluteStepIndex = 0L
        countInStepsRemaining = if (withCountIn && project.countInBars > 0) {
            project.countInBars * project.timeSignature.stepsPerBar
        } else 0
        isPlaying = true
        if (!audioLoopRunning) startEngine()
    }

    fun stopTransport() {
        isPlaying = false
        countInStepsRemaining = 0
        totalTransportSamples = 0L
        nextStepSamplePos = 0L
        absoluteStepIndex = 0L
        _telemetry.value = AudioTelemetrySnapshot(isPlaying = false, isRecording = isRecording)
    }

    fun seekToBar(bar: Int) {
        val project = currentProject ?: return
        val stepsPerBar = project.timeSignature.stepsPerBar
        val targetStep = (bar.coerceAtLeast(0) * stepsPerBar).toLong()
        val baseSamplesPerStep = sampleRate * 60.0 / (project.bpm.coerceIn(40, 240) * 4.0)
        absoluteStepIndex = targetStep
        totalTransportSamples = (targetStep * baseSamplesPerStep).toLong()
        nextStepSamplePos = totalTransportSamples
    }

    fun setArrangementPlaybackMode(enabled: Boolean) {
        arrangementPlaybackMode = enabled
    }

    fun auditionNote(track: InstrumentTrack, midiNote: Int, durationMs: Int = 420) {
        if (!audioLoopRunning) startEngine()
        val durSamples = ((durationMs / 1000f) * sampleRate).toInt().coerceAtLeast(1024)
        auditionQueue.offer(AuditionEvent.Note(track, midiNote, durSamples))
    }

    fun auditionDrum(track: InstrumentTrack, lane: DrumLane) {
        if (!audioLoopRunning) startEngine()
        auditionQueue.offer(AuditionEvent.Drum(track, lane))
    }

    fun auditionLibraryItem(item: SoundLibraryItem) {
        val tempTrack = InstrumentTrack(
            id = "audition",
            name = item.name,
            shape = item.shape,
            color = item.color,
            synthParams = item.synthParams ?: com.example.model.SynthParams(),
            sampleParams = com.example.model.SampleParams(preset = item.preset)
        )
        when (item.shape) {
            InstrumentShape.SQUARE -> {
                auditionDrum(tempTrack, DrumLane.KICK)
                auditionDrum(tempTrack, DrumLane.SNARE)
            }
            else -> {
                val root = item.notes.firstOrNull()?.pitch ?: 60
                auditionNote(tempTrack, root, 600)
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startMicRecording(onFinished: (sampleId: String, peaks: List<Float>, durationMs: Long) -> Unit): Boolean {
        if (isRecording) return false
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        } catch (e: SecurityException) {
            Log.e(TAG, "RECORD_AUDIO permission missing", e)
            return false
        } catch (e: Exception) {
            Log.e(TAG, "Failed to create AudioRecord", e)
            return false
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return false
        }

        audioRecord = recorder
        isRecording = true
        val recordedChunks = ArrayList<Float>(sampleRate * 8)

        recordingThread = Thread({
            val shortBuf = ShortArray(1024)
            try {
                recorder.startRecording()
                while (isRecording && recordedChunks.size < sampleRate * 30) {
                    val read = recorder.read(shortBuf, 0, shortBuf.size)
                    if (read > 0) {
                        for (i in 0 until read) {
                            recordedChunks.add(shortBuf[i] / 32768f)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Mic recording error", e)
            } finally {
                try {
                    recorder.stop()
                } catch (_: Throwable) {
                }
                recorder.release()
                audioRecord = null
                isRecording = false
                if (recordedChunks.isNotEmpty()) {
                    val pcm = recordedChunks.toFloatArray()
                    val sampleId = "mic_${UUID.randomUUID()}"
                    SampleBufferStore.putSample(sampleId, pcm)
                    val peaks = SampleBufferStore.computeWaveformPeaks(pcm, 64)
                    val durationMs = (pcm.size * 1000L) / sampleRate
                    onFinished(sampleId, peaks, durationMs)
                }
            }
        }, "PolyMicRecorder").apply { start() }
        return true
    }

    fun stopMicRecording() {
        isRecording = false
    }

    private fun stopRecordingInternal() {
        isRecording = false
        try {
            recordingThread?.join(400)
        } catch (_: InterruptedException) {
        }
        recordingThread = null
    }

    private fun runAudioLoop() {
        val minBufBytes = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val blockFrames = 512
        val targetBufBytes = maxOf(minBufBytes * 2, blockFrames * 4 * 4)

        val builder = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(targetBufBytes)
            .setTransferMode(AudioTrack.MODE_STREAM)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
        }

        val track = try {
            builder.build()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize AudioTrack", e)
            audioLoopRunning = false
            return
        }

        audioTrack = track
        var trackActive = false

        val pcmBuffer = ShortArray(blockFrames * 2)
        val waveformSnapshot = FloatArray(32)
        var telemetryFrameCounter = 0
        var idleBlocks = 0

        while (audioLoopRunning) {
            val project = currentProject
            processAuditionQueue()

            val hasActiveVoices = synthVoices.isNotEmpty() || drumVoices.isNotEmpty() ||
                sampleVoices.isNotEmpty() || metronomeAge >= 0

            if (project == null || (!isPlaying && !hasActiveVoices)) {
                idleBlocks++
                if (trackActive && idleBlocks > 12) {
                    try {
                        track.pause()
                        track.flush()
                    } catch (_: Throwable) {
                    }
                    trackActive = false
                    _telemetry.value = AudioTelemetrySnapshot(
                        isPlaying = false,
                        isRecording = isRecording,
                        bpm = project?.bpm ?: 88,
                        stepsPerBar = project?.timeSignature?.stepsPerBar ?: 16
                    )
                }
                if (!trackActive) {
                    try {
                        Thread.sleep(20)
                    } catch (_: InterruptedException) {
                    }
                } else {
                    pcmBuffer.fill(0)
                    track.write(pcmBuffer, 0, pcmBuffer.size)
                }
                continue
            }

            idleBlocks = 0
            if (!trackActive) {
                try {
                    track.play()
                    trackActive = true
                } catch (e: Exception) {
                    Log.e(TAG, "AudioTrack play failed", e)
                    releaseAudioTrack()
                    audioLoopRunning = false
                    return
                }
            }

            val tracks = project.tracks
            val trackCount = tracks.size.coerceAtMost(MAX_TRACKS)
            val bpm = project.bpm.coerceIn(40, 240)
            val stepsPerBar = project.timeSignature.stepsPerBar
            val baseSamplesPerStep = (sampleRate * 60.0) / (bpm * 4.0)
            val swingRatio = project.swing.coerceIn(0f, 0.75f)
            var anySoloed = false
            for (i in 0 until trackCount) {
                val t = tracks[i]
                if (t.mixer.soloed && t.shape != InstrumentShape.HEXAGON) {
                    anySoloed = true
                    break
                }
            }

            var masterFx: EffectParams? = null
            for (i in 0 until trackCount) {
                val t = tracks[i]
                if (t.shape == InstrumentShape.HEXAGON && t.isPlaying && !t.mixer.muted && t.effectParams.targetTrackId == null) {
                    masterFx = t.effectParams
                    break
                }
            }
            val fx = masterFx ?: DEFAULT_FX

            if (abs(fx.filterCutoffHz - lastFilterCutoff) > 10f || abs(fx.filterResonance - lastFilterRes) > 0.02f) {
                masterFilter.setLowPass(sampleRate.toFloat(), fx.filterCutoffHz, 0.7f + fx.filterResonance * 2.5f)
                lastFilterCutoff = fx.filterCutoffHz
                lastFilterRes = fx.filterResonance
            }

            var blockPeakL = 0f
            var blockPeakR = 0f
            var blockClipped = false
            trackPeakAccum.fill(0f, 0, trackCount)

            val delaySamples = ((60f / bpm) * fx.delayBeats * sampleRate).toInt()

            for (frame in 0 until blockFrames) {
                if (isPlaying) {
                    if (totalTransportSamples >= nextStepSamplePos) {
                        if (countInStepsRemaining > 0) {
                            val stepInBar = (stepsPerBar - (countInStepsRemaining % stepsPerBar)) % stepsPerBar
                            if (stepInBar % 4 == 0) {
                                metronomeAge = 0
                                metronomeAccent = (stepInBar == 0)
                            }
                            countInStepsRemaining--
                        } else {
                            val stepInBar = (absoluteStepIndex % stepsPerBar).toInt()
                            if (stepInBar == 0) {
                                onBarBoundary?.invoke()
                            }
                            triggerTransportStep(project, tracks, trackCount, absoluteStepIndex, baseSamplesPerStep)
                            absoluteStepIndex++
                        }

                        val nextIsOdd = (absoluteStepIndex % 2L) == 1L
                        val stepDuration = if (nextIsOdd) {
                            baseSamplesPerStep * (1.0 + swingRatio * 0.45)
                        } else {
                            baseSamplesPerStep * (1.0 - swingRatio * 0.45)
                        }
                        nextStepSamplePos += stepDuration.toLong().coerceAtLeast(256L)
                    }
                    totalTransportSamples++
                }

                trackMixL.fill(0f, 0, trackCount)
                trackMixR.fill(0f, 0, trackCount)
                var audL = 0f
                var audR = 0f

                // Render synth voices
                var si = synthVoices.size - 1
                while (si >= 0) {
                    val v = synthVoices[si]
                    v.renderInPlace()
                    val idx = v.trackIndex
                    if (idx in 0 until trackCount) {
                        trackMixL[idx] += v.outL
                        trackMixR[idx] += v.outR
                    } else {
                        audL += v.outL
                        audR += v.outR
                    }
                    if (v.isFinished) synthVoices.removeAt(si)
                    si--
                }

                // Render drum voices
                var di = drumVoices.size - 1
                while (di >= 0) {
                    val v = drumVoices[di]
                    val s = v.renderSample()
                    val idx = v.trackIndex
                    if (idx in 0 until trackCount) {
                        trackMixL[idx] += s
                        trackMixR[idx] += s
                    } else {
                        audL += s
                        audR += s
                    }
                    if (v.isFinished) drumVoices.removeAt(di)
                    di--
                }

                // Render sample voices
                var smpi = sampleVoices.size - 1
                while (smpi >= 0) {
                    val v = sampleVoices[smpi]
                    val s = v.renderSample()
                    val idx = v.trackIndex
                    if (idx in 0 until trackCount) {
                        trackMixL[idx] += s
                        trackMixR[idx] += s
                    } else {
                        audL += s
                        audR += s
                    }
                    if (v.isFinished) sampleVoices.removeAt(smpi)
                    smpi--
                }

                var dryBusL = audL
                var dryBusR = audR
                var revSendL = 0f
                var revSendR = 0f
                var delSendL = 0f
                var delSendR = 0f

                for (i in 0 until trackCount) {
                    val inL = trackMixL[i]
                    val inR = trackMixR[i]
                    if (inL == 0f && inR == 0f) continue

                    val t = tracks[i]
                    if (t.shape == InstrumentShape.HEXAGON) continue
                    if (t.mixer.muted || (anySoloed && !t.mixer.soloed)) continue

                    val eq = trackEqArray[i] ?: ThreeBandEq(sampleRate.toFloat()).also { trackEqArray[i] = it }
                    eq.update(t.mixer.eqLowDb, t.mixer.eqMidDb, t.mixer.eqHighDb)
                    var procL = eq.processLeft(inL)
                    var procR = eq.processRight(inR)

                    if (t.mixer.compAmount > 0.05f) {
                        procL = softClip(procL, t.mixer.compAmount * 0.35f)
                        procR = softClip(procR, t.mixer.compAmount * 0.35f)
                    }

                    val pan = t.mixer.pan.coerceIn(-1f, 1f)
                    val gainL = t.mixer.volume * (1f - pan.coerceAtLeast(0f) * 0.7f)
                    val gainR = t.mixer.volume * (1f + pan.coerceAtMost(0f) * 0.7f)
                    val outL = procL * gainL
                    val outR = procR * gainR

                    val peak = maxOf(abs(outL), abs(outR))
                    if (peak > trackPeakAccum[i]) trackPeakAccum[i] = peak

                    dryBusL += outL
                    dryBusR += outR
                    revSendL += outL * t.mixer.reverbSend
                    revSendR += outR * t.mixer.reverbSend
                    delSendL += outL * t.mixer.delaySend
                    delSendR += outR * t.mixer.delaySend
                }

                // Metronome click
                if (metronomeAge in 0 until 900) {
                    val tSec = metronomeAge / sampleRate.toFloat()
                    val freq = if (metronomeAccent) 1550f else 1020f
                    val click = sin(2.0 * PI * freq * tSec).toFloat() * exp(-tSec * 95f) * 0.35f
                    dryBusL += click
                    dryBusR += click
                    metronomeAge++
                } else {
                    metronomeAge = -1
                }

                var busL = softClip(dryBusL, fx.driveAmount)
                var busR = softClip(dryBusR, fx.driveAmount)

                masterChorus.processInPlace(busL, busR, fx.chorusMix)
                masterDelay.processInPlace(
                    masterChorus.outL + delSendL * 0.5f,
                    masterChorus.outR + delSendR * 0.5f,
                    delaySamples,
                    0.38f,
                    fx.delayMix
                )
                masterReverb.processInPlace(
                    masterDelay.outL + revSendL * 0.65f,
                    masterDelay.outR + revSendR * 0.65f,
                    fx.reverbMix
                )

                busL = masterFilter.processLeft(masterReverb.outL) * project.masterVolume
                busR = masterFilter.processRight(masterReverb.outR) * project.masterVolume

                if (abs(busL) > 1.15f || abs(busR) > 1.15f) blockClipped = true
                val limL = masterLimitSample(busL, project.masterLimiterEnabled)
                val limR = masterLimitSample(busR, project.masterLimiterEnabled)

                if (abs(limL) > blockPeakL) blockPeakL = abs(limL)
                if (abs(limR) > blockPeakR) blockPeakR = abs(limR)

                if ((frame and 7) == 0) {
                    val wIdx = (frame shr 3).coerceIn(0, 31)
                    waveformSnapshot[wIdx] = (limL + limR) * 0.5f
                }

                pcmBuffer[frame * 2] = (limL * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                pcmBuffer[frame * 2 + 1] = (limR * 32767f).toInt().coerceIn(-32768, 32767).toShort()
            }

            track.write(pcmBuffer, 0, pcmBuffer.size)

            telemetryFrameCounter++
            if (telemetryFrameCounter % 3 == 0) {
                publishTelemetry(project, tracks, trackCount, blockPeakL, blockPeakR, blockClipped, waveformSnapshot)
            }
        }

        releaseAudioTrack()
    }

    private fun processAuditionQueue() {
        val map = trackIndexMap
        while (true) {
            val ev = auditionQueue.poll() ?: break
            when (ev) {
                is AuditionEvent.Note -> {
                    val idx = map[ev.track.id] ?: -1
                    if (synthVoices.size < 36) {
                        val preset = if (ev.track.shape == InstrumentShape.DIAMOND || ev.track.shape == InstrumentShape.CIRCLE) {
                            ev.track.sampleParams.preset
                        } else null
                        val importedBuf = SampleBufferStore.getSample(ev.track.sampleParams.importedSampleId)
                        if (preset == MelodicPreset.IMPORTED_SAMPLE && importedBuf != null) {
                            sampleVoices.add(
                                ActiveSampleVoice(
                                    trackId = ev.track.id,
                                    trackIndex = idx,
                                    buffer = importedBuf,
                                    chopStart = ev.track.sampleParams.chopStart,
                                    chopEnd = ev.track.sampleParams.chopEnd,
                                    pitchSemitones = ev.track.sampleParams.pitchSemitones + (ev.midi - 60),
                                    reversed = ev.track.sampleParams.reversed,
                                    velocity = 0.9f
                                )
                            )
                        } else {
                            synthVoices.add(
                                ActiveSynthVoice(
                                    trackId = ev.track.id,
                                    trackIndex = idx,
                                    midiNote = ev.midi,
                                    velocity = 0.85f,
                                    durationSamples = ev.durationSamples,
                                    sampleRate = sampleRate.toFloat(),
                                    params = ev.track.synthParams,
                                    melodicPreset = preset,
                                    pan = ev.track.mixer.pan
                                )
                            )
                        }
                    }
                }
                is AuditionEvent.Drum -> {
                    val idx = map[ev.track.id] ?: -1
                    if (drumVoices.size < 24) {
                        drumVoices.add(ActiveDrumVoice(ev.track.id, idx, ev.lane, 0.95f, sampleRate.toFloat()))
                    }
                }
            }
        }
    }

    private fun triggerTransportStep(
        project: PolyProject,
        tracks: List<InstrumentTrack>,
        trackCount: Int,
        stepAbs: Long,
        baseSamplesPerStep: Double
    ) {
        val stepsPerBar = project.timeSignature.stepsPerBar
        val currentBar = (stepAbs / stepsPerBar).toInt()
        val stepInBar = (stepAbs % stepsPerBar).toInt()

        if (project.metronomeEnabled && stepInBar % 4 == 0) {
            metronomeAge = 0
            metronomeAccent = (stepInBar == 0)
        }

        for (i in 0 until trackCount) {
            val t = tracks[i]
            if (t.shape == InstrumentShape.HEXAGON || !t.isPlaying) continue

            var clipGain = 1f
            if (arrangementPlaybackMode && project.clips.isNotEmpty()) {
                val clip = project.clips.firstOrNull {
                    it.trackId == t.id && currentBar >= it.startBar && currentBar < (it.startBar + it.lengthBars)
                } ?: continue
                val posInClip = currentBar - clip.startBar + stepInBar.toFloat() / stepsPerBar
                val fadeIn = if (clip.fadeInBars > 0.05f && posInClip < clip.fadeInBars) (posInClip / clip.fadeInBars).coerceIn(0f, 1f) else 1f
                val distFromEnd = clip.lengthBars - posInClip
                val fadeOut = if (clip.fadeOutBars > 0.05f && distFromEnd < clip.fadeOutBars) (distFromEnd / clip.fadeOutBars).coerceIn(0f, 1f) else 1f
                val autoFrac = (posInClip / clip.lengthBars.coerceAtLeast(1)).coerceIn(0f, 1f)
                val autoGain = clip.gainStart + (clip.gainEnd - clip.gainStart) * autoFrac
                clipGain = fadeIn * fadeOut * autoGain
            }

            when (t.shape) {
                InstrumentShape.SQUARE -> {
                    val totalSteps = t.drumStepCount.coerceIn(1, 32)
                    val localStep = (stepAbs % totalSteps).toInt()
                    val dsList = t.drumSteps
                    for (dIdx in dsList.indices) {
                        val ds = dsList[dIdx]
                        if (ds.active && ds.step == localStep) {
                            val lane = DrumLane.entries.getOrNull(ds.lane) ?: DrumLane.KICK
                            if (drumVoices.size < 36) {
                                drumVoices.add(ActiveDrumVoice(t.id, i, lane, (ds.velocity / 127f) * clipGain, sampleRate.toFloat()))
                            }
                        }
                    }
                }
                InstrumentShape.CIRCLE -> {
                    val loopSteps = t.loopBars.coerceIn(1, 16) * stepsPerBar
                    val localStep = (stepAbs % loopSteps).toInt()
                    val recBuf = SampleBufferStore.getSample(t.recordedSampleId ?: t.sampleParams.importedSampleId)
                    if (recBuf != null && localStep == 0) {
                        if (sampleVoices.size < 20) {
                            sampleVoices.add(
                                ActiveSampleVoice(
                                    t.id, i, recBuf, t.sampleParams.chopStart, t.sampleParams.chopEnd,
                                    t.sampleParams.pitchSemitones, t.sampleParams.reversed, clipGain
                                )
                            )
                        }
                    } else {
                        triggerTrackMidiNotes(t, i, localStep, baseSamplesPerStep, clipGain)
                    }
                }
                InstrumentShape.TRIANGLE, InstrumentShape.DIAMOND -> {
                    val loopSteps = t.loopBars.coerceIn(1, 16) * stepsPerBar
                    val localStep = (stepAbs % loopSteps).toInt()
                    triggerTrackMidiNotes(t, i, localStep, baseSamplesPerStep, clipGain)
                }
                InstrumentShape.HEXAGON -> Unit
            }
        }
    }

    private fun triggerTrackMidiNotes(
        track: InstrumentTrack,
        trackIndex: Int,
        localStep: Int,
        baseSamplesPerStep: Double,
        clipGain: Float
    ) {
        val notes = track.notes
        val importedBuf = if (track.shape == InstrumentShape.DIAMOND && track.sampleParams.preset == MelodicPreset.IMPORTED_SAMPLE) {
            SampleBufferStore.getSample(track.sampleParams.importedSampleId)
        } else null
        val preset = if (track.shape == InstrumentShape.DIAMOND || track.shape == InstrumentShape.CIRCLE) {
            track.sampleParams.preset
        } else null

        for (ni in notes.indices) {
            val n = notes[ni]
            if (n.startStep != localStep) continue
            if (importedBuf != null) {
                if (sampleVoices.size < 24) {
                    sampleVoices.add(
                        ActiveSampleVoice(
                            track.id, trackIndex, importedBuf,
                            track.sampleParams.chopStart, track.sampleParams.chopEnd,
                            track.sampleParams.pitchSemitones + (n.pitch - 60),
                            track.sampleParams.reversed, (n.velocity / 127f) * clipGain
                        )
                    )
                }
            } else if (synthVoices.size < 44) {
                val durSamples = (n.durationSteps.coerceAtLeast(1) * baseSamplesPerStep).toInt()
                synthVoices.add(
                    ActiveSynthVoice(
                        track.id, trackIndex, n.pitch, (n.velocity / 127f) * clipGain,
                        durSamples, sampleRate.toFloat(), track.synthParams, preset, track.mixer.pan
                    )
                )
            }
        }
    }

    private fun publishTelemetry(
        project: PolyProject,
        tracks: List<InstrumentTrack>,
        trackCount: Int,
        peakL: Float,
        peakR: Float,
        clipped: Boolean,
        waveform: FloatArray
    ) {
        val stepsPerBar = project.timeSignature.stepsPerBar
        val bpm = project.bpm.coerceIn(40, 240)
        val baseSamplesPerStep = (sampleRate * 60.0) / (bpm * 4.0)
        val samplesNow = totalTransportSamples
        val stepIdx = absoluteStepIndex.toInt()
        val currentBar = stepIdx / stepsPerBar
        val stepInBar = stepIdx % stepsPerBar
        val currentBeat = stepInBar / 4
        val barSamples = (stepsPerBar * baseSamplesPerStep).coerceAtLeast(1.0)
        val barProgress = ((samplesNow % barSamples) / barSamples).toFloat().coerceIn(0f, 1f)
        val beatSamples = (4.0 * baseSamplesPerStep).coerceAtLeast(1.0)
        val beatPulse = (1.0 - ((samplesNow % beatSamples) / beatSamples)).toFloat().coerceIn(0f, 1f)

        val levels = HashMap<String, Float>(trackCount)
        val loopProg = HashMap<String, Float>(trackCount)
        for (i in 0 until trackCount) {
            val t = tracks[i]
            levels[t.id] = trackPeakAccum[i].coerceIn(0f, 1f)
            val loopSteps = if (t.shape == InstrumentShape.SQUARE) t.drumStepCount else t.loopBars * stepsPerBar
            val loopSamples = (loopSteps.coerceAtLeast(1) * baseSamplesPerStep).coerceAtLeast(1.0)
            loopProg[t.id] = if (!isPlaying || !t.isPlaying) 0f else ((samplesNow % loopSamples) / loopSamples).toFloat().coerceIn(0f, 1f)
        }

        _telemetry.value = AudioTelemetrySnapshot(
            isPlaying = isPlaying,
            isRecording = isRecording,
            countInBeatsRemaining = (countInStepsRemaining + 3) / 4,
            currentBar = currentBar,
            currentBeat = currentBeat,
            currentStep = stepInBar,
            barProgress = barProgress,
            beatPulse = if (isPlaying) beatPulse else 0f,
            masterPeakLeft = peakL.coerceIn(0f, 1f),
            masterPeakRight = peakR.coerceIn(0f, 1f),
            masterClipped = clipped,
            trackLevels = levels,
            trackLoopProgress = loopProg,
            waveformSamples = waveform.toList(),
            bpm = bpm,
            stepsPerBar = stepsPerBar,
            transportSamples = samplesNow
        )
    }

    private fun releaseAudioTrack() {
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Throwable) {
        }
        audioTrack = null
    }

    companion object {
        private val DEFAULT_FX = EffectParams(
            reverbMix = 0.22f,
            delayMix = 0.14f,
            chorusMix = 0.12f,
            driveAmount = 0.05f,
            filterCutoffHz = 18000f
        )
    }
}

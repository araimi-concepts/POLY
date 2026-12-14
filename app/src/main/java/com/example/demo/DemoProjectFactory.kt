package com.example.demo

import com.example.model.ArrangementClip
import com.example.model.ArrangementMarker
import com.example.model.DrumLane
import com.example.model.DrumStep
import com.example.model.EffectParams
import com.example.model.InstrumentColor
import com.example.model.InstrumentShape
import com.example.model.InstrumentTrack
import com.example.model.MelodicPreset
import com.example.model.MidiNote
import com.example.model.MixerChannel
import com.example.model.MusicalScale
import com.example.model.PolyProject
import com.example.model.PresetLibrary
import com.example.model.SampleParams
import com.example.model.Scene
import com.example.model.SynthParams
import com.example.model.SynthWaveform
import com.example.model.TimeSignature

object DemoProjectFactory {

    const val DEMO_PROJECT_ID = "demo_after_hours_in_tokyo"

    fun createAfterHoursInTokyo(): PolyProject {
        val epTrackId = "trk_tokyo_ep"
        val bassTrackId = "trk_tokyo_bass"
        val drumsTrackId = "trk_tokyo_drums"
        val leadTrackId = "trk_tokyo_lead"
        val padTrackId = "trk_tokyo_pad"
        val percTrackId = "trk_tokyo_perc"
        val fxTrackId = "trk_tokyo_fx"

        // 2-bar (32-step) lush Japanese Jazz Fusion + Lo-Fi Hip-Hop progression in D Dorian:
        // Bar 1: Dm9 (D-F-A-C-E) -> G13 (G-B-E-F)
        // Bar 2: Cmaj9 (C-E-G-B-D) -> A7alt (A-C#-G-Bb)
        val epNotes = listOf(
            // Dm9 (beat 1 & syncopated push)
            MidiNote(pitch = 62, startStep = 0, durationSteps = 6, velocity = 94),
            MidiNote(pitch = 65, startStep = 0, durationSteps = 6, velocity = 88),
            MidiNote(pitch = 69, startStep = 0, durationSteps = 6, velocity = 90),
            MidiNote(pitch = 72, startStep = 0, durationSteps = 6, velocity = 86),
            MidiNote(pitch = 76, startStep = 0, durationSteps = 6, velocity = 84),
            // Ghost chord
            MidiNote(pitch = 65, startStep = 6, durationSteps = 2, velocity = 68),
            MidiNote(pitch = 69, startStep = 6, durationSteps = 2, velocity = 68),
            MidiNote(pitch = 72, startStep = 6, durationSteps = 2, velocity = 66),
            // G13
            MidiNote(pitch = 59, startStep = 8, durationSteps = 7, velocity = 90),
            MidiNote(pitch = 65, startStep = 8, durationSteps = 7, velocity = 86),
            MidiNote(pitch = 69, startStep = 8, durationSteps = 7, velocity = 88),
            MidiNote(pitch = 76, startStep = 8, durationSteps = 7, velocity = 84),
            // Cmaj9 (Bar 2)
            MidiNote(pitch = 60, startStep = 16, durationSteps = 7, velocity = 92),
            MidiNote(pitch = 64, startStep = 16, durationSteps = 7, velocity = 86),
            MidiNote(pitch = 67, startStep = 16, durationSteps = 7, velocity = 88),
            MidiNote(pitch = 71, startStep = 16, durationSteps = 7, velocity = 85),
            MidiNote(pitch = 74, startStep = 16, durationSteps = 7, velocity = 84),
            // A7alt turnaround
            MidiNote(pitch = 57, startStep = 24, durationSteps = 6, velocity = 90),
            MidiNote(pitch = 61, startStep = 24, durationSteps = 6, velocity = 84),
            MidiNote(pitch = 67, startStep = 24, durationSteps = 6, velocity = 86),
            MidiNote(pitch = 70, startStep = 24, durationSteps = 6, velocity = 84)
        )

        // Groovy syncopated finger bass
        val bassNotes = listOf(
            MidiNote(pitch = 38, startStep = 0, durationSteps = 3, velocity = 110),
            MidiNote(pitch = 50, startStep = 3, durationSteps = 1, velocity = 96),
            MidiNote(pitch = 45, startStep = 6, durationSteps = 2, velocity = 102),
            MidiNote(pitch = 43, startStep = 8, durationSteps = 3, velocity = 108),
            MidiNote(pitch = 47, startStep = 12, durationSteps = 2, velocity = 98),
            MidiNote(pitch = 50, startStep = 14, durationSteps = 2, velocity = 94),
            MidiNote(pitch = 36, startStep = 16, durationSteps = 3, velocity = 112),
            MidiNote(pitch = 48, startStep = 19, durationSteps = 1, velocity = 96),
            MidiNote(pitch = 43, startStep = 22, durationSteps = 2, velocity = 102),
            MidiNote(pitch = 45, startStep = 24, durationSteps = 3, velocity = 108),
            MidiNote(pitch = 40, startStep = 28, durationSteps = 2, velocity = 98),
            MidiNote(pitch = 41, startStep = 30, durationSteps = 2, velocity = 100)
        )

        // Soft acoustic-style swung lo-fi jazz drums (32 steps = 2 bars)
        val drumSteps = mutableListOf<DrumStep>().apply {
            // Bar 1
            listOf(0, 7, 10, 16, 23, 26, 29).forEach { add(DrumStep(DrumLane.KICK.index, it, true, 114)) }
            listOf(4, 12, 20, 28).forEach { add(DrumStep(DrumLane.SNARE.index, it, true, 102)) }
            listOf(15, 31).forEach { add(DrumStep(DrumLane.SNARE.index, it, true, 64)) } // Ghost snares
            for (s in 0 until 32 step 2) {
                val vel = if (s % 4 == 0) 86 else 64
                add(DrumStep(DrumLane.CLOSED_HAT.index, s, true, vel))
            }
            add(DrumStep(DrumLane.OPEN_HAT.index, 14, true, 78))
            add(DrumStep(DrumLane.OPEN_HAT.index, 30, true, 82))
        }

        // Jazz-inspired melodic synthesizer (Triangle)
        val leadNotes = listOf(
            MidiNote(pitch = 76, startStep = 2, durationSteps = 3, velocity = 88),
            MidiNote(pitch = 74, startStep = 5, durationSteps = 2, velocity = 82),
            MidiNote(pitch = 72, startStep = 7, durationSteps = 3, velocity = 90),
            MidiNote(pitch = 69, startStep = 11, durationSteps = 3, velocity = 84),
            MidiNote(pitch = 72, startStep = 14, durationSteps = 2, velocity = 86),
            MidiNote(pitch = 74, startStep = 18, durationSteps = 4, velocity = 92),
            MidiNote(pitch = 76, startStep = 22, durationSteps = 2, velocity = 86),
            MidiNote(pitch = 79, startStep = 24, durationSteps = 4, velocity = 94),
            MidiNote(pitch = 76, startStep = 29, durationSteps = 3, velocity = 82)
        )

        // Atmospheric Pad (Circle Audio Loop)
        val padNotes = listOf(
            MidiNote(pitch = 50, startStep = 0, durationSteps = 16, velocity = 72),
            MidiNote(pitch = 57, startStep = 0, durationSteps = 16, velocity = 70),
            MidiNote(pitch = 64, startStep = 0, durationSteps = 16, velocity = 68),
            MidiNote(pitch = 48, startStep = 16, durationSteps = 16, velocity = 72),
            MidiNote(pitch = 55, startStep = 16, durationSteps = 16, velocity = 70),
            MidiNote(pitch = 62, startStep = 16, durationSteps = 16, velocity = 68)
        )

        // Percussion groove
        val percSteps = PresetLibrary.buildDrumSteps(
            perc = listOf(2, 6, 11, 14),
            rim = listOf(3, 9, 13),
            crash = listOf(0)
        )

        val tracks = listOf(
            InstrumentTrack(
                id = epTrackId,
                name = "Warm Electric Piano",
                shape = InstrumentShape.DIAMOND,
                color = InstrumentColor.PEACH,
                orderIndex = 0,
                loopBars = 2,
                isPlaying = true,
                mixer = MixerChannel(volume = 0.84f, pan = -0.15f, reverbSend = 0.34f, delaySend = 0.22f),
                sampleParams = SampleParams(
                    preset = MelodicPreset.ELECTRIC_PIANO,
                    loopWaveformPeaks = List(48) { i -> 0.35f + 0.5f * kotlin.math.abs(kotlin.math.sin(i * 0.35f)) }
                ),
                notes = epNotes
            ),
            InstrumentTrack(
                id = bassTrackId,
                name = "Groovy Bass",
                shape = InstrumentShape.DIAMOND,
                color = InstrumentColor.ICE_BLUE,
                orderIndex = 1,
                loopBars = 2,
                isPlaying = true,
                mixer = MixerChannel(volume = 0.88f, pan = 0f, eqLowDb = 2.5f, compAmount = 0.45f, reverbSend = 0.05f),
                sampleParams = SampleParams(preset = MelodicPreset.GROOVY_BASS),
                notes = bassNotes
            ),
            InstrumentTrack(
                id = drumsTrackId,
                name = "Soft Acoustic Drums",
                shape = InstrumentShape.SQUARE,
                color = InstrumentColor.MATCHA,
                orderIndex = 2,
                loopBars = 2,
                drumStepCount = 32,
                isPlaying = true,
                mixer = MixerChannel(volume = 0.90f, pan = 0f, compAmount = 0.4f, reverbSend = 0.16f),
                drumSteps = drumSteps
            ),
            InstrumentTrack(
                id = leadTrackId,
                name = "Jazz Lead Synth",
                shape = InstrumentShape.TRIANGLE,
                color = InstrumentColor.LAVENDER,
                orderIndex = 3,
                loopBars = 2,
                isPlaying = true,
                mixer = MixerChannel(volume = 0.74f, pan = 0.22f, reverbSend = 0.38f, delaySend = 0.34f),
                synthParams = SynthParams(
                    waveform = SynthWaveform.TRIANGLE,
                    attackMs = 24f,
                    decayMs = 320f,
                    sustain = 0.62f,
                    releaseMs = 260f,
                    cutoffHz = 2600f,
                    resonance = 0.35f,
                    lfoRateHz = 4.2f,
                    lfoDepth = 0.16f
                ),
                notes = leadNotes
            ),
            InstrumentTrack(
                id = padTrackId,
                name = "Tokyo Rain Pad",
                shape = InstrumentShape.CIRCLE,
                color = InstrumentColor.SOFT_PINK,
                orderIndex = 4,
                loopBars = 2,
                isPlaying = true,
                mixer = MixerChannel(volume = 0.66f, pan = 0f, reverbSend = 0.55f, delaySend = 0.25f),
                sampleParams = SampleParams(
                    preset = MelodicPreset.ATMOSPHERIC_PAD,
                    loopWaveformPeaks = List(64) { i -> 0.4f + 0.45f * kotlin.math.abs(kotlin.math.cos(i * 0.2f)) }
                ),
                synthParams = SynthParams(
                    waveform = SynthWaveform.SINE,
                    attackMs = 300f,
                    decayMs = 500f,
                    sustain = 0.85f,
                    releaseMs = 650f,
                    cutoffHz = 1600f
                ),
                notes = padNotes
            ),
            InstrumentTrack(
                id = percTrackId,
                name = "Shaker & Rim Perc",
                shape = InstrumentShape.SQUARE,
                color = InstrumentColor.BUTTER,
                orderIndex = 5,
                loopBars = 1,
                drumStepCount = 16,
                isPlaying = true,
                mixer = MixerChannel(volume = 0.68f, pan = -0.28f, reverbSend = 0.28f, delaySend = 0.2f),
                drumSteps = percSteps
            ),
            InstrumentTrack(
                id = fxTrackId,
                name = "Warm Space FX",
                shape = InstrumentShape.HEXAGON,
                color = InstrumentColor.LAVENDER,
                orderIndex = 6,
                loopBars = 2,
                isPlaying = true,
                mixer = MixerChannel(volume = 0.85f),
                effectParams = EffectParams(
                    reverbMix = 0.32f,
                    delayMix = 0.24f,
                    delayBeats = 0.5f,
                    chorusMix = 0.22f,
                    driveAmount = 0.10f,
                    compThresholdDb = -12f,
                    filterCutoffHz = 14500f
                )
            )
        )

        val clips = listOf(
            ArrangementClip(trackId = epTrackId, startBar = 0, lengthBars = 8, fadeInBars = 0.5f),
            ArrangementClip(trackId = padTrackId, startBar = 0, lengthBars = 8, fadeInBars = 1f),
            ArrangementClip(trackId = drumsTrackId, startBar = 2, lengthBars = 6),
            ArrangementClip(trackId = bassTrackId, startBar = 2, lengthBars = 6),
            ArrangementClip(trackId = leadTrackId, startBar = 4, lengthBars = 4),
            ArrangementClip(trackId = percTrackId, startBar = 2, lengthBars = 6)
        )

        val markers = listOf(
            ArrangementMarker(bar = 0, label = "Intro", color = InstrumentColor.SOFT_PINK),
            ArrangementMarker(bar = 2, label = "Groove", color = InstrumentColor.MATCHA),
            ArrangementMarker(bar = 4, label = "Jazz Solo", color = InstrumentColor.LAVENDER),
            ArrangementMarker(bar = 6, label = "Outro", color = InstrumentColor.PEACH)
        )

        val scenes = listOf(
            Scene(index = 0, name = "Midnight Intro", activeTrackIds = setOf(epTrackId, padTrackId, fxTrackId)),
            Scene(index = 1, name = "Lo-Fi Pocket", activeTrackIds = setOf(epTrackId, bassTrackId, drumsTrackId, percTrackId, fxTrackId)),
            Scene(index = 2, name = "Full Tokyo Jam", activeTrackIds = setOf(epTrackId, bassTrackId, drumsTrackId, leadTrackId, padTrackId, percTrackId, fxTrackId)),
            Scene(index = 3, name = "Stripped Dub", activeTrackIds = setOf(bassTrackId, drumsTrackId, padTrackId, fxTrackId))
        )

        return PolyProject(
            id = DEMO_PROJECT_ID,
            name = "AFTER HOURS IN TOKYO",
            subtitle = "Japanese Jazz Fusion • Lo-Fi Hip-Hop",
            bpm = 88,
            swing = 0.22f,
            timeSignature = TimeSignature.FOUR_FOUR,
            metronomeEnabled = false,
            countInBars = 1,
            masterVolume = 0.88f,
            masterLimiterEnabled = true,
            scaleRootMidi = 2, // D
            scaleType = MusicalScale.DORIAN,
            tracks = tracks,
            clips = clips,
            markers = markers,
            scenes = scenes,
            isDemo = true
        )
    }

    fun createBlankProject(name: String = "UNTITLED SESSION"): PolyProject {
        val drumsId = "trk_init_drums"
        val epId = "trk_init_ep"
        val fxId = "trk_init_fx"
        return PolyProject(
            name = name,
            subtitle = "Custom Live Session",
            bpm = 110,
            swing = 0.08f,
            timeSignature = TimeSignature.FOUR_FOUR,
            tracks = listOf(
                InstrumentTrack(
                    id = drumsId,
                    name = "Drum Rack",
                    shape = InstrumentShape.SQUARE,
                    color = InstrumentColor.MATCHA,
                    orderIndex = 0,
                    loopBars = 1,
                    drumStepCount = 16,
                    drumSteps = PresetLibrary.buildDrumSteps(
                        kick = listOf(0, 8),
                        snare = listOf(4, 12),
                        hat = listOf(0, 2, 4, 6, 8, 10, 12, 14)
                    )
                ),
                InstrumentTrack(
                    id = epId,
                    name = "Keys & Chords",
                    shape = InstrumentShape.DIAMOND,
                    color = InstrumentColor.PEACH,
                    orderIndex = 1,
                    loopBars = 2,
                    sampleParams = SampleParams(preset = MelodicPreset.ELECTRIC_PIANO),
                    notes = listOf(
                        MidiNote(pitch = 60, startStep = 0, durationSteps = 6, velocity = 90),
                        MidiNote(pitch = 64, startStep = 0, durationSteps = 6, velocity = 85),
                        MidiNote(pitch = 67, startStep = 0, durationSteps = 6, velocity = 85)
                    )
                ),
                InstrumentTrack(
                    id = fxId,
                    name = "Master FX",
                    shape = InstrumentShape.HEXAGON,
                    color = InstrumentColor.LAVENDER,
                    orderIndex = 2,
                    effectParams = EffectParams()
                )
            ),
            scenes = listOf(
                Scene(index = 0, name = "Scene 1", activeTrackIds = setOf(drumsId, epId, fxId)),
                Scene(index = 1, name = "Drums Only", activeTrackIds = setOf(drumsId, fxId)),
                Scene(index = 2, name = "Keys Solo", activeTrackIds = setOf(epId, fxId)),
                Scene(index = 3, name = "Break", activeTrackIds = setOf(fxId))
            )
        )
    }
}

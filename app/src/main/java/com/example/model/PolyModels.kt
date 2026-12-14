package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.PolyButter
import com.example.ui.theme.PolyIceBlue
import com.example.ui.theme.PolyLavender
import com.example.ui.theme.PolyMatcha
import com.example.ui.theme.PolyPeach
import com.example.ui.theme.PolySoftPink
import java.util.UUID

enum class WorkspaceTab(val label: String, val shortCode: String) {
    CREATE("CREATE", "01"),
    ORBIT("ORBIT", "02"),
    SEQUENCE("SEQUENCE", "03"),
    ARRANGE("ARRANGE", "04"),
    MIX("MIX", "05"),
    LIBRARY("LIBRARY", "06"),
    PROJECTS("PROJECTS", "07")
}

enum class InstrumentShape(val label: String, val roleLabel: String) {
    CIRCLE("Circle", "AUDIO LOOP"),
    SQUARE("Square", "DRUMS"),
    TRIANGLE("Triangle", "SYNTH"),
    DIAMOND("Diamond", "MELODIC / SAMPLE"),
    HEXAGON("Hexagon", "FX RACK")
}

enum class InstrumentColor(val label: String, val color: Color) {
    PEACH("Peach", PolyPeach),
    MATCHA("Matcha", PolyMatcha),
    LAVENDER("Lavender", PolyLavender),
    BUTTER("Butter", PolyButter),
    ICE_BLUE("Ice Blue", PolyIceBlue),
    SOFT_PINK("Soft Pink", PolySoftPink)
}

enum class TimeSignature(val numerator: Int, val denominator: Int, val label: String) {
    FOUR_FOUR(4, 4, "4/4"),
    THREE_FOUR(3, 4, "3/4"),
    FIVE_FOUR(5, 4, "5/4"),
    SIX_EIGHT(6, 8, "6/8"),
    SEVEN_EIGHT(7, 8, "7/8");

    val stepsPerBar: Int
        get() = when (this) {
            FOUR_FOUR -> 16
            THREE_FOUR -> 12
            FIVE_FOUR -> 20
            SIX_EIGHT -> 12
            SEVEN_EIGHT -> 14
        }

    val beatsPerBar: Int
        get() = numerator
}

enum class SynthWaveform(val label: String) {
    SINE("Sine"),
    TRIANGLE("Triangle"),
    SAW("Saw"),
    SQUARE("Square"),
    FM_BELL("FM Tine")
}

enum class DrumLane(val index: Int, val shortName: String, val fullName: String, val midiNote: Int) {
    KICK(0, "KCK", "Kick", 36),
    SNARE(1, "SNR", "Snare", 38),
    CLAP(2, "CLP", "Clap", 39),
    CLOSED_HAT(3, "CHH", "Closed Hat", 42),
    OPEN_HAT(4, "OHH", "Open Hat", 46),
    PERC_1(5, "PRC", "Perc / Darbuka", 48),
    PERC_2(6, "RIM", "Rim / Wood", 37),
    CRASH(7, "CRS", "Crash / Texture", 49)
}

enum class MelodicPreset(val id: String, val displayName: String, val category: String) {
    ELECTRIC_PIANO("electric_piano", "Tokyo Rhodes EP", "Japanese Jazz Fusion"),
    GROOVY_BASS("groovy_bass", "Shibuya Finger Bass", "Japanese Jazz Fusion"),
    ACOUSTIC_PIANO("acoustic_piano", "Lo-Fi Felt Piano", "Lo-fi Hip-Hop"),
    JAZZ_LEAD("jazz_lead", "Warm Mono Lead", "Japanese Jazz Fusion"),
    ATMOSPHERIC_PAD("atmospheric_pad", "Night Rain Pad", "Ambient"),
    PLUCK_HARP("pluck_harp", "Koto Pluck", "Cinematic"),
    OUD_PLUCK("oud_pluck", "Muscat Oud Pluck", "Omani & Arabic"),
    SUB_BASS("sub_bass", "Deep 808 Sub", "R&B"),
    FUNK_CLAV("funk_clav", "Retro Clavinet", "Funk"),
    SYNTHWAVE_BRASS("synthwave_brass", "Neon Poly Brass", "Synthwave"),
    HOUSE_ORGAN("house_organ", "M1 House Organ", "House"),
    IMPORTED_SAMPLE("imported_sample", "Custom Audio Sample", "Imported")
}

enum class MusicalScale(val label: String, val intervals: List<Int>) {
    CHROMATIC("Chromatic", (0..11).toList()),
    MAJOR("Major (Ionian)", listOf(0, 2, 4, 5, 7, 9, 11)),
    MINOR("Natural Minor", listOf(0, 2, 3, 5, 7, 8, 10)),
    DORIAN("Dorian Jazz", listOf(0, 2, 3, 5, 7, 9, 10)),
    PENTATONIC_MINOR("Minor Pentatonic", listOf(0, 3, 5, 7, 10)),
    HIRAJOSHI("Hirajoshi (JP)", listOf(0, 2, 3, 7, 8)),
    HIJAZ("Hijaz (Arabic)", listOf(0, 1, 4, 5, 7, 8, 11))
}

data class MidiNote(
    val id: String = UUID.randomUUID().toString(),
    val pitch: Int, // MIDI note 24..96 (C4 = 60)
    val startStep: Int, // 0 until (loopBars * stepsPerBar)
    val durationSteps: Int = 2,
    val velocity: Int = 100 // 1..127
)

data class DrumStep(
    val lane: Int, // 0..7
    val step: Int, // 0..31
    val active: Boolean = false,
    val velocity: Int = 105
)

data class SynthParams(
    val waveform: SynthWaveform = SynthWaveform.SAW,
    val attackMs: Float = 15f,
    val decayMs: Float = 260f,
    val sustain: Float = 0.55f,
    val releaseMs: Float = 220f,
    val cutoffHz: Float = 3200f,
    val resonance: Float = 0.28f,
    val lfoRateHz: Float = 2.4f,
    val lfoDepth: Float = 0.12f,
    val detuneCents: Float = 8f
)

data class SampleParams(
    val preset: MelodicPreset = MelodicPreset.ELECTRIC_PIANO,
    val chopStart: Float = 0f,
    val chopEnd: Float = 1f,
    val pitchSemitones: Int = 0,
    val reversed: Boolean = false,
    val importedSampleId: String? = null,
    val loopWaveformPeaks: List<Float> = List(48) { idx ->
        0.25f + 0.6f * kotlin.math.abs(kotlin.math.sin(idx * 0.45f))
    }
)

data class EffectParams(
    val reverbMix: Float = 0.28f,
    val delayMix: Float = 0.22f,
    val delayBeats: Float = 0.5f,
    val chorusMix: Float = 0.18f,
    val driveAmount: Float = 0.08f,
    val compThresholdDb: Float = -14f,
    val filterCutoffHz: Float = 16000f,
    val filterResonance: Float = 0.15f,
    val targetTrackId: String? = null // null = Master bus
)

data class MixerChannel(
    val volume: Float = 0.82f, // 0f..1.2f
    val pan: Float = 0f, // -1f..1f
    val muted: Boolean = false,
    val soloed: Boolean = false,
    val eqLowDb: Float = 0f, // -12..12
    val eqMidDb: Float = 0f,
    val eqHighDb: Float = 0f,
    val compAmount: Float = 0.2f,
    val reverbSend: Float = 0.22f,
    val delaySend: Float = 0.15f
)

data class InstrumentTrack(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val shape: InstrumentShape,
    val color: InstrumentColor,
    val orderIndex: Int = 0,
    val loopBars: Int = 2, // 1, 2, 4, 8, 16
    val drumStepCount: Int = 16, // 16 or 32
    val isPlaying: Boolean = true,
    val isQueuedToToggle: Boolean = false,
    val isOverdubbing: Boolean = false,
    val mixer: MixerChannel = MixerChannel(),
    val synthParams: SynthParams = SynthParams(),
    val sampleParams: SampleParams = SampleParams(),
    val effectParams: EffectParams = EffectParams(),
    val drumSteps: List<DrumStep> = emptyList(),
    val notes: List<MidiNote> = emptyList(),
    val recordedSampleId: String? = null
)

data class ArrangementClip(
    val id: String = UUID.randomUUID().toString(),
    val trackId: String,
    val startBar: Int,
    val lengthBars: Int,
    val trimStartBars: Int = 0,
    val fadeInBars: Float = 0f,
    val fadeOutBars: Float = 0f,
    val gainStart: Float = 1f,
    val gainEnd: Float = 1f
)

data class ArrangementMarker(
    val id: String = UUID.randomUUID().toString(),
    val bar: Int,
    val label: String,
    val color: InstrumentColor = InstrumentColor.PEACH
)

data class Scene(
    val id: String = UUID.randomUUID().toString(),
    val index: Int,
    val name: String,
    val activeTrackIds: Set<String>
)

data class PolyProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val subtitle: String = "Live Loop Session",
    val bpm: Int = 88,
    val swing: Float = 0.18f, // 0f..0.75f
    val timeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
    val metronomeEnabled: Boolean = false,
    val countInBars: Int = 1, // 0, 1, 2
    val masterVolume: Float = 0.88f,
    val masterLimiterEnabled: Boolean = true,
    val scaleRootMidi: Int = 0, // 0 = C .. 11 = B
    val scaleType: MusicalScale = MusicalScale.DORIAN,
    val tracks: List<InstrumentTrack> = emptyList(),
    val clips: List<ArrangementClip> = emptyList(),
    val markers: List<ArrangementMarker> = emptyList(),
    val scenes: List<Scene> = emptyList(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
    val isDemo: Boolean = false
)

data class ImportedSampleMeta(
    val id: String,
    val name: String,
    val durationMs: Long,
    val sampleRate: Int,
    val filePath: String,
    val waveformPeaks: List<Float>,
    val isMicRecording: Boolean = false
)

data class SoundLibraryItem(
    val id: String,
    val name: String,
    val category: String,
    val shape: InstrumentShape,
    val color: InstrumentColor,
    val description: String,
    val bpmHint: Int,
    val preset: MelodicPreset = MelodicPreset.ELECTRIC_PIANO,
    val synthParams: SynthParams? = null,
    val drumPattern: List<DrumStep> = emptyList(),
    val notes: List<MidiNote> = emptyList(),
    val loopBars: Int = 2
)

data class AudioTelemetrySnapshot(
    val isPlaying: Boolean = false,
    val isRecording: Boolean = false,
    val countInBeatsRemaining: Int = 0,
    val currentBar: Int = 0,
    val currentBeat: Int = 0,
    val currentStep: Int = 0,
    val barProgress: Float = 0f,
    val beatPulse: Float = 0f,
    val masterPeakLeft: Float = 0f,
    val masterPeakRight: Float = 0f,
    val masterClipped: Boolean = false,
    val trackLevels: Map<String, Float> = emptyMap(),
    val trackLoopProgress: Map<String, Float> = emptyMap(),
    val waveformSamples: List<Float> = List(32) { 0f },
    val bpm: Int = 88,
    val stepsPerBar: Int = 16,
    val transportSamples: Long = 0L
)

enum class ExportKind {
    WAV_MIXDOWN,
    WAV_STEMS,
    MIDI_STANDARD,
    PROJECT_BACKUP
}

data class ExportProgressState(
    val isExporting: Boolean = false,
    val kind: ExportKind? = null,
    val progress: Float = 0f,
    val statusText: String = "",
    val completedMessage: String? = null
)

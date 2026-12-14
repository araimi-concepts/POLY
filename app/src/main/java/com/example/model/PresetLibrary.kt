package com.example.model

object PresetLibrary {

    val categories = listOf(
        "All",
        "Lo-fi hip-hop",
        "Japanese jazz fusion",
        "Ambient",
        "House",
        "Electronic",
        "Synthwave",
        "Cinematic",
        "R&B",
        "Funk",
        "Omani & Arabic"
    )

    val items: List<SoundLibraryItem> by lazy {
        listOf(
            SoundLibraryItem(
                id = "lib_lofi_rhodes",
                name = "Shibuya Dusty Rhodes",
                category = "Japanese jazz fusion",
                shape = InstrumentShape.DIAMOND,
                color = InstrumentColor.PEACH,
                description = "Warm Maj9 & Min11 electric piano chords with gentle tape saturation.",
                bpmHint = 88,
                preset = MelodicPreset.ELECTRIC_PIANO,
                notes = listOf(
                    MidiNote(pitch = 62, startStep = 0, durationSteps = 6, velocity = 92),
                    MidiNote(pitch = 65, startStep = 0, durationSteps = 6, velocity = 88),
                    MidiNote(pitch = 69, startStep = 0, durationSteps = 6, velocity = 90),
                    MidiNote(pitch = 72, startStep = 0, durationSteps = 6, velocity = 84),
                    MidiNote(pitch = 64, startStep = 8, durationSteps = 8, velocity = 90),
                    MidiNote(pitch = 67, startStep = 8, durationSteps = 8, velocity = 86),
                    MidiNote(pitch = 71, startStep = 8, durationSteps = 8, velocity = 88),
                    MidiNote(pitch = 74, startStep = 8, durationSteps = 8, velocity = 82)
                ),
                loopBars = 2
            ),
            SoundLibraryItem(
                id = "lib_lofi_kit",
                name = "Kissa Vinyl Kit",
                category = "Lo-fi hip-hop",
                shape = InstrumentShape.SQUARE,
                color = InstrumentColor.MATCHA,
                description = "Dusty swung boom-bap kick, brush snare, and soft hi-hat groove.",
                bpmHint = 86,
                drumPattern = buildDrumSteps(
                    kick = listOf(0, 7, 10),
                    snare = listOf(4, 12),
                    hat = listOf(0, 2, 4, 6, 8, 10, 12, 14),
                    perc = listOf(15)
                ),
                loopBars = 1
            ),
            SoundLibraryItem(
                id = "lib_fusion_bass",
                name = "Casiopea Slap & Finger Bass",
                category = "Japanese jazz fusion",
                shape = InstrumentShape.DIAMOND,
                color = InstrumentColor.ICE_BLUE,
                description = "Syncopated fusion bassline in D Dorian with octave pops.",
                bpmHint = 96,
                preset = MelodicPreset.GROOVY_BASS,
                notes = listOf(
                    MidiNote(pitch = 38, startStep = 0, durationSteps = 3, velocity = 112),
                    MidiNote(pitch = 50, startStep = 3, durationSteps = 1, velocity = 96),
                    MidiNote(pitch = 43, startStep = 6, durationSteps = 2, velocity = 104),
                    MidiNote(pitch = 45, startStep = 8, durationSteps = 3, velocity = 110),
                    MidiNote(pitch = 48, startStep = 12, durationSteps = 2, velocity = 100),
                    MidiNote(pitch = 50, startStep = 14, durationSteps = 2, velocity = 95)
                ),
                loopBars = 1
            ),
            SoundLibraryItem(
                id = "lib_ambient_pad",
                name = "Kyoto Mist Pad",
                category = "Ambient",
                shape = InstrumentShape.CIRCLE,
                color = InstrumentColor.SOFT_PINK,
                description = "Slow-blooming stereo pad loop for spacious harmonic beds.",
                bpmHint = 75,
                preset = MelodicPreset.ATMOSPHERIC_PAD,
                synthParams = SynthParams(
                    waveform = SynthWaveform.TRIANGLE,
                    attackMs = 280f,
                    decayMs = 450f,
                    sustain = 0.85f,
                    releaseMs = 600f,
                    cutoffHz = 1800f,
                    lfoRateHz = 0.6f,
                    lfoDepth = 0.22f
                ),
                notes = listOf(
                    MidiNote(pitch = 57, startStep = 0, durationSteps = 16, velocity = 78),
                    MidiNote(pitch = 60, startStep = 0, durationSteps = 16, velocity = 72),
                    MidiNote(pitch = 64, startStep = 0, durationSteps = 16, velocity = 74),
                    MidiNote(pitch = 67, startStep = 16, durationSteps = 16, velocity = 76)
                ),
                loopBars = 2
            ),
            SoundLibraryItem(
                id = "lib_house_drums",
                name = "Deep Terrace 909",
                category = "House",
                shape = InstrumentShape.SQUARE,
                color = InstrumentColor.BUTTER,
                description = "Four-on-the-floor house pulse with crisp off-beat open hats and clap.",
                bpmHint = 122,
                drumPattern = buildDrumSteps(
                    kick = listOf(0, 4, 8, 12),
                    clap = listOf(4, 12),
                    hat = listOf(0, 4, 8, 12),
                    openHat = listOf(2, 6, 10, 14)
                ),
                loopBars = 1
            ),
            SoundLibraryItem(
                id = "lib_house_organ",
                name = "M1 Chord Organ",
                category = "House",
                shape = InstrumentShape.DIAMOND,
                color = InstrumentColor.LAVENDER,
                description = "Classic percussive organ stabs for deep house & UK garage.",
                bpmHint = 124,
                preset = MelodicPreset.HOUSE_ORGAN,
                notes = listOf(
                    MidiNote(pitch = 60, startStep = 0, durationSteps = 2, velocity = 105),
                    MidiNote(pitch = 63, startStep = 0, durationSteps = 2, velocity = 100),
                    MidiNote(pitch = 67, startStep = 0, durationSteps = 2, velocity = 100),
                    MidiNote(pitch = 62, startStep = 6, durationSteps = 2, velocity = 98),
                    MidiNote(pitch = 65, startStep = 6, durationSteps = 2, velocity = 94),
                    MidiNote(pitch = 69, startStep = 6, durationSteps = 2, velocity = 94),
                    MidiNote(pitch = 63, startStep = 10, durationSteps = 3, velocity = 102)
                ),
                loopBars = 1
            ),
            SoundLibraryItem(
                id = "lib_electronic_arp",
                name = "Modular Acid Arp",
                category = "Electronic",
                shape = InstrumentShape.TRIANGLE,
                color = InstrumentColor.ICE_BLUE,
                description = "Resonant sawtooth arpeggio with snappy filter decay.",
                bpmHint = 128,
                synthParams = SynthParams(
                    waveform = SynthWaveform.SAW,
                    attackMs = 4f,
                    decayMs = 150f,
                    sustain = 0.25f,
                    releaseMs = 110f,
                    cutoffHz = 2400f,
                    resonance = 0.62f,
                    lfoRateHz = 3.2f,
                    lfoDepth = 0.18f
                ),
                notes = listOf(
                    MidiNote(pitch = 48, startStep = 0, durationSteps = 1, velocity = 110),
                    MidiNote(pitch = 55, startStep = 2, durationSteps = 1, velocity = 96),
                    MidiNote(pitch = 60, startStep = 4, durationSteps = 1, velocity = 108),
                    MidiNote(pitch = 63, startStep = 6, durationSteps = 1, velocity = 102),
                    MidiNote(pitch = 60, startStep = 8, durationSteps = 1, velocity = 105),
                    MidiNote(pitch = 55, startStep = 10, durationSteps = 1, velocity = 94),
                    MidiNote(pitch = 58, startStep = 12, durationSteps = 1, velocity = 112),
                    MidiNote(pitch = 62, startStep = 14, durationSteps = 1, velocity = 98)
                ),
                loopBars = 1
            ),
            SoundLibraryItem(
                id = "lib_synthwave_brass",
                name = "1984 Midnight Poly",
                category = "Synthwave",
                shape = InstrumentShape.TRIANGLE,
                color = InstrumentColor.SOFT_PINK,
                description = "Detuned analog poly brass synth with lush chorus shimmer.",
                bpmHint = 108,
                preset = MelodicPreset.SYNTHWAVE_BRASS,
                synthParams = SynthParams(
                    waveform = SynthWaveform.SAW,
                    attackMs = 45f,
                    decayMs = 340f,
                    sustain = 0.7f,
                    releaseMs = 280f,
                    cutoffHz = 2900f,
                    resonance = 0.25f,
                    detuneCents = 14f
                ),
                notes = listOf(
                    MidiNote(pitch = 57, startStep = 0, durationSteps = 8, velocity = 96),
                    MidiNote(pitch = 64, startStep = 0, durationSteps = 8, velocity = 96),
                    MidiNote(pitch = 60, startStep = 8, durationSteps = 8, velocity = 94),
                    MidiNote(pitch = 67, startStep = 8, durationSteps = 8, velocity = 94)
                ),
                loopBars = 1
            ),
            SoundLibraryItem(
                id = "lib_cinematic_koto",
                name = "Kamakura Pluck Ensemble",
                category = "Cinematic",
                shape = InstrumentShape.DIAMOND,
                color = InstrumentColor.BUTTER,
                description = "Delicate Hirajoshi pentatonic plucks for filmic motion.",
                bpmHint = 84,
                preset = MelodicPreset.PLUCK_HARP,
                notes = listOf(
                    MidiNote(pitch = 62, startStep = 0, durationSteps = 2, velocity = 98),
                    MidiNote(pitch = 64, startStep = 3, durationSteps = 2, velocity = 92),
                    MidiNote(pitch = 65, startStep = 6, durationSteps = 2, velocity = 95),
                    MidiNote(pitch = 69, startStep = 8, durationSteps = 3, velocity = 104),
                    MidiNote(pitch = 70, startStep = 12, durationSteps = 4, velocity = 90)
                ),
                loopBars = 1
            ),
            SoundLibraryItem(
                id = "lib_rnb_sub",
                name = "Velvet 808 Glide",
                category = "R&B",
                shape = InstrumentShape.DIAMOND,
                color = InstrumentColor.LAVENDER,
                description = "Deep warm sub-bass tailored for neo-soul & slow R&B.",
                bpmHint = 76,
                preset = MelodicPreset.SUB_BASS,
                notes = listOf(
                    MidiNote(pitch = 36, startStep = 0, durationSteps = 6, velocity = 118),
                    MidiNote(pitch = 41, startStep = 8, durationSteps = 4, velocity = 110),
                    MidiNote(pitch = 43, startStep = 12, durationSteps = 4, velocity = 106)
                ),
                loopBars = 1
            ),
            SoundLibraryItem(
                id = "lib_funk_clav",
                name = "Clavinet Pocket",
                category = "Funk",
                shape = InstrumentShape.DIAMOND,
                color = InstrumentColor.PEACH,
                description = "Punchy syncopated funk clav riff on the 16th-note grid.",
                bpmHint = 104,
                preset = MelodicPreset.FUNK_CLAV,
                notes = listOf(
                    MidiNote(pitch = 64, startStep = 0, durationSteps = 1, velocity = 112),
                    MidiNote(pitch = 67, startStep = 3, durationSteps = 1, velocity = 104),
                    MidiNote(pitch = 69, startStep = 6, durationSteps = 1, velocity = 110),
                    MidiNote(pitch = 67, startStep = 8, durationSteps = 2, velocity = 100),
                    MidiNote(pitch = 64, startStep = 11, durationSteps = 1, velocity = 108),
                    MidiNote(pitch = 62, startStep = 14, durationSteps = 2, velocity = 96)
                ),
                loopBars = 1
            ),
            SoundLibraryItem(
                id = "lib_omani_baraah",
                name = "Omani Al-Bar'ah & Rahmani Pulse",
                category = "Omani & Arabic",
                shape = InstrumentShape.SQUARE,
                color = InstrumentColor.BUTTER,
                description = "Traditional Omani-inspired kasir/rahmani percussion & darbuka groove.",
                bpmHint = 110,
                drumPattern = buildDrumSteps(
                    kick = listOf(0, 6, 8, 14),
                    perc = listOf(0, 3, 6, 8, 11, 12, 14),
                    rim = listOf(2, 4, 10, 15),
                    hat = listOf(0, 2, 4, 6, 8, 10, 12, 14)
                ),
                loopBars = 1
            ),
            SoundLibraryItem(
                id = "lib_arabic_oud",
                name = "Muscat Oud Maqam Hijaz",
                category = "Omani & Arabic",
                shape = InstrumentShape.DIAMOND,
                color = InstrumentColor.PEACH,
                description = "Expressive plucked Oud phrase in Maqam Hijaz (D - Eb - F# - G - A).",
                bpmHint = 96,
                preset = MelodicPreset.OUD_PLUCK,
                notes = listOf(
                    MidiNote(pitch = 62, startStep = 0, durationSteps = 3, velocity = 108),
                    MidiNote(pitch = 63, startStep = 3, durationSteps = 2, velocity = 98),
                    MidiNote(pitch = 66, startStep = 5, durationSteps = 3, velocity = 112),
                    MidiNote(pitch = 67, startStep = 8, durationSteps = 2, velocity = 104),
                    MidiNote(pitch = 69, startStep = 10, durationSteps = 3, velocity = 108),
                    MidiNote(pitch = 66, startStep = 13, durationSteps = 1, velocity = 96),
                    MidiNote(pitch = 63, startStep = 14, durationSteps = 2, velocity = 92)
                ),
                loopBars = 1
            ),
            SoundLibraryItem(
                id = "lib_tape_fx",
                name = "Warm Space & Tape Hexagon",
                category = "Lo-fi hip-hop",
                shape = InstrumentShape.HEXAGON,
                color = InstrumentColor.LAVENDER,
                description = "Master warmth effect rack with stereo tape delay, chorus, and gentle reverb.",
                bpmHint = 88,
                loopBars = 2
            )
        )
    }

    fun buildDrumSteps(
        kick: List<Int> = emptyList(),
        snare: List<Int> = emptyList(),
        clap: List<Int> = emptyList(),
        hat: List<Int> = emptyList(),
        openHat: List<Int> = emptyList(),
        perc: List<Int> = emptyList(),
        rim: List<Int> = emptyList(),
        crash: List<Int> = emptyList()
    ): List<DrumStep> {
        val result = mutableListOf<DrumStep>()
        kick.forEach { result.add(DrumStep(DrumLane.KICK.index, it, true, 118)) }
        snare.forEach { result.add(DrumStep(DrumLane.SNARE.index, it, true, 108)) }
        clap.forEach { result.add(DrumStep(DrumLane.CLAP.index, it, true, 102)) }
        hat.forEach { result.add(DrumStep(DrumLane.CLOSED_HAT.index, it, true, 84)) }
        openHat.forEach { result.add(DrumStep(DrumLane.OPEN_HAT.index, it, true, 90)) }
        perc.forEach { result.add(DrumStep(DrumLane.PERC_1.index, it, true, 96)) }
        rim.forEach { result.add(DrumStep(DrumLane.PERC_2.index, it, true, 88)) }
        crash.forEach { result.add(DrumStep(DrumLane.CRASH.index, it, true, 95)) }
        return result
    }
}

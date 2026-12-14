package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioFileDecoder
import com.example.audio.MidiAndBackupExporter
import com.example.audio.OfflineAudioRenderer
import com.example.audio.PolyAudioEngine
import com.example.audio.SampleBufferStore
import com.example.data.ai.PolyBrainRepository
import com.example.data.ai.PolyBrainSuggestion
import com.example.data.ai.PolyBrainUiState
import com.example.data.local.PreferencesRepository
import com.example.data.local.ProjectRepository
import com.example.demo.DemoProjectFactory
import com.example.model.ArrangementClip
import com.example.model.ArrangementMarker
import com.example.model.AudioTelemetrySnapshot
import com.example.model.DrumLane
import com.example.model.DrumStep
import com.example.model.EffectParams
import com.example.model.ExportKind
import com.example.model.ExportProgressState
import com.example.model.ImportedSampleMeta
import com.example.model.InstrumentColor
import com.example.model.InstrumentShape
import com.example.model.InstrumentTrack
import com.example.model.MelodicPreset
import com.example.model.MidiNote
import com.example.model.MixerChannel
import com.example.model.MusicalScale
import com.example.model.PolyProject
import com.example.model.SampleParams
import com.example.model.Scene
import com.example.model.SoundLibraryItem
import com.example.model.SynthParams
import com.example.model.TimeSignature
import com.example.model.WorkspaceTab
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.random.Random

class PolyViewModel(application: Application) : AndroidViewModel(application) {

    val audioEngine = PolyAudioEngine()
    private val projectRepo = ProjectRepository(application)
    private val prefsRepo = PreferencesRepository(application)
    private val brainRepo = PolyBrainRepository()

    private val _project = MutableStateFlow(DemoProjectFactory.createAfterHoursInTokyo())
    val project: StateFlow<PolyProject> = _project.asStateFlow()

    val telemetry: StateFlow<AudioTelemetrySnapshot> = audioEngine.telemetry

    private val _activeTab = MutableStateFlow(WorkspaceTab.CREATE)
    val activeTab: StateFlow<WorkspaceTab> = _activeTab.asStateFlow()

    private val _selectedTrackId = MutableStateFlow<String?>(_project.value.tracks.firstOrNull()?.id)
    val selectedTrackId: StateFlow<String?> = _selectedTrackId.asStateFlow()

    private val _editingTrackId = MutableStateFlow<String?>(null)
    val editingTrackId: StateFlow<String?> = _editingTrackId.asStateFlow()

    private val _showBrainSheet = MutableStateFlow(false)
    val showBrainSheet: StateFlow<Boolean> = _showBrainSheet.asStateFlow()

    private val _brainState = MutableStateFlow<PolyBrainUiState>(PolyBrainUiState.Idle)
    val brainState: StateFlow<PolyBrainUiState> = _brainState.asStateFlow()

    private val _exportState = MutableStateFlow(ExportProgressState())
    val exportState: StateFlow<ExportProgressState> = _exportState.asStateFlow()

    private val _recordingTrackId = MutableStateFlow<String?>(null)
    val recordingTrackId: StateFlow<String?> = _recordingTrackId.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val savedProjects: StateFlow<List<PolyProject>> = projectRepo.projectsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val importedSamples: StateFlow<List<ImportedSampleMeta>> = projectRepo.importedSamplesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val darkTheme: StateFlow<Boolean> = prefsRepo.darkThemeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val reducedMotion: StateFlow<Boolean> = prefsRepo.reducedMotionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val exportSampleRate: StateFlow<Int> = prefsRepo.exportSampleRateFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 44100)

    private val _showTutorial = MutableStateFlow(false)
    val showTutorial: StateFlow<Boolean> = _showTutorial.asStateFlow()

    private val undoStack = ArrayDeque<PolyProject>()
    private val redoStack = ArrayDeque<PolyProject>()
    val canUndo: StateFlow<Boolean> get() = _canUndo
    val canRedo: StateFlow<Boolean> get() = _canRedo
    private val _canUndo = MutableStateFlow(false)
    private val _canRedo = MutableStateFlow(false)

    private val tapTimestamps = ArrayDeque<Long>()
    private var debouncedSaveJob: Job? = null

    init {
        audioEngine.onBarBoundary = {
            applyQueuedLoopToggles()
        }
        audioEngine.updateProject(_project.value)
        audioEngine.startEngine()

        viewModelScope.launch {
            val seeded = projectRepo.ensureDemoSeeded()
            _project.value = seeded
            _selectedTrackId.value = seeded.tracks.firstOrNull()?.id
            audioEngine.updateProject(seeded)

            if (!prefsRepo.isTutorialCompleted()) {
                _showTutorial.value = true
            }
        }
    }

    override fun onCleared() {
        debouncedSaveJob?.cancel()
        audioEngine.stopEngine()
        super.onCleared()
    }

    fun selectTab(tab: WorkspaceTab) {
        _activeTab.value = tab
        audioEngine.setArrangementPlaybackMode(tab == WorkspaceTab.ARRANGE)
    }

    fun selectTrack(trackId: String?) {
        _selectedTrackId.value = trackId
    }

    fun openTrackEditor(trackId: String) {
        _selectedTrackId.value = trackId
        _editingTrackId.value = trackId
    }

    fun closeTrackEditor() {
        _editingTrackId.value = null
    }

    fun setShowBrainSheet(show: Boolean) {
        _showBrainSheet.value = show
    }

    fun openTutorial() {
        _showTutorial.value = true
    }

    fun dismissTutorial(startDemoPlayback: Boolean = false) {
        _showTutorial.value = false
        viewModelScope.launch {
            prefsRepo.setTutorialCompleted(true)
        }
        if (startDemoPlayback && !telemetry.value.isPlaying) {
            audioEngine.startTransport(withCountIn = false)
        }
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun toggleDarkTheme() {
        viewModelScope.launch { prefsRepo.setDarkTheme(!darkTheme.value) }
    }

    fun toggleReducedMotion() {
        viewModelScope.launch { prefsRepo.setReducedMotion(!reducedMotion.value) }
    }

    fun setExportSampleRate(rate: Int) {
        viewModelScope.launch { prefsRepo.setExportSampleRate(rate) }
    }

    private fun scheduleProjectSave(project: PolyProject, immediate: Boolean) {
        debouncedSaveJob?.cancel()
        debouncedSaveJob = viewModelScope.launch(Dispatchers.IO) {
            if (!immediate) delay(380)
            projectRepo.saveProject(project)
        }
    }

    private fun commitProject(recordUndo: Boolean = true, transform: (PolyProject) -> PolyProject) {
        val prev = _project.value
        val next = transform(prev).copy(updatedAtMillis = System.currentTimeMillis())
        if (next == prev) return
        if (recordUndo) {
            undoStack.addLast(prev)
            if (undoStack.size > 40) undoStack.removeFirst()
            redoStack.clear()
            _canUndo.value = undoStack.isNotEmpty()
            _canRedo.value = false
        }
        _project.value = next
        audioEngine.updateProject(next)
        scheduleProjectSave(next, immediate = recordUndo)
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_project.value)
        _project.value = prev
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
        audioEngine.updateProject(prev)
        viewModelScope.launch { projectRepo.saveProject(prev) }
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_project.value)
        _project.value = next
        _canUndo.value = undoStack.isNotEmpty()
        _canRedo.value = redoStack.isNotEmpty()
        audioEngine.updateProject(next)
        viewModelScope.launch { projectRepo.saveProject(next) }
    }

    // Transport Controls
    fun togglePlay(withCountIn: Boolean = false) = audioEngine.togglePlay(withCountIn)
    fun stopPlayback() = audioEngine.stopTransport()
    fun seekToBar(bar: Int) = audioEngine.seekToBar(bar)

    fun setBpm(bpm: Int) = commitProject(recordUndo = false) { it.copy(bpm = bpm.coerceIn(40, 240)) }
    fun setSwing(swing: Float) = commitProject(recordUndo = false) { it.copy(swing = swing.coerceIn(0f, 0.75f)) }
    fun setTimeSignature(ts: TimeSignature) = commitProject { it.copy(timeSignature = ts) }
    fun toggleMetronome() = commitProject(recordUndo = false) { it.copy(metronomeEnabled = !it.metronomeEnabled) }
    fun setCountInBars(bars: Int) = commitProject(recordUndo = false) { it.copy(countInBars = bars.coerceIn(0, 2)) }
    fun setScale(root: Int, scale: MusicalScale) = commitProject { it.copy(scaleRootMidi = root, scaleType = scale) }
    fun setMasterVolume(vol: Float) = commitProject(recordUndo = false) { it.copy(masterVolume = vol.coerceIn(0f, 1.2f)) }
    fun toggleMasterLimiter() = commitProject(recordUndo = false) { it.copy(masterLimiterEnabled = !it.masterLimiterEnabled) }

    fun tapTempo() {
        val now = System.currentTimeMillis()
        if (tapTimestamps.isNotEmpty() && now - tapTimestamps.last() > 2200L) {
            tapTimestamps.clear()
        }
        tapTimestamps.addLast(now)
        if (tapTimestamps.size > 5) tapTimestamps.removeFirst()
        if (tapTimestamps.size >= 2) {
            val intervals = tapTimestamps.zipWithNext { a, b -> (b - a).toDouble() }
            val avgMs = intervals.average()
            if (avgMs > 200.0) {
                val bpm = (60_000.0 / avgMs).roundToInt().coerceIn(40, 240)
                setBpm(bpm)
            }
        }
    }

    // Quantized Live Loop Performance
    fun toggleTrackPlay(trackId: String) {
        if (!telemetry.value.isPlaying) {
            commitProject(recordUndo = false) { proj ->
                proj.copy(tracks = proj.tracks.map { t ->
                    if (t.id == trackId) t.copy(isPlaying = !t.isPlaying, isQueuedToToggle = false) else t
                })
            }
        } else {
            commitProject(recordUndo = false) { proj ->
                proj.copy(tracks = proj.tracks.map { t ->
                    if (t.id == trackId) t.copy(isQueuedToToggle = !t.isQueuedToToggle) else t
                })
            }
        }
    }

    private fun applyQueuedLoopToggles() {
        val current = _project.value
        if (current.tracks.none { it.isQueuedToToggle }) return
        val updated = current.copy(tracks = current.tracks.map { t ->
            if (t.isQueuedToToggle) t.copy(isPlaying = !t.isPlaying, isQueuedToToggle = false) else t
        })
        _project.value = updated
        audioEngine.updateProject(updated)
    }

    fun launchScene(scene: Scene) {
        commitProject(recordUndo = false) { proj ->
            proj.copy(tracks = proj.tracks.map { t ->
                t.copy(isPlaying = t.id in scene.activeTrackIds, isQueuedToToggle = false)
            })
        }
    }

    // Instrument Management
    fun addInstrument(shape: InstrumentShape, color: InstrumentColor, name: String? = null) {
        val newTrack = InstrumentTrack(
            name = name ?: when (shape) {
                InstrumentShape.CIRCLE -> "Audio Loop"
                InstrumentShape.SQUARE -> "Drum Rack"
                InstrumentShape.TRIANGLE -> "Poly Synth"
                InstrumentShape.DIAMOND -> "Melodic Keys"
                InstrumentShape.HEXAGON -> "FX Rack"
            },
            shape = shape,
            color = color,
            orderIndex = _project.value.tracks.size,
            loopBars = if (shape == InstrumentShape.SQUARE) 1 else 2,
            drumSteps = if (shape == InstrumentShape.SQUARE) {
                listOf(
                    DrumStep(DrumLane.KICK.index, 0, true, 112),
                    DrumStep(DrumLane.KICK.index, 8, true, 108),
                    DrumStep(DrumLane.SNARE.index, 4, true, 104),
                    DrumStep(DrumLane.SNARE.index, 12, true, 104)
                )
            } else emptyList(),
            notes = if (shape == InstrumentShape.TRIANGLE || shape == InstrumentShape.DIAMOND) {
                listOf(MidiNote(pitch = 60, startStep = 0, durationSteps = 4, velocity = 95))
            } else emptyList()
        )
        commitProject { proj ->
            proj.copy(tracks = proj.tracks + newTrack)
        }
        _selectedTrackId.value = newTrack.id
        _editingTrackId.value = newTrack.id
    }

    fun addLibraryItemToProject(item: SoundLibraryItem) {
        val track = InstrumentTrack(
            name = item.name,
            shape = item.shape,
            color = item.color,
            orderIndex = _project.value.tracks.size,
            loopBars = item.loopBars,
            synthParams = item.synthParams ?: SynthParams(),
            sampleParams = SampleParams(preset = item.preset),
            drumSteps = item.drumPattern,
            notes = item.notes
        )
        commitProject { proj -> proj.copy(tracks = proj.tracks + track) }
        _selectedTrackId.value = track.id
        showTempStatus("Added '${item.name}' to studio")
    }

    fun duplicateTrack(trackId: String) {
        val src = _project.value.tracks.firstOrNull { it.id == trackId } ?: return
        val copy = src.copy(
            id = UUID.randomUUID().toString(),
            name = "${src.name} II",
            orderIndex = _project.value.tracks.size
        )
        commitProject { proj -> proj.copy(tracks = proj.tracks + copy) }
        _selectedTrackId.value = copy.id
    }

    fun renameTrack(trackId: String, newName: String) {
        if (newName.isBlank()) return
        commitProject { proj ->
            proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(name = newName.trim()) else it })
        }
    }

    fun recolorTrack(trackId: String, color: InstrumentColor) {
        commitProject { proj ->
            proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(color = color) else it })
        }
    }

    fun deleteTrack(trackId: String) {
        commitProject { proj ->
            val filtered = proj.tracks.filterNot { it.id == trackId }
                .mapIndexed { idx, t -> t.copy(orderIndex = idx) }
            val filteredClips = proj.clips.filterNot { it.trackId == trackId }
            proj.copy(tracks = filtered, clips = filteredClips)
        }
        if (_selectedTrackId.value == trackId) {
            _selectedTrackId.value = _project.value.tracks.firstOrNull()?.id
        }
        if (_editingTrackId.value == trackId) {
            _editingTrackId.value = null
        }
    }

    fun moveTrackOrder(trackId: String, delta: Int) {
        val tracks = _project.value.tracks.toMutableList()
        val idx = tracks.indexOfFirst { it.id == trackId }
        val target = (idx + delta).coerceIn(0, tracks.lastIndex)
        if (idx < 0 || idx == target) return
        val item = tracks.removeAt(idx)
        tracks.add(target, item)
        commitProject { proj ->
            proj.copy(tracks = tracks.mapIndexed { i, t -> t.copy(orderIndex = i) })
        }
    }

    fun setTrackLoopBars(trackId: String, bars: Int) {
        commitProject { proj ->
            proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(loopBars = bars) else it })
        }
    }

    fun setDrumStepCount(trackId: String, steps: Int) {
        commitProject { proj ->
            proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(drumStepCount = steps) else it })
        }
    }

    fun toggleOverdub(trackId: String) {
        commitProject(recordUndo = false) { proj ->
            proj.copy(tracks = proj.tracks.map {
                if (it.id == trackId) it.copy(isOverdubbing = !it.isOverdubbing) else it
            })
        }
    }

    fun toggleDrumStep(trackId: String, lane: Int, step: Int) {
        commitProject { proj ->
            proj.copy(tracks = proj.tracks.map { t ->
                if (t.id != trackId) t else {
                    val existing = t.drumSteps.firstOrNull { it.lane == lane && it.step == step }
                    val updatedSteps = if (existing != null) {
                        t.drumSteps.filterNot { it.lane == lane && it.step == step }
                    } else {
                        t.drumSteps + DrumStep(lane = lane, step = step, active = true, velocity = 108)
                    }
                    t.copy(drumSteps = updatedSteps)
                }
            })
        }
    }

    fun auditionAndRecordNote(track: InstrumentTrack, midiNote: Int) {
        audioEngine.auditionNote(track, midiNote)
        if (telemetry.value.isPlaying && track.isOverdubbing) {
            val totalSteps = track.loopBars * _project.value.timeSignature.stepsPerBar
            val step = (telemetry.value.currentBar * _project.value.timeSignature.stepsPerBar + telemetry.value.currentStep) % totalSteps.coerceAtLeast(1)
            addOrToggleMidiNote(track.id, midiNote, step, 2)
        }
    }

    fun auditionAndRecordDrum(track: InstrumentTrack, lane: DrumLane) {
        audioEngine.auditionDrum(track, lane)
        if (telemetry.value.isPlaying && track.isOverdubbing) {
            val step = telemetry.value.currentStep % track.drumStepCount.coerceAtLeast(1)
            commitProject { proj ->
                proj.copy(tracks = proj.tracks.map { t ->
                    if (t.id != track.id) t else {
                        val exists = t.drumSteps.any { it.lane == lane.index && it.step == step }
                        if (exists) t else t.copy(drumSteps = t.drumSteps + DrumStep(lane.index, step, true, 110))
                    }
                })
            }
        }
    }

    fun addOrToggleMidiNote(trackId: String, pitch: Int, startStep: Int, durationSteps: Int = 2) {
        commitProject { proj ->
            proj.copy(tracks = proj.tracks.map { t ->
                if (t.id != trackId) t else {
                    val existing = t.notes.firstOrNull { it.pitch == pitch && it.startStep == startStep }
                    val newNotes = if (existing != null) {
                        t.notes.filterNot { it.id == existing.id }
                    } else {
                        t.notes + MidiNote(pitch = pitch, startStep = startStep, durationSteps = durationSteps, velocity = 98)
                    }
                    t.copy(notes = newNotes)
                }
            })
        }
    }

    fun updateNoteVelocity(trackId: String, noteId: String, velocity: Int) {
        commitProject(recordUndo = false) { proj ->
            proj.copy(tracks = proj.tracks.map { t ->
                if (t.id != trackId) t else t.copy(notes = t.notes.map { n ->
                    if (n.id == noteId) n.copy(velocity = velocity.coerceIn(20, 127)) else n
                })
            })
        }
    }

    fun quantizeTrackNotes(trackId: String, gridSize: Int = 2) {
        commitProject { proj ->
            proj.copy(tracks = proj.tracks.map { t ->
                if (t.id != trackId) t else t.copy(notes = t.notes.map { n ->
                    val snapped = ((n.startStep + gridSize / 2) / gridSize) * gridSize
                    n.copy(startStep = snapped.coerceIn(0, (t.loopBars * proj.timeSignature.stepsPerBar - 1).coerceAtLeast(0)))
                })
            })
        }
        showTempStatus("Quantized pattern to 1/${16 / gridSize} grid")
    }

    fun insertChordAtStep(trackId: String, rootMidi: Int, intervals: List<Int>, startStep: Int) {
        commitProject { proj ->
            proj.copy(tracks = proj.tracks.map { t ->
                if (t.id != trackId) t else {
                    val chordNotes = intervals.map { iv ->
                        MidiNote(pitch = (rootMidi + iv).coerceIn(36, 90), startStep = startStep, durationSteps = 4, velocity = 90)
                    }
                    t.copy(notes = t.notes + chordNotes)
                }
            })
        }
    }

    fun randomizeTrackPattern(trackId: String) {
        val scale = _project.value.scaleType.intervals
        val root = 60 + _project.value.scaleRootMidi
        commitProject { proj ->
            proj.copy(tracks = proj.tracks.map { t ->
                if (t.id != trackId) t else if (t.shape == InstrumentShape.SQUARE) {
                    val steps = mutableListOf<DrumStep>()
                    for (s in 0 until t.drumStepCount) {
                        if (s % 4 == 0 || Random.nextFloat() < 0.16f) steps.add(DrumStep(DrumLane.KICK.index, s, true, 114))
                        if (s % 8 == 4) steps.add(DrumStep(DrumLane.SNARE.index, s, true, 104))
                        if (s % 2 == 0 || Random.nextFloat() < 0.28f) steps.add(DrumStep(DrumLane.CLOSED_HAT.index, s, true, Random.nextInt(65, 96)))
                        if (Random.nextFloat() < 0.14f) steps.add(DrumStep(DrumLane.PERC_1.index, s, true, 92))
                    }
                    t.copy(drumSteps = steps)
                } else {
                    val maxStep = (t.loopBars * proj.timeSignature.stepsPerBar).coerceAtLeast(16)
                    val baseOct = if (t.sampleParams.preset == MelodicPreset.GROOVY_BASS || t.sampleParams.preset == MelodicPreset.SUB_BASS) -24 else 0
                    val generated = (0 until maxStep step 2).mapNotNull { step ->
                        if (Random.nextFloat() < 0.58f) {
                            val iv = scale.random()
                            MidiNote(
                                pitch = (root + baseOct + iv).coerceIn(32, 86),
                                startStep = step,
                                durationSteps = listOf(1, 2, 3, 4).random(),
                                velocity = Random.nextInt(76, 115)
                            )
                        } else null
                    }
                    t.copy(notes = generated)
                }
            })
        }
    }

    fun updateSynthParams(trackId: String, updater: (SynthParams) -> SynthParams) {
        commitProject(recordUndo = false) { proj ->
            proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(synthParams = updater(it.synthParams)) else it })
        }
    }

    fun updateSampleParams(trackId: String, updater: (SampleParams) -> SampleParams) {
        commitProject(recordUndo = false) { proj ->
            proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(sampleParams = updater(it.sampleParams)) else it })
        }
    }

    fun updateEffectParams(trackId: String, updater: (EffectParams) -> EffectParams) {
        commitProject(recordUndo = false) { proj ->
            proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(effectParams = updater(it.effectParams)) else it })
        }
    }

    fun updateMixerChannel(trackId: String, updater: (MixerChannel) -> MixerChannel) {
        commitProject(recordUndo = false) { proj ->
            proj.copy(tracks = proj.tracks.map { if (it.id == trackId) it.copy(mixer = updater(it.mixer)) else it })
        }
    }

    // Arrangement Timeline
    fun addArrangementClip(trackId: String, startBar: Int, lengthBars: Int = 2) {
        commitProject { proj ->
            proj.copy(clips = proj.clips + ArrangementClip(trackId = trackId, startBar = startBar.coerceAtLeast(0), lengthBars = lengthBars.coerceIn(1, 16)))
        }
    }

    fun moveArrangementClip(clipId: String, newStartBar: Int) {
        commitProject { proj ->
            proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(startBar = newStartBar.coerceIn(0, 31)) else it })
        }
    }

    fun resizeArrangementClip(clipId: String, newLengthBars: Int) {
        commitProject { proj ->
            proj.copy(clips = proj.clips.map { if (it.id == clipId) it.copy(lengthBars = newLengthBars.coerceIn(1, 16)) else it })
        }
    }

    fun splitArrangementClip(clipId: String) {
        val clip = _project.value.clips.firstOrNull { it.id == clipId } ?: return
        if (clip.lengthBars < 2) return
        val firstLen = clip.lengthBars / 2
        val secondLen = clip.lengthBars - firstLen
        commitProject { proj ->
            val rest = proj.clips.filterNot { it.id == clipId }
            val c1 = clip.copy(lengthBars = firstLen)
            val c2 = clip.copy(id = UUID.randomUUID().toString(), startBar = clip.startBar + firstLen, lengthBars = secondLen, trimStartBars = clip.trimStartBars + firstLen)
            proj.copy(clips = rest + c1 + c2)
        }
    }

    fun duplicateArrangementClip(clipId: String) {
        val clip = _project.value.clips.firstOrNull { it.id == clipId } ?: return
        commitProject { proj ->
            proj.copy(clips = proj.clips + clip.copy(id = UUID.randomUUID().toString(), startBar = clip.startBar + clip.lengthBars))
        }
    }

    fun deleteArrangementClip(clipId: String) {
        commitProject { proj -> proj.copy(clips = proj.clips.filterNot { it.id == clipId }) }
    }

    fun updateClipFadeAndAutomation(clipId: String, fadeIn: Float, fadeOut: Float, gainStart: Float, gainEnd: Float) {
        commitProject(recordUndo = false) { proj ->
            proj.copy(clips = proj.clips.map {
                if (it.id == clipId) it.copy(fadeInBars = fadeIn, fadeOutBars = fadeOut, gainStart = gainStart, gainEnd = gainEnd) else it
            })
        }
    }

    fun addArrangementMarker(bar: Int, label: String) {
        commitProject { proj ->
            proj.copy(markers = (proj.markers + ArrangementMarker(bar = bar.coerceAtLeast(0), label = label)).sortedBy { it.bar })
        }
    }

    // Audio Import & Mic Recording
    fun importAudioFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            showTempStatus("Decoding audio sample...")
            val name = queryDisplayName(context, uri) ?: "Imported Audio"
            val decoded = withContext(Dispatchers.IO) { AudioFileDecoder.decodeUri(context, uri) }
            if (decoded == null) {
                showTempStatus("Could not decode audio format")
                return@launch
            }
            val id = "imp_${UUID.randomUUID()}"
            val meta = projectRepo.saveImportedSample(id, name, decoded.samples, decoded.sampleRate, decoded.peaks, false)
            val newTrack = InstrumentTrack(
                name = name.substringBeforeLast(".").take(22),
                shape = InstrumentShape.DIAMOND,
                color = InstrumentColor.ICE_BLUE,
                orderIndex = _project.value.tracks.size,
                loopBars = 2,
                sampleParams = SampleParams(
                    preset = MelodicPreset.IMPORTED_SAMPLE,
                    importedSampleId = meta.id,
                    loopWaveformPeaks = meta.waveformPeaks
                ),
                notes = listOf(MidiNote(pitch = 60, startStep = 0, durationSteps = 8, velocity = 110))
            )
            commitProject { proj -> proj.copy(tracks = proj.tracks + newTrack) }
            showTempStatus("Imported '${meta.name}'")
        }
    }

    fun startMicRecordingForTrack(trackId: String) {
        val started = audioEngine.startMicRecording { sampleId, peaks, _ ->
            viewModelScope.launch {
                val samples = SampleBufferStore.getSample(sampleId)
                if (samples != null) {
                    projectRepo.saveImportedSample(sampleId, "Mic Loop", samples, SampleBufferStore.BASE_SAMPLE_RATE, peaks, true)
                }
                commitProject { proj ->
                    proj.copy(tracks = proj.tracks.map { t ->
                        if (t.id == trackId) {
                            t.copy(
                                recordedSampleId = sampleId,
                                sampleParams = t.sampleParams.copy(
                                    preset = MelodicPreset.IMPORTED_SAMPLE,
                                    importedSampleId = sampleId,
                                    loopWaveformPeaks = peaks
                                )
                            )
                        } else t
                    })
                }
                _recordingTrackId.value = null
                showTempStatus("Mic loop captured & synced")
            }
        }
        if (started) {
            _recordingTrackId.value = trackId
        } else {
            showTempStatus("Microphone unavailable or permission denied")
        }
    }

    fun stopMicRecording() {
        audioEngine.stopMicRecording()
    }

    // Projects & Export
    fun createNewProject(name: String) {
        val fresh = DemoProjectFactory.createBlankProject(name.ifBlank { "NEW SESSION" })
        _project.value = fresh
        _selectedTrackId.value = fresh.tracks.firstOrNull()?.id
        undoStack.clear(); redoStack.clear()
        audioEngine.stopTransport()
        audioEngine.updateProject(fresh)
        viewModelScope.launch { projectRepo.saveProject(fresh) }
        selectTab(WorkspaceTab.CREATE)
    }

    fun openProject(projectId: String) {
        viewModelScope.launch {
            val loaded = projectRepo.loadProject(projectId) ?: return@launch
            _project.value = loaded
            _selectedTrackId.value = loaded.tracks.firstOrNull()?.id
            undoStack.clear(); redoStack.clear()
            audioEngine.stopTransport()
            audioEngine.updateProject(loaded)
            selectTab(WorkspaceTab.CREATE)
        }
    }

    fun renameCurrentProject(newName: String) {
        if (newName.isBlank()) return
        commitProject { it.copy(name = newName.trim()) }
    }

    fun duplicateProject(project: PolyProject) {
        val dup = project.copy(
            id = UUID.randomUUID().toString(),
            name = "${project.name} COPY",
            isDemo = false,
            updatedAtMillis = System.currentTimeMillis()
        )
        viewModelScope.launch { projectRepo.saveProject(dup) }
        showTempStatus("Duplicated '${project.name}'")
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch { projectRepo.deleteProject(projectId) }
    }

    fun exportWavMixdown(context: Context, uri: Uri, soloTrackId: String? = null) {
        viewModelScope.launch {
            val sr = exportSampleRate.value
            val kind = if (soloTrackId == null) ExportKind.WAV_MIXDOWN else ExportKind.WAV_STEMS
            _exportState.value = ExportProgressState(true, kind, 0.05f, "Rendering ${sr / 1000}kHz Stereo WAV...")
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        OfflineAudioRenderer.renderProjectToWav(_project.value, out, sr, soloTrackId) { p ->
                            _exportState.value = _exportState.value.copy(progress = p)
                        }
                    }
                }
                _exportState.value = ExportProgressState(false, kind, 1f, "Complete", "Exported WAV successfully!")
            } catch (e: Exception) {
                _exportState.value = ExportProgressState(false, kind, 0f, "Failed: ${e.localizedMessage}")
            }
        }
    }

    fun exportMidiFile(context: Context, uri: Uri) {
        viewModelScope.launch {
            _exportState.value = ExportProgressState(true, ExportKind.MIDI_STANDARD, 0.4f, "Writing Standard MIDI File...")
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        MidiAndBackupExporter.exportStandardMidi(_project.value, out)
                    }
                }
                _exportState.value = ExportProgressState(false, ExportKind.MIDI_STANDARD, 1f, "Complete", "Exported .mid file!")
            } catch (e: Exception) {
                _exportState.value = ExportProgressState(false, ExportKind.MIDI_STANDARD, 0f, "Failed: ${e.localizedMessage}")
            }
        }
    }

    fun exportBackupJson(context: Context, uri: Uri) {
        viewModelScope.launch {
            _exportState.value = ExportProgressState(true, ExportKind.PROJECT_BACKUP, 0.5f, "Packing project backup...")
            try {
                val json = MidiAndBackupExporter.projectToJson(_project.value)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
                _exportState.value = ExportProgressState(false, ExportKind.PROJECT_BACKUP, 1f, "Complete", "Backup saved!")
            } catch (e: Exception) {
                _exportState.value = ExportProgressState(false, ExportKind.PROJECT_BACKUP, 0f, "Failed: ${e.localizedMessage}")
            }
        }
    }

    fun importBackupJson(context: Context, uri: Uri) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }
            val parsed = text?.let { MidiAndBackupExporter.jsonToProject(it) }
            if (parsed != null) {
                val restored = parsed.copy(id = UUID.randomUUID().toString(), updatedAtMillis = System.currentTimeMillis())
                projectRepo.saveProject(restored)
                _project.value = restored
                _selectedTrackId.value = restored.tracks.firstOrNull()?.id
                audioEngine.updateProject(restored)
                showTempStatus("Imported project '${restored.name}'")
            } else {
                showTempStatus("Invalid backup file")
            }
        }
    }

    // POLY BRAIN AI Assistant
    fun askPolyBrainPattern(prompt: String) {
        val target = _project.value.tracks.firstOrNull { it.id == _selectedTrackId.value }
            ?: _project.value.tracks.firstOrNull()
        val trackName = target?.name ?: "Lead"
        val trackRole = target?.shape?.roleLabel ?: "SYNTH"

        viewModelScope.launch {
            _brainState.value = PolyBrainUiState.Loading
            try {
                val suggestion = brainRepo.generateMusicalPattern(prompt, _project.value, trackName, trackRole)
                _brainState.value = PolyBrainUiState.Ready(suggestion)
            } catch (e: TimeoutCancellationException) {
                _brainState.value = PolyBrainUiState.Error("POLY BRAIN timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _brainState.value = PolyBrainUiState.Error(e.localizedMessage ?: "POLY BRAIN could not complete request.")
            }
        }
    }

    fun askPolyBrainAdvice(question: String) {
        viewModelScope.launch {
            _brainState.value = PolyBrainUiState.Loading
            try {
                val full = brainRepo.streamStudioAdvice(question, _project.value) { partial ->
                    _brainState.value = PolyBrainUiState.Streaming(partial)
                }
                _brainState.value = PolyBrainUiState.Ready(
                    PolyBrainSuggestion(
                        title = "POLY BRAIN Studio Guidance",
                        explanation = full,
                        targetKind = "ADVICE"
                    )
                )
            } catch (e: TimeoutCancellationException) {
                _brainState.value = PolyBrainUiState.Error("POLY BRAIN timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _brainState.value = PolyBrainUiState.Error(e.localizedMessage ?: "POLY BRAIN request failed.")
            }
        }
    }

    fun applyBrainSuggestionToTrack(suggestion: PolyBrainSuggestion) {
        val targetId = _selectedTrackId.value ?: _project.value.tracks.firstOrNull()?.id ?: return
        commitProject { proj ->
            val updatedTracks = proj.tracks.map { t ->
                if (t.id != targetId) t else {
                    when {
                        suggestion.suggestedDrums.isNotEmpty() && t.shape == InstrumentShape.SQUARE ->
                            t.copy(drumSteps = suggestion.suggestedDrums)
                        suggestion.suggestedNotes.isNotEmpty() ->
                            t.copy(notes = suggestion.suggestedNotes)
                        else -> t
                    }
                }
            }
            proj.copy(
                bpm = suggestion.suggestedBpm ?: proj.bpm,
                tracks = updatedTracks
            )
        }
        showTempStatus("Applied '${suggestion.title}' to track")
    }

    private fun showTempStatus(msg: String) {
        _statusBanner.value = msg
        viewModelScope.launch {
            delay(3000)
            if (_statusBanner.value == msg) _statusBanner.value = null
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}

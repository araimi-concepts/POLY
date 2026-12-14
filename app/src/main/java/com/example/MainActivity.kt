package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewTimeline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.configureAppCheck
import com.example.model.WorkspaceTab
import com.example.ui.PolyViewModel
import com.example.ui.components.InstrumentEditorSheet
import com.example.ui.components.StartupSplashOverlay
import com.example.ui.components.StudioTutorialOverlay
import com.example.ui.components.TransportTopBar
import com.example.ui.screens.ArrangeWorkspaceScreen
import com.example.ui.screens.CreateWorkspaceScreen
import com.example.ui.screens.LibraryWorkspaceScreen
import com.example.ui.screens.MixWorkspaceScreen
import com.example.ui.screens.OrbitModeScreen
import com.example.ui.screens.PolyBrainSheet
import com.example.ui.screens.ProjectsWorkspaceScreen
import com.example.ui.screens.SequenceWorkspaceScreen
import com.example.ui.theme.LocalPolyColors
import com.example.ui.theme.PolyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModel creation.
        configureAppCheck(this, intent)

        configureHighRefreshRate()
        enableEdgeToEdge()
        setContent {
            val polyViewModel: PolyViewModel = viewModel()
            PolyStudioApp(viewModel = polyViewModel)
        }
    }

    private fun configureHighRefreshRate() {
        try {
            val currentDisplay: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val activeMode = currentDisplay?.mode ?: return
            val bestMode = currentDisplay.supportedModes
                .filter { it.physicalWidth == activeMode.physicalWidth && it.physicalHeight == activeMode.physicalHeight }
                .maxByOrNull { it.refreshRate }
            if (bestMode != null) {
                val params = window.attributes
                params.preferredDisplayModeId = bestMode.modeId
                window.attributes = params
            }
        } catch (_: Throwable) {
        }
    }
}

@Composable
fun PolyStudioApp(viewModel: PolyViewModel) {
    val context = LocalContext.current
    val project by viewModel.project.collectAsStateWithLifecycle()
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val selectedTrackId by viewModel.selectedTrackId.collectAsStateWithLifecycle()
    val editingTrackId by viewModel.editingTrackId.collectAsStateWithLifecycle()
    val showBrainSheet by viewModel.showBrainSheet.collectAsStateWithLifecycle()
    val brainState by viewModel.brainState.collectAsStateWithLifecycle()
    val savedProjects by viewModel.savedProjects.collectAsStateWithLifecycle()
    val importedSamples by viewModel.importedSamples.collectAsStateWithLifecycle()
    val exportState by viewModel.exportState.collectAsStateWithLifecycle()
    val recordingTrackId by viewModel.recordingTrackId.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val canUndo by viewModel.canUndo.collectAsStateWithLifecycle()
    val canRedo by viewModel.canRedo.collectAsStateWithLifecycle()
    val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
    val reducedMotion by viewModel.reducedMotion.collectAsStateWithLifecycle()
    val exportSampleRate by viewModel.exportSampleRate.collectAsStateWithLifecycle()
    val showTutorial by viewModel.showTutorial.collectAsStateWithLifecycle()

    var showStartupSplash by remember { mutableStateOf(true) }
    var pendingRecordTrackId by remember { mutableStateOf<String?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            val targetId = pendingRecordTrackId ?: selectedTrackId ?: project.tracks.firstOrNull()?.id
            if (granted && targetId != null) {
                viewModel.startMicRecordingForTrack(targetId)
            }
            pendingRecordTrackId = null
        }
    )

    fun requestOrToggleMicRecording(trackId: String?) {
        if (recordingTrackId != null) {
            viewModel.stopMicRecording()
            return
        }
        val targetId = trackId ?: selectedTrackId ?: project.tracks.firstOrNull()?.id ?: return
        val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            viewModel.startMicRecordingForTrack(targetId)
        } else {
            pendingRecordTrackId = targetId
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    if (activeTab != WorkspaceTab.CREATE) {
        BackHandler { viewModel.selectTab(WorkspaceTab.CREATE) }
    }

    PolyTheme(darkTheme = darkTheme, reducedMotion = reducedMotion) {
        val polyColors = LocalPolyColors.current

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown) {
                        when (keyEvent.key) {
                            Key.Spacebar -> {
                                viewModel.togglePlay(false)
                                true
                            }
                            Key.One -> { viewModel.selectTab(WorkspaceTab.CREATE); true }
                            Key.Two -> { viewModel.selectTab(WorkspaceTab.ORBIT); true }
                            Key.Three -> { viewModel.selectTab(WorkspaceTab.SEQUENCE); true }
                            Key.Four -> { viewModel.selectTab(WorkspaceTab.ARRANGE); true }
                            Key.Five -> { viewModel.selectTab(WorkspaceTab.MIX); true }
                            Key.Six -> { viewModel.selectTab(WorkspaceTab.LIBRARY); true }
                            Key.Seven -> { viewModel.selectTab(WorkspaceTab.PROJECTS); true }
                            else -> false
                        }
                    } else false
                }
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useSideRail = maxWidth >= 700.dp

                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                        TransportTopBar(
                            project = project,
                            telemetryFlow = viewModel.telemetry,
                            canUndo = canUndo,
                            canRedo = canRedo,
                            isRecording = recordingTrackId != null,
                            onTogglePlay = { countIn -> viewModel.togglePlay(countIn) },
                            onStop = { viewModel.stopPlayback() },
                            onTapTempo = { viewModel.tapTempo() },
                            onChangeBpm = { viewModel.setBpm(it) },
                            onChangeTimeSignature = { viewModel.setTimeSignature(it) },
                            onToggleMetronome = { viewModel.toggleMetronome() },
                            onChangeSwing = { viewModel.setSwing(it) },
                            onUndo = { viewModel.undo() },
                            onRedo = { viewModel.redo() },
                            onToggleTheme = { viewModel.toggleDarkTheme() },
                            onOpenBrain = { viewModel.setShowBrainSheet(true) },
                            onOpenTutorial = { viewModel.openTutorial() },
                            onRecordMic = { requestOrToggleMicRecording(selectedTrackId) }
                        )
                    },
                    bottomBar = {
                        if (!useSideRail) {
                            PolyBottomWorkspaceBar(
                                activeTab = activeTab,
                                onSelectTab = { viewModel.selectTab(it) }
                            )
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useSideRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                WorkspaceTab.entries.forEach { tab ->
                                    NavigationRailItem(
                                        selected = activeTab == tab,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = { Icon(tabIcon(tab), contentDescription = tab.label) },
                                        label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            AnimatedContent(
                                targetState = activeTab,
                                transitionSpec = {
                                    val dur = if (polyColors.reducedMotion) 0 else 220
                                    fadeIn(tween(dur)) togetherWith fadeOut(tween(dur))
                                },
                                label = "workspace_transition"
                            ) { tab ->
                                when (tab) {
                                    WorkspaceTab.CREATE -> CreateWorkspaceScreen(
                                        project = project,
                                        telemetryFlow = viewModel.telemetry,
                                        selectedTrackId = selectedTrackId,
                                        onSelectTrack = { viewModel.selectTrack(it) },
                                        onTapToggleTrack = { viewModel.toggleTrackPlay(it) },
                                        onEditTrack = { viewModel.openTrackEditor(it) },
                                        onDuplicateTrack = { viewModel.duplicateTrack(it) },
                                        onDeleteTrack = { viewModel.deleteTrack(it) },
                                        onMoveTrack = { id, delta -> viewModel.moveTrackOrder(id, delta) },
                                        onAddInstrument = { shape, color -> viewModel.addInstrument(shape, color) },
                                        onLaunchScene = { viewModel.launchScene(it) },
                                        onPlayNote = { trk, midi -> viewModel.auditionAndRecordNote(trk, midi) },
                                        onPlayDrum = { trk, lane -> viewModel.auditionAndRecordDrum(trk, lane) }
                                    )

                                    WorkspaceTab.ORBIT -> OrbitModeScreen(
                                        project = project,
                                        telemetryFlow = viewModel.telemetry,
                                        selectedTrackId = selectedTrackId,
                                        onSelectTrack = { viewModel.selectTrack(it) },
                                        onToggleTransport = { viewModel.togglePlay(false) },
                                        onTapToggleTrack = { viewModel.toggleTrackPlay(it) },
                                        onEditTrack = { viewModel.openTrackEditor(it) },
                                        onUpdateMixer = { id, upd -> viewModel.updateMixerChannel(id, upd) }
                                    )

                                    WorkspaceTab.SEQUENCE -> SequenceWorkspaceScreen(
                                        project = project,
                                        telemetryFlow = viewModel.telemetry,
                                        selectedTrackId = selectedTrackId,
                                        onSelectTrack = { viewModel.selectTrack(it) },
                                        onToggleDrumStep = { id, lane, step -> viewModel.toggleDrumStep(id, lane, step) },
                                        onSetDrumStepCount = { id, count -> viewModel.setDrumStepCount(id, count) },
                                        onToggleMidiNote = { id, pitch, step, len -> viewModel.addOrToggleMidiNote(id, pitch, step, len) },
                                        onQuantize = { id, grid -> viewModel.quantizeTrackNotes(id, grid) },
                                        onRandomize = { id -> viewModel.randomizeTrackPattern(id) },
                                        onInsertChord = { id, root, ivs, step -> viewModel.insertChordAtStep(id, root, ivs, step) },
                                        onSetScale = { root, sc -> viewModel.setScale(root, sc) },
                                        onAuditionNote = { trk, midi -> viewModel.auditionAndRecordNote(trk, midi) },
                                        onAuditionDrum = { trk, lane -> viewModel.auditionAndRecordDrum(trk, lane) }
                                    )

                                    WorkspaceTab.ARRANGE -> ArrangeWorkspaceScreen(
                                        project = project,
                                        telemetryFlow = viewModel.telemetry,
                                        onSeekToBar = { viewModel.seekToBar(it) },
                                        onAddClip = { id, bar, len -> viewModel.addArrangementClip(id, bar, len) },
                                        onMoveClip = { cid, bar -> viewModel.moveArrangementClip(cid, bar) },
                                        onResizeClip = { cid, len -> viewModel.resizeArrangementClip(cid, len) },
                                        onSplitClip = { cid -> viewModel.splitArrangementClip(cid) },
                                        onDuplicateClip = { cid -> viewModel.duplicateArrangementClip(cid) },
                                        onDeleteClip = { cid -> viewModel.deleteArrangementClip(cid) },
                                        onUpdateClipFades = { cid, fi, fo, gs, ge -> viewModel.updateClipFadeAndAutomation(cid, fi, fo, gs, ge) },
                                        onAddMarker = { bar, lbl -> viewModel.addArrangementMarker(bar, lbl) }
                                    )

                                    WorkspaceTab.MIX -> MixWorkspaceScreen(
                                        project = project,
                                        telemetryFlow = viewModel.telemetry,
                                        onUpdateMixer = { id, upd -> viewModel.updateMixerChannel(id, upd) },
                                        onSetMasterVolume = { viewModel.setMasterVolume(it) },
                                        onToggleMasterLimiter = { viewModel.toggleMasterLimiter() }
                                    )

                                    WorkspaceTab.LIBRARY -> LibraryWorkspaceScreen(
                                        importedSamples = importedSamples,
                                        onAuditionItem = { viewModel.audioEngine.auditionLibraryItem(it) },
                                        onAddLibraryItem = { viewModel.addLibraryItemToProject(it) },
                                        onImportAudioUri = { uri -> viewModel.importAudioFromUri(context, uri) }
                                    )

                                    WorkspaceTab.PROJECTS -> ProjectsWorkspaceScreen(
                                        currentProject = project,
                                        savedProjects = savedProjects,
                                        exportState = exportState,
                                        exportSampleRate = exportSampleRate,
                                        darkTheme = darkTheme,
                                        reducedMotion = reducedMotion,
                                        onCreateProject = { viewModel.createNewProject(it) },
                                        onOpenProject = { viewModel.openProject(it) },
                                        onRenameCurrent = { viewModel.renameCurrentProject(it) },
                                        onDuplicateProject = { viewModel.duplicateProject(it) },
                                        onDeleteProject = { viewModel.deleteProject(it) },
                                        onExportWav = { uri, stemId -> viewModel.exportWavMixdown(context, uri, stemId) },
                                        onExportMidi = { uri -> viewModel.exportMidiFile(context, uri) },
                                        onExportBackup = { uri -> viewModel.exportBackupJson(context, uri) },
                                        onImportBackup = { uri -> viewModel.importBackupJson(context, uri) },
                                        onSetSampleRate = { viewModel.setExportSampleRate(it) },
                                        onToggleTheme = { viewModel.toggleDarkTheme() },
                                        onToggleReducedMotion = { viewModel.toggleReducedMotion() },
                                        onOpenTutorial = { viewModel.openTutorial() }
                                    )
                                }
                            }

                            // Floating Status Pill
                            androidx.compose.animation.AnimatedVisibility(
                                visible = statusBanner != null,
                                enter = fadeIn(),
                                exit = fadeOut(),
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = polyColors.charcoal,
                                    tonalElevation = 6.dp
                                ) {
                                    Text(
                                        text = statusBanner.orEmpty(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = polyColors.cream,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Instrument Editor Modal Sheet
            val editingTrack = project.tracks.firstOrNull { it.id == editingTrackId }
            if (editingTrack != null) {
                InstrumentEditorSheet(
                    track = editingTrack,
                    stepsPerBar = project.timeSignature.stepsPerBar,
                    telemetryFlow = viewModel.telemetry,
                    isMicRecordingThisTrack = recordingTrackId == editingTrack.id,
                    onDismiss = { viewModel.closeTrackEditor() },
                    onRename = { viewModel.renameTrack(editingTrack.id, it) },
                    onRecolor = { viewModel.recolorTrack(editingTrack.id, it) },
                    onDuplicate = { viewModel.duplicateTrack(editingTrack.id) },
                    onDelete = { viewModel.deleteTrack(editingTrack.id) },
                    onSetLoopBars = { viewModel.setTrackLoopBars(editingTrack.id, it) },
                    onToggleOverdub = { viewModel.toggleOverdub(editingTrack.id) },
                    onToggleDrumStep = { lane, step -> viewModel.toggleDrumStep(editingTrack.id, lane, step) },
                    onSetDrumStepCount = { count -> viewModel.setDrumStepCount(editingTrack.id, count) },
                    onAuditionDrum = { lane -> viewModel.auditionAndRecordDrum(editingTrack, lane) },
                    onAuditionNote = { midi -> viewModel.auditionAndRecordNote(editingTrack, midi) },
                    onUpdateSynth = { upd -> viewModel.updateSynthParams(editingTrack.id, upd) },
                    onUpdateSample = { upd -> viewModel.updateSampleParams(editingTrack.id, upd) },
                    onUpdateEffect = { upd -> viewModel.updateEffectParams(editingTrack.id, upd) },
                    onStartMicRecord = { requestOrToggleMicRecording(editingTrack.id) },
                    onStopMicRecord = { viewModel.stopMicRecording() }
                )
            }

            // POLY BRAIN AI Assistant Sheet
            if (showBrainSheet) {
                val targetTrack = project.tracks.firstOrNull { it.id == selectedTrackId } ?: project.tracks.firstOrNull()
                PolyBrainSheet(
                    brainState = brainState,
                    selectedTrackName = targetTrack?.name ?: "Session",
                    onDismiss = { viewModel.setShowBrainSheet(false) },
                    onAskPattern = { viewModel.askPolyBrainPattern(it) },
                    onAskAdvice = { viewModel.askPolyBrainAdvice(it) },
                    onApplySuggestion = { viewModel.applyBrainSuggestionToTrack(it) }
                )
            }

            // First-Time Studio Tutorial Overlay (shown cleanly after startup splash)
            if (!showStartupSplash && showTutorial) {
                StudioTutorialOverlay(
                    onDismiss = { startDemo -> viewModel.dismissTutorial(startDemo) }
                )
            }

            // Animated Startup Splash Overlay
            if (showStartupSplash) {
                StartupSplashOverlay(
                    reducedMotion = reducedMotion,
                    onFinished = { showStartupSplash = false }
                )
            }
        }
    }
}

@Composable
private fun PolyBottomWorkspaceBar(
    activeTab: WorkspaceTab,
    onSelectTab: (WorkspaceTab) -> Unit
) {
    val polyColors = LocalPolyColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WorkspaceTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val pillColor = when {
                    selected && tab == WorkspaceTab.ORBIT -> polyColors.lavender
                    selected -> polyColors.peach
                    else -> MaterialTheme.colorScheme.surfaceContainer
                }
                Surface(
                    onClick = { onSelectTab(tab) },
                    shape = RoundedCornerShape(14.dp),
                    color = pillColor,
                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = tabIcon(tab),
                            contentDescription = tab.label,
                            tint = if (selected) polyColors.charcoal else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) polyColors.charcoal else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: WorkspaceTab) = when (tab) {
    WorkspaceTab.CREATE -> Icons.Default.GridView
    WorkspaceTab.ORBIT -> Icons.Default.Public
    WorkspaceTab.SEQUENCE -> Icons.Default.Apps
    WorkspaceTab.ARRANGE -> Icons.Default.ViewTimeline
    WorkspaceTab.MIX -> Icons.Default.Tune
    WorkspaceTab.LIBRARY -> Icons.Default.LibraryMusic
    WorkspaceTab.PROJECTS -> Icons.Default.Folder
}

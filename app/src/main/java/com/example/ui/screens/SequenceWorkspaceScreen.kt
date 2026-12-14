package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AudioTelemetrySnapshot
import com.example.model.DrumLane
import com.example.model.InstrumentShape
import com.example.model.InstrumentTrack
import com.example.model.MusicalScale
import com.example.model.PolyProject
import com.example.ui.theme.LocalPolyColors
import kotlinx.coroutines.flow.StateFlow

@Composable
fun SequenceWorkspaceScreen(
    project: PolyProject,
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>,
    selectedTrackId: String?,
    onSelectTrack: (String) -> Unit,
    onToggleDrumStep: (String, Int, Int) -> Unit,
    onSetDrumStepCount: (String, Int) -> Unit,
    onToggleMidiNote: (String, Int, Int, Int) -> Unit,
    onQuantize: (String, Int) -> Unit,
    onRandomize: (String) -> Unit,
    onInsertChord: (String, Int, List<Int>, Int) -> Unit,
    onSetScale: (Int, MusicalScale) -> Unit,
    onAuditionNote: (InstrumentTrack, Int) -> Unit,
    onAuditionDrum: (InstrumentTrack, DrumLane) -> Unit
) {
    val polyColors = LocalPolyColors.current
    val seqTracks = project.tracks.filter { it.shape != InstrumentShape.HEXAGON }
    val track = seqTracks.firstOrNull { it.id == selectedTrackId } ?: seqTracks.firstOrNull()

    var noteLengthSteps by remember { mutableIntStateOf(2) }
    var showScaleMenu by remember { mutableStateOf(false) }
    var showChordMenu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Track selector strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            seqTracks.forEach { t ->
                FilterChip(
                    selected = t.id == track?.id,
                    onClick = { onSelectTrack(t.id) },
                    label = { Text("${t.name} (${t.shape.label})") }
                )
            }
        }

        if (track == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Add an instrument to sequence notes or beats.")
            }
            return
        }

        // Toolbar: Scale, Chord Helper, Note Length, Quantize, Randomize
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (track.shape != InstrumentShape.SQUARE) {
                Box {
                    FilterChip(
                        selected = true,
                        onClick = { showScaleMenu = true },
                        label = { Text("Scale: ${project.scaleType.label}") }
                    )
                    DropdownMenu(expanded = showScaleMenu, onDismissRequest = { showScaleMenu = false }) {
                        MusicalScale.entries.forEach { sc ->
                            DropdownMenuItem(
                                text = { Text(sc.label) },
                                onClick = {
                                    onSetScale(project.scaleRootMidi, sc)
                                    showScaleMenu = false
                                }
                            )
                        }
                    }
                }

                Box {
                    FilterChip(
                        selected = false,
                        onClick = { showChordMenu = true },
                        label = { Text("+ Chord") }
                    )
                    DropdownMenu(expanded = showChordMenu, onDismissRequest = { showChordMenu = false }) {
                        val root = 60 + project.scaleRootMidi
                        DropdownMenuItem(
                            text = { Text("Maj9 Chord") },
                            onClick = {
                                onInsertChord(track.id, root, listOf(0, 4, 7, 11, 14), telemetryFlow.value.currentStep)
                                showChordMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Min9 Jazz Chord") },
                            onClick = {
                                onInsertChord(track.id, root, listOf(0, 3, 7, 10, 14), telemetryFlow.value.currentStep)
                                showChordMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Dom13 Turnaround") },
                            onClick = {
                                onInsertChord(track.id, root, listOf(0, 4, 7, 10, 21), telemetryFlow.value.currentStep)
                                showChordMenu = false
                            }
                        )
                    }
                }

                listOf(1 to "1/16", 2 to "1/8", 4 to "1/4").forEach { (len, lbl) ->
                    FilterChip(
                        selected = noteLengthSteps == len,
                        onClick = { noteLengthSteps = len },
                        label = { Text(lbl) }
                    )
                }

                FilterChip(
                    selected = false,
                    onClick = { onQuantize(track.id, 2) },
                    label = { Text("Quantize") },
                    leadingIcon = { Icon(Icons.Default.GridOn, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            } else {
                listOf(16, 32).forEach { count ->
                    FilterChip(
                        selected = track.drumStepCount == count,
                        onClick = { onSetDrumStepCount(track.id, count) },
                        label = { Text("$count Steps") }
                    )
                }
            }

            FilterChip(
                selected = false,
                onClick = { onRandomize(track.id) },
                label = { Text("Mutate") },
                leadingIcon = { Icon(Icons.Default.Casino, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("randomize_pattern_button")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (track.shape == InstrumentShape.SQUARE) {
            val horizScroll = rememberScrollState()
            val activeStepSet = remember(track.drumSteps) {
                track.drumSteps.filter { it.active }.map { (it.lane shl 8) or it.step }.toHashSet()
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DrumLane.entries.forEach { lane ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                onClick = { onAuditionDrum(track, lane) },
                                shape = RoundedCornerShape(10.dp),
                                color = track.color.color.copy(alpha = 0.55f),
                                modifier = Modifier.width(68.dp)
                            ) {
                                Text(
                                    text = lane.shortName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = polyColors.charcoal,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(horizScroll),
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                for (step in 0 until track.drumStepCount) {
                                    val active = activeStepSet.contains((lane.index shl 8) or step)
                                    val cellColor = when {
                                        active -> track.color.color
                                        step % 4 == 0 -> MaterialTheme.colorScheme.surfaceContainerHigh
                                        else -> MaterialTheme.colorScheme.surfaceContainer
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(cellColor)
                                            .clickable {
                                                onToggleDrumStep(track.id, lane.index, step)
                                                if (!active) onAuditionDrum(track, lane)
                                            }
                                    )
                                }
                            }
                        }
                    }
                }

                SequencerPlayheadOverlay(
                    labelOffsetDp = 76.dp,
                    cellWidthDp = 34.dp,
                    cellGapDp = 5.dp,
                    totalSteps = track.drumStepCount,
                    stepsPerBar = project.timeSignature.stepsPerBar,
                    horizScroll = horizScroll,
                    telemetryFlow = telemetryFlow
                )
            }
        } else {
            // Piano Roll Grid (MIDI pitches 48..79 or 36..67 for bass)
            val isBass = track.name.contains("bass", ignoreCase = true)
            val lowPitch = if (isBass) 32 else 52
            val highPitch = lowPitch + 24
            val totalSteps = (track.loopBars.coerceAtMost(4) * project.timeSignature.stepsPerBar).coerceAtLeast(16)
            val noteNames = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
            val horizScroll = rememberScrollState()

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    for (pitch in highPitch downTo lowPitch) {
                        val semitone = ((pitch - project.scaleRootMidi) % 12 + 12) % 12
                        val inScale = semitone in project.scaleType.intervals
                        val pitchLabel = "${noteNames[pitch % 12]}${(pitch / 12) - 1}"

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 1.dp)
                        ) {
                            Surface(
                                onClick = { onAuditionNote(track, pitch) },
                                shape = RoundedCornerShape(6.dp),
                                color = if (inScale) track.color.color.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.width(44.dp)
                            ) {
                                Text(
                                    text = pitchLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(horizScroll),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                for (step in 0 until totalSteps) {
                                    val startingNote = track.notes.firstOrNull { it.pitch == pitch && it.startStep == step }
                                    val sustainedNote = track.notes.firstOrNull { it.pitch == pitch && step in it.startStep until (it.startStep + it.durationSteps) }

                                    val bg = when {
                                        startingNote != null -> track.color.color
                                        sustainedNote != null -> track.color.color.copy(alpha = 0.65f)
                                        inScale && step % 4 == 0 -> MaterialTheme.colorScheme.surfaceContainerHigh
                                        inScale -> MaterialTheme.colorScheme.surfaceContainer
                                        else -> MaterialTheme.colorScheme.surfaceContainerLowest
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(width = 26.dp, height = 24.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(bg)
                                            .border(
                                                width = if (startingNote != null) 1.dp else 0.dp,
                                                color = if (startingNote != null) polyColors.charcoal.copy(alpha = 0.4f) else bg,
                                                shape = RoundedCornerShape(4.dp)
                                            )
                                            .clickable {
                                                onToggleMidiNote(track.id, pitch, step, noteLengthSteps)
                                                if (startingNote == null) onAuditionNote(track, pitch)
                                            }
                                    )
                                }
                            }
                        }
                    }
                }

                SequencerPlayheadOverlay(
                    labelOffsetDp = 48.dp,
                    cellWidthDp = 26.dp,
                    cellGapDp = 3.dp,
                    totalSteps = totalSteps,
                    stepsPerBar = project.timeSignature.stepsPerBar,
                    horizScroll = horizScroll,
                    telemetryFlow = telemetryFlow
                )
            }
        }
    }
}

@Composable
private fun SequencerPlayheadOverlay(
    labelOffsetDp: Dp,
    cellWidthDp: Dp,
    cellGapDp: Dp,
    totalSteps: Int,
    stepsPerBar: Int,
    horizScroll: ScrollState,
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>
) {
    val telemetry by telemetryFlow.collectAsStateWithLifecycle()
    if (!telemetry.isPlaying || totalSteps <= 0) return

    val polyColors = LocalPolyColors.current
    val absStep = telemetry.currentBar * stepsPerBar + telemetry.currentStep
    val activeStep = absStep % totalSteps

    Row(modifier = Modifier.fillMaxSize()) {
        Spacer(modifier = Modifier.width(labelOffsetDp))
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clipToBounds()
        ) {
            val stepPx = (cellWidthDp + cellGapDp).toPx()
            val cellW = cellWidthDp.toPx()
            val x = activeStep * stepPx - horizScroll.value
            if (x + cellW >= 0f && x <= size.width) {
                drawRoundRect(
                    color = polyColors.charcoal.copy(alpha = 0.18f),
                    topLeft = Offset(x, 0f),
                    size = Size(cellW, size.height),
                    cornerRadius = CornerRadius(6.dp.toPx())
                )
                drawRoundRect(
                    color = polyColors.charcoal.copy(alpha = 0.72f),
                    topLeft = Offset(x, 0f),
                    size = Size(cellW, size.height),
                    cornerRadius = CornerRadius(6.dp.toPx()),
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }
        }
    }
}

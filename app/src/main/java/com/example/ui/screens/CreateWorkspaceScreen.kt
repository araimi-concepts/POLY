package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Piano
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AudioTelemetrySnapshot
import com.example.model.DrumLane
import com.example.model.InstrumentColor
import com.example.model.InstrumentShape
import com.example.model.InstrumentTrack
import com.example.model.PolyProject
import com.example.model.Scene
import com.example.ui.components.GeometricInstrumentPad
import com.example.ui.components.rememberSmoothTelemetry
import com.example.ui.theme.LocalPolyColors
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CreateWorkspaceScreen(
    project: PolyProject,
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>,
    selectedTrackId: String?,
    onSelectTrack: (String) -> Unit,
    onTapToggleTrack: (String) -> Unit,
    onEditTrack: (String) -> Unit,
    onDuplicateTrack: (String) -> Unit,
    onDeleteTrack: (String) -> Unit,
    onMoveTrack: (String, Int) -> Unit,
    onAddInstrument: (InstrumentShape, InstrumentColor) -> Unit,
    onLaunchScene: (Scene) -> Unit,
    onPlayNote: (InstrumentTrack, Int) -> Unit,
    onPlayDrum: (InstrumentTrack, DrumLane) -> Unit
) {
    val polyColors = LocalPolyColors.current
    var showAddDialog by remember { mutableStateOf(false) }
    var showPerformDeck by remember { mutableStateOf(true) }
    var menuTrackId by remember { mutableStateOf<String?>(null) }

    val selectedTrack = project.tracks.firstOrNull { it.id == selectedTrackId }
        ?: project.tracks.firstOrNull()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = when {
            maxWidth >= 900.dp -> 4
            maxWidth >= 600.dp -> 3
            else -> 2
        }

        // Static Nothing-style dot grid cached into a single GPU drawPoints batch
        StaticDotGridBackground()

        // Isolated audio-reactive particle canvas running at native 90Hz/120Hz with 0 recompositions
        if (!polyColors.reducedMotion) {
            ReactiveParticlesOverlay(telemetryFlow = telemetryFlow)
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Scene Launcher Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SCENES",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                project.scenes.forEach { scene ->
                    val isSceneActive = project.tracks.all { t -> t.isPlaying == (t.id in scene.activeTrackIds) }
                    Surface(
                        onClick = { onLaunchScene(scene) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSceneActive) polyColors.matcha else MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.testTag("scene_button_${scene.index}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = if (isSceneActive) polyColors.charcoal else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = scene.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSceneActive) polyColors.charcoal else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Geometric Instrument Grid
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(
                    items = project.tracks,
                    key = { it.id },
                    contentType = { "instrument_pad" }
                ) { track ->
                    Box {
                        GeometricInstrumentPad(
                            track = track,
                            isSelected = track.id == selectedTrack?.id,
                            stepsPerBar = project.timeSignature.stepsPerBar,
                            telemetryFlow = telemetryFlow,
                            onTapToggle = {
                                onSelectTrack(track.id)
                                onTapToggleTrack(track.id)
                            },
                            onLongPressEdit = { onEditTrack(track.id) },
                            onOpenMenu = { menuTrackId = track.id }
                        )

                        DropdownMenu(
                            expanded = menuTrackId == track.id,
                            onDismissRequest = { menuTrackId = null }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit Instrument") },
                                leadingIcon = { Icon(Icons.Default.Edit, contentDescription = null) },
                                onClick = { menuTrackId = null; onEditTrack(track.id) }
                            )
                            DropdownMenuItem(
                                text = { Text("Move Earlier") },
                                leadingIcon = { Icon(Icons.Default.ArrowUpward, contentDescription = null) },
                                onClick = { menuTrackId = null; onMoveTrack(track.id, -1) }
                            )
                            DropdownMenuItem(
                                text = { Text("Move Later") },
                                leadingIcon = { Icon(Icons.Default.ArrowDownward, contentDescription = null) },
                                onClick = { menuTrackId = null; onMoveTrack(track.id, 1) }
                            )
                            DropdownMenuItem(
                                text = { Text("Duplicate") },
                                leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                                onClick = { menuTrackId = null; onDuplicateTrack(track.id) }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete") },
                                leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                onClick = { menuTrackId = null; onDeleteTrack(track.id) }
                            )
                        }
                    }
                }

                item(span = { GridItemSpan(1) }) {
                    Surface(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.7f),
                        modifier = Modifier
                            .height(188.dp)
                            .testTag("add_instrument_tile")
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(polyColors.peach.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Add Instrument")
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("ADD SHAPE", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "Loop • Drum • Synth • FX",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Live Touch Performance Pad / Keyboard Drawer
            if (selectedTrack != null && selectedTrack.shape != InstrumentShape.HEXAGON) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showPerformDeck = !showPerformDeck },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Piano, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "LIVE PLAY: ${selectedTrack.name.uppercase()}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            Icon(
                                imageVector = if (showPerformDeck) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
                                contentDescription = "Toggle Performance Deck"
                            )
                        }

                        AnimatedVisibility(visible = showPerformDeck) {
                            if (selectedTrack.shape == InstrumentShape.SQUARE) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DrumLane.entries.forEach { lane ->
                                        Surface(
                                            onClick = { onPlayDrum(selectedTrack, lane) },
                                            shape = RoundedCornerShape(14.dp),
                                            color = selectedTrack.color.color.copy(alpha = 0.72f),
                                            modifier = Modifier
                                                .size(width = 72.dp, height = 52.dp)
                                                .testTag("drum_pad_${lane.shortName}")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = lane.shortName,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = polyColors.charcoal,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                val scaleNotes = remember(project.scaleType, project.scaleRootMidi) {
                                    project.scaleType.intervals.map { iv -> 60 + project.scaleRootMidi + iv } +
                                        listOf(72 + project.scaleRootMidi)
                                }
                                val noteNames = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    scaleNotes.forEach { midi ->
                                        val label = "${noteNames[midi % 12]}${(midi / 12) - 1}"
                                        Surface(
                                            onClick = { onPlayNote(selectedTrack, midi) },
                                            shape = RoundedCornerShape(12.dp),
                                            color = selectedTrack.color.color.copy(alpha = 0.8f),
                                            modifier = Modifier
                                                .size(width = 56.dp, height = 56.dp)
                                                .testTag("key_pad_$midi")
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = polyColors.charcoal,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddInstrumentDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { shape, color ->
                onAddInstrument(shape, color)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun StaticDotGridBackground() {
    val dotColor = LocalPolyColors.current.dotGrid
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val spacing = 32.dp.toPx()
                val strokeWidth = 2.2.dp.toPx()
                val pts = ArrayList<Offset>(320)
                var x = spacing / 2f
                while (x < size.width) {
                    var y = spacing / 2f
                    while (y < size.height) {
                        pts.add(Offset(x, y))
                        y += spacing
                    }
                    x += spacing
                }
                onDrawBehind {
                    drawPoints(
                        points = pts,
                        pointMode = PointMode.Points,
                        color = dotColor,
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round
                    )
                }
            }
    )
}

@Composable
private fun ReactiveParticlesOverlay(telemetryFlow: StateFlow<AudioTelemetrySnapshot>) {
    val polyColors = LocalPolyColors.current
    val smooth = rememberSmoothTelemetry(telemetryFlow = telemetryFlow, enabled = !polyColors.reducedMotion)
    val colors = remember(polyColors) {
        listOf(
            polyColors.peach.copy(alpha = 0.34f),
            polyColors.matcha.copy(alpha = 0.34f),
            polyColors.lavender.copy(alpha = 0.34f),
            polyColors.butter.copy(alpha = 0.34f),
            polyColors.iceBlue.copy(alpha = 0.34f)
        )
    }
    Canvas(modifier = Modifier.fillMaxSize()) {
        val telemetry = smooth.snapshotState.value
        if (!telemetry.isPlaying) return@Canvas
        val samples = telemetry.waveformSamples
        val energy = (telemetry.masterPeakLeft + telemetry.masterPeakRight) * 0.5f
        val barSamples = (telemetry.stepsPerBar * (44100.0 * 60.0 / (telemetry.bpm.coerceIn(40, 240) * 4.0))).coerceAtLeast(1.0)
        val smoothBarProg = ((smooth.smoothSamplesState.value % barSamples) / barSamples).toFloat()
        val count = samples.size.coerceAtMost(8)
        for (idx in 0 until count) {
            val sample = samples[idx]
            val angle = idx * 0.68f + smoothBarProg * 6.283185f
            val px = size.width * (0.12f + 0.76f * ((idx * 37 % 100) / 100f)) + cos(angle) * 18f * energy
            val py = size.height * (0.15f + 0.68f * ((idx * 53 % 100) / 100f)) + sin(angle) * 18f * energy
            val r = (3.dp.toPx() + kotlin.math.abs(sample) * 10.dp.toPx() * (0.4f + energy))
            drawCircle(
                color = colors[idx % colors.size],
                radius = r,
                center = Offset(px, py)
            )
        }
    }
}

@Composable
private fun AddInstrumentDialog(
    onDismiss: () -> Unit,
    onConfirm: (InstrumentShape, InstrumentColor) -> Unit
) {
    var chosenShape by remember { mutableStateOf(InstrumentShape.TRIANGLE) }
    var chosenColor by remember { mutableStateOf(InstrumentColor.LAVENDER) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Geometric Instrument") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("SELECT SHAPE", style = MaterialTheme.typography.labelLarge)
                InstrumentShape.entries.forEach { shape ->
                    Surface(
                        onClick = { chosenShape = shape },
                        shape = RoundedCornerShape(12.dp),
                        color = if (chosenShape == shape) chosenColor.color.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(shape.label, fontWeight = FontWeight.SemiBold)
                            Text(shape.roleLabel, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                Text("SELECT PASTEL", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    InstrumentColor.entries.forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(c.color)
                                .clickable { chosenColor = c }
                        ) {
                            if (c == chosenColor) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(LocalPolyColors.current.charcoal)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(chosenShape, chosenColor) }) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

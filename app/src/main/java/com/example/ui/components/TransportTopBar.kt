package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AudioTelemetrySnapshot
import com.example.model.PolyProject
import com.example.model.TimeSignature
import com.example.ui.theme.LocalPolyColors
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
fun TransportTopBar(
    project: PolyProject,
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>,
    canUndo: Boolean,
    canRedo: Boolean,
    isRecording: Boolean,
    onTogglePlay: (Boolean) -> Unit,
    onStop: () -> Unit,
    onTapTempo: () -> Unit,
    onChangeBpm: (Int) -> Unit,
    onChangeTimeSignature: (TimeSignature) -> Unit,
    onToggleMetronome: () -> Unit,
    onChangeSwing: (Float) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onToggleTheme: () -> Unit,
    onOpenBrain: () -> Unit,
    onOpenTutorial: () -> Unit,
    onRecordMic: () -> Unit
) {
    val polyColors = LocalPolyColors.current
    var showTimeSigMenu by remember { mutableStateOf(false) }
    var showSwingMenu by remember { mutableStateOf(false) }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    TransportBeatDot(telemetryFlow = telemetryFlow)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "POLY.",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            TransportClockReadout(telemetryFlow = telemetryFlow)
                        }
                        Text(
                            text = project.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TransportPlayButton(
                        telemetryFlow = telemetryFlow,
                        onClick = { onTogglePlay(false) }
                    )

                    Surface(
                        onClick = onRecordMic,
                        shape = CircleShape,
                        color = if (isRecording) polyColors.recordRed else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("transport_record_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.FiberManualRecord,
                                contentDescription = "Record microphone loop",
                                tint = if (isRecording) polyColors.cream else polyColors.recordRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenBrain,
                        shape = RoundedCornerShape(50),
                        color = polyColors.lavender,
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("open_poly_brain_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "POLY BRAIN AI Assistant",
                                tint = polyColors.charcoal,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "BRAIN",
                                style = MaterialTheme.typography.labelSmall,
                                color = polyColors.charcoal
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Decrease BPM",
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { onChangeBpm(project.bpm - 1) }
                    )
                    Text(
                        text = "${project.bpm} BPM",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .padding(horizontal = 6.dp)
                            .testTag("bpm_readout")
                    )
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Increase BPM",
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { onChangeBpm(project.bpm + 1) }
                    )
                }

                SmallHardwarePill(
                    label = "TAP",
                    active = false,
                    activeColor = polyColors.butter,
                    onClick = onTapTempo,
                    modifier = Modifier.testTag("tap_tempo_button")
                )

                Box {
                    SmallHardwarePill(
                        label = project.timeSignature.label,
                        active = false,
                        activeColor = polyColors.iceBlue,
                        onClick = { showTimeSigMenu = true }
                    )
                    DropdownMenu(
                        expanded = showTimeSigMenu,
                        onDismissRequest = { showTimeSigMenu = false }
                    ) {
                        TimeSignature.entries.forEach { ts ->
                            DropdownMenuItem(
                                text = { Text(ts.label, style = MaterialTheme.typography.labelLarge) },
                                onClick = {
                                    onChangeTimeSignature(ts)
                                    showTimeSigMenu = false
                                }
                            )
                        }
                    }
                }

                Box {
                    SmallHardwarePill(
                        label = "SWG ${(project.swing * 100).toInt()}%",
                        active = project.swing > 0.05f,
                        activeColor = polyColors.peach,
                        onClick = { showSwingMenu = true }
                    )
                    DropdownMenu(
                        expanded = showSwingMenu,
                        onDismissRequest = { showSwingMenu = false }
                    ) {
                        listOf(0f, 0.12f, 0.22f, 0.35f, 0.5f, 0.65f).forEach { s ->
                            DropdownMenuItem(
                                text = { Text("Swing ${(s * 100).toInt()}%") },
                                onClick = {
                                    onChangeSwing(s)
                                    showSwingMenu = false
                                }
                            )
                        }
                    }
                }

                SmallHardwarePill(
                    label = "CLICK",
                    active = project.metronomeEnabled,
                    activeColor = polyColors.butter,
                    onClick = onToggleMetronome,
                    modifier = Modifier.testTag("metronome_button")
                )

                SmallHardwarePill(
                    label = if (project.countInBars > 0) "CNT ${project.countInBars}B" else "CNT OFF",
                    active = false,
                    activeColor = polyColors.softPink,
                    onClick = { onTogglePlay(true) }
                )

                Surface(
                    onClick = onUndo,
                    enabled = canUndo,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (canUndo) 1f else 0.45f),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", modifier = Modifier.size(16.dp))
                    }
                }
                Surface(
                    onClick = onRedo,
                    enabled = canRedo,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (canRedo) 1f else 0.45f),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo", modifier = Modifier.size(16.dp))
                    }
                }

                Surface(
                    onClick = onToggleTheme,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(30.dp)
                        .testTag("theme_toggle_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Brightness4, contentDescription = "Toggle Light or Dark Theme", modifier = Modifier.size(16.dp))
                    }
                }

                Surface(
                    onClick = onOpenTutorial,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(30.dp)
                        .testTag("open_tutorial_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "Open Studio Tutorial", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TransportBeatDot(telemetryFlow: StateFlow<AudioTelemetrySnapshot>) {
    val polyColors = LocalPolyColors.current
    val smooth = rememberSmoothTelemetry(telemetryFlow = telemetryFlow, enabled = !polyColors.reducedMotion)
    val isPlaying by produceState(initialValue = telemetryFlow.value.isPlaying, key1 = telemetryFlow) {
        telemetryFlow.map { it.isPlaying }.distinctUntilChanged().collect { value = it }
    }
    Box(
        modifier = Modifier
            .size(10.dp)
            .graphicsLayer {
                val snap = smooth.snapshotState.value
                if (!snap.isPlaying) {
                    scaleX = 1f
                    scaleY = 1f
                } else {
                    val beatSamples = (44100.0 * 60.0 / snap.bpm.coerceIn(40, 240)).coerceAtLeast(1.0)
                    val pulse = (1.0 - ((smooth.smoothSamplesState.value % beatSamples) / beatSamples)).toFloat().coerceIn(0f, 1f)
                    val s = 1f + pulse * 0.28f
                    scaleX = s
                    scaleY = s
                }
            }
            .clip(CircleShape)
            .background(if (isPlaying) polyColors.matcha else polyColors.peach)
    )
}

@Composable
private fun TransportClockReadout(telemetryFlow: StateFlow<AudioTelemetrySnapshot>) {
    val readout by produceState(
        initialValue = "BAR 1.1",
        key1 = telemetryFlow
    ) {
        telemetryFlow
            .map { Triple(it.countInBeatsRemaining, it.currentBar, it.currentBeat) }
            .distinctUntilChanged()
            .collect { (cnt, bar, beat) ->
                value = if (cnt > 0) "COUNT IN $cnt" else "BAR ${bar + 1}.${beat + 1}"
            }
    }
    Text(
        text = readout,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun TransportPlayButton(
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>,
    onClick: () -> Unit
) {
    val polyColors = LocalPolyColors.current
    val isPlaying by produceState(initialValue = telemetryFlow.value.isPlaying, key1 = telemetryFlow) {
        telemetryFlow.map { it.isPlaying }.distinctUntilChanged().collect { value = it }
    }
    val playBtnColor by animateColorAsState(
        targetValue = if (isPlaying) polyColors.matcha else MaterialTheme.colorScheme.primary,
        label = "play_color"
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = playBtnColor,
        modifier = Modifier
            .size(44.dp)
            .testTag("transport_play_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                contentDescription = if (isPlaying) "Stop playback" else "Play",
                tint = if (isPlaying) polyColors.charcoal else MaterialTheme.colorScheme.onPrimary
            )
        }
    }
}

@Composable
private fun SmallHardwarePill(
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val polyColors = LocalPolyColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) activeColor else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier.height(30.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) polyColors.charcoal else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

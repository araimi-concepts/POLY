package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.ScrollState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AudioTelemetrySnapshot
import com.example.model.InstrumentShape
import com.example.model.PolyProject
import com.example.ui.theme.LocalPolyColors
import kotlinx.coroutines.flow.StateFlow

@Composable
fun ArrangeWorkspaceScreen(
    project: PolyProject,
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>,
    onSeekToBar: (Int) -> Unit,
    onAddClip: (String, Int, Int) -> Unit,
    onMoveClip: (String, Int) -> Unit,
    onResizeClip: (String, Int) -> Unit,
    onSplitClip: (String) -> Unit,
    onDuplicateClip: (String) -> Unit,
    onDeleteClip: (String) -> Unit,
    onUpdateClipFades: (String, Float, Float, Float, Float) -> Unit,
    onAddMarker: (Int, String) -> Unit
) {
    val polyColors = LocalPolyColors.current
    var barWidthDp by remember { mutableFloatStateOf(52f) }
    var selectedClipId by remember { mutableStateOf<String?>(project.clips.firstOrNull()?.id) }
    val selectedClip = project.clips.firstOrNull { it.id == selectedClipId }
    val totalBars = 16
    val horizScroll = rememberScrollState()
    val arrangerTracks = project.tracks.filter { it.shape != InstrumentShape.HEXAGON }

    Column(modifier = Modifier.fillMaxSize()) {
        // Timeline Controls & Zoom
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("TIMELINE ARRANGEMENT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(
                    selected = false,
                    onClick = { onAddMarker(telemetryFlow.value.currentBar, "Section ${project.markers.size + 1}") },
                    label = { Text("+ Marker") },
                    leadingIcon = { Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(14.dp)) }
                )
                IconButton(onClick = { barWidthDp = (barWidthDp - 10f).coerceAtLeast(34f) }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out timeline")
                }
                IconButton(onClick = { barWidthDp = (barWidthDp + 10f).coerceAtMost(96f) }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in timeline")
                }
            }
        }

        // Scrollable Multitrack Timeline
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
        ) {
            // Markers + Bar Ruler (isolated telemetry collector)
            ArrangeBarRulerRow(
                project = project,
                totalBars = totalBars,
                barWidthDp = barWidthDp,
                horizScroll = horizScroll,
                telemetryFlow = telemetryFlow,
                onSeekToBar = onSeekToBar
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Track Lanes
            arrangerTracks.forEach { track ->
                val trackClips = project.clips.filter { it.trackId == track.id }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Track label
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = track.color.color.copy(alpha = 0.4f),
                        modifier = Modifier
                            .width(102.dp)
                            .height(52.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = track.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = track.shape.roleLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    // Bar Grid + Clips Overlay
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .horizontalScroll(horizScroll)
                    ) {
                        Row {
                            for (bar in 0 until totalBars) {
                                Box(
                                    modifier = Modifier
                                        .width(barWidthDp.dp)
                                        .height(52.dp)
                                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
                                        .clickable { onAddClip(track.id, bar, track.loopBars.coerceAtMost(4)) }
                                )
                            }
                        }

                        trackClips.forEach { clip ->
                            val isSel = clip.id == selectedClip?.id
                            Surface(
                                onClick = { selectedClipId = clip.id },
                                shape = RoundedCornerShape(10.dp),
                                color = track.color.color.copy(alpha = if (isSel) 0.96f else 0.78f),
                                modifier = Modifier
                                    .offset(x = (clip.startBar * barWidthDp).dp, y = 4.dp)
                                    .width((clip.lengthBars * barWidthDp).dp)
                                    .height(44.dp)
                                    .border(
                                        width = if (isSel) 2.dp else 1.dp,
                                        color = if (isSel) polyColors.charcoal else polyColors.charcoal.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${track.name.take(8)} • ${clip.lengthBars}B",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = polyColors.charcoal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Selected Clip Inspector (Move, Extend/Trim, Split, Duplicate, Fades, Automation)
        if (selectedClip != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 4.dp,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "CLIP: BAR ${selectedClip.startBar + 1} (${selectedClip.lengthBars}B)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(onClick = { onMoveClip(selectedClip.id, selectedClip.startBar - 1) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Move clip earlier", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onMoveClip(selectedClip.id, selectedClip.startBar + 1) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Move clip later", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onResizeClip(selectedClip.id, selectedClip.lengthBars - 1) }, modifier = Modifier.size(34.dp)) {
                                Text("-1B", style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = { onResizeClip(selectedClip.id, selectedClip.lengthBars + 1) }, modifier = Modifier.size(34.dp)) {
                                Text("+1B", style = MaterialTheme.typography.labelSmall)
                            }
                            IconButton(onClick = { onSplitClip(selectedClip.id) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.ContentCut, contentDescription = "Split clip", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDuplicateClip(selectedClip.id) }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate clip", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteClip(selectedClip.id); selectedClipId = null }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete clip", tint = polyColors.clipRed, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Fade In: ${"%.1f".format(selectedClip.fadeInBars)}B", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = selectedClip.fadeInBars,
                                onValueChange = { onUpdateClipFades(selectedClip.id, it, selectedClip.fadeOutBars, selectedClip.gainStart, selectedClip.gainEnd) },
                                valueRange = 0f..2f
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto End Gain: ${(selectedClip.gainEnd * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = selectedClip.gainEnd,
                                onValueChange = { onUpdateClipFades(selectedClip.id, selectedClip.fadeInBars, selectedClip.fadeOutBars, selectedClip.gainStart, it) },
                                valueRange = 0.2f..1.2f
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArrangeBarRulerRow(
    project: PolyProject,
    totalBars: Int,
    barWidthDp: Float,
    horizScroll: ScrollState,
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>,
    onSeekToBar: (Int) -> Unit
) {
    val telemetry by telemetryFlow.collectAsStateWithLifecycle()
    val polyColors = LocalPolyColors.current
    Row(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.width(106.dp).height(42.dp), contentAlignment = Alignment.CenterStart) {
            Text("BARS", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(modifier = Modifier.weight(1f).horizontalScroll(horizScroll)) {
            for (bar in 0 until totalBars) {
                val marker = project.markers.firstOrNull { it.bar == bar }
                val isPlayheadBar = telemetry.isPlaying && (telemetry.currentBar % totalBars) == bar
                Column(
                    modifier = Modifier
                        .width(barWidthDp.dp)
                        .height(42.dp)
                        .clickable { onSeekToBar(bar) }
                        .background(
                            if (isPlayheadBar) polyColors.matcha.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.surfaceContainerLow
                        )
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${bar + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isPlayheadBar) FontWeight.Bold else FontWeight.Normal
                    )
                    if (marker != null) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = marker.color.color.copy(alpha = 0.75f)
                        ) {
                            Text(
                                text = marker.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = polyColors.charcoal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

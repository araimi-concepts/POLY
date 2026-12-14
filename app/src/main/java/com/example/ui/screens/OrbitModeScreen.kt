package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.model.AudioTelemetrySnapshot
import com.example.model.InstrumentShape
import com.example.model.MixerChannel
import com.example.model.PolyProject
import com.example.ui.components.rememberSmoothTelemetry
import com.example.ui.theme.LocalPolyColors
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun OrbitModeScreen(
    project: PolyProject,
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>,
    selectedTrackId: String?,
    onSelectTrack: (String) -> Unit,
    onToggleTransport: () -> Unit,
    onTapToggleTrack: (String) -> Unit,
    onEditTrack: (String) -> Unit,
    onUpdateMixer: (String, (MixerChannel) -> MixerChannel) -> Unit
) {
    val selectedTrack = project.tracks.firstOrNull { it.id == selectedTrackId }
        ?: project.tracks.firstOrNull()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("ORBIT MODE", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "Conduct your musical universe • Tap planet to select • Tap center sun to play",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "${project.bpm} BPM",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        OrbitStageCanvas(
            project = project,
            telemetryFlow = telemetryFlow,
            selectedTrackId = selectedTrack?.id,
            onToggleTransport = onToggleTransport,
            onSelectTrack = onSelectTrack,
            onTapToggleTrack = onTapToggleTrack,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )

        AnimatedVisibility(visible = selectedTrack != null) {
            selectedTrack?.let { track ->
                Surface(
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${track.shape.roleLabel} • ${track.loopBars} BARS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(track.name, style = MaterialTheme.typography.titleLarge)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = track.isPlaying,
                                    onClick = { onTapToggleTrack(track.id) },
                                    label = { Text(if (track.isPlaying) "PLAYING" else "STOPPED") },
                                    leadingIcon = {
                                        Icon(
                                            if (track.isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                            contentDescription = null
                                        )
                                    }
                                )
                                FilterChip(
                                    selected = track.mixer.muted,
                                    onClick = { onUpdateMixer(track.id) { it.copy(muted = !it.muted) } },
                                    label = { Text("M") }
                                )
                                Button(onClick = { onEditTrack(track.id) }) {
                                    Icon(Icons.Default.Edit, contentDescription = null)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Edit")
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("VOL", style = MaterialTheme.typography.labelMedium)
                            Spacer(modifier = Modifier.width(12.dp))
                            Slider(
                                value = track.mixer.volume,
                                onValueChange = { v -> onUpdateMixer(track.id) { it.copy(volume = v) } },
                                valueRange = 0f..1.2f,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("${(track.mixer.volume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrbitStageCanvas(
    project: PolyProject,
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>,
    selectedTrackId: String?,
    onToggleTransport: () -> Unit,
    onSelectTrack: (String) -> Unit,
    onTapToggleTrack: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val polyColors = LocalPolyColors.current
    val smoothTelemetry = rememberSmoothTelemetry(
        telemetryFlow = telemetryFlow,
        enabled = !polyColors.reducedMotion
    )
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    val shapePath = remember { Path() }

    Box(
        modifier = modifier
            .onSizeChanged { canvasSize = it }
            .pointerInput(project.tracks, selectedTrackId, canvasSize) {
                detectTapGestures { tapOffset ->
                    val w = canvasSize.width.toFloat()
                    val h = canvasSize.height.toFloat()
                    if (w <= 0f || h <= 0f) return@detectTapGestures
                    val cx = w / 2f
                    val cy = h / 2f
                    val maxR = minOf(w, h) * 0.43f

                    if (hypot(tapOffset.x - cx, tapOffset.y - cy) < maxR * 0.22f) {
                        onToggleTransport()
                        return@detectTapGestures
                    }

                    val tracks = project.tracks
                    val count = tracks.size.coerceAtLeast(1)
                    val snap = smoothTelemetry.snapshotState.value
                    val smoothSamples = smoothTelemetry.smoothSamplesState.value
                    val baseSamplesPerStep = (44100.0 * 60.0) / (snap.bpm.coerceIn(40, 240) * 4.0)
                    var hitTrackId: String? = null
                    tracks.forEachIndexed { idx, t ->
                        val orbitR = maxR * (0.30f + 0.65f * ((idx + 1f) / count.toFloat()))
                        val loopSteps = if (t.shape == InstrumentShape.SQUARE) t.drumStepCount else t.loopBars * snap.stepsPerBar
                        val loopSamples = (loopSteps.coerceAtLeast(1) * baseSamplesPerStep).coerceAtLeast(1.0)
                        val progress = if (snap.isPlaying && t.isPlaying) {
                            ((smoothSamples % loopSamples) / loopSamples).toFloat()
                        } else {
                            idx.toFloat() / count
                        }
                        val angleRad = (progress * 2.0 * PI) - PI / 2.0 + (idx * 0.9)
                        val px = cx + (orbitR * cos(angleRad)).toFloat()
                        val py = cy + (orbitR * sin(angleRad)).toFloat()
                        if (hypot(tapOffset.x - px, tapOffset.y - py) < 56f) {
                            hitTrackId = t.id
                        }
                    }
                    hitTrackId?.let { id ->
                        if (id == selectedTrackId) onTapToggleTrack(id) else onSelectTrack(id)
                    }
                }
            }
            .testTag("orbit_canvas")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val telemetry = smoothTelemetry.snapshotState.value
            val smoothSamples = smoothTelemetry.smoothSamplesState.value
            val baseSamplesPerStep = (44100.0 * 60.0) / (telemetry.bpm.coerceIn(40, 240) * 4.0)
            val beatSamples = (4.0 * baseSamplesPerStep).coerceAtLeast(1.0)
            val smoothBeatPulse = if (telemetry.isPlaying) {
                (1.0 - ((smoothSamples % beatSamples) / beatSamples)).toFloat().coerceIn(0f, 1f)
            } else 0f

            val cx = size.width / 2f
            val cy = size.height / 2f
            val maxR = size.minDimension * 0.43f
            val tracks = project.tracks
            val count = tracks.size.coerceAtLeast(1)
            val masterEnergy = (telemetry.masterPeakLeft + telemetry.masterPeakRight) * 0.5f

            val sunRadius = maxR * (0.16f + smoothBeatPulse * 0.03f + masterEnergy * 0.04f)
            drawCircle(
                color = if (telemetry.isPlaying) polyColors.matcha.copy(alpha = 0.3f) else polyColors.peach.copy(alpha = 0.2f),
                radius = sunRadius * 1.45f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = if (telemetry.isPlaying) polyColors.matcha else polyColors.peach,
                radius = sunRadius,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = polyColors.charcoal.copy(alpha = 0.25f),
                radius = sunRadius,
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
            )

            tracks.forEachIndexed { idx, t ->
                val orbitR = maxR * (0.30f + 0.65f * ((idx + 1f) / count.toFloat()))
                val isSel = t.id == selectedTrackId
                val level = telemetry.trackLevels[t.id] ?: 0f
                val loopSteps = if (t.shape == InstrumentShape.SQUARE) t.drumStepCount else t.loopBars * telemetry.stepsPerBar
                val loopSamples = (loopSteps.coerceAtLeast(1) * baseSamplesPerStep).coerceAtLeast(1.0)
                val progress = if (telemetry.isPlaying && t.isPlaying) {
                    ((smoothSamples % loopSamples) / loopSamples).toFloat().coerceIn(0f, 1f)
                } else {
                    idx.toFloat() / count
                }

                drawCircle(
                    color = if (isSel) t.color.color.copy(alpha = 0.7f) else polyColors.dotGrid,
                    radius = orbitR,
                    center = Offset(cx, cy),
                    style = Stroke(width = if (isSel) 2.2.dp.toPx() else 1.2.dp.toPx())
                )

                val angleRad = (progress * 2.0 * PI) - PI / 2.0 + (idx * 0.9)
                val px = cx + (orbitR * cos(angleRad)).toFloat()
                val py = cy + (orbitR * sin(angleRad)).toFloat()

                val baseSize = if (isSel) 24.dp.toPx() else 17.dp.toPx()
                val planetR = baseSize * (0.82f + t.mixer.volume * 0.24f + level * 0.35f)
                val alpha = if (t.isPlaying && !t.mixer.muted) (0.72f + t.mixer.volume * 0.25f).coerceIn(0.4f, 1f) else 0.35f

                if (t.isPlaying) {
                    drawArc(
                        color = t.color.color,
                        startAngle = -90f,
                        sweepAngle = progress * 360f,
                        useCenter = false,
                        topLeft = Offset(px - planetR * 1.45f, py - planetR * 1.45f),
                        size = Size(planetR * 2.9f, planetR * 2.9f),
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                val col = t.color.color.copy(alpha = alpha)
                when (t.shape) {
                    InstrumentShape.CIRCLE -> drawCircle(color = col, radius = planetR, center = Offset(px, py))
                    InstrumentShape.SQUARE -> drawRoundRect(
                        color = col,
                        topLeft = Offset(px - planetR, py - planetR),
                        size = Size(planetR * 2f, planetR * 2f),
                        cornerRadius = CornerRadius(5.dp.toPx())
                    )
                    InstrumentShape.TRIANGLE -> {
                        shapePath.reset()
                        shapePath.moveTo(px, py - planetR * 1.1f)
                        shapePath.lineTo(px + planetR, py + planetR * 0.85f)
                        shapePath.lineTo(px - planetR, py + planetR * 0.85f)
                        shapePath.close()
                        drawPath(shapePath, color = col)
                    }
                    InstrumentShape.DIAMOND -> {
                        rotate(45f, Offset(px, py)) {
                            drawRoundRect(
                                color = col,
                                topLeft = Offset(px - planetR * 0.85f, py - planetR * 0.85f),
                                size = Size(planetR * 1.7f, planetR * 1.7f),
                                cornerRadius = CornerRadius(4.dp.toPx())
                            )
                        }
                    }
                    InstrumentShape.HEXAGON -> {
                        shapePath.reset()
                        for (i in 0 until 6) {
                            val a = (i * 60f - 30f) * (PI / 180f).toFloat()
                            val hx = px + cos(a) * planetR
                            val hy = py + sin(a) * planetR
                            if (i == 0) shapePath.moveTo(hx, hy) else shapePath.lineTo(hx, hy)
                        }
                        shapePath.close()
                        drawPath(shapePath, color = col)
                    }
                }
            }
        }
    }
}

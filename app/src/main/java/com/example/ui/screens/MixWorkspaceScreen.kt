package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AudioTelemetrySnapshot
import com.example.model.InstrumentShape
import com.example.model.InstrumentTrack
import com.example.model.MixerChannel
import com.example.model.PolyProject
import com.example.ui.theme.LocalPolyColors
import kotlinx.coroutines.flow.StateFlow

@Composable
fun MixWorkspaceScreen(
    project: PolyProject,
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>,
    onUpdateMixer: (String, (MixerChannel) -> MixerChannel) -> Unit,
    onSetMasterVolume: (Float) -> Unit,
    onToggleMasterLimiter: () -> Unit
) {
    val mixTracks = project.tracks.filter { it.shape != InstrumentShape.HEXAGON }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp)
    ) {
        // Master Console Banner
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 3.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("MASTER BUS", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Stereo Output • Limiter ${if (project.masterLimiterEnabled) "ENGAGED" else "BYPASSED"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MasterClipLed(telemetryFlow = telemetryFlow)
                        Switch(
                            checked = project.masterLimiterEnabled,
                            onCheckedChange = { onToggleMasterLimiter() }
                        )
                    }
                }

                // Real-time Stereo L/R Meters
                StereoLevelMeter(telemetryFlow = telemetryFlow)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("MASTER", style = MaterialTheme.typography.labelLarge)
                    Spacer(modifier = Modifier.width(12.dp))
                    Slider(
                        value = project.masterVolume,
                        onValueChange = onSetMasterVolume,
                        valueRange = 0f..1.2f,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("master_volume_slider")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${(project.masterVolume * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Channel Strips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            mixTracks.forEach { track ->
                MixerChannelStrip(
                    track = track,
                    telemetryFlow = telemetryFlow,
                    onUpdateMixer = { updater -> onUpdateMixer(track.id, updater) }
                )
            }
        }
    }
}

@Composable
private fun MasterClipLed(telemetryFlow: StateFlow<AudioTelemetrySnapshot>) {
    val telemetry by telemetryFlow.collectAsStateWithLifecycle()
    val polyColors = LocalPolyColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(if (telemetry.masterClipped) polyColors.clipRed else MaterialTheme.colorScheme.outlineVariant)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text("CLIP", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun MixerChannelStrip(
    track: InstrumentTrack,
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>,
    onUpdateMixer: ((MixerChannel) -> MixerChannel) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 2.dp,
        modifier = Modifier.width(164.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(track.color.color)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = track.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            LiveTrackMeterBar(
                trackId = track.id,
                trackColor = track.color.color,
                telemetryFlow = telemetryFlow
            )

            // Mute & Solo
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = track.mixer.muted,
                    onClick = { onUpdateMixer { it.copy(muted = !it.muted) } },
                    label = { Text("M") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = track.mixer.soloed,
                    onClick = { onUpdateMixer { it.copy(soloed = !it.soloed) } },
                    label = { Text("S") },
                    modifier = Modifier.weight(1f)
                )
            }

            // Volume & Pan
            MiniMixSlider("VOL", "${(track.mixer.volume * 100).toInt()}%", track.mixer.volume, 0f..1.2f) { v ->
                onUpdateMixer { it.copy(volume = v) }
            }
            MiniMixSlider(
                "PAN",
                when {
                    track.mixer.pan < -0.05f -> "L${(-track.mixer.pan * 50).toInt()}"
                    track.mixer.pan > 0.05f -> "R${(track.mixer.pan * 50).toInt()}"
                    else -> "C"
                },
                track.mixer.pan,
                -1f..1f
            ) { p ->
                onUpdateMixer { it.copy(pan = p) }
            }

            // 3-Band EQ
            Text("3-BAND EQ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            MiniMixSlider("LOW", "${track.mixer.eqLowDb.toInt()}dB", track.mixer.eqLowDb, -12f..12f) { v ->
                onUpdateMixer { it.copy(eqLowDb = v) }
            }
            MiniMixSlider("MID", "${track.mixer.eqMidDb.toInt()}dB", track.mixer.eqMidDb, -12f..12f) { v ->
                onUpdateMixer { it.copy(eqMidDb = v) }
            }
            MiniMixSlider("HIGH", "${track.mixer.eqHighDb.toInt()}dB", track.mixer.eqHighDb, -12f..12f) { v ->
                onUpdateMixer { it.copy(eqHighDb = v) }
            }

            // Comp + Sends
            MiniMixSlider("COMP", "${(track.mixer.compAmount * 100).toInt()}%", track.mixer.compAmount, 0f..1f) { v ->
                onUpdateMixer { it.copy(compAmount = v) }
            }
            MiniMixSlider("REV", "${(track.mixer.reverbSend * 100).toInt()}%", track.mixer.reverbSend, 0f..1f) { v ->
                onUpdateMixer { it.copy(reverbSend = v) }
            }
            MiniMixSlider("DEL", "${(track.mixer.delaySend * 100).toInt()}%", track.mixer.delaySend, 0f..1f) { v ->
                onUpdateMixer { it.copy(delaySend = v) }
            }
        }
    }
}

@Composable
private fun MiniMixSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.height(26.dp)
        )
    }
}

@Composable
private fun LiveTrackMeterBar(
    trackId: String,
    trackColor: Color,
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>
) {
    val telemetry by telemetryFlow.collectAsStateWithLifecycle()
    val polyColors = LocalPolyColors.current
    val level = (telemetry.trackLevels[trackId] ?: 0f).coerceIn(0f, 1f)
    val recessed = polyColors.surfaceRecessed
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
    ) {
        drawRect(color = recessed)
        if (level > 0.005f) {
            drawRect(
                color = if (level > 0.9f) polyColors.clipRed else trackColor,
                size = Size(size.width * level, size.height)
            )
        }
    }
}

@Composable
private fun StereoLevelMeter(telemetryFlow: StateFlow<AudioTelemetrySnapshot>) {
    val telemetry by telemetryFlow.collectAsStateWithLifecycle()
    val polyColors = LocalPolyColors.current
    val left = telemetry.masterPeakLeft
    val right = telemetry.masterPeakRight
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
    ) {
        val barH = 8.dp.toPx()
        val gap = 4.dp.toPx()
        drawRoundRect(
            color = polyColors.surfaceRecessed,
            topLeft = Offset.Zero,
            size = Size(size.width, barH),
            cornerRadius = CornerRadius(4.dp.toPx())
        )
        drawRoundRect(
            color = if (left > 0.92f) polyColors.clipRed else polyColors.matcha,
            topLeft = Offset.Zero,
            size = Size(size.width * left.coerceIn(0f, 1f), barH),
            cornerRadius = CornerRadius(4.dp.toPx())
        )

        drawRoundRect(
            color = polyColors.surfaceRecessed,
            topLeft = Offset(0f, barH + gap),
            size = Size(size.width, barH),
            cornerRadius = CornerRadius(4.dp.toPx())
        )
        drawRoundRect(
            color = if (right > 0.92f) polyColors.clipRed else polyColors.iceBlue,
            topLeft = Offset(0f, barH + gap),
            size = Size(size.width * right.coerceIn(0f, 1f), barH),
            cornerRadius = CornerRadius(4.dp.toPx())
        )
    }
}

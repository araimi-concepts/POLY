package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.AudioTelemetrySnapshot
import com.example.model.DrumLane
import com.example.model.EffectParams
import com.example.model.InstrumentColor
import com.example.model.InstrumentShape
import com.example.model.InstrumentTrack
import com.example.model.MelodicPreset
import com.example.model.SampleParams
import com.example.model.SynthParams
import com.example.model.SynthWaveform
import com.example.ui.theme.LocalPolyColors
import kotlinx.coroutines.flow.StateFlow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstrumentEditorSheet(
    track: InstrumentTrack,
    stepsPerBar: Int,
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>,
    isMicRecordingThisTrack: Boolean,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onRecolor: (InstrumentColor) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onSetLoopBars: (Int) -> Unit,
    onToggleOverdub: () -> Unit,
    onToggleDrumStep: (Int, Int) -> Unit,
    onSetDrumStepCount: (Int) -> Unit,
    onAuditionDrum: (DrumLane) -> Unit,
    onAuditionNote: (Int) -> Unit,
    onUpdateSynth: ((SynthParams) -> SynthParams) -> Unit,
    onUpdateSample: ((SampleParams) -> SampleParams) -> Unit,
    onUpdateEffect: ((EffectParams) -> EffectParams) -> Unit,
    onStartMicRecord: () -> Unit,
    onStopMicRecord: () -> Unit
) {
    val polyColors = LocalPolyColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nameDraft by remember(track.id) { mutableStateOf(track.name) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${track.shape.label.uppercase()} • ${track.shape.roleLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = track.name,
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(onClick = { onDuplicate(); onDismiss() }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate instrument")
                    }
                    IconButton(onClick = { onDelete(); onDismiss() }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete instrument", tint = polyColors.clipRed)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close editor")
                    }
                }
            }

            // Rename + Recolor
            OutlinedTextField(
                value = nameDraft,
                onValueChange = {
                    nameDraft = it
                    onRename(it)
                },
                label = { Text("Instrument Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("COLOR", style = MaterialTheme.typography.labelMedium)
                InstrumentColor.entries.forEach { c ->
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(c.color)
                            .clickable { onRecolor(c) }
                            .padding(4.dp)
                    ) {
                        if (c == track.color) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(polyColors.charcoal)
                            )
                        }
                    }
                }
            }

            // Loop Bar Length & Live Overdub
            if (track.shape != InstrumentShape.HEXAGON) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("BARS", style = MaterialTheme.typography.labelMedium)
                        listOf(1, 2, 4, 8, 16).forEach { bars ->
                            FilterChip(
                                selected = track.loopBars == bars,
                                onClick = { onSetLoopBars(bars) },
                                label = { Text("${bars}B", style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Live Overdub", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Capture pad & keyboard hits directly into loop",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = track.isOverdubbing, onCheckedChange = { onToggleOverdub() })
                }
            }

            // Shape-Specific Functional Controls
            when (track.shape) {
                InstrumentShape.SQUARE -> {
                    DrumMachineEditor(
                        track = track,
                        stepsPerBar = stepsPerBar,
                        telemetryFlow = telemetryFlow,
                        onToggleStep = onToggleDrumStep,
                        onSetStepCount = onSetDrumStepCount,
                        onAuditionDrum = onAuditionDrum
                    )
                }

                InstrumentShape.TRIANGLE -> {
                    SynthControlsEditor(
                        params = track.synthParams,
                        onUpdate = onUpdateSynth,
                        onAuditionNote = onAuditionNote
                    )
                }

                InstrumentShape.DIAMOND -> {
                    SampleAndMelodicEditor(
                        params = track.sampleParams,
                        onUpdate = onUpdateSample,
                        onAuditionNote = onAuditionNote
                    )
                }

                InstrumentShape.CIRCLE -> {
                    AudioLoopEditor(
                        track = track,
                        isMicRecording = isMicRecordingThisTrack,
                        onStartMicRecord = onStartMicRecord,
                        onStopMicRecord = onStopMicRecord,
                        onUpdateSample = onUpdateSample,
                        onAuditionNote = onAuditionNote
                    )
                }

                InstrumentShape.HEXAGON -> {
                    EffectsRackEditor(
                        params = track.effectParams,
                        onUpdate = onUpdateEffect
                    )
                }
            }
        }
    }
}

@Composable
private fun DrumMachineEditor(
    track: InstrumentTrack,
    stepsPerBar: Int,
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>,
    onToggleStep: (Int, Int) -> Unit,
    onSetStepCount: (Int) -> Unit,
    onAuditionDrum: (DrumLane) -> Unit
) {
    val polyColors = LocalPolyColors.current
    val horizScroll = rememberScrollState()
    val activeStepSet = remember(track.drumSteps) {
        track.drumSteps.filter { it.active }.map { (it.lane shl 8) or it.step }.toHashSet()
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("DRUM SEQUENCER", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(16, 32).forEach { count ->
                    FilterChip(
                        selected = track.drumStepCount == count,
                        onClick = { onSetStepCount(count) },
                        label = { Text("$count STEPS") }
                    )
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DrumLane.entries.forEach { lane ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            onClick = { onAuditionDrum(lane) },
                            shape = RoundedCornerShape(8.dp),
                            color = track.color.color.copy(alpha = 0.45f),
                            modifier = Modifier.width(64.dp)
                        ) {
                            Text(
                                text = lane.shortName,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(horizScroll),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (step in 0 until track.drumStepCount) {
                                val active = activeStepSet.contains((lane.index shl 8) or step)
                                val bg = when {
                                    active -> track.color.color
                                    step % 4 == 0 -> MaterialTheme.colorScheme.surfaceVariant
                                    else -> MaterialTheme.colorScheme.surfaceContainer
                                }
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(bg)
                                        .clickable { onToggleStep(lane.index, step) }
                                )
                            }
                        }
                    }
                }
            }

            // Isolated playhead highlight column
            val telemetry by telemetryFlow.collectAsStateWithLifecycle()
            if (telemetry.isPlaying) {
                val activeStep = (telemetry.currentBar * stepsPerBar + telemetry.currentStep) % track.drumStepCount
                Row(modifier = Modifier.matchParentSize()) {
                    Spacer(modifier = Modifier.width(70.dp))
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clipToBounds()
                    ) {
                        val stepPx = 32.dp.toPx()
                        val cellW = 28.dp.toPx()
                        val x = activeStep * stepPx - horizScroll.value
                        if (x + cellW >= 0f && x <= size.width) {
                            drawRoundRect(
                                color = polyColors.charcoal.copy(alpha = 0.16f),
                                topLeft = Offset(x, 0f),
                                size = Size(cellW, size.height),
                                cornerRadius = CornerRadius(6.dp.toPx())
                            )
                            drawRoundRect(
                                color = polyColors.charcoal.copy(alpha = 0.7f),
                                topLeft = Offset(x, 0f),
                                size = Size(cellW, size.height),
                                cornerRadius = CornerRadius(6.dp.toPx()),
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SynthControlsEditor(
    params: SynthParams,
    onUpdate: ((SynthParams) -> SynthParams) -> Unit,
    onAuditionNote: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("OSCILLATOR & FILTER", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SynthWaveform.entries.forEach { wf ->
                FilterChip(
                    selected = params.waveform == wf,
                    onClick = {
                        onUpdate { it.copy(waveform = wf) }
                        onAuditionNote(60)
                    },
                    label = { Text(wf.label) }
                )
            }
        }

        ParamSlider("Filter Cutoff", "${params.cutoffHz.toInt()} Hz", params.cutoffHz, 180f..12000f) { v ->
            onUpdate { it.copy(cutoffHz = v) }
        }
        ParamSlider("Resonance", "${(params.resonance * 100).toInt()}%", params.resonance, 0.05f..0.95f) { v ->
            onUpdate { it.copy(resonance = v) }
        }
        ParamSlider("Attack", "${params.attackMs.toInt()} ms", params.attackMs, 2f..500f) { v ->
            onUpdate { it.copy(attackMs = v) }
        }
        ParamSlider("Decay", "${params.decayMs.toInt()} ms", params.decayMs, 40f..1200f) { v ->
            onUpdate { it.copy(decayMs = v) }
        }
        ParamSlider("Sustain", "${(params.sustain * 100).toInt()}%", params.sustain, 0.05f..1f) { v ->
            onUpdate { it.copy(sustain = v) }
        }
        ParamSlider("LFO Modulation", "${(params.lfoDepth * 100).toInt()}%", params.lfoDepth, 0f..0.8f) { v ->
            onUpdate { it.copy(lfoDepth = v) }
        }

        Button(onClick = { onAuditionNote(60) }, modifier = Modifier.fillMaxWidth()) {
            Text("Audition Synth Note (C4)")
        }
    }
}

@Composable
private fun SampleAndMelodicEditor(
    params: SampleParams,
    onUpdate: ((SampleParams) -> SampleParams) -> Unit,
    onAuditionNote: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("INSTRUMENT PRESET & CHOP", style = MaterialTheme.typography.labelLarge)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MelodicPreset.entries.forEach { preset ->
                FilterChip(
                    selected = params.preset == preset,
                    onClick = {
                        onUpdate { it.copy(preset = preset) }
                        onAuditionNote(62)
                    },
                    label = { Text(preset.displayName) }
                )
            }
        }

        ParamSlider("Chop Start", "${(params.chopStart * 100).toInt()}%", params.chopStart, 0f..0.85f) { v ->
            onUpdate { it.copy(chopStart = v.coerceAtMost(it.chopEnd - 0.05f)) }
        }
        ParamSlider("Chop End", "${(params.chopEnd * 100).toInt()}%", params.chopEnd, 0.15f..1f) { v ->
            onUpdate { it.copy(chopEnd = v.coerceAtLeast(it.chopStart + 0.05f)) }
        }
        ParamSlider(
            "Pitch Shift",
            "${if (params.pitchSemitones >= 0) "+" else ""}${params.pitchSemitones} st",
            params.pitchSemitones.toFloat(),
            -12f..12f
        ) { v ->
            onUpdate { it.copy(pitchSemitones = v.toInt()) }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Reverse Playback", style = MaterialTheme.typography.titleMedium)
            Switch(
                checked = params.reversed,
                onCheckedChange = { rev -> onUpdate { it.copy(reversed = rev) } }
            )
        }

        Button(onClick = { onAuditionNote(60) }, modifier = Modifier.fillMaxWidth()) {
            Text("Preview Melodic Sound")
        }
    }
}

@Composable
private fun AudioLoopEditor(
    track: InstrumentTrack,
    isMicRecording: Boolean,
    onStartMicRecord: () -> Unit,
    onStopMicRecord: () -> Unit,
    onUpdateSample: ((SampleParams) -> SampleParams) -> Unit,
    onAuditionNote: (Int) -> Unit
) {
    val polyColors = LocalPolyColors.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("AUDIO LOOP & MICROPHONE CAPTURE", style = MaterialTheme.typography.labelLarge)

        // Waveform visualization
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 8.dp, vertical = 8.dp)
        ) {
            val peaks = track.sampleParams.loopWaveformPeaks
            val stepX = size.width / peaks.size.coerceAtLeast(1)
            val midY = size.height / 2f
            peaks.forEachIndexed { idx, amp ->
                val x = idx * stepX + stepX / 2f
                val h = amp * size.height * 0.85f
                drawLine(
                    color = track.color.color,
                    start = Offset(x, midY - h / 2f),
                    end = Offset(x, midY + h / 2f),
                    strokeWidth = (stepX * 0.55f).coerceAtLeast(2f),
                    cap = StrokeCap.Round
                )
            }
        }

        Button(
            onClick = { if (isMicRecording) onStopMicRecord() else onStartMicRecord() },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isMicRecording) polyColors.recordRed else MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = if (isMicRecording) Icons.Default.Stop else Icons.Default.Mic,
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(if (isMicRecording) "Stop Recording Loop" else "Record Microphone Loop")
        }

        ParamSlider(
            "Loop Pitch",
            "${if (track.sampleParams.pitchSemitones >= 0) "+" else ""}${track.sampleParams.pitchSemitones} st",
            track.sampleParams.pitchSemitones.toFloat(),
            -12f..12f
        ) { v ->
            onUpdateSample { it.copy(pitchSemitones = v.toInt()) }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Reverse Audio Loop", style = MaterialTheme.typography.titleMedium)
            Switch(
                checked = track.sampleParams.reversed,
                onCheckedChange = { rev -> onUpdateSample { it.copy(reversed = rev) } }
            )
        }

        OutlinedButton(onClick = { onAuditionNote(60) }, modifier = Modifier.fillMaxWidth()) {
            Text("Audition Loop")
        }
    }
}

@Composable
private fun EffectsRackEditor(
    params: EffectParams,
    onUpdate: ((EffectParams) -> EffectParams) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("HEXAGON DSP EFFECTS RACK", style = MaterialTheme.typography.labelLarge)
        ParamSlider("Reverb Space", "${(params.reverbMix * 100).toInt()}%", params.reverbMix, 0f..0.9f) { v ->
            onUpdate { it.copy(reverbMix = v) }
        }
        ParamSlider("Stereo Delay", "${(params.delayMix * 100).toInt()}%", params.delayMix, 0f..0.85f) { v ->
            onUpdate { it.copy(delayMix = v) }
        }
        ParamSlider("Chorus Width", "${(params.chorusMix * 100).toInt()}%", params.chorusMix, 0f..0.9f) { v ->
            onUpdate { it.copy(chorusMix = v) }
        }
        ParamSlider("Tape Drive", "${(params.driveAmount * 100).toInt()}%", params.driveAmount, 0f..0.8f) { v ->
            onUpdate { it.copy(driveAmount = v) }
        }
        ParamSlider("Master Filter", "${params.filterCutoffHz.toInt()} Hz", params.filterCutoffHz, 350f..18000f) { v ->
            onUpdate { it.copy(filterCutoffHz = v) }
        }
    }
}

@Composable
fun ParamSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}

package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.example.model.AudioTelemetrySnapshot
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Stable
class SmoothTelemetryHandle(
    val snapshotState: State<AudioTelemetrySnapshot>,
    val smoothSamplesState: State<Double>
)

/**
 * Collects [telemetryFlow] inside a coroutine (zero Composable recompositions) and
 * interpolates transport sample position at native display VSync (60Hz / 90Hz / 120Hz)
 * whenever playback is active. Read `.value` strictly inside DrawScope / graphicsLayer.
 */
@Composable
fun rememberSmoothTelemetry(
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>,
    enabled: Boolean = true
): SmoothTelemetryHandle {
    val snapshotState = remember(telemetryFlow) { mutableStateOf(telemetryFlow.value) }
    val smoothSamplesState = remember(telemetryFlow) { mutableDoubleStateOf(telemetryFlow.value.transportSamples.toDouble()) }

    LaunchedEffect(telemetryFlow, enabled) {
        var anchorSamples = telemetryFlow.value.transportSamples
        var anchorNanos = System.nanoTime()

        launch {
            telemetryFlow.collect { snap ->
                snapshotState.value = snap
                anchorSamples = snap.transportSamples
                anchorNanos = System.nanoTime()
                if (!snap.isPlaying) {
                    smoothSamplesState.doubleValue = snap.transportSamples.toDouble()
                }
            }
        }

        if (enabled) {
            snapshotFlow { snapshotState.value.isPlaying }.collectLatest { playing ->
                if (!playing) {
                    smoothSamplesState.doubleValue = snapshotState.value.transportSamples.toDouble()
                    return@collectLatest
                }
                while (true) {
                    withFrameNanos { frameNanos ->
                        val dtSec = ((frameNanos - anchorNanos).coerceIn(0L, 65_000_000L)) / 1_000_000_000.0
                        smoothSamplesState.doubleValue = anchorSamples.toDouble() + dtSec * 44100.0
                    }
                }
            }
        }
    }

    return remember(snapshotState, smoothSamplesState) {
        SmoothTelemetryHandle(snapshotState, smoothSamplesState)
    }
}

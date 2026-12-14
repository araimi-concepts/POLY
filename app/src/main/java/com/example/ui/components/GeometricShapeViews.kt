package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AudioTelemetrySnapshot
import com.example.model.InstrumentShape
import com.example.model.InstrumentTrack
import com.example.ui.theme.LocalPolyColors
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GeometricInstrumentPad(
    track: InstrumentTrack,
    isSelected: Boolean,
    stepsPerBar: Int,
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>,
    onTapToggle: () -> Unit,
    onLongPressEdit: () -> Unit,
    onOpenMenu: () -> Unit,
    modifier: Modifier = Modifier
) {
    val polyColors = LocalPolyColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pad_press_scale"
    )

    val padColor = track.color.color
    val cardBg = MaterialTheme.colorScheme.surfaceContainerLowest
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.onSurface
        track.isPlaying -> padColor.copy(alpha = 0.85f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cardBg,
        tonalElevation = if (track.isPlaying) 4.dp else 1.dp,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .border(
                width = if (isSelected) 2.dp else 1.2.dp,
                color = borderColor,
                shape = RoundedCornerShape(22.dp)
            )
            .clip(RoundedCornerShape(22.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onTapToggle,
                onLongClick = onLongPressEdit
            )
            .testTag("instrument_pad_${track.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    track.isQueuedToToggle -> polyColors.butter
                                    track.isPlaying && !track.mixer.muted -> polyColors.meterGreen
                                    else -> MaterialTheme.colorScheme.outline
                                }
                            )
                    )
                    Text(
                        text = if (track.isQueuedToToggle) "QUEUED" else track.shape.roleLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = onOpenMenu,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription = "Edit ${track.name}",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp),
                contentAlignment = Alignment.Center
            ) {
                GeometricGlyphCanvas(
                    track = track,
                    stepsPerBar = stepsPerBar,
                    telemetryFlow = telemetryFlow,
                    modifier = Modifier.size(96.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = track.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${track.loopBars}B • ${if (track.mixer.muted) "MUTE" else if (track.mixer.soloed) "SOLO" else "ON"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    onClick = onLongPressEdit,
                    shape = RoundedCornerShape(8.dp),
                    color = padColor.copy(alpha = 0.35f)
                ) {
                    Text(
                        text = "EDIT",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun GeometricGlyphCanvas(
    track: InstrumentTrack,
    stepsPerBar: Int,
    telemetryFlow: StateFlow<AudioTelemetrySnapshot>,
    modifier: Modifier = Modifier
) {
    val polyColors = LocalPolyColors.current
    val animateLoop = track.isPlaying && !track.mixer.muted && !polyColors.reducedMotion
    val smoothTelemetry = rememberSmoothTelemetry(
        telemetryFlow = telemetryFlow,
        enabled = animateLoop
    )
    val baseColor = track.color.color
    val inkColor = polyColors.charcoal
    val dimAlpha = if (track.isPlaying && !track.mixer.muted) 1f else 0.42f

    // Pre-cache colors & Paths so DrawScope allocates 0 objects per frame at 90Hz
    val baseDim = remember(baseColor, dimAlpha) { baseColor.copy(alpha = dimAlpha) }
    val baseBgSoft = remember(baseColor, dimAlpha) { baseColor.copy(alpha = 0.28f * dimAlpha) }
    val baseCellDim = remember(baseColor) { baseColor.copy(alpha = 0.22f) }
    val baseCellHit = remember(baseColor, dimAlpha) { baseColor.copy(alpha = 0.95f * dimAlpha) }
    val baseSolid = remember(baseColor, dimAlpha) { baseColor.copy(alpha = 0.85f * dimAlpha) }
    val inkArc = remember(inkColor, dimAlpha) { inkColor.copy(alpha = 0.7f * dimAlpha) }
    val inkBorder = remember(inkColor) { inkColor.copy(alpha = 0.25f) }
    val inkWave = remember(inkColor, dimAlpha) { inkColor.copy(alpha = 0.8f * dimAlpha) }

    val primaryPath = remember { Path() }
    val wavePath = remember { Path() }

    // Precompute active 16-step bitmask so DrawScope allocates zero lists
    val drumStepMask = remember(track.drumSteps) {
        var mask = 0
        for (ds in track.drumSteps) {
            if (ds.active) mask = mask or (1 shl (ds.step and 15))
        }
        mask
    }

    Canvas(modifier = modifier) {
        val telemetry = smoothTelemetry.snapshotState.value
        val smoothSamples = smoothTelemetry.smoothSamplesState.value
        val audioLevel = if (track.isPlaying) (telemetry.trackLevels[track.id] ?: 0f) else 0f

        val loopSteps = if (track.shape == InstrumentShape.SQUARE) {
            track.drumStepCount.coerceIn(1, 32)
        } else {
            (track.loopBars.coerceIn(1, 16) * stepsPerBar).coerceAtLeast(1)
        }
        val baseSamplesPerStep = (44100.0 * 60.0) / (telemetry.bpm.coerceIn(40, 240) * 4.0)
        val loopSamples = loopSteps * baseSamplesPerStep
        val loopProgress = if (telemetry.isPlaying && track.isPlaying && loopSamples > 1.0) {
            ((smoothSamples % loopSamples) / loopSamples).toFloat().coerceIn(0f, 1f)
        } else 0f
        val currentStep = telemetry.currentStep + telemetry.currentBar * stepsPerBar

        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = size.minDimension * 0.42f

        when (track.shape) {
            InstrumentShape.CIRCLE -> {
                drawCircle(
                    color = baseBgSoft,
                    radius = r * (0.85f + audioLevel * 0.12f),
                    center = Offset(cx, cy)
                )
                val peaks = track.sampleParams.loopWaveformPeaks
                val peakCount = peaks.size.coerceAtMost(32).coerceAtLeast(16)
                val stepAngle = (2f * PI.toFloat()) / peakCount
                val startAng = -PI.toFloat() / 2f
                val strokeW = 2.dp.toPx()
                val inner = r * 0.72f
                val ampScale = 0.65f + audioLevel * 0.6f
                for (i in 0 until peakCount) {
                    val angle = i * stepAngle + startAng
                    val cosA = cos(angle)
                    val sinA = sin(angle)
                    val amp = peaks[(i * peaks.size) / peakCount] * ampScale
                    val outer = inner + r * 0.28f * amp
                    drawLine(
                        color = baseDim,
                        start = Offset(cx + cosA * inner, cy + sinA * inner),
                        end = Offset(cx + cosA * outer, cy + sinA * outer),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                }
                drawArc(
                    color = inkArc,
                    startAngle = -90f,
                    sweepAngle = loopProgress * 360f,
                    useCenter = false,
                    topLeft = Offset(cx - r * 0.56f, cy - r * 0.56f),
                    size = Size(r * 1.12f, r * 1.12f),
                    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            InstrumentShape.SQUARE -> {
                drawRoundRect(
                    color = baseBgSoft,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2f, r * 2f),
                    cornerRadius = CornerRadius(12.dp.toPx())
                )
                val gridSize = (r * 1.62f)
                val cell = gridSize / 4f
                val startX = cx - gridSize / 2f
                val startY = cy - gridSize / 2f
                val activeStep = currentStep and 15
                val pad = cell * 0.14f
                val cellDrawSize = Size(cell - pad * 2f, cell - pad * 2f)
                val cellCorner = CornerRadius(3.dp.toPx())

                for (row in 0 until 4) {
                    for (col in 0 until 4) {
                        val stepIdx = row * 4 + col
                        val hasHit = (drumStepMask and (1 shl stepIdx)) != 0
                        val isTriggered = telemetry.isPlaying && track.isPlaying && stepIdx == activeStep
                        val cellColor = when {
                            isTriggered && hasHit -> inkColor
                            isTriggered -> baseColor
                            hasHit -> baseCellHit
                            else -> baseCellDim
                        }
                        drawRoundRect(
                            color = cellColor,
                            topLeft = Offset(startX + col * cell + pad, startY + row * cell + pad),
                            size = cellDrawSize,
                            cornerRadius = cellCorner
                        )
                    }
                }
            }

            InstrumentShape.TRIANGLE -> {
                val pulseR = r * (1f + audioLevel * 0.1f)
                primaryPath.reset()
                primaryPath.moveTo(cx, cy - pulseR)
                primaryPath.lineTo(cx + pulseR * 0.92f, cy + pulseR * 0.75f)
                primaryPath.lineTo(cx - pulseR * 0.92f, cy + pulseR * 0.75f)
                primaryPath.close()

                drawPath(primaryPath, color = baseSolid)
                drawPath(primaryPath, color = inkBorder, style = Stroke(width = 1.5.dp.toPx()))

                wavePath.reset()
                val waveWidth = pulseR * 0.95f
                val startX = cx - waveWidth / 2f
                val amp = pulseR * (0.12f + audioLevel * 0.24f)
                val freq = 2f + (track.synthParams.cutoffHz / 4000f) * 3f
                val phaseShift = loopProgress * 4f
                for (i in 0..20) {
                    val t = i / 20f
                    val x = startX + t * waveWidth
                    val y = cy + pulseR * 0.24f + sin((t * freq + phaseShift) * 2f * PI.toFloat()) * amp
                    if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                }
                drawPath(wavePath, color = inkWave, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
            }

            InstrumentShape.DIAMOND -> {
                val pulseR = r * (0.94f + audioLevel * 0.08f)
                rotate(45f, Offset(cx, cy)) {
                    drawRoundRect(
                        color = baseSolid,
                        topLeft = Offset(cx - pulseR * 0.72f, cy - pulseR * 0.72f),
                        size = Size(pulseR * 1.44f, pulseR * 1.44f),
                        cornerRadius = CornerRadius(8.dp.toPx())
                    )
                }
                val bars = 9
                val barW = r / bars
                val strokeW = 2.dp.toPx()
                val baseX = cx - (bars * barW) / 2f + barW * 0.2f
                for (i in 0 until bars) {
                    val distFromCenter = kotlin.math.abs(i - bars / 2) / (bars / 2f)
                    val hFrac = (1f - distFromCenter * 0.55f) * (0.35f + audioLevel * 0.65f)
                    val bh = r * 0.75f * hFrac
                    val bx = baseX + i * barW
                    drawLine(
                        color = inkWave,
                        start = Offset(bx, cy - bh / 2f),
                        end = Offset(bx, cy + bh / 2f),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round
                    )
                }
            }

            InstrumentShape.HEXAGON -> {
                primaryPath.reset()
                for (i in 0 until 6) {
                    val angle = (i * 60f - 30f) * (PI / 180f).toFloat()
                    val px = cx + cos(angle) * r
                    val py = cy + sin(angle) * r
                    if (i == 0) primaryPath.moveTo(px, py) else primaryPath.lineTo(px, py)
                }
                primaryPath.close()
                drawPath(primaryPath, color = baseSolid)
                drawPath(primaryPath, color = inkBorder, style = Stroke(width = 1.5.dp.toPx()))

                val rMix = track.effectParams.reverbMix
                val dMix = track.effectParams.delayMix
                val cMix = track.effectParams.chorusMix
                val drMix = track.effectParams.driveAmount
                val dist = r * 0.48f
                for (idx in 0 until 4) {
                    val v = when (idx) {
                        0 -> rMix
                        1 -> dMix
                        2 -> cMix
                        else -> drMix
                    }
                    val angle = (idx * 90f + loopProgress * 180f) * (PI / 180f).toFloat()
                    drawCircle(
                        color = inkColor.copy(alpha = (0.3f + v * 0.7f).coerceIn(0.25f, 1f)),
                        radius = (3.5f + v * 4.5f).dp.toPx(),
                        center = Offset(cx + cos(angle) * dist, cy + sin(angle) * dist)
                    )
                }
            }
        }
    }
}

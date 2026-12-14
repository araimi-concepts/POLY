package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalPolyColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class TutorialStepSpec(
    val code: String,
    val title: String,
    val subtitle: String,
    val highlights: List<Pair<String, String>>
)

@Composable
fun StudioTutorialOverlay(
    onDismiss: (startDemoPlayback: Boolean) -> Unit
) {
    val polyColors = LocalPolyColors.current
    var page by remember { mutableIntStateOf(0) }

    val steps = remember {
        listOf(
            TutorialStepSpec(
                code = "01 / 04",
                title = "GEOMETRY IS SOUND",
                subtitle = "Every pastel shape on your grid is a live, synchronized instrument.",
                highlights = listOf(
                    "CIRCLE • AUDIO LOOP" to "Mic captures & synced audio rings",
                    "SQUARE • DRUM MACHINE" to "16 or 32-step percussive grooves",
                    "TRIANGLE • SYNTH" to "Oscillators, filters & LFO motion",
                    "DIAMOND • MELODIC" to "Rhodes, bass, plucks & sample chops",
                    "HEXAGON • FX RACK" to "Master reverb, delay, chorus & drive"
                )
            ),
            TutorialStepSpec(
                code = "02 / 04",
                title = "TAP TO PERFORM IN SYNC",
                subtitle = "Play cleanly without stopping the beat — POLY. keeps everything locked to one master clock.",
                highlights = listOf(
                    "TAP ANY PAD" to "Arms or toggles that loop right on the next bar boundary",
                    "LONG-PRESS OR EDIT" to "Opens deep synth, drum, chop, mic & FX controls",
                    "SCENES BAR" to "Switch full song sections in a single tap",
                    "LIVE PLAY DECK" to "Tap keys or drum pads at the bottom (arm Overdub to record live)"
                )
            ),
            TutorialStepSpec(
                code = "03 / 04",
                title = "SEVEN WORKSPACES + BRAIN",
                subtitle = "Move seamlessly from jamming live loops to mixing and exporting finished tracks.",
                highlights = listOf(
                    "ORBIT" to "Conduct orbiting instruments — tap the center sun to play, planets to mix",
                    "SEQUENCE & ARRANGE" to "Program piano rolls, step drums, clips & song markers",
                    "MIX & LIBRARY" to "Shape 3-band EQ, reverb sends, import WAVs or load genre presets",
                    "BRAIN & PROJECTS" to "Ask POLY BRAIN for chords/beats or export WAV stems & MIDI"
                )
            ),
            TutorialStepSpec(
                code = "04 / 04",
                title = "AFTER HOURS IN TOKYO",
                subtitle = "We loaded a warm 88 BPM Tokyo fusion groove so you can hear POLY. in action right away.",
                highlights = listOf(
                    "PRESS PLAY" to "Hear Rhodes, finger bass, crisp kit, and tape space come alive",
                    "MAKE IT YOURS" to "Mute instruments, swap scenes, or open ORBIT mode",
                    "REPLAY ANYTIME" to "Tap the ? icon in the top bar whenever you want a refresher"
                )
            )
        )
    }

    BackHandler {
        if (page > 0) page-- else onDismiss(false)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(polyColors.charcoal.copy(alpha = 0.62f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { /* consume backdrop taps cleanly */ }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp)
            .testTag("studio_tutorial_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header row with dot-matrix index + Skip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = polyColors.peach.copy(alpha = 0.45f)
                    ) {
                        Text(
                            text = "WELCOME TO POLY. • ${steps[page].code}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    IconButton(
                        onClick = { onDismiss(false) },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("tutorial_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Skip tutorial")
                    }
                }

                // Visual Geometric Illustration Banner
                TutorialGraphicBanner(page = page)

                // Step Copy
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        val d = if (polyColors.reducedMotion) 0 else 180
                        fadeIn(tween(d)) togetherWith fadeOut(tween(d))
                    },
                    label = "tutorial_step_content"
                ) { activePage ->
                    val current = steps[activePage]
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = current.title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = current.subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val badgeColors = listOf(
                                polyColors.peach,
                                polyColors.butter,
                                polyColors.lavender,
                                polyColors.matcha,
                                polyColors.iceBlue
                            )
                            current.highlights.forEachIndexed { idx, (label, desc) ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(badgeColors[idx % badgeColors.size])
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = desc,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Dot Progress Indicators
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    steps.indices.forEach { idx ->
                        val active = idx == page
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .height(8.dp)
                                .width(if (active) 24.dp else 8.dp)
                                .clip(CircleShape)
                                .background(if (active) polyColors.matcha else MaterialTheme.colorScheme.outlineVariant)
                                .clickable { page = idx }
                        )
                    }
                }

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (page > 0) {
                        OutlinedButton(onClick = { page-- }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Back")
                        }
                    } else {
                        TextButton(onClick = { onDismiss(false) }) {
                            Text("Skip Tour")
                        }
                    }

                    if (page < steps.lastIndex) {
                        Button(
                            onClick = { page++ },
                            modifier = Modifier.testTag("tutorial_next_button")
                        ) {
                            Text("Next")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onDismiss(false) }) {
                                Text("Explore")
                            }
                            Button(
                                onClick = { onDismiss(true) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = polyColors.matcha,
                                    contentColor = polyColors.charcoal
                                ),
                                modifier = Modifier.testTag("tutorial_start_demo_button")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Play Demo")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TutorialGraphicBanner(page: Int) {
    val polyColors = LocalPolyColors.current
    val path = remember { Path() }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .height(82.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            when (page) {
                0 -> {
                    val cols = listOf(polyColors.peach, polyColors.butter, polyColors.lavender, polyColors.iceBlue, polyColors.softPink)
                    val spacing = size.width / 6f
                    val r = 18.dp.toPx()
                    // 0 Circle
                    drawCircle(cols[0], radius = r, center = Offset(spacing * 1f, cy))
                    // 1 Square
                    drawRoundRect(cols[1], topLeft = Offset(spacing * 2f - r, cy - r), size = Size(r * 2f, r * 2f), cornerRadius = CornerRadius(5.dp.toPx()))
                    // 2 Triangle
                    val cx3 = spacing * 3f
                    path.reset()
                    path.moveTo(cx3, cy - r)
                    path.lineTo(cx3 + r, cy + r * 0.85f)
                    path.lineTo(cx3 - r, cy + r * 0.85f)
                    path.close()
                    drawPath(path, cols[2])
                    // 3 Diamond
                    val cx4 = spacing * 4f
                    rotate(45f, Offset(cx4, cy)) {
                        drawRoundRect(cols[3], topLeft = Offset(cx4 - r * 0.72f, cy - r * 0.72f), size = Size(r * 1.44f, r * 1.44f), cornerRadius = CornerRadius(4.dp.toPx()))
                    }
                    // 4 Hexagon
                    val cx5 = spacing * 5f
                    path.reset()
                    for (i in 0 until 6) {
                        val a = (i * 60f - 30f) * (PI / 180f).toFloat()
                        val hx = cx5 + cos(a) * r
                        val hy = cy + sin(a) * r
                        if (i == 0) path.moveTo(hx, hy) else path.lineTo(hx, hy)
                    }
                    path.close()
                    drawPath(path, cols[4])
                }
                1 -> {
                    val bars = 12
                    val stepW = size.width / (bars + 2)
                    for (i in 0 until bars) {
                        val x = stepW * (i + 1.5f)
                        val h = (14f + (i % 4) * 10f).dp.toPx()
                        val col = if (i % 4 == 0) polyColors.matcha else polyColors.peach.copy(alpha = 0.75f)
                        drawLine(col, Offset(x, cy - h / 2f), Offset(x, cy + h / 2f), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
                    }
                }
                2 -> {
                    val cx = size.width / 2f
                    drawCircle(polyColors.matcha, radius = 14.dp.toPx(), center = Offset(cx, cy))
                    listOf(28.dp.toPx(), 46.dp.toPx()).forEachIndexed { idx, rx ->
                        drawCircle(polyColors.dotGrid, radius = rx, center = Offset(cx, cy), style = Stroke(1.5.dp.toPx()))
                        val a = (idx * 2.1f)
                        drawCircle(
                            color = if (idx == 0) polyColors.lavender else polyColors.iceBlue,
                            radius = 7.dp.toPx(),
                            center = Offset(cx + cos(a) * rx, cy + sin(a) * rx)
                        )
                    }
                }
                else -> {
                    val cols = listOf(polyColors.matcha, polyColors.peach, polyColors.butter, polyColors.lavender)
                    val cx = size.width / 2f
                    for (i in 0 until 4) {
                        val offsetX = (i - 1.5f) * 38.dp.toPx()
                        drawCircle(cols[i], radius = 13.dp.toPx(), center = Offset(cx + offsetX, cy))
                    }
                }
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalPolyColors
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun StartupSplashOverlay(
    reducedMotion: Boolean,
    onFinished: () -> Unit
) {
    var visible by remember { mutableStateOf(true) }
    val progress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val polyColors = LocalPolyColors.current

    LaunchedEffect(Unit) {
        if (!reducedMotion) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
            delay(450)
        } else {
            delay(250)
        }
        visible = false
        delay(280)
        onFinished()
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(tween(280))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { visible = false; onFinished() },
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Canvas(modifier = Modifier.size(180.dp)) {
                    val p = progress.value
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val radius = size.minDimension * 0.34f * p

                    // Orbital rings
                    drawCircle(
                        color = polyColors.dotGrid,
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(
                        color = polyColors.dotGrid.copy(alpha = 0.45f),
                        radius = radius * 0.65f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5.dp.toPx())
                    )

                    val angleOffset = (1f - p) * 180f
                    val items = listOf(
                        Triple(0f, polyColors.peach, 0),
                        Triple(90f, polyColors.butter, 1),
                        Triple(180f, polyColors.lavender, 2),
                        Triple(270f, polyColors.matcha, 3)
                    )

                    items.forEach { (baseAngle, col, shapeIdx) ->
                        val rad = Math.toRadians((baseAngle + angleOffset - 90f).toDouble())
                        val x = cx + (radius * cos(rad)).toFloat()
                        val y = cy + (radius * sin(rad)).toFloat()
                        val s = 22.dp.toPx() * (0.4f + 0.6f * p)
                        when (shapeIdx) {
                            0 -> drawCircle(color = col, radius = s * 0.55f, center = Offset(x, y))
                            1 -> rotate(45f, Offset(x, y)) {
                                drawRoundRect(
                                    color = col,
                                    topLeft = Offset(x - s * 0.45f, y - s * 0.45f),
                                    size = Size(s * 0.9f, s * 0.9f),
                                    cornerRadius = CornerRadius(4.dp.toPx())
                                )
                            }
                            2 -> {
                                val path = Path().apply {
                                    moveTo(x, y - s * 0.6f)
                                    lineTo(x + s * 0.55f, y + s * 0.45f)
                                    lineTo(x - s * 0.55f, y + s * 0.45f)
                                    close()
                                }
                                drawPath(path, color = col)
                            }
                            else -> drawRoundRect(
                                color = col,
                                topLeft = Offset(x - s * 0.5f, y - s * 0.5f),
                                size = Size(s, s),
                                cornerRadius = CornerRadius(5.dp.toPx())
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "POLY.",
                    style = MaterialTheme.typography.displayLarge.copy(letterSpacing = 4.sp),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "MUSIC IN MOTION",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

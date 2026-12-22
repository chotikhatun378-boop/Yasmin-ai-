package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanSoft
import com.example.ui.theme.NeuralBlue
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusReady
import com.example.viewmodel.AssistantStatus
import kotlin.math.cos
import kotlin.math.sin

/**
 * Multi-layered holographic JARVIS Arc Core with smooth counter-rotating rings
 * reacting to live voice RMS amplitude and assistant state.
 */
@Composable
fun JarvisCore(
    status: AssistantStatus,
    rmsLevel: Float,
    modifier: Modifier = Modifier,
    size: Dp = 232.dp,
    onClick: () -> Unit = {}
) {
    val infinite = rememberInfiniteTransition(label = "jarvis_core_orbit")
    val slowRotation by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (status == AssistantStatus.THINKING || status == AssistantStatus.VISION) 4200 else 14000, easing = LinearEasing)
        ),
        label = "slow_rot"
    )
    val reverseRotation by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (status == AssistantStatus.THINKING || status == AssistantStatus.VISION) 3200 else 9500, easing = LinearEasing)
        ),
        label = "rev_rot"
    )
    val breath by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (status == AssistantStatus.LISTENING) 750 else 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath"
    )
    val smoothRms by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 300f),
        label = "rms_smooth"
    )

    val coreColor: Color = when (status) {
        AssistantStatus.READY -> ArcCyan
        AssistantStatus.LISTENING -> ArcCyanSoft
        AssistantStatus.THINKING -> NeuralBlue
        AssistantStatus.SPEAKING -> StatusReady
        AssistantStatus.VISION -> StatusAmber
        AssistantStatus.ERROR -> StatusCrimson
    }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "YESMIN AI core, status ${status.label}. Tap to toggle voice listening." }
            .testTag("jarvis_core_button")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = size / 2, color = coreColor),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val center = Offset(w / 2f, h / 2f)
            val maxR = minOf(w, h) / 2f

            // Ambient radial halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        coreColor.copy(alpha = 0.28f + smoothRms * 0.18f),
                        coreColor.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * (0.98f + smoothRms * 0.08f)
                ),
                radius = maxR,
                center = center
            )

            // Outer dashed telemetry ticks
            rotate(degrees = slowRotation * 0.35f, pivot = center) {
                val tickRadius = maxR * 0.90f
                val tickCount = 36
                for (i in 0 until tickCount) {
                    val angleRad = Math.toRadians((i * 360.0 / tickCount))
                    val major = i % 3 == 0
                    val inner = tickRadius - if (major) maxR * 0.06f else maxR * 0.03f
                    drawLine(
                        color = coreColor.copy(alpha = if (major) 0.72f else 0.28f),
                        start = Offset(
                            center.x + cos(angleRad).toFloat() * inner,
                            center.y + sin(angleRad).toFloat() * inner
                        ),
                        end = Offset(
                            center.x + cos(angleRad).toFloat() * tickRadius,
                            center.y + sin(angleRad).toFloat() * tickRadius
                        ),
                        strokeWidth = if (major) 3f else 1.5f,
                        cap = StrokeCap.Round
                    )
                }
            }

            // Counter-rotating segmented arc ring 1
            rotate(degrees = reverseRotation, pivot = center) {
                val r = maxR * 0.78f
                val arcSize = Size(r * 2, r * 2)
                val topLeft = Offset(center.x - r, center.y - r)
                listOf(0f to 85f, 120f to 75f, 235f to 95f).forEach { (start, sweep) ->
                    drawArc(
                        color = coreColor.copy(alpha = 0.78f),
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )
                }
            }

            // Rotating glowing arc ring 2
            rotate(degrees = slowRotation, pivot = center) {
                val r = maxR * 0.65f
                val arcSize = Size(r * 2, r * 2)
                val topLeft = Offset(center.x - r, center.y - r)
                drawArc(
                    color = coreColor.copy(alpha = 0.35f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = 2f)
                )
                listOf(20f to 62f, 200f to 62f).forEach { (start, sweep) ->
                    drawArc(
                        color = ArcCyanSoft.copy(alpha = 0.92f),
                        startAngle = start,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 7f, cap = StrokeCap.Round)
                    )
                }
            }

            // Inner reactive pulse sphere
            val innerPulse = maxR * (0.43f * breath + smoothRms * 0.08f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.92f),
                        coreColor.copy(alpha = 0.75f),
                        coreColor.copy(alpha = 0.18f)
                    ),
                    center = center,
                    radius = innerPulse
                ),
                radius = innerPulse,
                center = center
            )

            // Crisp luminous inner ring
            drawCircle(
                color = ArcCyanSoft.copy(alpha = 0.9f),
                radius = maxR * 0.32f,
                center = center,
                style = Stroke(width = 3f)
            )

            // Subtle core center diamond
            val d = maxR * 0.12f
            drawLine(coreColor, Offset(center.x, center.y - d), Offset(center.x + d, center.y), strokeWidth = 3f)
            drawLine(coreColor, Offset(center.x + d, center.y), Offset(center.x, center.y + d), strokeWidth = 3f)
            drawLine(coreColor, Offset(center.x, center.y + d), Offset(center.x - d, center.y), strokeWidth = 3f)
            drawLine(coreColor, Offset(center.x - d, center.y), Offset(center.x, center.y - d), strokeWidth = 3f)
        }
    }
}

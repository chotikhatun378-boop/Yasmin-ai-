package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanSoft
import com.example.ui.theme.HudBorderBright
import com.example.ui.theme.StatusReady
import kotlin.math.sin

/**
 * Animated voice waveform visualizer driven by SpeechRecognizer RMS dB or TTS pulse.
 */
@Composable
fun VoiceWaveform(
    isActive: Boolean,
    isSpeaking: Boolean,
    rmsLevel: Float,
    modifier: Modifier = Modifier,
    barCount: Int = 26
) {
    val infinite = rememberInfiniteTransition(label = "waveform_anim")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isActive || isSpeaking) 900 else 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    val activeColor: Color = when {
        isSpeaking -> StatusReady
        isActive -> ArcCyanSoft
        else -> HudBorderBright
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
    ) {
        val totalWidth = size.width
        val centerY = size.height / 2f
        val slotWidth = totalWidth / barCount
        val barWidth = (slotWidth * 0.52f).coerceAtLeast(3f)

        for (i in 0 until barCount) {
            val normalizedPos = i.toFloat() / (barCount - 1).coerceAtLeast(1)
            val centerEnvelope = sin(normalizedPos * Math.PI).toFloat().coerceIn(0.18f, 1f)
            val wave = ((sin(phase * 2.2f + i * 0.58f) + 1f) / 2f)
            val amplitude = when {
                isActive -> (0.2f + rmsLevel * 0.8f) * (0.45f + 0.55f * wave) * centerEnvelope
                isSpeaking -> (0.28f + 0.65f * wave) * centerEnvelope
                else -> (0.12f + 0.14f * wave) * centerEnvelope
            }.coerceIn(0.08f, 1f)

            val barHeight = size.height * amplitude
            val x = i * slotWidth + (slotWidth - barWidth) / 2f
            val y = centerY - barHeight / 2f

            drawRoundRect(
                color = if (isActive || isSpeaking) {
                    activeColor.copy(alpha = 0.45f + 0.55f * amplitude)
                } else {
                    ArcCyan.copy(alpha = 0.25f)
                },
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

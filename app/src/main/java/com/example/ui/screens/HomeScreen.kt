package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ScreenSearchDesktop
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.prefs.AssistantLanguage
import com.example.ui.components.JarvisCore
import com.example.ui.components.VoiceWaveform
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanDim
import com.example.ui.theme.ArcCyanSoft
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudBorderBright
import com.example.ui.theme.HudCard
import com.example.ui.theme.HudCardElevated
import com.example.ui.theme.NeuralBlue
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusReady
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import com.example.viewmodel.AssistantStatus

private val QUICK_COMMANDS = listOf(
    "Hey Yesmin, meri baat suno.",
    "Yesmin, screen par kya likha hai?",
    "Yesmin, Chrome kholo.",
    "Yesmin, mujhe Hindi mein samjhao.",
    "Yesmin, ab listening band karo."
)

@Composable
fun HomeScreen(
    status: AssistantStatus,
    language: AssistantLanguage,
    isListening: Boolean,
    isSpeaking: Boolean,
    rmsLevel: Float,
    partialTranscript: String,
    lastResponsePreview: String,
    isScreenSharing: Boolean,
    isAccessibilityReady: Boolean,
    conversationCount: Int,
    onMicToggle: () -> Unit,
    onStopSpeaking: () -> Unit,
    onReplayPreview: () -> Unit,
    onQuickCommand: (String) -> Unit,
    onOpenChat: () -> Unit,
    onOpenVision: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidObsidian)
    ) {
        // Subtle holographic HUD background art
        Image(
            painter = painterResource(id = R.drawable.img_jarvis_backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.28f)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            VoidObsidian.copy(alpha = 0.72f),
                            VoidObsidian.copy(alpha = 0.50f),
                            VoidObsidian.copy(alpha = 0.94f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Subtitle badge
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(HudCard.copy(alpha = 0.85f))
                    .border(1.dp, HudBorder, RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = ArcCyan,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "MODE: ${language.label.uppercase()} • WAKE: \"HEY YESMIN\"",
                    style = MaterialTheme.typography.labelSmall,
                    color = ArcCyanSoft
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Central Animated JARVIS Arc Core
            JarvisCore(
                status = status,
                rmsLevel = rmsLevel,
                size = 228.dp,
                onClick = onMicToggle
            )

            // Live Waveform Visualizer
            VoiceWaveform(
                isActive = isListening,
                isSpeaking = isSpeaking,
                rmsLevel = rmsLevel,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .padding(top = 4.dp)
            )

            // Partial transcript / live cue
            Text(
                text = when {
                    partialTranscript.isNotBlank() -> "\"$partialTranscript\""
                    isListening -> "Sun rahi hoon... Speak now"
                    isSpeaking -> "Speaking reply..."
                    else -> "Tap the core or mic to talk to YESMIN AI"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (isListening || partialTranscript.isNotBlank()) ArcCyanSoft else TextSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )

            // Primary Radiant Microphone Control Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                QuickCircleButton(
                    icon = Icons.Rounded.ScreenSearchDesktop,
                    contentDescription = "Open Screen Vision",
                    tint = if (isScreenSharing) StatusAmber else ArcCyanSoft,
                    onClick = onOpenVision,
                    tag = "home_vision_circle"
                )

                // Large Microphone Button
                Surface(
                    onClick = onMicToggle,
                    shape = CircleShape,
                    color = if (isListening) StatusCrimson else ArcCyan,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .size(74.dp)
                        .testTag("home_mic_button")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .border(
                                width = 2.dp,
                                color = if (isListening) Color.White.copy(alpha = 0.7f) else ArcCyanSoft,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            contentDescription = if (isListening) "Stop listening" else "Start voice listening",
                            tint = if (isListening) Color.White else VoidObsidian,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                QuickCircleButton(
                    icon = Icons.Rounded.PhoneAndroid,
                    contentDescription = "Open Phone Control & Tools",
                    tint = if (isAccessibilityReady) StatusReady else ArcCyanSoft,
                    onClick = onOpenTools,
                    tag = "home_tools_circle"
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Latest Assistant Response Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(HudCard.copy(alpha = 0.92f))
                    .border(1.dp, HudBorderBright.copy(alpha = 0.75f), RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenChat)
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ArcCyan)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "YESMIN RESPONSE",
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcCyan
                        )
                    }
                    IconButton(
                        onClick = if (isSpeaking) onStopSpeaking else onReplayPreview,
                        modifier = Modifier.testTag("home_speak_toggle")
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = if (isSpeaking) "Stop speech" else "Read response aloud",
                            tint = if (isSpeaking) StatusAmber else ArcCyanSoft,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = lastResponsePreview,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Tap to continue full chat • $conversationCount saved session(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Primary Feature Deck (2x2 Grid)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FeatureDeckTile(
                    title = "AI Chat",
                    subtitle = "Streaming Gemini",
                    icon = Icons.AutoMirrored.Rounded.Chat,
                    accent = ArcCyan,
                    onClick = onOpenChat,
                    modifier = Modifier.weight(1f).testTag("tile_chat")
                )
                FeatureDeckTile(
                    title = "Screen Vision",
                    subtitle = if (isScreenSharing) "Sharing Active" else "Capture & Explain",
                    icon = Icons.Rounded.ScreenSearchDesktop,
                    accent = if (isScreenSharing) StatusAmber else NeuralBlue,
                    onClick = onOpenVision,
                    modifier = Modifier.weight(1f).testTag("tile_vision")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FeatureDeckTile(
                    title = "Phone Control",
                    subtitle = if (isAccessibilityReady) "Service Enabled" else "Apps, Notes & Tools",
                    icon = Icons.Rounded.PhoneAndroid,
                    accent = if (isAccessibilityReady) StatusReady else ArcCyanDim,
                    onClick = onOpenTools,
                    modifier = Modifier.weight(1f).testTag("tile_tools")
                )
                FeatureDeckTile(
                    title = "Settings",
                    subtitle = "Voice & Permissions",
                    icon = Icons.Rounded.Settings,
                    accent = ArcCyanSoft,
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f).testTag("tile_settings")
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Quick Command Chips
            Text(
                text = "QUICK COMMANDS",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QUICK_COMMANDS.forEach { cmd ->
                    Surface(
                        onClick = { onQuickCommand(cmd) },
                        shape = RoundedCornerShape(14.dp),
                        color = HudCardElevated,
                        border = androidx.compose.foundation.BorderStroke(1.dp, HudBorder)
                    ) {
                        Text(
                            text = cmd,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun QuickCircleButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = HudCard,
        border = androidx.compose.foundation.BorderStroke(1.dp, HudBorderBright),
        modifier = Modifier
            .size(52.dp)
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun FeatureDeckTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = HudCard.copy(alpha = 0.92f),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

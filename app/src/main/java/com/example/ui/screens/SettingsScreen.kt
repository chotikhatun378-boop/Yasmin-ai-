package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.assistant.PermissionSnapshot
import com.example.assistant.VoiceOption
import com.example.data.prefs.AssistantLanguage
import com.example.data.prefs.UserPreferences
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanSoft
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudCard
import com.example.ui.theme.HudCardElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusReady
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    permissions: PermissionSnapshot,
    activeVoiceLabel: String,
    availableVoices: List<VoiceOption>,
    onLanguageChange: (AssistantLanguage) -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onContinuousModeChange: (Boolean) -> Unit,
    onWakePhraseModeChange: (Boolean) -> Unit,
    onSelectVoice: (String) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onSpeechPitchChange: (Float) -> Unit,
    onTestVoice: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidObsidian)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .widthIn(max = 600.dp)
    ) {
        // Security & Privacy Banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ArcCyan.copy(alpha = 0.1f))
                .border(1.dp, ArcCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(Icons.Rounded.Security, contentDescription = null, tint = ArcCyan, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text("Firebase AI Logic + Privacy Shield", style = MaterialTheme.typography.titleMedium, color = ArcCyanSoft)
                Text(
                    "Gemini runs securely via Firebase AI Logic with App Check protection — no private API key stored in the APK. Mic and screen sharing are always visible and user-controlled.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        SectionHeader("PERMISSIONS DASHBOARD")

        PermissionRow(
            icon = Icons.Rounded.Mic,
            title = "Microphone",
            rationale = "Needed for Hindi, English & Hinglish voice commands via SpeechRecognizer.",
            granted = permissions.microphoneGranted,
            actionLabel = if (permissions.microphoneGranted) "Granted" else "Allow Mic",
            onAction = onRequestMicPermission
        )
        PermissionRow(
            icon = Icons.Rounded.Notifications,
            title = "Notifications",
            rationale = "Shows visible Mic/Screen Sharing foreground indicators and reminder alerts.",
            granted = permissions.notificationsGranted,
            actionLabel = if (permissions.notificationsGranted) "Granted" else "Allow",
            onAction = onRequestNotificationPermission
        )
        PermissionRow(
            icon = Icons.Rounded.AccessibilityNew,
            title = "Accessibility Phone Control",
            rationale = "Optional. Allows safe UI inspection, scrolling, back navigation, and confirmed typing.",
            granted = permissions.accessibilityEnabled,
            actionLabel = if (permissions.accessibilityEnabled) "Manage" else "Enable",
            onAction = onOpenAccessibilitySettings
        )
        PermissionRow(
            icon = Icons.Rounded.BatteryAlert,
            title = "Battery Optimization",
            rationale = "Prevents Android from interrupting active foreground voice sessions.",
            granted = permissions.batteryUnrestricted,
            actionLabel = if (permissions.batteryUnrestricted) "Unrestricted" else "Review",
            onAction = onOpenBatterySettings
        )

        Spacer(modifier = Modifier.height(18.dp))
        SectionHeader("LANGUAGE & VOICE ENGINE")

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(HudCard)
                .border(1.dp, HudBorder, RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Text("Conversation Language", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistantLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = preferences.language == lang,
                        onClick = { onLanguageChange(lang) },
                        label = { Text(lang.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ArcCyan.copy(alpha = 0.22f),
                            selectedLabelColor = ArcCyanSoft,
                            containerColor = HudCardElevated,
                            labelColor = TextSecondary
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            ToggleRow(
                title = "Auto-Speak Replies",
                subtitle = "Read Gemini responses aloud with female TTS voice",
                checked = preferences.autoSpeakReplies,
                onCheckedChange = onAutoSpeakChange
            )
            ToggleRow(
                title = "Continuous Conversation",
                subtitle = "Shows persistent Mic notification and listens again after reply",
                checked = preferences.continuousMode,
                onCheckedChange = onContinuousModeChange
            )
            ToggleRow(
                title = "Wake-Phrase Mode (\"Hey Yesmin\")",
                subtitle = "Foreground-only user-activated listening. Never records secretly in background.",
                checked = preferences.wakePhraseMode,
                onCheckedChange = onWakePhraseModeChange
            )

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Speech Rate: ${String.format(java.util.Locale.US, "%.2f", preferences.speechRate)}x",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Slider(
                value = preferences.speechRate,
                onValueChange = onSpeechRateChange,
                valueRange = 0.7f..1.5f,
                colors = SliderDefaults.colors(thumbColor = ArcCyan, activeTrackColor = ArcCyan)
            )
            Text(
                text = "Voice Pitch: ${String.format(java.util.Locale.US, "%.2f", preferences.speechPitch)}",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Slider(
                value = preferences.speechPitch,
                onValueChange = onSpeechPitchChange,
                valueRange = 0.8f..1.4f,
                colors = SliderDefaults.colors(thumbColor = ArcCyan, activeTrackColor = ArcCyan)
            )

            Text(
                text = "Active Voice: $activeVoiceLabel",
                style = MaterialTheme.typography.labelSmall,
                color = ArcCyanSoft
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onTestVoice,
                colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = VoidObsidian),
                modifier = Modifier.fillMaxWidth().testTag("test_voice_button")
            ) {
                Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Test YESMIN Voice")
            }

            if (availableVoices.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text("Installed Device Voices (Female Prioritized)", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                Spacer(modifier = Modifier.height(6.dp))
                availableVoices.take(8).forEach { voice ->
                    val selected = preferences.preferredVoiceName == voice.name
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) ArcCyan.copy(alpha = 0.16f) else HudCardElevated)
                            .border(1.dp, if (selected) ArcCyan else HudBorder, RoundedCornerShape(10.dp))
                            .clickable { onSelectVoice(voice.name) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = voice.displayLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (selected) ArcCyanSoft else TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        if (selected) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = ArcCyan, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        SectionHeader("DATA CONTROL")
        OutlinedButton(
            onClick = onClearHistory,
            border = androidx.compose.foundation.BorderStroke(1.dp, StatusCrimson.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth().testTag("clear_history_button")
        ) {
            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = StatusCrimson, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Clear Local Conversation History", color = StatusCrimson)
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = ArcCyan,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    rationale: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(HudCard)
            .border(1.dp, if (granted) StatusReady.copy(alpha = 0.35f) else HudBorder, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = if (granted) StatusReady else StatusAmber,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = ArcCyanSoft, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            Text(rationale, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Spacer(modifier = Modifier.width(8.dp))
        OutlinedButton(onClick = onAction) {
            Text(actionLabel, color = if (granted) StatusReady else ArcCyanSoft, maxLines = 1)
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        Spacer(modifier = Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidObsidian,
                checkedTrackColor = ArcCyan,
                uncheckedTrackColor = HudCardElevated
            )
        )
    }
}

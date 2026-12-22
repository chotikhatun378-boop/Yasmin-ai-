package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudCard
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusReady
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AssistantStatus

/**
 * Compact persistent HUD header showing YESMIN AI identity, live AI status pill,
 * transparent active microphone / screen-sharing indicators, and emergency Stop All control.
 */
@Composable
fun HudTopBar(
    title: String,
    status: AssistantStatus,
    isMicActive: Boolean,
    isScreenSharing: Boolean,
    onStopAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val statusColor = when (status) {
        AssistantStatus.READY -> StatusReady
        AssistantStatus.LISTENING -> ArcCyan
        AssistantStatus.THINKING -> MaterialTheme.colorScheme.secondary
        AssistantStatus.SPEAKING -> StatusReady
        AssistantStatus.VISION -> StatusAmber
        AssistantStatus.ERROR -> StatusCrimson
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    maxLines = 1
                )
                if (isMicActive) {
                    Spacer(modifier = Modifier.width(8.dp))
                    IndicatorChip(icon = Icons.Rounded.Mic, label = "MIC", tint = ArcCyan)
                }
                if (isScreenSharing) {
                    Spacer(modifier = Modifier.width(6.dp))
                    IndicatorChip(icon = Icons.Rounded.ScreenShare, label = "LIVE", tint = StatusAmber)
                }
            }
        }

        if (isMicActive || isScreenSharing || status == AssistantStatus.SPEAKING || status == AssistantStatus.THINKING) {
            IconButton(
                onClick = onStopAll,
                modifier = Modifier
                    .testTag("stop_all_button")
                    .clip(CircleShape)
                    .background(StatusCrimson.copy(alpha = 0.16f))
                    .border(1.dp, StatusCrimson.copy(alpha = 0.6f), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.StopCircle,
                    contentDescription = "Stop all YESMIN AI activities",
                    tint = StatusCrimson,
                    modifier = Modifier.size(22.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(HudCard)
                    .border(1.dp, HudBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "GEMINI",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun IndicatorChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 5.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(11.dp)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}

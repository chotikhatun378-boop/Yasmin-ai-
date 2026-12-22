package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.ScreenShare
import androidx.compose.material.icons.rounded.StopScreenShare
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.assistant.ScreenAnalysisMode
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanSoft
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudCard
import com.example.ui.theme.HudCardElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import com.example.viewmodel.VisionUiState

@Composable
fun VisionScreen(
    isScreenSharing: Boolean,
    statusMessage: String,
    capturedBitmap: Bitmap?,
    visionState: VisionUiState,
    createCaptureIntent: () -> Intent,
    onStartScreenSharing: (Int, Intent) -> Unit,
    onStopScreenSharing: () -> Unit,
    onAnalyzeScreen: (ScreenAnalysisMode, String?) -> Unit,
    onPickScreenshot: (Uri) -> Unit,
    onSpeakResult: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedMode by remember { mutableStateOf(ScreenAnalysisMode.EXPLAIN) }
    var customQuestion by remember { mutableStateOf("") }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            onStartScreenSharing(result.resultCode, result.data!!)
        }
    }

    val screenshotPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickScreenshot(uri)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidObsidian)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .widthIn(max = 600.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Preview Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(20.dp))
                .background(HudCard)
                .border(
                    width = 1.dp,
                    color = if (isScreenSharing) StatusAmber else HudBorder,
                    shape = RoundedCornerShape(20.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (capturedBitmap != null) {
                Image(
                    bitmap = capturedBitmap.asImageBitmap(),
                    contentDescription = "Captured screen frame",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_screen_vision_hud),
                    contentDescription = "Screen Vision scanner ready",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(VoidObsidian.copy(alpha = 0.8f))
                    .border(
                        1.dp,
                        if (isScreenSharing) StatusAmber else ArcCyan,
                        RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (isScreenSharing) "LIVE SHARING ACTIVE" else statusMessage.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isScreenSharing) StatusAmber else ArcCyanSoft
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Start / Stop Screen Sharing & Photo Picker
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isScreenSharing) {
                Button(
                    onClick = onStopScreenSharing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusCrimson,
                        contentColor = TextPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("stop_screen_sharing_button")
                ) {
                    Icon(Icons.Rounded.StopScreenShare, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Stop Sharing")
                }
            } else {
                Button(
                    onClick = { mediaProjectionLauncher.launch(createCaptureIntent()) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArcCyan,
                        contentColor = VoidObsidian
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("start_screen_sharing_button")
                ) {
                    Icon(Icons.Rounded.ScreenShare, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Start Screen Sharing")
                }
            }

            OutlinedButton(
                onClick = {
                    screenshotPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier
                    .height(50.dp)
                    .testTag("pick_screenshot_button")
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Pick screenshot", tint = ArcCyanSoft, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Screenshot", color = ArcCyanSoft)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Analysis Mode Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ScreenAnalysisMode.entries.forEach { mode ->
                val icon = when (mode) {
                    ScreenAnalysisMode.EXPLAIN -> Icons.Rounded.Visibility
                    ScreenAnalysisMode.READ_TEXT -> Icons.Rounded.TextFields
                    ScreenAnalysisMode.DETECT_ERROR -> Icons.Rounded.BugReport
                    ScreenAnalysisMode.UI_ELEMENTS -> Icons.Rounded.TouchApp
                }
                val selected = selectedMode == mode
                Surface(
                    onClick = { selectedMode = mode },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) ArcCyan.copy(alpha = 0.2f) else HudCard,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (selected) ArcCyan else HudBorder
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (selected) ArcCyanSoft else TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) ArcCyanSoft else TextSecondary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = customQuestion,
            onValueChange = { customQuestion = it },
            placeholder = { Text("Optional question (e.g., \"Ye error kaise fix karoon?\")", color = TextMuted) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = ArcCyan,
                unfocusedBorderColor = HudBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = { onAnalyzeScreen(selectedMode, customQuestion.ifBlank { null }) },
            colors = ButtonDefaults.buttonColors(
                containerColor = HudCardElevated,
                contentColor = ArcCyanSoft
            ),
            border = androidx.compose.foundation.BorderStroke(1.dp, ArcCyan),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("capture_analyze_button")
        ) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Capture & Analyze with Gemini")
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Vision Result Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(HudCard)
                .border(1.dp, HudBorder, RoundedCornerShape(18.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VISUAL ANALYSIS OUTPUT",
                    style = MaterialTheme.typography.labelSmall,
                    color = ArcCyan
                )
                val speakable = when (visionState) {
                    is VisionUiState.Success -> visionState.text
                    is VisionUiState.Streaming -> visionState.text
                    else -> ""
                }
                if (speakable.isNotBlank()) {
                    IconButton(onClick = { onSpeakResult(speakable) }) {
                        Icon(Icons.Rounded.VolumeUp, contentDescription = "Speak analysis", tint = ArcCyanSoft)
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            when (visionState) {
                VisionUiState.Idle -> Text(
                    text = "Approve screen sharing or pick a screenshot to read text, explain UI elements, or diagnose app errors. YESMIN AI never captures your screen secretly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                VisionUiState.Analyzing -> {
                    LinearProgressIndicator(
                        color = ArcCyan,
                        trackColor = HudCardElevated,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Inspecting screen with Gemini Vision...", style = MaterialTheme.typography.bodyMedium, color = ArcCyanSoft)
                }
                is VisionUiState.Streaming -> Text(
                    text = visionState.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )
                is VisionUiState.Success -> Text(
                    text = visionState.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )
                is VisionUiState.Error -> Text(
                    text = visionState.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = StatusCrimson
                )
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

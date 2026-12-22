package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.prefs.AssistantLanguage
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanSoft
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudCard
import com.example.ui.theme.HudCardElevated
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    conversations: List<ConversationEntity>,
    activeConversationId: Long?,
    messages: List<ChatMessageEntity>,
    streamingReply: String,
    isGenerating: Boolean,
    isListening: Boolean,
    partialTranscript: String,
    language: AssistantLanguage,
    attachedBitmap: Bitmap?,
    onLanguageChange: (AssistantLanguage) -> Unit,
    onSendMessage: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onMicToggle: () -> Unit,
    onSpeakText: (String) -> Unit,
    onAttachImageUri: (Uri) -> Unit,
    onClearAttachedImage: () -> Unit,
    onSelectConversation: (Long) -> Unit,
    onNewConversation: () -> Unit,
    onDeleteConversation: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by remember { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAttachImageUri(uri)
    }

    LaunchedEffect(messages.size, streamingReply.length) {
        val total = messages.size + if (streamingReply.isNotBlank() || isGenerating) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidObsidian)
    ) {
        // Language & History toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistantLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = language == lang,
                        onClick = { onLanguageChange(lang) },
                        label = {
                            Text(
                                text = lang.label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ArcCyan.copy(alpha = 0.2f),
                            selectedLabelColor = ArcCyanSoft,
                            containerColor = HudCard,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = language == lang,
                            borderColor = HudBorder,
                            selectedBorderColor = ArcCyan
                        ),
                        modifier = Modifier.testTag("lang_chip_${lang.code}")
                    )
                }
            }
            Row {
                IconButton(
                    onClick = onNewConversation,
                    modifier = Modifier.testTag("new_chat_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New conversation", tint = ArcCyanSoft)
                }
                IconButton(
                    onClick = { showHistorySheet = true },
                    modifier = Modifier.testTag("chat_history_button")
                ) {
                    Icon(Icons.Rounded.History, contentDescription = "Conversation history", tint = ArcCyanSoft)
                }
            }
        }

        // Message stream
        if (messages.isEmpty() && !isGenerating && streamingReply.isBlank()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(ArcCyan.copy(alpha = 0.14f))
                            .border(1.dp, ArcCyan.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = ArcCyan,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Start a conversation with YESMIN AI",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Ask in Hindi, English, or Hinglish — or attach a screenshot for instant error diagnosis.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    listOf(
                        "Mujhe Android error diagnosis samjhao",
                        "Write a polite reply in English",
                        "Calculate 1250 * 18 / 100"
                    ).forEach { prompt ->
                        Surface(
                            onClick = { onSendMessage(prompt) },
                            shape = RoundedCornerShape(14.dp),
                            color = HudCard,
                            border = androidx.compose.foundation.BorderStroke(1.dp, HudBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 420.dp)
                                .padding(vertical = 4.dp)
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.bodyMedium,
                                color = ArcCyanSoft,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    ChatBubble(
                        role = msg.role,
                        content = msg.content,
                        isError = msg.isError,
                        hasImage = msg.hasImageAttachment,
                        onSpeak = { onSpeakText(msg.content) }
                    )
                }
                if (isGenerating || streamingReply.isNotBlank()) {
                    item(key = "streaming_bubble") {
                        Column {
                            if (streamingReply.isBlank()) {
                                LinearProgressIndicator(
                                    color = ArcCyan,
                                    trackColor = HudCard,
                                    modifier = Modifier
                                        .fillMaxWidth(0.55f)
                                        .padding(vertical = 8.dp)
                                )
                                Text(
                                    text = "YESMIN AI is thinking...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ArcCyanSoft
                                )
                            } else {
                                ChatBubble(
                                    role = "model",
                                    content = streamingReply,
                                    isError = false,
                                    hasImage = false,
                                    onSpeak = { onSpeakText(streamingReply) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Attached image preview
        if (attachedBitmap != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(HudCard)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    bitmap = attachedBitmap.asImageBitmap(),
                    contentDescription = "Attached screenshot preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, ArcCyan, RoundedCornerShape(10.dp))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Image attached for Gemini analysis",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ArcCyanSoft,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClearAttachedImage) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove image", tint = TextSecondary)
                }
            }
        }

        // Live speech partial banner
        if (isListening && partialTranscript.isNotBlank()) {
            Text(
                text = "Listening: \"$partialTranscript\"",
                style = MaterialTheme.typography.labelSmall,
                color = ArcCyanSoft,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ArcCyan.copy(alpha = 0.1f))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }

        // Input bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(HudCard)
                .border(1.dp, HudBorder)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                modifier = Modifier.testTag("chat_attach_image_button")
            ) {
                Icon(Icons.Rounded.Image, contentDescription = "Attach screenshot", tint = ArcCyanSoft)
            }

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = "Ask YESMIN AI (Hindi / English / Hinglish)",
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ArcCyan,
                    unfocusedBorderColor = HudBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = ArcCyan
                ),
                shape = RoundedCornerShape(16.dp),
                maxLines = 4,
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input_field")
            )

            IconButton(
                onClick = onMicToggle,
                modifier = Modifier.testTag("chat_mic_button")
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = if (isListening) "Stop listening" else "Speak message",
                    tint = if (isListening) StatusCrimson else ArcCyanSoft
                )
            }

            if (isGenerating) {
                IconButton(
                    onClick = onStopGeneration,
                    modifier = Modifier.testTag("chat_stop_button")
                ) {
                    Icon(Icons.Rounded.Stop, contentDescription = "Stop response", tint = StatusCrimson)
                }
            } else {
                Surface(
                    onClick = {
                        if (inputText.isNotBlank() || attachedBitmap != null) {
                            onSendMessage(inputText)
                            inputText = ""
                        }
                    },
                    shape = CircleShape,
                    color = if (inputText.isNotBlank() || attachedBitmap != null) ArcCyan else HudCardElevated,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send message",
                            tint = if (inputText.isNotBlank() || attachedBitmap != null) VoidObsidian else TextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(
            onDismissRequest = { showHistorySheet = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = HudCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CONVERSATION HISTORY",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    IconButton(onClick = {
                        onNewConversation()
                        showHistorySheet = false
                    }) {
                        Icon(Icons.Rounded.Add, contentDescription = "New session", tint = ArcCyan)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                if (conversations.isEmpty()) {
                    Text(
                        text = "No saved conversations yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    conversations.forEach { conv ->
                        val active = conv.id == activeConversationId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) ArcCyan.copy(alpha = 0.14f) else HudCardElevated)
                                .border(1.dp, if (active) ArcCyan else HudBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectConversation(conv.id)
                                    showHistorySheet = false
                                }
                                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = conv.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (active) ArcCyanSoft else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteConversation(conv.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete conversation",
                                    tint = TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    role: String,
    content: String,
    isError: Boolean,
    hasImage: Boolean,
    onSpeak: () -> Unit
) {
    val isUser = role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 310.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 18.dp
                    )
                )
                .background(
                    when {
                        isError -> StatusCrimson.copy(alpha = 0.18f)
                        isUser -> ArcCyan.copy(alpha = 0.22f)
                        else -> HudCard
                    }
                )
                .border(
                    width = 1.dp,
                    color = when {
                        isError -> StatusCrimson
                        isUser -> ArcCyan.copy(alpha = 0.6f)
                        else -> HudBorder
                    },
                    shape = RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 18.dp
                    )
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (hasImage) {
                Text(
                    text = "IMAGE ATTACHED",
                    style = MaterialTheme.typography.labelSmall,
                    color = ArcCyanSoft,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            Text(
                text = content,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isError) Color(0xFFFFB4AB) else TextPrimary
            )
            if (!isUser && !isError) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    IconButton(onClick = onSpeak) {
                        Icon(
                            imageVector = Icons.Rounded.VolumeUp,
                            contentDescription = "Speak reply",
                            tint = ArcCyanSoft,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

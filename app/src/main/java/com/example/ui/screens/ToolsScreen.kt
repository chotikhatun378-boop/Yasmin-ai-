package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.assistant.AccessibleElement
import com.example.assistant.Calculator
import com.example.assistant.QuickApp
import com.example.data.local.NoteEntity
import com.example.data.local.ReminderEntity
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanSoft
import com.example.ui.theme.HudBorder
import com.example.ui.theme.HudCard
import com.example.ui.theme.HudCardElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusReady
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidObsidian
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ToolsSection(val label: String) {
    CONTROL("Phone Control"),
    APPS("Apps"),
    NOTES("Notes"),
    REMINDERS("Reminders"),
    CALC("Calculator")
}

@Composable
fun ToolsScreen(
    isAccessibilityEnabled: Boolean,
    activePackage: String,
    visibleElements: List<AccessibleElement>,
    lastActionReport: String,
    quickApps: List<QuickApp>,
    notes: List<NoteEntity>,
    reminders: List<ReminderEntity>,
    onOpenAccessibilitySettings: () -> Unit,
    onInspectScreen: () -> Unit,
    onClickElement: (String) -> Unit,
    onScroll: (Boolean) -> Unit,
    onNavigateBack: () -> Unit,
    onGoHome: () -> Unit,
    onRequestTypeText: (String) -> Unit,
    onLaunchApp: (QuickApp) -> Unit,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onAddReminder: (String, Long) -> Unit,
    onToggleReminder: (ReminderEntity) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onOpenSystemAlarm: (String, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSection by remember { mutableStateOf(ToolsSection.CONTROL) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VoidObsidian)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .widthIn(max = 600.dp)
    ) {
        // Section Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ToolsSection.entries.forEach { section ->
                val selected = selectedSection == section
                Surface(
                    onClick = { selectedSection = section },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) ArcCyan.copy(alpha = 0.2f) else HudCard,
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (selected) ArcCyan else HudBorder
                    ),
                    modifier = Modifier.testTag("tools_tab_${section.name.lowercase()}")
                ) {
                    Text(
                        text = section.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) ArcCyanSoft else TextSecondary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        when (selectedSection) {
            ToolsSection.CONTROL -> PhoneControlSection(
                isEnabled = isAccessibilityEnabled,
                activePackage = activePackage,
                visibleElements = visibleElements,
                lastActionReport = lastActionReport,
                onOpenSettings = onOpenAccessibilitySettings,
                onInspect = onInspectScreen,
                onClickElement = onClickElement,
                onScroll = onScroll,
                onBack = onNavigateBack,
                onHome = onGoHome,
                onRequestTypeText = onRequestTypeText
            )
            ToolsSection.APPS -> AppLauncherSection(quickApps, onLaunchApp)
            ToolsSection.NOTES -> NotesSection(notes, onAddNote, onDeleteNote)
            ToolsSection.REMINDERS -> RemindersSection(reminders, onAddReminder, onToggleReminder, onDeleteReminder, onOpenSystemAlarm)
            ToolsSection.CALC -> CalculatorSection()
        }
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun PhoneControlSection(
    isEnabled: Boolean,
    activePackage: String,
    visibleElements: List<AccessibleElement>,
    lastActionReport: String,
    onOpenSettings: () -> Unit,
    onInspect: () -> Unit,
    onClickElement: (String) -> Unit,
    onScroll: (Boolean) -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onRequestTypeText: (String) -> Unit
) {
    var clickQuery by remember { mutableStateOf("") }
    var typeQuery by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(HudCard)
            .border(1.dp, if (isEnabled) StatusReady.copy(alpha = 0.6f) else StatusAmber.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.AccessibilityNew,
                contentDescription = null,
                tint = if (isEnabled) StatusReady else StatusAmber
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isEnabled) "Accessibility Service Connected" else "Accessibility Service Off",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (isEnabled) {
                "Active app: ${activePackage.ifBlank { "Ready" }}. Protected screens, passwords, OTPs, and payments are automatically blocked."
            } else {
                "Enable YESMIN AI Phone Control in Android Accessibility Settings to inspect visible UI, scroll lists, navigate back, click requested buttons, and enter confirmed text."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onOpenSettings,
                colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = VoidObsidian),
                modifier = Modifier.testTag("open_accessibility_settings_btn")
            ) {
                Text(if (isEnabled) "Manage Service" else "Enable Accessibility")
            }
            OutlinedButton(onClick = onInspect) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = ArcCyanSoft, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Inspect", color = ArcCyanSoft)
            }
        }
        if (lastActionReport.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Status: $lastActionReport",
                style = MaterialTheme.typography.labelSmall,
                color = ArcCyanSoft
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Navigation & Scroll Actions
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ActionTileButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack, Modifier.weight(1f))
        ActionTileButton(Icons.Rounded.Home, "Home", onHome, Modifier.weight(1f))
        ActionTileButton(Icons.Rounded.ArrowUpward, "Scroll Up", { onScroll(false) }, Modifier.weight(1f))
        ActionTileButton(Icons.Rounded.ArrowDownward, "Scroll Down", { onScroll(true) }, Modifier.weight(1f))
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Confirmed Text Entry
    OutlinedTextField(
        value = typeQuery,
        onValueChange = { typeQuery = it },
        label = { Text("Text to enter (asks confirmation first)", color = TextSecondary) },
        colors = fieldColors(),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(6.dp))
    Button(
        onClick = { onRequestTypeText(typeQuery) },
        enabled = typeQuery.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = HudCardElevated, contentColor = ArcCyanSoft),
        border = androidx.compose.foundation.BorderStroke(1.dp, ArcCyan),
        modifier = Modifier.fillMaxWidth().testTag("stage_type_text_btn")
    ) {
        Icon(Icons.Rounded.Keyboard, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Request Confirmed Text Entry")
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Click by text
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = clickQuery,
            onValueChange = { clickQuery = it },
            label = { Text("Button text to click", color = TextSecondary) },
            colors = fieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f)
        )
        Button(
            onClick = { if (clickQuery.isNotBlank()) onClickElement(clickQuery) },
            colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = VoidObsidian),
            modifier = Modifier.height(52.dp)
        ) {
            Text("Click")
        }
    }

    if (visibleElements.isNotEmpty()) {
        Spacer(modifier = Modifier.height(14.dp))
        Text("VISIBLE NON-SENSITIVE ELEMENTS", style = MaterialTheme.typography.labelSmall, color = TextMuted)
        Spacer(modifier = Modifier.height(6.dp))
        visibleElements.take(15).forEach { el ->
            Surface(
                onClick = { if (el.isClickable) onClickElement(el.label) },
                shape = RoundedCornerShape(12.dp),
                color = HudCardElevated,
                border = androidx.compose.foundation.BorderStroke(1.dp, HudBorder),
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = el.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = when {
                            el.isEditable -> "INPUT"
                            el.isClickable -> "TAP"
                            else -> "TEXT"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (el.isClickable) ArcCyan else TextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionTileButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = HudCard,
        border = androidx.compose.foundation.BorderStroke(1.dp, HudBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = ArcCyanSoft, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun AppLauncherSection(
    quickApps: List<QuickApp>,
    onLaunchApp: (QuickApp) -> Unit
) {
    Text("QUICK APP LAUNCHER", style = MaterialTheme.typography.labelSmall, color = TextMuted)
    Spacer(modifier = Modifier.height(10.dp))
    val rows = quickApps.chunked(3)
    rows.forEach { rowApps ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            rowApps.forEach { app ->
                Surface(
                    onClick = { onLaunchApp(app) },
                    shape = RoundedCornerShape(16.dp),
                    color = HudCard,
                    border = androidx.compose.foundation.BorderStroke(1.dp, HudBorder),
                    modifier = Modifier.weight(1f).testTag("launch_app_${app.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 16.dp, horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Launch,
                            contentDescription = "Open ${app.label}",
                            tint = ArcCyan,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = app.label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            repeat(3 - rowApps.size) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun NotesSection(
    notes: List<NoteEntity>,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text("Note title", color = TextSecondary) },
        colors = fieldColors(),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedTextField(
        value = body,
        onValueChange = { body = it },
        label = { Text("Write a note...", color = TextSecondary) },
        colors = fieldColors(),
        shape = RoundedCornerShape(14.dp),
        maxLines = 4,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(8.dp))
    Button(
        onClick = {
            onAddNote(title, body)
            title = ""
            body = ""
        },
        enabled = title.isNotBlank() || body.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = VoidObsidian),
        modifier = Modifier.fillMaxWidth().testTag("save_note_button")
    ) {
        Icon(Icons.Rounded.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Save Note")
    }
    Spacer(modifier = Modifier.height(14.dp))
    if (notes.isEmpty()) {
        Text("No notes yet. Say \"Note: buy groceries\" or add one above.", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
    } else {
        notes.forEach { note ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(HudCard)
                    .border(1.dp, HudBorder, RoundedCornerShape(16.dp))
                    .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(note.title, style = MaterialTheme.typography.titleMedium, color = ArcCyanSoft)
                    if (note.content.isNotBlank()) {
                        Text(note.content, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                }
                IconButton(onClick = { onDeleteNote(note.id) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete note", tint = TextMuted)
                }
            }
        }
    }
}

@Composable
private fun RemindersSection(
    reminders: List<ReminderEntity>,
    onAddReminder: (String, Long) -> Unit,
    onToggleReminder: (ReminderEntity) -> Unit,
    onDeleteReminder: (Long) -> Unit,
    onOpenSystemAlarm: (String, Long) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var minutesInput by remember { mutableStateOf("15") }
    val fmt = remember { SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()) }

    OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text("Reminder message", color = TextSecondary) },
        colors = fieldColors(),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = minutesInput,
            onValueChange = { minutesInput = it.filter(Char::isDigit) },
            label = { Text("In mins", color = TextSecondary) },
            colors = fieldColors(),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(0.42f)
        )
        Button(
            onClick = {
                val mins = minutesInput.toLongOrNull()?.coerceAtLeast(1L) ?: 15L
                onAddReminder(title, mins)
                title = ""
            },
            enabled = title.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = ArcCyan, contentColor = VoidObsidian),
            modifier = Modifier.weight(0.58f).height(52.dp).testTag("save_reminder_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Set Reminder")
        }
    }
    Spacer(modifier = Modifier.height(6.dp))
    OutlinedButton(
        onClick = {
            val mins = minutesInput.toLongOrNull()?.coerceAtLeast(1L) ?: 15L
            onOpenSystemAlarm(title.ifBlank { "YESMIN AI Alarm" }, mins)
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.Rounded.Alarm, contentDescription = null, tint = ArcCyanSoft, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Open System Clock Alarm", color = ArcCyanSoft)
    }

    Spacer(modifier = Modifier.height(14.dp))
    if (reminders.isEmpty()) {
        Text("No reminders set yet.", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
    } else {
        reminders.forEach { rem ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(HudCard)
                    .border(1.dp, HudBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = rem.isCompleted,
                    onCheckedChange = { onToggleReminder(rem) },
                    colors = CheckboxDefaults.colors(checkedColor = ArcCyan, uncheckedColor = TextMuted)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rem.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (rem.isCompleted) TextMuted else TextPrimary,
                        textDecoration = if (rem.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    )
                    Text(
                        text = fmt.format(Date(rem.triggerAtMillis)),
                        style = MaterialTheme.typography.labelSmall,
                        color = ArcCyanSoft
                    )
                }
                IconButton(onClick = { onDeleteReminder(rem.id) }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete reminder", tint = TextMuted)
                }
            }
        }
    }
}

@Composable
private fun CalculatorSection() {
    var expression by remember { mutableStateOf("") }
    var resultText by remember { mutableStateOf("0") }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(HudCard)
            .border(1.dp, HudBorder, RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            Text(
                text = expression.ifBlank { "Enter expression" },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = resultText,
                style = MaterialTheme.typography.headlineLarge,
                color = ArcCyanSoft
            )
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
    val keypad = listOf(
        listOf("C", "(", ")", "÷"),
        listOf("7", "8", "9", "×"),
        listOf("4", "5", "6", "-"),
        listOf("1", "2", "3", "+"),
        listOf("0", ".", "^", "=")
    )
    keypad.forEach { row ->
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            row.forEach { key ->
                val isAccent = key in listOf("=", "÷", "×", "-", "+", "^")
                Surface(
                    onClick = {
                        when (key) {
                            "C" -> { expression = ""; resultText = "0" }
                            "=" -> {
                                resultText = Calculator.evaluate(expression).fold(
                                    onSuccess = { Calculator.format(it) },
                                    onFailure = { it.localizedMessage ?: "Error" }
                                )
                            }
                            else -> expression += key
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (key == "=") ArcCyan else HudCardElevated,
                    border = androidx.compose.foundation.BorderStroke(1.dp, if (isAccent) ArcCyan.copy(alpha = 0.6f) else HudBorder),
                    modifier = Modifier.weight(1f).height(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = key,
                            style = MaterialTheme.typography.titleLarge,
                            color = if (key == "=") VoidObsidian else if (isAccent) ArcCyanSoft else TextPrimary
                        )
                    }
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Calculate, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Or say: \"Calculate 250 * 18\"", style = MaterialTheme.typography.labelSmall, color = TextMuted)
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ArcCyan,
    unfocusedBorderColor = HudBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = ArcCyan
)

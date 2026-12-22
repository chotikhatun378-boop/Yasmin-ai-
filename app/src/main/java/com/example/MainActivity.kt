package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.ScreenSearchDesktop
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ScreenSearchDesktop
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.ConfirmTextEntryDialog
import com.example.ui.components.HudTopBar
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.VisionScreen
import com.example.ui.theme.ArcCyan
import com.example.ui.theme.ArcCyanSoft
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.HudCard
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VoidObsidian
import com.example.ui.theme.YesminAiTheme
import com.example.viewmodel.MainViewModel

private data class YesminNavDestination(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val topTitle: String
)

private val YESMIN_DESTINATIONS = listOf(
    YesminNavDestination("Core", Icons.Rounded.Home, Icons.Outlined.Home, "YESMIN AI"),
    YesminNavDestination("Chat", Icons.AutoMirrored.Rounded.Chat, Icons.AutoMirrored.Outlined.Chat, "NEURAL CHAT"),
    YesminNavDestination("Vision", Icons.Rounded.ScreenSearchDesktop, Icons.Outlined.ScreenSearchDesktop, "SCREEN VISION"),
    YesminNavDestination("Tools", Icons.Rounded.PhoneAndroid, Icons.Outlined.PhoneAndroid, "PHONE TOOLS"),
    YesminNavDestination("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, "SYSTEM HUB")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL: Configure Firebase App Check with launch intent BEFORE Compose UI,
        // ViewModels, or any Firebase AI Logic call.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            YesminAiTheme {
                YesminAppShell()
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }
}

@Composable
private fun YesminAppShell(vm: MainViewModel = viewModel()) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    val status by vm.assistantStatus.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val isListening by vm.voiceManager.isListening.collectAsStateWithLifecycle()
    val isSpeaking by vm.voiceManager.isSpeaking.collectAsStateWithLifecycle()
    val rmsLevel by vm.voiceManager.rmsLevel.collectAsStateWithLifecycle()
    val partialTranscript by vm.voiceManager.partialTranscript.collectAsStateWithLifecycle()
    val activeVoiceLabel by vm.voiceManager.activeVoiceLabel.collectAsStateWithLifecycle()
    val availableVoices by vm.voiceManager.availableVoices.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val activeConversationId by vm.activeConversationId.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val streamingReply by vm.streamingReply.collectAsStateWithLifecycle()
    val isGenerating by vm.isGenerating.collectAsStateWithLifecycle()
    val lastPreview by vm.lastAssistantPreview.collectAsStateWithLifecycle()
    val chatAttachedBitmap by vm.chatAttachedBitmap.collectAsStateWithLifecycle()
    val isScreenSharing by vm.screenCaptureManager.isSharing.collectAsStateWithLifecycle()
    val screenStatusMessage by vm.screenCaptureManager.statusMessage.collectAsStateWithLifecycle()
    val capturedBitmap by vm.screenCaptureManager.lastCapturedBitmap.collectAsStateWithLifecycle()
    val visionState by vm.visionState.collectAsStateWithLifecycle()
    val isAccessibilityReady by vm.actionController.isAccessibilityConnected.collectAsStateWithLifecycle()
    val activePackage by vm.actionController.activePackage.collectAsStateWithLifecycle()
    val visibleElements by vm.actionController.visibleElements.collectAsStateWithLifecycle()
    val lastActionReport by vm.actionController.lastActionReport.collectAsStateWithLifecycle()
    val pendingTextConfirm by vm.actionController.pendingTextConfirmation.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val permissions by vm.permissionSnapshot.collectAsStateWithLifecycle()
    val bannerMessage by vm.bannerMessage.collectAsStateWithLifecycle()
    val navRequest by vm.navigateToTab.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        vm.refreshPermissions()
        if (granted) vm.startVoiceSession()
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        vm.refreshPermissions()
    }

    val speechFallbackRequested by vm.requestSystemSpeechFallback.collectAsStateWithLifecycle()

    val systemSpeechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            val transcript = matches?.firstOrNull().orEmpty().trim()
            if (transcript.isNotBlank()) {
                vm.handleSystemSpeechResult(transcript)
            }
        }
    }

    LaunchedEffect(speechFallbackRequested) {
        if (speechFallbackRequested) {
            vm.consumeSystemSpeechFallback()
            try {
                systemSpeechLauncher.launch(vm.voiceManager.buildSpeechIntent(prefs.language))
            } catch (_: Exception) {
                snackbarHostState.showSnackbar(
                    "Google voice input unavailable. Install/update 'Speech Services by Google' from Play Store."
                )
            }
        }
    }

    val toggleMicWithPermission = {
        if (permissions.microphoneGranted) {
            vm.toggleListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearBanner()
        }
    }

    LaunchedEffect(navRequest) {
        val target = navRequest
        if (target != null) {
            selectedTab = target.coerceIn(0, YESMIN_DESTINATIONS.lastIndex)
            vm.consumeNavigationRequest()
        }
    }

    if (selectedTab != 0) {
        BackHandler { selectedTab = 0 }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidObsidian)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = VoidObsidian,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = HudCard,
                        contentColor = TextPrimary
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = DeepNavy,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        YESMIN_DESTINATIONS.forEachIndexed { index, dest ->
                            val selected = selectedTab == index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ArcCyan,
                                    selectedTextColor = ArcCyanSoft,
                                    indicatorColor = ArcCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                ),
                                modifier = Modifier.testTag("nav_tab_${dest.label.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = DeepNavy,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        YESMIN_DESTINATIONS.forEachIndexed { index, dest ->
                            val selected = selectedTab == index
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ArcCyan,
                                    selectedTextColor = ArcCyanSoft,
                                    indicatorColor = ArcCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    HudTopBar(
                        title = YESMIN_DESTINATIONS[selectedTab].topTitle,
                        status = status,
                        isMicActive = isListening,
                        isScreenSharing = isScreenSharing,
                        onStopAll = vm::stopAllActivities
                    )

                    Box(modifier = Modifier.weight(1f)) {
                        when (selectedTab) {
                            0 -> HomeScreen(
                                status = status,
                                language = prefs.language,
                                isListening = isListening,
                                isSpeaking = isSpeaking,
                                rmsLevel = rmsLevel,
                                partialTranscript = partialTranscript,
                                lastResponsePreview = lastPreview,
                                isScreenSharing = isScreenSharing,
                                isAccessibilityReady = isAccessibilityReady,
                                conversationCount = conversations.size,
                                onMicToggle = toggleMicWithPermission,
                                onStopSpeaking = { vm.voiceManager.stopSpeaking() },
                                onReplayPreview = { vm.voiceManager.speak(lastPreview) },
                                onQuickCommand = { cmd ->
                                    if (cmd.contains("meri baat suno", ignoreCase = true) && !permissions.microphoneGranted) {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        vm.processUserInput(cmd, fromVoice = false)
                                    }
                                    if (!cmd.contains("band karo", ignoreCase = true) &&
                                        !cmd.contains("screen par", ignoreCase = true) &&
                                        !cmd.contains("kholo", ignoreCase = true)
                                    ) {
                                        selectedTab = 1
                                    }
                                },
                                onOpenChat = { selectedTab = 1 },
                                onOpenVision = { selectedTab = 2 },
                                onOpenTools = { selectedTab = 3 },
                                onOpenSettings = { selectedTab = 4 }
                            )
                            1 -> ChatScreen(
                                conversations = conversations,
                                activeConversationId = activeConversationId,
                                messages = messages,
                                streamingReply = streamingReply,
                                isGenerating = isGenerating,
                                isListening = isListening,
                                partialTranscript = partialTranscript,
                                language = prefs.language,
                                attachedBitmap = chatAttachedBitmap,
                                onLanguageChange = vm::setLanguage,
                                onSendMessage = vm::sendChatMessage,
                                onStopGeneration = vm::stopGeneration,
                                onMicToggle = toggleMicWithPermission,
                                onSpeakText = { text -> vm.voiceManager.speak(text) },
                                onAttachImageUri = vm::attachChatImageFromUri,
                                onClearAttachedImage = vm::clearAttachedChatImage,
                                onSelectConversation = vm::selectConversation,
                                onNewConversation = vm::startNewConversation,
                                onDeleteConversation = vm::deleteConversation
                            )
                            2 -> VisionScreen(
                                isScreenSharing = isScreenSharing,
                                statusMessage = screenStatusMessage,
                                capturedBitmap = capturedBitmap,
                                visionState = visionState,
                                createCaptureIntent = { vm.screenCaptureManager.createScreenCaptureIntent() },
                                onStartScreenSharing = vm::startScreenSharing,
                                onStopScreenSharing = vm::stopScreenSharing,
                                onAnalyzeScreen = vm::analyzeActiveScreen,
                                onPickScreenshot = vm::loadScreenshotForVision,
                                onSpeakResult = { vm.voiceManager.speak(it) }
                            )
                            3 -> ToolsScreen(
                                isAccessibilityEnabled = isAccessibilityReady,
                                activePackage = activePackage,
                                visibleElements = visibleElements,
                                lastActionReport = lastActionReport,
                                quickApps = vm.appLauncher.quickApps,
                                notes = notes,
                                reminders = reminders,
                                onOpenAccessibilitySettings = { vm.settingsHelper.openAccessibilitySettings() },
                                onInspectScreen = { vm.actionController.inspectScreen() },
                                onClickElement = { vm.actionController.clickByText(it) },
                                onScroll = { down -> vm.actionController.scroll(down) },
                                onNavigateBack = { vm.actionController.navigateBack() },
                                onGoHome = { vm.actionController.goHome() },
                                onRequestTypeText = { vm.actionController.requestTextEntryConfirmation(it) },
                                onLaunchApp = vm::launchQuickApp,
                                onAddNote = vm::addNote,
                                onDeleteNote = vm::deleteNote,
                                onAddReminder = vm::addReminder,
                                onToggleReminder = vm::toggleReminder,
                                onDeleteReminder = vm::deleteReminder,
                                onOpenSystemAlarm = vm::openSystemAlarm
                            )
                            4 -> SettingsScreen(
                                preferences = prefs,
                                permissions = permissions,
                                activeVoiceLabel = activeVoiceLabel,
                                availableVoices = availableVoices,
                                onLanguageChange = vm::setLanguage,
                                onAutoSpeakChange = vm::setAutoSpeak,
                                onContinuousModeChange = vm::setContinuousMode,
                                onWakePhraseModeChange = { enable ->
                                    if (enable && !permissions.microphoneGranted) {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        vm.setWakePhraseMode(enable)
                                    }
                                },
                                onSelectVoice = vm::setPreferredVoice,
                                onSpeechRateChange = vm::setSpeechRate,
                                onSpeechPitchChange = vm::setSpeechPitch,
                                onTestVoice = vm::speakTestGreeting,
                                onRequestMicPermission = {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        vm.settingsHelper.openNotificationSettings()
                                    }
                                },
                                onOpenAccessibilitySettings = { vm.settingsHelper.openAccessibilitySettings() },
                                onOpenBatterySettings = { vm.settingsHelper.openBatteryOptimizationSettings() },
                                onClearHistory = vm::clearAllHistory
                            )
                        }
                    }
                }
            }
        }
    }

    pendingTextConfirm?.let { pending ->
        ConfirmTextEntryDialog(
            pending = pending,
            onConfirm = { vm.actionController.confirmTextEntry() },
            onCancel = { vm.actionController.cancelTextEntry() }
        )
    }
}

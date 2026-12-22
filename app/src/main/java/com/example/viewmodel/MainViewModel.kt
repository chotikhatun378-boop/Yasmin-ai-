package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.assistant.ActionController
import com.example.assistant.AppLauncher
import com.example.assistant.Calculator
import com.example.assistant.CommandIntent
import com.example.assistant.CommandRouter
import com.example.assistant.PermissionSnapshot
import com.example.assistant.QuickApp
import com.example.assistant.ScreenAnalysisMode
import com.example.assistant.ScreenAnalyzer
import com.example.assistant.ScreenCaptureManager
import com.example.assistant.SettingsHelper
import com.example.assistant.VoiceForegroundService
import com.example.assistant.VoiceManager
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ConversationEntity
import com.example.data.local.NoteEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.YesminDatabase
import com.example.data.prefs.AssistantLanguage
import com.example.data.prefs.PreferencesManager
import com.example.data.prefs.UserPreferences
import com.example.data.repository.ChatHistoryTurn
import com.example.data.repository.ConversationManager
import com.example.data.repository.GeminiRepository
import com.example.data.repository.NotesManager
import com.example.data.repository.ReminderManager
import com.example.data.repository.StreamChunkResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"

enum class AssistantStatus(val label: String) {
    READY("SYSTEM READY"),
    LISTENING("LISTENING"),
    THINKING("THINKING"),
    SPEAKING("SPEAKING"),
    VISION("ANALYZING SCREEN"),
    ERROR("ATTENTION")
}

sealed interface VisionUiState {
    data object Idle : VisionUiState
    data object Analyzing : VisionUiState
    data class Streaming(val text: String) : VisionUiState
    data class Success(val text: String, val mode: ScreenAnalysisMode) : VisionUiState
    data class Error(val message: String) : VisionUiState
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = YesminDatabase.getInstance(application)
    private val dao = database.yesminDao()

    private val preferencesManager = PreferencesManager(application)
    private val geminiRepository = GeminiRepository()
    private val conversationManager = ConversationManager(dao)
    private val notesManager = NotesManager(dao)
    private val reminderManager = ReminderManager(application, dao)
    val appLauncher = AppLauncher(application)
    val actionController = ActionController(appLauncher)
    val settingsHelper = SettingsHelper(application)
    val screenCaptureManager = ScreenCaptureManager(application)
    private val screenAnalyzer = ScreenAnalyzer(geminiRepository)

    private val _requestSystemSpeechFallback = MutableStateFlow(false)
    val requestSystemSpeechFallback: StateFlow<Boolean> = _requestSystemSpeechFallback.asStateFlow()

    val voiceManager: VoiceManager = VoiceManager(
        context = application,
        onFinalTranscript = { transcript -> handleVoiceTranscript(transcript) },
        onErrorMessage = { msg -> postTransientBanner(msg, isError = true) },
        onRequestSystemSpeechFallback = { _requestSystemSpeechFallback.value = true }
    )

    fun consumeSystemSpeechFallback() {
        _requestSystemSpeechFallback.value = false
    }

    fun handleSystemSpeechResult(transcript: String) {
        if (transcript.isNotBlank()) {
            handleVoiceTranscript(transcript)
        }
    }

    val preferences: StateFlow<UserPreferences> = preferencesManager.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val conversations: StateFlow<List<ConversationEntity>> = conversationManager.conversations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    val messages: StateFlow<List<ChatMessageEntity>> = _activeConversationId
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList()) else conversationManager.observeMessages(id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<NoteEntity>> = notesManager.notes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = reminderManager.reminders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _streamingReply = MutableStateFlow("")
    val streamingReply: StateFlow<String> = _streamingReply.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _assistantStatus = MutableStateFlow(AssistantStatus.READY)
    val assistantStatus: StateFlow<AssistantStatus> = _assistantStatus.asStateFlow()

    private val _visionState = MutableStateFlow<VisionUiState>(VisionUiState.Idle)
    val visionState: StateFlow<VisionUiState> = _visionState.asStateFlow()

    private val _lastAssistantPreview = MutableStateFlow(
        "Namaste! I am YESMIN AI. Tap the glowing core or ask me anything in Hindi, English, or Hinglish."
    )
    val lastAssistantPreview: StateFlow<String> = _lastAssistantPreview.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _permissionSnapshot = MutableStateFlow(settingsHelper.getPermissionSnapshot())
    val permissionSnapshot: StateFlow<PermissionSnapshot> = _permissionSnapshot.asStateFlow()

    private val _chatAttachedBitmap = MutableStateFlow<Bitmap?>(null)
    val chatAttachedBitmap: StateFlow<Bitmap?> = _chatAttachedBitmap.asStateFlow()

    private val _navigateToTab = MutableStateFlow<Int?>(null)
    val navigateToTab: StateFlow<Int?> = _navigateToTab.asStateFlow()

    private var activeAiJob: Job? = null
    private var activeVisionJob: Job? = null

    init {
        VoiceForegroundService.stopCallback = {
            stopVoiceSession()
        }
        viewModelScope.launch {
            preferencesManager.preferencesFlow.collect { prefs ->
                voiceManager.applyVoiceSettings(
                    language = prefs.language,
                    voiceName = prefs.preferredVoiceName,
                    rate = prefs.speechRate,
                    pitch = prefs.speechPitch
                )
            }
        }
        viewModelScope.launch {
            voiceManager.isListening.collect { listening ->
                updateDerivedStatus(listening = listening, speaking = voiceManager.isSpeaking.value)
            }
        }
        viewModelScope.launch {
            voiceManager.isSpeaking.collect { speaking ->
                updateDerivedStatus(listening = voiceManager.isListening.value, speaking = speaking)
            }
        }
        viewModelScope.launch {
            val existing = conversationManager.conversations
            existing.collect { list ->
                if (_activeConversationId.value == null && list.isNotEmpty()) {
                    _activeConversationId.value = list.first().id
                }
            }
        }
    }

    private fun updateDerivedStatus(listening: Boolean, speaking: Boolean) {
        _assistantStatus.value = when {
            _visionState.value is VisionUiState.Analyzing || _visionState.value is VisionUiState.Streaming -> AssistantStatus.VISION
            _isGenerating.value -> AssistantStatus.THINKING
            listening -> AssistantStatus.LISTENING
            speaking -> AssistantStatus.SPEAKING
            else -> AssistantStatus.READY
        }
    }

    fun consumeNavigationRequest() {
        _navigateToTab.value = null
    }

    fun refreshPermissions() {
        _permissionSnapshot.value = settingsHelper.getPermissionSnapshot()
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    private fun postTransientBanner(message: String, isError: Boolean = false) {
        _bannerMessage.value = message
        if (isError) {
            _assistantStatus.value = AssistantStatus.ERROR
        }
    }

    // --- Voice Controls ---

    fun toggleListening() {
        if (voiceManager.isListening.value) {
            stopVoiceSession()
        } else {
            startVoiceSession()
        }
    }

    fun startVoiceSession() {
        refreshPermissions()
        if (!_permissionSnapshot.value.microphoneGranted) {
            postTransientBanner("Microphone permission is required for voice commands.", isError = true)
            return
        }
        val prefs = preferences.value
        val useContinuous = prefs.continuousMode || prefs.wakePhraseMode
        if (useContinuous) {
            try {
                VoiceForegroundService.start(
                    getApplication(),
                    if (prefs.wakePhraseMode) "Wake phrase mode active — say \"Hey Yesmin\"" else "Continuous conversation active"
                )
            } catch (e: Exception) {
                Log.w(TAG, "Foreground service start skipped", e)
            }
        }
        voiceManager.startListening(prefs.language, isContinuous = useContinuous)
    }

    fun stopVoiceSession() {
        voiceManager.stopListening()
        VoiceForegroundService.stop(getApplication())
        updateDerivedStatus(listening = false, speaking = voiceManager.isSpeaking.value)
    }

    fun stopAllActivities() {
        activeAiJob?.cancel()
        activeVisionJob?.cancel()
        _isGenerating.value = false
        _streamingReply.value = ""
        voiceManager.stopAll()
        VoiceForegroundService.stop(getApplication())
        screenCaptureManager.stopSession()
        actionController.cancelTextEntry()
        _assistantStatus.value = AssistantStatus.READY
        postTransientBanner("All YESMIN AI listening, speaking, and screen-sharing sessions stopped.")
    }

    private fun handleVoiceTranscript(transcript: String) {
        val prefs = preferences.value
        if (prefs.wakePhraseMode) {
            val lower = transcript.lowercase()
            if ("hey yesmin" !in lower && "yesmin" !in lower) {
                // In foreground wake-phrase mode, ignore non-wake chatter transparently
                voiceManager.startListening(prefs.language, isContinuous = true)
                return
            }
        }
        processUserInput(transcript, fromVoice = true)
    }

    // --- Conversations & Gemini Chat ---

    fun selectConversation(conversationId: Long) {
        _activeConversationId.value = conversationId
    }

    fun startNewConversation() {
        viewModelScope.launch {
            val id = conversationManager.createConversation("New Session")
            _activeConversationId.value = id
        }
    }

    fun deleteConversation(conversationId: Long) {
        viewModelScope.launch {
            conversationManager.deleteConversation(conversationId)
            if (_activeConversationId.value == conversationId) {
                _activeConversationId.value = null
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            conversationManager.clearAll()
            _activeConversationId.value = null
            postTransientBanner("Conversation history cleared.")
        }
    }

    fun attachChatImageFromUri(uri: Uri) {
        viewModelScope.launch {
            val bitmap = screenAnalyzer.loadBitmapFromUri(getApplication(), uri)
            if (bitmap != null) {
                _chatAttachedBitmap.value = bitmap
            } else {
                postTransientBanner("Could not load selected image.", isError = true)
            }
        }
    }

    fun clearAttachedChatImage() {
        _chatAttachedBitmap.value = null
    }

    fun stopGeneration() {
        activeAiJob?.cancel()
        _isGenerating.value = false
        _streamingReply.value = ""
        updateDerivedStatus(listening = voiceManager.isListening.value, speaking = voiceManager.isSpeaking.value)
    }

    fun sendChatMessage(text: String) {
        processUserInput(text, fromVoice = false)
    }

    fun processUserInput(rawText: String, fromVoice: Boolean = false) {
        val clean = rawText.trim()
        val attached = _chatAttachedBitmap.value
        if (clean.isBlank() && attached == null) return

        if (attached != null) {
            _chatAttachedBitmap.value = null
            sendToGemini(clean.ifBlank { "Please analyze this image and explain it clearly." }, attached, fromVoice)
            return
        }

        when (val command = CommandRouter.parse(clean)) {
            CommandIntent.StopListening -> {
                stopVoiceSession()
                recordToolExchange(clean, "Listening band kar di hai. Jab zaroorat ho, mic button tap karein.")
            }
            CommandIntent.StartListening -> {
                recordToolExchange(clean, "Ji, main sun rahi hoon. Bataiye kaise madad karoon?")
                if (!fromVoice) startVoiceSession()
            }
            is CommandIntent.OpenApp -> {
                val result = actionController.launchApp(command.appQuery)
                recordToolExchange(clean, result)
            }
            is CommandIntent.OpenSettings -> {
                settingsHelper.openAppDetailsSettings()
                recordToolExchange(clean, "Opening Settings...")
            }
            is CommandIntent.AnalyzeScreen -> {
                _navigateToTab.value = 2
                if (screenCaptureManager.isSharing.value || screenCaptureManager.lastCapturedBitmap.value != null) {
                    analyzeActiveScreen(command.mode, command.customQuestion)
                    recordToolExchange(clean, "Screen Vision analysis started. Results are streaming on the Vision tab.")
                } else {
                    recordToolExchange(
                        clean,
                        "Screen sharing is currently off. Go to Screen Vision to start sharing or pick a screenshot to analyze."
                    )
                }
            }
            is CommandIntent.CreateNote -> {
                viewModelScope.launch {
                    notesManager.createNote("Voice Note", command.content)
                    recordToolExchange(clean, "Note saved: \"${command.content}\"")
                }
            }
            is CommandIntent.CreateReminder -> {
                viewModelScope.launch {
                    val triggerAt = System.currentTimeMillis() + command.delayMinutes * 60_000L
                    reminderManager.createReminder(command.title, triggerAt)
                    recordToolExchange(
                        clean,
                        "Reminder set for ${command.delayMinutes} minute(s) from now: \"${command.title}\""
                    )
                }
            }
            is CommandIntent.Calculate -> {
                val result = Calculator.evaluate(command.expression).fold(
                    onSuccess = { "${command.expression} = ${Calculator.format(it)}" },
                    onFailure = { "Could not calculate that: ${it.localizedMessage}" }
                )
                recordToolExchange(clean, result)
            }
            is CommandIntent.RequestTypeText -> {
                actionController.requestTextEntryConfirmation(command.text)
                recordToolExchange(clean, "Please confirm the text in the popup dialog before I type it into the focused field.")
            }
            is CommandIntent.ClickElement -> {
                val result = actionController.clickByText(command.label)
                recordToolExchange(clean, result)
            }
            is CommandIntent.Scroll -> {
                val result = actionController.scroll(command.down)
                recordToolExchange(clean, result)
            }
            CommandIntent.NavigateBack -> {
                val result = actionController.navigateBack()
                recordToolExchange(clean, result)
            }
            CommandIntent.GoHome -> {
                val result = actionController.goHome()
                recordToolExchange(clean, result)
            }
            is CommandIntent.AskGemini -> {
                sendToGemini(command.prompt, null, fromVoice)
            }
        }
    }

    private fun recordToolExchange(userText: String, assistantReply: String) {
        _lastAssistantPreview.value = assistantReply
        viewModelScope.launch {
            val convId = ensureActiveConversation(userText)
            val isFirst = conversationManager.getMessagesOnce(convId).isEmpty()
            conversationManager.addMessage(convId, "user", userText, updateTitleIfFirst = isFirst)
            conversationManager.addMessage(convId, "model", assistantReply)
            if (preferences.value.autoSpeakReplies) {
                voiceManager.speak(
                    assistantReply,
                    resumeListeningAfter = preferences.value.continuousMode || preferences.value.wakePhraseMode
                )
            } else if (preferences.value.continuousMode || preferences.value.wakePhraseMode) {
                voiceManager.startListening(preferences.value.language, isContinuous = true)
            }
        }
    }

    private fun sendToGemini(prompt: String, image: Bitmap?, fromVoice: Boolean) {
        activeAiJob?.cancel()
        activeAiJob = viewModelScope.launch {
            val convId = ensureActiveConversation(prompt)
            val existingMessages = conversationManager.getMessagesOnce(convId)
            val historyTurns = existingMessages
                .filter { !it.isError && (it.role == "user" || it.role == "model") }
                .map { ChatHistoryTurn(role = it.role, text = it.content) }

            conversationManager.addMessage(
                conversationId = convId,
                role = "user",
                content = prompt,
                hasImage = image != null,
                updateTitleIfFirst = existingMessages.isEmpty()
            )

            _isGenerating.value = true
            _streamingReply.value = ""
            _assistantStatus.value = AssistantStatus.THINKING

            try {
                var finalReply = ""
                geminiRepository.streamChatReply(
                    history = historyTurns,
                    userMessage = prompt,
                    language = preferences.value.language,
                    attachedImage = image
                ).collect { event ->
                    when (event) {
                        is StreamChunkResult.Delta -> {
                            _streamingReply.value = event.accumulatedText
                            _lastAssistantPreview.value = event.accumulatedText
                        }
                        is StreamChunkResult.Complete -> {
                            finalReply = event.fullText
                        }
                    }
                }
                _isGenerating.value = false
                _streamingReply.value = ""
                if (finalReply.isNotBlank()) {
                    conversationManager.addMessage(convId, "model", finalReply)
                    _lastAssistantPreview.value = finalReply
                    if (preferences.value.autoSpeakReplies || fromVoice) {
                        voiceManager.speak(
                            finalReply,
                            resumeListeningAfter = (preferences.value.continuousMode || preferences.value.wakePhraseMode) && fromVoice
                        )
                    }
                }
                updateDerivedStatus(voiceManager.isListening.value, voiceManager.isSpeaking.value)
            } catch (e: CancellationException) {
                _isGenerating.value = false
                _streamingReply.value = ""
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini chat error", e)
                val errorText = geminiRepository.formatErrorMessage(e)
                _isGenerating.value = false
                _streamingReply.value = ""
                _assistantStatus.value = AssistantStatus.ERROR
                conversationManager.addMessage(convId, "model", errorText, isError = true)
                _lastAssistantPreview.value = errorText
                postTransientBanner(errorText, isError = true)
            }
        }
    }

    private suspend fun ensureActiveConversation(seedTitle: String): Long {
        val current = _activeConversationId.value
        if (current != null) return current
        val created = conversationManager.createConversation(seedTitle.take(38))
        _activeConversationId.value = created
        return created
    }

    // --- Screen Vision ---

    fun startScreenSharing(resultCode: Int, data: Intent) {
        screenCaptureManager.startSession(resultCode, data) { err ->
            postTransientBanner(err, isError = true)
        }
    }

    fun stopScreenSharing() {
        screenCaptureManager.stopSession()
    }

    fun loadScreenshotForVision(uri: Uri) {
        viewModelScope.launch {
            val bitmap = screenAnalyzer.loadBitmapFromUri(getApplication(), uri)
            if (bitmap != null) {
                screenCaptureManager.setExternalPreviewBitmap(bitmap)
                analyzeActiveScreen(ScreenAnalysisMode.EXPLAIN, null)
            } else {
                postTransientBanner("Unable to decode selected screenshot.", isError = true)
            }
        }
    }

    fun analyzeActiveScreen(mode: ScreenAnalysisMode, customQuestion: String?) {
        val bitmap = if (screenCaptureManager.isSharing.value) {
            screenCaptureManager.captureCurrentFrame()
        } else {
            screenCaptureManager.lastCapturedBitmap.value
        }

        if (bitmap == null) {
            _visionState.value = VisionUiState.Error(
                "No screen frame available yet. Tap \"Start Screen Sharing\" or \"Pick Screenshot\" first."
            )
            return
        }

        activeVisionJob?.cancel()
        activeVisionJob = viewModelScope.launch {
            _visionState.value = VisionUiState.Analyzing
            _assistantStatus.value = AssistantStatus.VISION
            try {
                var finalText = ""
                screenAnalyzer.analyzeBitmap(
                    bitmap = bitmap,
                    mode = mode,
                    language = preferences.value.language,
                    customQuestion = customQuestion
                ).collect { chunk ->
                    when (chunk) {
                        is StreamChunkResult.Delta -> {
                            _visionState.value = VisionUiState.Streaming(chunk.accumulatedText)
                        }
                        is StreamChunkResult.Complete -> {
                            finalText = chunk.fullText
                        }
                    }
                }
                _visionState.value = VisionUiState.Success(finalText, mode)
                _lastAssistantPreview.value = finalText
                if (preferences.value.autoSpeakReplies) {
                    voiceManager.speak(finalText)
                }
                updateDerivedStatus(voiceManager.isListening.value, voiceManager.isSpeaking.value)
            } catch (e: CancellationException) {
                _visionState.value = VisionUiState.Idle
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Screen Vision error", e)
                val errorText = geminiRepository.formatErrorMessage(e)
                _visionState.value = VisionUiState.Error(errorText)
                _assistantStatus.value = AssistantStatus.ERROR
            }
        }
    }

    // --- Notes, Reminders & Quick Apps ---

    fun addNote(title: String, content: String) {
        if (content.isBlank() && title.isBlank()) return
        viewModelScope.launch {
            notesManager.createNote(title, content)
            postTransientBanner("Note saved.")
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch { notesManager.deleteNote(id) }
    }

    fun addReminder(title: String, minutesFromNow: Long) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val triggerAt = System.currentTimeMillis() + minutesFromNow.coerceAtLeast(1L) * 60_000L
            reminderManager.createReminder(title, triggerAt)
            postTransientBanner("Reminder set for $minutesFromNow min from now.")
        }
    }

    fun toggleReminder(reminder: ReminderEntity) {
        viewModelScope.launch { reminderManager.setCompleted(reminder.id, !reminder.isCompleted) }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch { reminderManager.deleteReminder(id) }
    }

    fun openSystemAlarm(label: String, minutesFromNow: Long) {
        val triggerAt = System.currentTimeMillis() + minutesFromNow.coerceAtLeast(1L) * 60_000L
        val ok = reminderManager.openSystemAlarm(label, triggerAt)
        if (!ok) postTransientBanner("Could not open Clock app on this device.", isError = true)
    }

    fun launchQuickApp(app: QuickApp) {
        val result = appLauncher.launchQuickApp(app)
        postTransientBanner(result.second, isError = !result.first)
    }

    // --- Preferences ---

    fun setLanguage(language: AssistantLanguage) {
        viewModelScope.launch { preferencesManager.setLanguage(language) }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setAutoSpeak(enabled) }
    }

    fun setContinuousMode(enabled: Boolean) {
        viewModelScope.launch { preferencesManager.setContinuousMode(enabled) }
    }

    fun setWakePhraseMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesManager.setWakePhraseMode(enabled)
            if (enabled) {
                startVoiceSession()
            } else if (voiceManager.isListening.value && !preferences.value.continuousMode) {
                stopVoiceSession()
            }
        }
    }

    fun setPreferredVoice(voiceName: String) {
        viewModelScope.launch { preferencesManager.setPreferredVoice(voiceName) }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { preferencesManager.setSpeechRate(rate) }
    }

    fun setSpeechPitch(pitch: Float) {
        viewModelScope.launch { preferencesManager.setSpeechPitch(pitch) }
    }

    fun speakTestGreeting() {
        val msg = when (preferences.value.language) {
            AssistantLanguage.HINDI -> "नमस्ते! मैं यसमीन एआई हूँ, आपकी पर्सनल असिस्टेंट।"
            AssistantLanguage.ENGLISH -> "Hello! I am YESMIN AI, your personal assistant. Systems are online."
            AssistantLanguage.HINGLISH -> "Namaste! Main YESMIN AI hoon, aapki personal assistant. Sabhi systems online hain."
        }
        voiceManager.speak(msg)
    }

    override fun onCleared() {
        super.onCleared()
        activeAiJob?.cancel()
        activeVisionJob?.cancel()
        voiceManager.release()
        screenCaptureManager.stopSession()
    }
}

package com.example.assistant

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.data.prefs.AssistantLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "VoiceManager"

data class VoiceOption(
    val name: String,
    val displayLabel: String,
    val localeTag: String,
    val isFemaleHint: Boolean
)

/**
 * Manages Android SpeechRecognizer and TextToSpeech with natural female voice preference,
 * RMS audio level streaming for waveform animations, Hindi/English/Hinglish recognition,
 * and explicit user-controlled listening & stop controls.
 */
class VoiceManager(
    private val context: Context,
    private val onFinalTranscript: (String) -> Unit,
    private val onErrorMessage: (String) -> Unit,
    private val onRequestSystemSpeechFallback: (() -> Unit)? = null
) : TextToSpeech.OnInitListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var isTtsReady = false

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    private val _activeVoiceLabel = MutableStateFlow("Default Female Voice")
    val activeVoiceLabel: StateFlow<String> = _activeVoiceLabel.asStateFlow()

    private var currentLanguage: AssistantLanguage = AssistantLanguage.HINGLISH
    private var preferredVoiceName: String = ""
    private var speechRate: Float = 1.0f
    private var speechPitch: Float = 1.08f
    private var keepListeningAfterSpeech: Boolean = false
    private var userStoppedExplicitly: Boolean = true
    private var disconnectRetryCount: Int = 0
    private var deliveredResultForSession: Boolean = false
    private var pendingRestartRunnable: Runnable? = null

    init {
        try {
            textToSpeech = TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            Log.e(TAG, "Unable to initialize TextToSpeech", e)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isTtsReady = true
            refreshAvailableVoices()
            applyVoiceSettings(currentLanguage, preferredVoiceName, speechRate, speechPitch)
            textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    mainHandler.post {
                        _isSpeaking.value = true
                        _rmsLevel.value = 0.55f
                    }
                }

                override fun onDone(utteranceId: String?) {
                    mainHandler.post {
                        _isSpeaking.value = false
                        _rmsLevel.value = 0f
                        if (keepListeningAfterSpeech && !userStoppedExplicitly) {
                            startListening(currentLanguage, isContinuous = true)
                        }
                    }
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    mainHandler.post {
                        _isSpeaking.value = false
                        _rmsLevel.value = 0f
                    }
                }
            })
            Log.d(TAG, "TTS initialized successfully.")
        } else {
            Log.e(TAG, "TTS initialization failed with status: $status")
        }
    }

    private fun refreshAvailableVoices() {
        val tts = textToSpeech ?: return
        val voices = try {
            tts.voices.orEmpty()
                .filter { v ->
                    val lang = v.locale.language.lowercase()
                    lang == "en" || lang == "hi"
                }
                .sortedWith(
                    compareByDescending<Voice> { isLikelyFemaleVoice(it) }
                        .thenByDescending { it.locale.country.equals("IN", ignoreCase = true) }
                        .thenBy { it.name }
                )
                .take(24)
                .map { voice ->
                    val femaleHint = isLikelyFemaleVoice(voice)
                    val tag = voice.locale.toLanguageTag()
                    val regionLabel = if (voice.locale.country.isNotBlank()) {
                        "${voice.locale.displayLanguage} (${voice.locale.country})"
                    } else {
                        voice.locale.displayLanguage
                    }
                    val suffix = if (femaleHint) " • Female" else ""
                    VoiceOption(
                        name = voice.name,
                        displayLabel = "$regionLabel$suffix — ${voice.name.takeLast(10)}",
                        localeTag = tag,
                        isFemaleHint = femaleHint
                    )
                }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to list TTS voices", e)
            emptyList()
        }
        _availableVoices.value = voices
    }

    private fun isLikelyFemaleVoice(voice: Voice): Boolean {
        val n = voice.name.lowercase()
        val features = voice.features.orEmpty().joinToString(" ").lowercase()
        return listOf(
            "female", "woman", "hie", "hid", "ene", "ena", "sfg", "tpc", "tpd",
            "samantha", "karen", "moira", "veena", "lekha", "aditi", "raveena"
        ).any { token -> token in n || token in features }
    }

    fun applyVoiceSettings(
        language: AssistantLanguage,
        voiceName: String,
        rate: Float,
        pitch: Float
    ) {
        currentLanguage = language
        preferredVoiceName = voiceName
        speechRate = rate
        speechPitch = pitch

        val tts = textToSpeech ?: return
        if (!isTtsReady) return

        tts.setSpeechRate(rate.coerceIn(0.6f, 1.8f))
        tts.setPitch(pitch.coerceIn(0.7f, 1.5f))

        val targetLocale = Locale.forLanguageTag(language.speechLocale)
        val voices = try { tts.voices.orEmpty() } catch (_: Exception) { emptySet() }

        val chosenVoice: Voice? = when {
            voiceName.isNotBlank() -> voices.firstOrNull { it.name == voiceName }
            else -> null
        } ?: voices.firstOrNull {
            it.locale.language == targetLocale.language &&
                it.locale.country.equals(targetLocale.country, ignoreCase = true) &&
                isLikelyFemaleVoice(it)
        } ?: voices.firstOrNull {
            it.locale.language == targetLocale.language && isLikelyFemaleVoice(it)
        } ?: voices.firstOrNull {
            it.locale.language == "en" && it.locale.country.equals("IN", ignoreCase = true) && isLikelyFemaleVoice(it)
        } ?: voices.firstOrNull { isLikelyFemaleVoice(it) }

        if (chosenVoice != null) {
            tts.voice = chosenVoice
            _activeVoiceLabel.value = "${chosenVoice.locale.toLanguageTag()} • ${chosenVoice.name.takeLast(12)}"
        } else {
            tts.language = targetLocale
            _activeVoiceLabel.value = targetLocale.displayName
        }
    }

    /**
     * Builds a standards-compliant RecognizerIntent used by both inline SpeechRecognizer
     * and the reliable system voice popup fallback (when ERROR_SERVER_DISCONNECTED = 11 occurs).
     */
    fun buildSpeechIntent(language: AssistantLanguage = currentLanguage): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.speechLocale)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language.speechLocale)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                when (language) {
                    AssistantLanguage.HINDI -> "बोलिए, YESMIN AI सुन रही है..."
                    AssistantLanguage.HINGLISH -> "Boliye, YESMIN AI sun rahi hai..."
                    AssistantLanguage.ENGLISH -> "Speak now, YESMIN AI is listening..."
                }
            )
        }
    }

    private fun createRecognizerSafely(): SpeechRecognizer {
        // Explicitly prefer Google's RecognitionService when installed (prevents OEM disconnects).
        val recognitionIntent = Intent("android.speech.RecognitionService")
        val services = try {
            context.packageManager.queryIntentServices(recognitionIntent, 0)
        } catch (_: Exception) {
            emptyList()
        }
        val preferredService = services.firstOrNull {
            val pkg = it.serviceInfo.packageName.lowercase()
            pkg == "com.google.android.tts" || pkg == "com.google.android.googlequicksearchbox"
        }
        return if (preferredService != null) {
            val component = android.content.ComponentName(
                preferredService.serviceInfo.packageName,
                preferredService.serviceInfo.name
            )
            Log.d(TAG, "Binding SpeechRecognizer to ${component.flattenToShortString()}")
            SpeechRecognizer.createSpeechRecognizer(context, component)
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }
    }

    private fun ensureRecognizer(): SpeechRecognizer {
        speechRecognizer?.let { return it }
        val recognizer = createRecognizerSafely()
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                deliveredResultForSession = false
                _isListening.value = true
                _partialTranscript.value = ""
            }

            override fun onBeginningOfSpeech() {
                _isListening.value = true
            }

            override fun onRmsChanged(rmsdB: Float) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                _rmsLevel.value = normalized
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _isListening.value = false
                _rmsLevel.value = 0f
            }

            override fun onError(error: Int) {
                _isListening.value = false
                _rmsLevel.value = 0f
                if (userStoppedExplicitly || deliveredResultForSession) {
                    return
                }

                // Error 11 = ERROR_SERVER_DISCONNECTED (common on Android 12+ / OEM phones).
                // Step 1: Recreate the recognizer and retry once after a short backoff.
                if (error == ERROR_SERVER_DISCONNECTED) {
                    Log.w(TAG, "SpeechRecognizer server disconnected (11). retryCount=$disconnectRetryCount")
                    destroyRecognizer()
                    if (disconnectRetryCount < 1) {
                        disconnectRetryCount++
                        scheduleRestart(delayMs = 550L, isContinuous = keepListeningAfterSpeech)
                        return
                    }
                    // Step 2: If background service still disconnects, launch system speech dialog fallback.
                    disconnectRetryCount = 0
                    if (onRequestSystemSpeechFallback != null) {
                        onErrorMessage("Switching to Google voice popup (Speech service disconnected).")
                        onRequestSystemSpeechFallback.invoke()
                        return
                    }
                }

                // Language pack missing/unavailable -> fallback dialog lets user pick or auto-download
                if ((error == ERROR_LANGUAGE_NOT_SUPPORTED || error == ERROR_LANGUAGE_UNAVAILABLE) &&
                    onRequestSystemSpeechFallback != null
                ) {
                    onErrorMessage(formatSpeechError(error))
                    onRequestSystemSpeechFallback.invoke()
                    return
                }

                val recoverable = error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                if (keepListeningAfterSpeech && recoverable) {
                    scheduleRestart(delayMs = 600L, isContinuous = true)
                    return
                }

                if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                    destroyRecognizer()
                }
                if (error != SpeechRecognizer.ERROR_CLIENT) {
                    onErrorMessage(formatSpeechError(error))
                }
            }

            override fun onResults(results: Bundle?) {
                deliveredResultForSession = true
                disconnectRetryCount = 0
                _isListening.value = false
                _rmsLevel.value = 0f
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val transcript = matches?.firstOrNull().orEmpty().trim()
                _partialTranscript.value = ""
                if (transcript.isNotBlank()) {
                    onFinalTranscript(transcript)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                _partialTranscript.value = partial
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        speechRecognizer = recognizer
        return recognizer
    }

    private fun scheduleRestart(delayMs: Long, isContinuous: Boolean) {
        cancelPendingRestart()
        val runnable = Runnable {
            if (!userStoppedExplicitly && !_isSpeaking.value) {
                startListeningInternal(currentLanguage, isContinuous, resetRetry = false)
            }
        }
        pendingRestartRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelPendingRestart() {
        pendingRestartRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingRestartRunnable = null
    }

    fun startListening(language: AssistantLanguage = currentLanguage, isContinuous: Boolean = false) {
        startListeningInternal(language, isContinuous, resetRetry = true)
    }

    private fun startListeningInternal(
        language: AssistantLanguage,
        isContinuous: Boolean,
        resetRetry: Boolean
    ) {
        currentLanguage = language
        userStoppedExplicitly = false
        keepListeningAfterSpeech = isContinuous
        deliveredResultForSession = false
        if (resetRetry) disconnectRetryCount = 0
        cancelPendingRestart()

        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                if (onRequestSystemSpeechFallback != null) {
                    onRequestSystemSpeechFallback.invoke()
                } else {
                    onErrorMessage("Speech recognition is not available on this device. Install/update Google Speech Services.")
                }
                return@post
            }

            stopSpeaking()

            try {
                val recognizer = ensureRecognizer()
                try {
                    recognizer.cancel()
                } catch (_: Exception) {
                }
                recognizer.startListening(buildSpeechIntent(language))
                _isListening.value = true
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start SpeechRecognizer", e)
                destroyRecognizer()
                _isListening.value = false
                if (onRequestSystemSpeechFallback != null) {
                    onRequestSystemSpeechFallback.invoke()
                } else {
                    onErrorMessage("Could not start microphone listener: ${e.localizedMessage}")
                }
            }
        }
    }

    companion object {
        const val ERROR_TOO_MANY_REQUESTS = 10
        const val ERROR_SERVER_DISCONNECTED = 11
        const val ERROR_LANGUAGE_NOT_SUPPORTED = 12
        const val ERROR_LANGUAGE_UNAVAILABLE = 13
        const val ERROR_CANNOT_CHECK_SUPPORT = 14

        fun formatSpeechError(error: Int): String = when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Close other mic apps and try again."
            SpeechRecognizer.ERROR_CLIENT -> "Speech client stopped."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
            SpeechRecognizer.ERROR_NETWORK -> "Network error during speech recognition."
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech network timeout. Check internet connection."
            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Please try speaking again."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Wait a second and try again."
            SpeechRecognizer.ERROR_SERVER -> "Speech server error. Try again shortly."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
            ERROR_TOO_MANY_REQUESTS -> "Too many voice requests. Please wait a moment."
            ERROR_SERVER_DISCONNECTED -> "Speech service disconnected (11). Update 'Speech Services by Google' or use voice popup."
            ERROR_LANGUAGE_NOT_SUPPORTED -> "Selected language is not supported by device speech engine."
            ERROR_LANGUAGE_UNAVAILABLE -> "Speech language pack not downloaded yet. Opening Google voice input."
            ERROR_CANNOT_CHECK_SUPPORT -> "Could not verify speech language support."
            else -> "Speech error ($error)."
        }
    }

    fun stopListening() {
        userStoppedExplicitly = true
        keepListeningAfterSpeech = false
        cancelPendingRestart()
        mainHandler.post {
            _isListening.value = false
            _rmsLevel.value = 0f
            _partialTranscript.value = ""
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping recognizer", e)
            }
        }
    }

    fun speak(text: String, resumeListeningAfter: Boolean = false) {
        if (!isTtsReady || text.isBlank()) return
        val sanitized = text
            .replace(Regex("[*#`_]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(1500)
        if (sanitized.isBlank()) return

        keepListeningAfterSpeech = resumeListeningAfter
        mainHandler.post {
            try {
                val utteranceId = UUID.randomUUID().toString()
                textToSpeech?.speak(sanitized, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            } catch (e: Exception) {
                Log.e(TAG, "TTS speak failed", e)
            }
        }
    }

    fun stopSpeaking() {
        mainHandler.post {
            _isSpeaking.value = false
            _rmsLevel.value = 0f
            try {
                textToSpeech?.stop()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping TTS", e)
            }
        }
    }

    fun stopAll() {
        stopListening()
        stopSpeaking()
    }

    private fun destroyRecognizer() {
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        }
        speechRecognizer = null
    }

    fun release() {
        stopAll()
        try {
            textToSpeech?.shutdown()
        } catch (_: Exception) {
        }
        textToSpeech = null
    }
}

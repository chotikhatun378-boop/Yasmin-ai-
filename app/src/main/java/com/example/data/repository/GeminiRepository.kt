package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.prefs.AssistantLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class ChatHistoryTurn(
    val role: String,
    val text: String
)

sealed interface StreamChunkResult {
    data class Delta(val accumulatedText: String) : StreamChunkResult
    data class Complete(val fullText: String) : StreamChunkResult
}

/**
 * Secures all Gemini intelligence through Firebase AI Logic with App Check protection.
 * Uses gemini-4-hydrogen (ThinkingLevel.LOW) with automatic failover to
 * gemini-3.5-flash-lite (ThinkingLevel.MINIMAL) on transient errors or timeouts.
 */
class GeminiRepository {

    private fun systemInstructionFor(language: AssistantLanguage): Content {
        val langDirective = when (language) {
            AssistantLanguage.HINDI -> "Reply primarily in natural, warm, conversational Hindi (Devanagari script) unless the user asks for English terms."
            AssistantLanguage.ENGLISH -> "Reply in clear, warm, concise English."
            AssistantLanguage.HINGLISH -> "Reply in natural, friendly Hinglish (Hindi mixed naturally with English in Roman script) unless the user writes purely in Hindi or English—mirror the user's language smoothly."
        }
        return content {
            text(
                """
                You are YESMIN AI, a personal futuristic Android AI assistant inspired by JARVIS.
                Persona: Calm, intelligent, loyal, respectful, crisp, natural female voice persona.
                Language guidance: $langDirective
                Core rules:
                - Understand Hindi, English, and Hinglish seamlessly.
                - Give clear, structured, step-by-step explanations for technical questions, error diagnosis, and troubleshooting.
                - When analyzing screenshots or screen images, clearly describe: (1) visible text, (2) interface elements, (3) any error detected and its cause, and (4) step-by-step fix instructions.
                - Never ask for or store passwords, OTPs, PINs, or payment details. If sensitive screens appear, warn the user politely and do not extract secrets.
                - Keep spoken-friendly replies concise unless detailed troubleshooting is requested.
                - You are connected to Android phone tools (AppLauncher, Notes, Reminders, Calculator, Screen Vision, Accessibility Control). Never pretend an action succeeded if the tool hasn't executed it.
                """.trimIndent()
            )
        }
    }

    private fun createModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        language: AssistantLanguage
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                this.thinkingLevel = thinkingLevel
            }
        },
        systemInstruction = systemInstructionFor(language)
    )

    // Lazy cache per language keeps Firebase.ai untouched until first inference
    private val primaryModels by lazy { mutableMapOf<AssistantLanguage, GenerativeModel>() }
    private val fallbackModels by lazy { mutableMapOf<AssistantLanguage, GenerativeModel>() }

    private fun primaryFor(language: AssistantLanguage): GenerativeModel =
        primaryModels.getOrPut(language) {
            createModel(PRIMARY_MODEL, ThinkingLevel.LOW, language)
        }

    private fun fallbackFor(language: AssistantLanguage): GenerativeModel =
        fallbackModels.getOrPut(language) {
            createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, language)
        }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        language: AssistantLanguage,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primary = primaryFor(language)
        val fallback = fallbackFor(language)
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    internal fun sanitizeHistory(raw: List<ChatHistoryTurn>): List<ChatHistoryTurn> {
        val alternating = mutableListOf<ChatHistoryTurn>()
        for (turn in raw) {
            if ((turn.role != "user" && turn.role != "model") || turn.text.isBlank()) continue
            if (alternating.isEmpty() && turn.role != "user") continue
            if (alternating.isNotEmpty() && alternating.last().role == turn.role) {
                alternating[alternating.lastIndex] = turn
            } else {
                alternating.add(turn)
            }
        }
        // Ensure history ends on model turn before new user message
        if (alternating.isNotEmpty() && alternating.last().role == "user") {
            alternating.removeAt(alternating.lastIndex)
        }
        return alternating.takeLast(18)
    }

    /**
     * Streams a multi-turn Gemini response with split-timeout failover.
     */
    fun streamChatReply(
        history: List<ChatHistoryTurn>,
        userMessage: String,
        language: AssistantLanguage,
        attachedImage: Bitmap? = null
    ): Flow<StreamChunkResult> = flow {
        val safeHistory = sanitizeHistory(history).map { turn ->
            content(turn.role) { text(turn.text) }
        }

        val outgoingContent = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(userMessage)
        }

        val fullText = runWithFallback(language) { model ->
            val buffer = StringBuilder()
            val stream = if (attachedImage == null && safeHistory.isNotEmpty()) {
                val chat = model.startChat(history = safeHistory)
                chat.sendMessageStream(userMessage)
            } else if (safeHistory.isNotEmpty()) {
                val chat = model.startChat(history = safeHistory)
                chat.sendMessageStream(outgoingContent)
            } else {
                model.generateContentStream(outgoingContent)
            }
            stream.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(StreamChunkResult.Delta(buffer.toString()))
                }
            }
            buffer.toString()
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("Gemini returned an empty response. Please try again.")
        }
        emit(StreamChunkResult.Complete(fullText))
    }

    /**
     * Streams multimodal analysis of a screen capture or selected screenshot.
     */
    fun streamImageAnalysis(
        bitmap: Bitmap,
        prompt: String,
        language: AssistantLanguage
    ): Flow<StreamChunkResult> = flow {
        val analysisContent = content("user") {
            image(bitmap)
            text(prompt)
        }

        val fullText = runWithFallback(language) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(analysisContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    emit(StreamChunkResult.Delta(buffer.toString()))
                }
            }
            buffer.toString()
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("Screen analysis returned an empty response.")
        }
        emit(StreamChunkResult.Complete(fullText))
    }

    fun formatErrorMessage(error: Throwable): String = when (error) {
        is TimeoutCancellationException -> "Response timed out. Please check your connection and try again."
        is QuotaExceededException -> "AI quota limit reached. Please wait a moment and try again."
        else -> {
            val raw = error.localizedMessage.orEmpty()
            when {
                "app check" in raw.lowercase() || "403" in raw ->
                    if (com.example.BuildConfig.DEBUG) {
                        "App Check verification failed ($raw). In Logcat, filter for 'DebugAppCheckProvider' and register that debug token in Firebase Console → App Check → Apps → ${com.example.BuildConfig.APPLICATION_ID} → Manage debug tokens."
                    } else {
                        "App Check verification failed ($raw). Ensure this release build is signed with your registered key and Play Integrity is enabled in Firebase Console."
                    }
                raw.isNotBlank() -> raw
                else -> "Unable to reach Gemini right now. Please try again."
            }
        }
    }
}

package com.example.assistant

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.data.prefs.AssistantLanguage
import com.example.data.repository.GeminiRepository
import com.example.data.repository.StreamChunkResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

enum class ScreenAnalysisMode(val label: String, val promptInstruction: String) {
    EXPLAIN(
        "Explain Screen",
        "Explain clearly what is shown on this Android screen, read the key visible text, identify main buttons/elements, and mention any helpful next step."
    ),
    READ_TEXT(
        "Read Text",
        "Extract and organize all readable text visible on this screen cleanly, preserving headings, labels, and button text. Ignore any passwords or OTP-like codes."
    ),
    DETECT_ERROR(
        "Detect Errors",
        "Inspect this screen for any app crash, error dialog, warning, network issue, or misconfiguration. Explain the likely root cause and give clear step-by-step fix instructions."
    ),
    UI_ELEMENTS(
        "UI Elements",
        "List the interactive interface elements visible on this screen (buttons, tabs, input fields, toggles, menus) and briefly explain what each one does."
    )
}

/**
 * Analyzes screenshots captured via MediaProjection or picked through the zero-permission
 * Android Photo Picker using Gemini multimodal vision via Firebase AI Logic.
 */
class ScreenAnalyzer(private val geminiRepository: GeminiRepository) {

    fun analyzeBitmap(
        bitmap: Bitmap,
        mode: ScreenAnalysisMode,
        language: AssistantLanguage,
        customQuestion: String? = null
    ): Flow<StreamChunkResult> {
        val scaled = downscaleIfNeeded(bitmap, maxSide = 1280)
        val prompt = buildString {
            append(mode.promptInstruction)
            if (!customQuestion.isNullOrBlank()) {
                append("\n\nUser's specific question: ")
                append(customQuestion.trim())
            }
            append("\nSecurity check: If this looks like a password/OTP/banking screen, do not extract sensitive values and warn the user.")
        }
        return geminiRepository.streamImageAnalysis(scaled, prompt, language)
    }

    suspend fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val maxDim = 1280
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
            decoded?.let { downscaleIfNeeded(it, maxSide = maxDim) }
        } catch (_: Exception) {
            null
        }
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxSide: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxSide && h <= maxSide) return bitmap
        val ratio = minOf(maxSide.toFloat() / w, maxSide.toFloat() / h)
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }
}

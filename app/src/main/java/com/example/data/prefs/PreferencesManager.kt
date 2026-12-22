package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.yesminDataStore by preferencesDataStore(name = "yesmin_preferences")

enum class AssistantLanguage(val code: String, val label: String, val speechLocale: String) {
    HINGLISH("hinglish", "Hinglish", "en-IN"),
    HINDI("hindi", "Hindi", "hi-IN"),
    ENGLISH("english", "English", "en-US");

    companion object {
        fun fromCode(code: String?): AssistantLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: HINGLISH
    }
}

data class UserPreferences(
    val language: AssistantLanguage = AssistantLanguage.HINGLISH,
    val autoSpeakReplies: Boolean = true,
    val continuousMode: Boolean = false,
    val wakePhraseMode: Boolean = false,
    val preferredVoiceName: String = "",
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.08f
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("assistant_language")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        val CONTINUOUS_MODE = booleanPreferencesKey("continuous_mode")
        val WAKE_PHRASE_MODE = booleanPreferencesKey("wake_phrase_mode")
        val PREFERRED_VOICE = stringPreferencesKey("preferred_voice_name")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
    }

    val preferencesFlow: Flow<UserPreferences> = context.yesminDataStore.data.map { prefs ->
        UserPreferences(
            language = AssistantLanguage.fromCode(prefs[Keys.LANGUAGE]),
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: true,
            continuousMode = prefs[Keys.CONTINUOUS_MODE] ?: false,
            wakePhraseMode = prefs[Keys.WAKE_PHRASE_MODE] ?: false,
            preferredVoiceName = prefs[Keys.PREFERRED_VOICE].orEmpty(),
            speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
            speechPitch = prefs[Keys.SPEECH_PITCH] ?: 1.08f
        )
    }

    suspend fun setLanguage(language: AssistantLanguage) {
        context.yesminDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.yesminDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setContinuousMode(enabled: Boolean) {
        context.yesminDataStore.edit { it[Keys.CONTINUOUS_MODE] = enabled }
    }

    suspend fun setWakePhraseMode(enabled: Boolean) {
        context.yesminDataStore.edit { it[Keys.WAKE_PHRASE_MODE] = enabled }
    }

    suspend fun setPreferredVoice(voiceName: String) {
        context.yesminDataStore.edit { it[Keys.PREFERRED_VOICE] = voiceName }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.yesminDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.8f) }
    }

    suspend fun setSpeechPitch(pitch: Float) {
        context.yesminDataStore.edit { it[Keys.SPEECH_PITCH] = pitch.coerceIn(0.7f, 1.5f) }
    }
}

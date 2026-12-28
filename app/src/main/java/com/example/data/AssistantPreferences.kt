package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.velaDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vela_preferences"
)

data class AssistantPreferences(
    val onlineAiEnabled: Boolean = true,
    val preferOfflineSpeech: Boolean = false,
    val ttsEnabled: Boolean = true,
    val speechRate: Float = 1.0f,
    val continuousWakeEnabled: Boolean = false,
    val wakeSensitivity: Float = 0.65f,
    val hapticsEnabled: Boolean = true,
    val setupBannerDismissed: Boolean = false,
    val autoSendMessages: Boolean = true,
    val runInBackground: Boolean = true
)

class AssistantPreferencesStore(private val context: Context) {

    private object Keys {
        val ONLINE_AI_ENABLED = booleanPreferencesKey("online_ai_enabled")
        val PREFER_OFFLINE_SPEECH = booleanPreferencesKey("prefer_offline_speech")
        val TTS_ENABLED = booleanPreferencesKey("tts_enabled")
        val SPEECH_RATE = floatPreferencesKey("speech_rate")
        val CONTINUOUS_WAKE_ENABLED = booleanPreferencesKey("continuous_wake_enabled")
        val WAKE_SENSITIVITY = floatPreferencesKey("wake_sensitivity")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val SETUP_BANNER_DISMISSED = booleanPreferencesKey("setup_banner_dismissed")
        val AUTO_SEND_MESSAGES = booleanPreferencesKey("auto_send_messages")
        val RUN_IN_BACKGROUND = booleanPreferencesKey("run_in_background")
    }

    val preferencesFlow: Flow<AssistantPreferences> = context.velaDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs ->
            AssistantPreferences(
                onlineAiEnabled = prefs[Keys.ONLINE_AI_ENABLED] ?: true,
                preferOfflineSpeech = prefs[Keys.PREFER_OFFLINE_SPEECH] ?: false,
                ttsEnabled = prefs[Keys.TTS_ENABLED] ?: true,
                speechRate = prefs[Keys.SPEECH_RATE] ?: 1.0f,
                continuousWakeEnabled = prefs[Keys.CONTINUOUS_WAKE_ENABLED] ?: false,
                wakeSensitivity = prefs[Keys.WAKE_SENSITIVITY] ?: 0.65f,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                setupBannerDismissed = prefs[Keys.SETUP_BANNER_DISMISSED] ?: false,
                autoSendMessages = prefs[Keys.AUTO_SEND_MESSAGES] ?: true,
                runInBackground = prefs[Keys.RUN_IN_BACKGROUND] ?: true
            )
        }

    suspend fun setOnlineAiEnabled(enabled: Boolean) {
        context.velaDataStore.edit { it[Keys.ONLINE_AI_ENABLED] = enabled }
    }

    suspend fun setPreferOfflineSpeech(prefer: Boolean) {
        context.velaDataStore.edit { it[Keys.PREFER_OFFLINE_SPEECH] = prefer }
    }

    suspend fun setTtsEnabled(enabled: Boolean) {
        context.velaDataStore.edit { it[Keys.TTS_ENABLED] = enabled }
    }

    suspend fun setSpeechRate(rate: Float) {
        context.velaDataStore.edit { it[Keys.SPEECH_RATE] = rate.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setContinuousWakeEnabled(enabled: Boolean) {
        context.velaDataStore.edit { it[Keys.CONTINUOUS_WAKE_ENABLED] = enabled }
    }

    suspend fun setWakeSensitivity(sensitivity: Float) {
        context.velaDataStore.edit { it[Keys.WAKE_SENSITIVITY] = sensitivity.coerceIn(0.2f, 1.0f) }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.velaDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setSetupBannerDismissed(dismissed: Boolean) {
        context.velaDataStore.edit { it[Keys.SETUP_BANNER_DISMISSED] = dismissed }
    }

    suspend fun setAutoSendMessages(enabled: Boolean) {
        context.velaDataStore.edit { it[Keys.AUTO_SEND_MESSAGES] = enabled }
    }

    suspend fun setRunInBackground(enabled: Boolean) {
        context.velaDataStore.edit { it[Keys.RUN_IN_BACKGROUND] = enabled }
    }
}

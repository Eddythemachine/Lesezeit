package com.example.services.tts

import com.example.data.preferences.UserPreferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class SpeechSettings(
    val speed: Float = 1.0f,
    val continuousReading: Boolean = true,
    val sentenceHighlighting: Boolean = true,
)

class SpeechSettingsRepository(private val dataStore: UserPreferencesDataStore) {
    val settingsFlow: Flow<SpeechSettings> = dataStore.preferencesFlow.map { prefs ->
        SpeechSettings(
            speed = prefs.ttsSpeed,
            continuousReading = prefs.continuousReading,
            sentenceHighlighting = prefs.sentenceHighlighting,
        )
    }

    suspend fun setSpeed(speed: Float) = dataStore.setTtsSpeed(speed)
    suspend fun setContinuousReading(enabled: Boolean) = dataStore.setContinuousReading(enabled)
    suspend fun setSentenceHighlighting(enabled: Boolean) = dataStore.setSentenceHighlighting(enabled)

    companion object {
        val SUPPORTED_SPEEDS = listOf(0.6f, 0.8f, 1.0f, 1.2f, 1.5f, 2.0f)
    }
}

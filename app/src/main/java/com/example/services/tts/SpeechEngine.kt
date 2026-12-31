package com.example.services.tts

import kotlinx.coroutines.flow.StateFlow

enum class SpeechEngineState {
    IDLE,
    INITIALIZING,
    SYNTHESIZING,
    PLAYING,
    PAUSED,
    UNAVAILABLE,
    ERROR,
}

data class SpeechStatus(
    val engineState: SpeechEngineState = SpeechEngineState.IDLE,
    val currentSentenceIndex: Int = -1,
    val totalSentences: Int = 0,
    val currentText: String = "",
    val playbackSpeed: Float = 1.0f,
    val modelReady: Boolean = false,
    val nativeLibraryLoaded: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

interface SpeechEngine {
    val engineName: String
    val status: StateFlow<SpeechStatus>

    suspend fun initialize(): Result<Unit>
    suspend fun speakSentence(text: String, sentenceIndex: Int, totalSentences: Int): Result<Unit>
    suspend fun speakWord(word: String): Result<Unit>
    fun pause()
    fun resume()
    fun stop()
    fun setSpeed(speed: Float)
    fun release()
}

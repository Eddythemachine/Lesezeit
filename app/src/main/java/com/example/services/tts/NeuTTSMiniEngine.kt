package com.example.services.tts

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Local offline German neural TTS implementation backed by Neuphonic's NeuTTS Mini 1
 * (`neuphonic/neutts-mini-1`) through [NativeNeuTTSBridge] and [SpeechPlaybackManager].
 *
 * Strictly zero cloud TTS fallback and zero fake audio output. If the native `libneutts.so`
 * runtime or Q8_0 GGUF model files are not installed, reports the exact missing prerequisite.
 */
class NeuTTSMiniEngine(
    private val modelManager: TTSModelManager,
    private val playbackManager: SpeechPlaybackManager,
) : SpeechEngine {

    override val engineName: String = "NeuTTS Mini 1 (Local GGUF)"

    private val _status = MutableStateFlow(SpeechStatus())
    override val status: StateFlow<SpeechStatus> = _status.asStateFlow()

    private val stopRequested = AtomicBoolean(false)
    @Volatile
    private var modelOpen = false

    override suspend fun initialize(): Result<Unit> = withContext(Dispatchers.IO) {
        modelManager.refreshStatus()
        val mStatus = modelManager.status.value
        val hasRuntime = NativeNeuTTSBridge.hasNativeRuntime()

        if (!mStatus.backboneInstalled || !mStatus.decoderInstalled) {
            val msg = "NeuTTS Mini 1 Q8_0 model files are not installed yet. Open German Neural Voice setup to download or import them."
            _status.value = _status.value.copy(
                engineState = SpeechEngineState.UNAVAILABLE,
                modelReady = false,
                nativeLibraryLoaded = hasRuntime,
                statusMessage = msg,
                errorMessage = null,
            )
            return@withContext Result.failure(IllegalStateException(msg))
        }

        if (!hasRuntime) {
            val msg = "Model files are verified, but native libneutts.so is not linked in this build. Add neutts.aar to app/libs and rebuild."
            _status.value = _status.value.copy(
                engineState = SpeechEngineState.UNAVAILABLE,
                modelReady = false,
                nativeLibraryLoaded = false,
                statusMessage = msg,
                errorMessage = null,
            )
            return@withContext Result.failure(IllegalStateException(msg))
        }

        _status.value = _status.value.copy(
            engineState = SpeechEngineState.INITIALIZING,
            statusMessage = "Loading NeuTTS Mini 1 into memory…",
            errorMessage = null,
        )

        val cores = Runtime.getRuntime().availableProcessors().coerceIn(2, 6)
        val ok = try {
            val (dataDir, voice) = modelManager.prepareRuntimeFiles()
            NativeNeuTTSBridge.openModel(
                backbonePath = mStatus.backbonePath!!,
                decoderPath = mStatus.decoderPath!!,
                dataDir = dataDir.absolutePath,
                voicePath = voice.absolutePath,
                transcript = TTSModelManager.VOICE_TRANSCRIPT,
                language = "de",
                numThreads = cores,
            )
        } catch (e: java.io.IOException) {
            android.util.Log.e("NeuTTS", "Missing speech files in the app", e)
            false
        }
        modelOpen = ok
        if (ok) {
            _status.value = _status.value.copy(
                engineState = SpeechEngineState.IDLE,
                modelReady = true,
                nativeLibraryLoaded = true,
                statusMessage = "NeuTTS Mini 1 ready offline.",
                errorMessage = null,
            )
            Result.success(Unit)
        } else {
            val err = "Failed to initialize NeuTTS Mini 1 native runtime. Check device memory and model integrity."
            _status.value = _status.value.copy(
                engineState = SpeechEngineState.ERROR,
                modelReady = false,
                nativeLibraryLoaded = true,
                errorMessage = err,
            )
            Result.failure(IllegalStateException(err))
        }
    }

    override suspend fun speakSentence(
        text: String,
        sentenceIndex: Int,
        totalSentences: Int,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!modelOpen) {
            val initRes = initialize()
            if (initRes.isFailure) return@withContext initRes
        }

        stopRequested.set(false)
        _status.value = _status.value.copy(
            engineState = SpeechEngineState.SYNTHESIZING,
            currentSentenceIndex = sentenceIndex,
            totalSentences = totalSentences,
            currentText = text,
            errorMessage = null,
        )

        return@withContext try {
            val ok = NativeNeuTTSBridge.synthesizeStream(
                text = text,
                langCode = "de",
                callback = object : NativeNeuTTSBridge.PcmChunkCallback {
                    override fun onPcmChunk(pcmSamples: ShortArray, sampleRate: Int): Boolean {
                        if (stopRequested.get()) return false
                        if (_status.value.engineState != SpeechEngineState.PLAYING) {
                            _status.value = _status.value.copy(engineState = SpeechEngineState.PLAYING)
                        }
                        return playbackManager.writePcmChunk(pcmSamples, sampleRate)
                    }
                },
            )
            if (stopRequested.get()) {
                _status.value = _status.value.copy(engineState = SpeechEngineState.IDLE)
                Result.success(Unit)
            } else if (ok) {
                _status.value = _status.value.copy(engineState = SpeechEngineState.IDLE)
                Result.success(Unit)
            } else {
                val err = "Local synthesis failed for the current sentence."
                _status.value = _status.value.copy(engineState = SpeechEngineState.ERROR, errorMessage = err)
                Result.failure(IllegalStateException(err))
            }
        } catch (e: CancellationException) {
            stop()
            throw e
        } catch (e: Exception) {
            val err = e.localizedMessage ?: "Audio synthesis error."
            _status.value = _status.value.copy(engineState = SpeechEngineState.ERROR, errorMessage = err)
            Result.failure(e)
        }
    }

    override suspend fun speakWord(word: String): Result<Unit> {
        return speakSentence(word, sentenceIndex = -1, totalSentences = 1)
    }

    override fun pause() {
        playbackManager.pause()
        if (_status.value.engineState == SpeechEngineState.PLAYING) {
            _status.value = _status.value.copy(engineState = SpeechEngineState.PAUSED)
        }
    }

    override fun resume() {
        playbackManager.resume()
        if (_status.value.engineState == SpeechEngineState.PAUSED) {
            _status.value = _status.value.copy(engineState = SpeechEngineState.PLAYING)
        }
    }

    override fun stop() {
        stopRequested.set(true)
        playbackManager.stop()
        if (_status.value.engineState in setOf(SpeechEngineState.PLAYING, SpeechEngineState.PAUSED, SpeechEngineState.SYNTHESIZING)) {
            _status.value = _status.value.copy(engineState = SpeechEngineState.IDLE)
        }
    }

    override fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.6f, 2.0f)
        playbackManager.setSpeed(clamped)
        _status.value = _status.value.copy(playbackSpeed = clamped)
    }

    override fun release() {
        stop()
        playbackManager.release()
        NativeNeuTTSBridge.closeModel()
        modelOpen = false
        _status.value = _status.value.copy(
            engineState = SpeechEngineState.IDLE,
            modelReady = false,
        )
    }
}

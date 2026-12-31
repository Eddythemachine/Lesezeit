package com.example.services.tts

/**
 * JNI bridge to `app/src/main/cpp/neutts_jni.cpp` wrapping the official Neuphonic
 * NeuTTS C runtime (`neutts.h` from https://github.com/neuphonic/neutts).
 *
 * Gracefully detects whether `libneutts_jni.so` + `libneutts.so` have been built
 * and bundled for the current device ABI without crashing on unsupported hardware.
 */
object NativeNeuTTSBridge {

    interface PcmChunkCallback {
        /** Return true to continue synthesis, false to cancel early. */
        fun onPcmChunk(pcmSamples: ShortArray, sampleRate: Int): Boolean
    }

    val isJniLibraryLoaded: Boolean by lazy {
        try {
            System.loadLibrary("neutts_jni")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun hasNativeRuntime(): Boolean = isJniLibraryLoaded

    fun openModel(
        backbonePath: String,
        decoderPath: String,
        dataDir: String,
        voicePath: String,
        transcript: String,
        language: String,
        numThreads: Int,
    ): Boolean {
        if (!isJniLibraryLoaded) return false
        return nativeOpenModel(backbonePath, decoderPath, dataDir, voicePath, transcript, language, numThreads)
    }

    fun synthesizeStream(text: String, langCode: String, callback: PcmChunkCallback): Boolean {
        if (!isJniLibraryLoaded) return false
        return nativeSynthesizeStream(text.toByteArray(Charsets.UTF_8), langCode, callback)
    }

    fun closeModel() {
        if (!isJniLibraryLoaded) return
        try {
            nativeCloseModel()
        } catch (_: UnsatisfiedLinkError) {
            // Ignore during teardown
        }
    }

    private external fun nativeOpenModel(
        backbonePath: String,
        decoderPath: String,
        dataDir: String,
        voicePath: String,
        transcript: String,
        language: String,
        numThreads: Int,
    ): Boolean
    private external fun nativeSynthesizeStream(utf8Text: ByteArray, langCode: String, callback: PcmChunkCallback): Boolean
    private external fun nativeCloseModel()
}

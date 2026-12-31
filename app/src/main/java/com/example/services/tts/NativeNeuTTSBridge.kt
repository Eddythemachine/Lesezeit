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

    fun hasNativeRuntime(): Boolean {
        if (!isJniLibraryLoaded) return false
        return try {
            nativeHasLibNeuTTS()
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    fun openModel(backbonePath: String, decoderPath: String, numThreads: Int): Boolean {
        if (!isJniLibraryLoaded) return false
        return try {
            nativeOpenModel(backbonePath, decoderPath, numThreads)
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    fun synthesizeStream(text: String, langCode: String, callback: PcmChunkCallback): Boolean {
        if (!isJniLibraryLoaded) return false
        return try {
            nativeSynthesizeStream(text, langCode, callback)
        } catch (_: UnsatisfiedLinkError) {
            false
        }
    }

    fun closeModel() {
        if (!isJniLibraryLoaded) return
        try {
            nativeCloseModel()
        } catch (_: UnsatisfiedLinkError) {
            // Ignore during teardown
        }
    }

    private external fun nativeHasLibNeuTTS(): Boolean
    private external fun nativeOpenModel(backbonePath: String, decoderPath: String, numThreads: Int): Boolean
    private external fun nativeSynthesizeStream(text: String, langCode: String, callback: PcmChunkCallback): Boolean
    private external fun nativeCloseModel()
}

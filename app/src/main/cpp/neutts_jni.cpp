#include <jni.h>
#include <android/log.h>
#include <algorithm>
#include <cmath>
#include <cstdint>
#include <mutex>
#include <string>
#include <vector>

#include "neutts.h"

#define LOG_TAG "NeuTTSJni"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

namespace {
std::mutex g_engine_mutex;
#if HAS_LIBNEUTTS
neutts_model *g_model = nullptr;
neutts_voice *g_voice = nullptr;
#endif

struct StreamState {
    JNIEnv *env;
    jobject callback;
    jmethodID on_chunk_method;
    jboolean cancelled;
};

#if HAS_LIBNEUTTS
int stream_trampoline(const float *pcm_chunk, size_t chunk_samples, int32_t sample_rate, void *user_data) {
    auto *state = static_cast<StreamState *>(user_data);
    if (!state || !state->env || !state->callback || !state->on_chunk_method) return 1;

    std::vector<int16_t> pcm16(chunk_samples);
    for (size_t i = 0; i < chunk_samples; ++i) {
        const float clamped = std::max(-1.0f, std::min(1.0f, pcm_chunk[i]));
        pcm16[i] = static_cast<int16_t>(std::lrintf(clamped * 32767.0f));
    }

    jshortArray array = state->env->NewShortArray(static_cast<jsize>(chunk_samples));
    if (!array) return 1;
    state->env->SetShortArrayRegion(array, 0, static_cast<jsize>(chunk_samples), pcm16.data());
    jboolean keep_going = state->env->CallBooleanMethod(state->callback, state->on_chunk_method, array, sample_rate);
    state->env->DeleteLocalRef(array);

    if (state->env->ExceptionCheck()) {
        state->env->ExceptionClear();
        return 1;
    }
    return keep_going ? 0 : 1;
}
#endif
} // namespace

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_example_services_tts_NativeNeuTTSBridge_nativeHasLibNeuTTS(JNIEnv *, jobject) {
#if HAS_LIBNEUTTS
    return JNI_TRUE;
#else
    return JNI_FALSE;
#endif
}

JNIEXPORT jboolean JNICALL
Java_com_example_services_tts_NativeNeuTTSBridge_nativeOpenModel(
    JNIEnv *env,
    jobject,
    jstring backbonePath,
    jstring decoderPath,
    jint numThreads
) {
#if HAS_LIBNEUTTS
    std::lock_guard<std::mutex> lock(g_engine_mutex);
    if (g_voice) {
        neutts_voice_close(g_voice);
        g_voice = nullptr;
    }
    if (g_model) {
        neutts_model_close(g_model);
        g_model = nullptr;
    }

    const char *backbone = env->GetStringUTFChars(backbonePath, nullptr);
    const char *decoder = env->GetStringUTFChars(decoderPath, nullptr);
    g_model = neutts_model_open(backbone, decoder, numThreads > 0 ? numThreads : 4);
    env->ReleaseStringUTFChars(backbonePath, backbone);
    env->ReleaseStringUTFChars(decoderPath, decoder);

    if (!g_model) {
        LOGE("neutts_model_open failed");
        return JNI_FALSE;
    }
    g_voice = neutts_voice_open(g_model, "default_de", "");
    LOGI("NeuTTS Mini 1 model loaded successfully");
    return g_voice != nullptr ? JNI_TRUE : JNI_FALSE;
#else
    (void)env; (void)backbonePath; (void)decoderPath; (void)numThreads;
    LOGW("libneutts.so not linked in this build; native synthesis unavailable");
    return JNI_FALSE;
#endif
}

JNIEXPORT jboolean JNICALL
Java_com_example_services_tts_NativeNeuTTSBridge_nativeSynthesizeStream(
    JNIEnv *env,
    jobject,
    jstring text,
    jstring langCode,
    jobject callback
) {
#if HAS_LIBNEUTTS
    std::lock_guard<std::mutex> lock(g_engine_mutex);
    if (!g_model || !g_voice) {
        LOGE("Model not initialized");
        return JNI_FALSE;
    }

    jclass cbClass = env->GetObjectClass(callback);
    jmethodID onChunk = env->GetMethodID(cbClass, "onPcmChunk", "([SI)Z");
    if (!onChunk) {
        LOGE("Missing onPcmChunk([SI)Z callback");
        return JNI_FALSE;
    }

    StreamState state{env, callback, onChunk, JNI_FALSE};
    const char *cText = env->GetStringUTFChars(text, nullptr);
    const char *cLang = env->GetStringUTFChars(langCode, nullptr);
    const int rc = neutts_synthesize_stream(g_model, g_voice, cText, cLang, stream_trampoline, &state);
    env->ReleaseStringUTFChars(text, cText);
    env->ReleaseStringUTFChars(langCode, cLang);
    return rc == 0 ? JNI_TRUE : JNI_FALSE;
#else
    (void)env; (void)text; (void)langCode; (void)callback;
    return JNI_FALSE;
#endif
}

JNIEXPORT void JNICALL
Java_com_example_services_tts_NativeNeuTTSBridge_nativeCloseModel(JNIEnv *, jobject) {
#if HAS_LIBNEUTTS
    std::lock_guard<std::mutex> lock(g_engine_mutex);
    if (g_voice) {
        neutts_voice_close(g_voice);
        g_voice = nullptr;
    }
    if (g_model) {
        neutts_model_close(g_model);
        g_model = nullptr;
    }
#endif
}

} // extern "C"

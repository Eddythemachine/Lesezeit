#pragma once

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

// Matches the official Neuphonic NeuTTS C runtime API (`neutts.h` in github.com/neuphonic/neutts).
// Handles Q8_0 GGUF backbone + decoder synthesis and optional streaming callbacks with word timings.

typedef struct neutts_model neutts_model;
typedef struct neutts_voice neutts_voice;

typedef struct neutts_word_timing {
    const char *word;
    float start_sec;
    float end_sec;
} neutts_word_timing;

typedef struct neutts_audio_result {
    float *samples;
    size_t sample_count;
    int32_t sample_rate;
    neutts_word_timing *words;
    size_t word_count;
} neutts_audio_result;

typedef int (*neutts_stream_callback)(
    const float *pcm_chunk,
    size_t chunk_samples,
    int32_t sample_rate,
    void *user_data
);

neutts_model *neutts_model_open(
    const char *backbone_gguf_path,
    const char *decoder_gguf_path,
    int32_t num_threads
);

void neutts_model_close(neutts_model *model);

neutts_voice *neutts_voice_open(
    neutts_model *model,
    const char *ref_codes_or_preset,
    const char *ref_text
);

void neutts_voice_close(neutts_voice *voice);

int neutts_synthesize(
    neutts_model *model,
    neutts_voice *voice,
    const char *text,
    const char *lang_code,
    neutts_audio_result *out_result
);

int neutts_synthesize_stream(
    neutts_model *model,
    neutts_voice *voice,
    const char *text,
    const char *lang_code,
    neutts_stream_callback callback,
    void *user_data
);

void neutts_audio_result_free(neutts_audio_result *result);

#ifdef __cplusplus
}
#endif

// JNI bridge to whisper.cpp (MIT, ggml-org). Original glue code.
// On-device only: small/base/tiny multilingual models bundled,
// audio never leaves the phone, nothing is logged here.
#include <jni.h>
#include <string>
#include <thread>
#include <algorithm>
#include <mutex>
#include "whisper.h"
#ifdef CRONCH_WHISPER_VULKAN
#include "ggml-backend.h"
#include "ggml.h"
#include <atomic>
#include <cstring>
// Only inspect the pinned engine's backend-selection status; never retain or
// emit a log line, audio, prompt, or transcript.
static std::atomic<bool> vk_selected{false};
static std::atomic<bool> vk_failed{false};
static void silent_log(enum ggml_log_level, const char *msg, void *) {
    if (msg == nullptr) return;
    if (std::strstr(msg, "whisper_backend_init_gpu: using Vulkan")) vk_selected = true;
    if (std::strstr(msg, "whisper_backend_init_gpu: failed to initialize")) vk_failed = true;
}
#endif

// Persistent context cache (1.1.7 live transcription): loading
// a 32-190 MB model per partial decode would lag seconds.
// One cached context keyed by model path; mutex serializes
// partial (tiny) and final (small/base) decodes. Switching
// models frees the old context first.
static std::mutex g_mutex;
static whisper_context *g_ctx = nullptr;
static std::string g_ctx_path;

static whisper_context *context_for(const char *path) {
    if (g_ctx != nullptr && g_ctx_path == path) return g_ctx;
    if (g_ctx != nullptr) { whisper_free(g_ctx); g_ctx = nullptr; }
    whisper_context_params cparams = whisper_context_default_params();
#ifdef CRONCH_WHISPER_VULKAN
    // Never initialize Vulkan in the IME process; this variant is loaded only
    // by the private worker. Require a real GPU-family device, not CPU Vulkan.
    vk_selected = false;
    vk_failed = false;
    whisper_log_set(silent_log, nullptr);
    ggml_log_set(silent_log, nullptr);
    bool found = false;
    for (size_t i = 0; i < ggml_backend_dev_count(); ++i) {
        const auto type = ggml_backend_dev_type(ggml_backend_dev_get(i));
        if (type == GGML_BACKEND_DEVICE_TYPE_GPU || type == GGML_BACKEND_DEVICE_TYPE_IGPU) {
            found = true; break;
        }
    }
    if (!found) return nullptr;
    cparams.use_gpu = true;
#else
    cparams.use_gpu = false;
#endif
    cparams.flash_attn = false;
    g_ctx = whisper_init_from_file_with_params(path, cparams);
#ifdef CRONCH_WHISPER_VULKAN
    if (g_ctx != nullptr && (!vk_selected || vk_failed)) {
        whisper_free(g_ctx); g_ctx = nullptr;
    }
#endif
    g_ctx_path = g_ctx != nullptr ? path : "";
    return g_ctx;
}

extern "C" JNIEXPORT jstring JNICALL
#ifdef CRONCH_WHISPER_VULKAN
Java_com_cronch_wpkeyboard_WhisperGpuNative_transcribe(
#else
Java_com_cronch_wpkeyboard_WhisperNative_transcribe(
#endif
        JNIEnv *env, jobject /*thiz*/, jstring modelPath,
        jfloatArray samples, jstring prompt, jstring language) {
#ifdef CRONCH_WHISPER_VULKAN
    try {
#endif
    std::lock_guard<std::mutex> lock(g_mutex);
    const char *path = env->GetStringUTFChars(modelPath, nullptr);
    if (path == nullptr) return nullptr;
    whisper_context *ctx = context_for(path);
    env->ReleaseStringUTFChars(modelPath, path);
    if (ctx == nullptr) return nullptr;

    jsize n = env->GetArrayLength(samples);
    jfloat *pcm = env->GetFloatArrayElements(samples, nullptr);
    if (pcm == nullptr) return nullptr;

    const char *promptChars = prompt != nullptr
        ? env->GetStringUTFChars(prompt, nullptr) : nullptr;

    whisper_full_params params =
        whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    unsigned cores = std::thread::hardware_concurrency();
    params.n_threads = (int) std::max(1u, std::min(4u, cores));
    const char *langChars = language != nullptr
        ? env->GetStringUTFChars(language, nullptr) : nullptr;
    params.language = langChars != nullptr ? langChars : "en";
    params.translate = false;
    params.no_timestamps = true;
    params.print_progress = false;
    params.print_realtime = false;
    params.print_timestamps = false;
    params.suppress_blank = true;
    params.suppress_nst = true;
    params.temperature = 0.0f;
    params.temperature_inc = 0.2f;
    params.no_speech_thold = 0.6f;
    params.initial_prompt = promptChars;
    params.carry_initial_prompt = true;

    int rc = whisper_full(ctx, params, pcm, (int) n);
    if (promptChars != nullptr) env->ReleaseStringUTFChars(prompt, promptChars);
    if (langChars != nullptr) env->ReleaseStringUTFChars(language, langChars);
    env->ReleaseFloatArrayElements(samples, pcm, JNI_ABORT);
    if (rc != 0) return nullptr;

    std::string out;
    const int segments = whisper_full_n_segments(ctx);
    for (int i = 0; i < segments; i++) {
        const char *text = whisper_full_get_segment_text(ctx, i);
        if (text != nullptr) out += text;
    }
    // Context stays cached for the next partial/final decode.
    return env->NewStringUTF(out.c_str());
#ifdef CRONCH_WHISPER_VULKAN
    } catch (...) {
        // Do not access a potentially damaged context again. The worker
        // treats any failure as terminal and falls back in the IME process.
        return nullptr;
    }
#endif
}

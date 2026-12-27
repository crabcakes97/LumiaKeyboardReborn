// Standalone, opt-in ADB benchmark for the upstream PUBLIC speech fixture.
// Never packaged in the APK or fed actual keyboard recordings. Reports only
// timing and a comparison digest, not audio, prompts or transcripts.
#include "whisper.h"
#include "ggml.h"
#include <algorithm>
#include <atomic>
#include <chrono>
#include <cstdint>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <fstream>
#include <string>
#include <thread>
#include <vector>

static std::atomic<bool> selected{false}, failed{false};
static void status_only(enum ggml_log_level, const char *msg, void *) {
    if (!msg) return;
    if (std::strstr(msg, "whisper_backend_init_gpu: using Vulkan")) selected = true;
    if (std::strstr(msg, "whisper_backend_init_gpu: failed to initialize")) failed = true;
}
using Clock = std::chrono::steady_clock;
static long long ms(Clock::time_point begin) {
    return std::chrono::duration_cast<std::chrono::milliseconds>(Clock::now()-begin).count();
}
int main(int argc, char **argv) {
    if (argc != 6 || std::strcmp(argv[1], "--public-fixture") != 0 ||
        (std::strcmp(argv[2], "cpu") && std::strcmp(argv[2], "gpu"))) {
        std::fprintf(stderr, "usage: cronchwhispervk_bench --public-fixture cpu|gpu MODEL PCM_F32LE RUNS\n"); return 2;
    }
    const bool gpu = !std::strcmp(argv[2], "gpu");
    int runs = std::atoi(argv[5]); if (runs < 1 || runs > 20) return 2;
    std::ifstream in(argv[4], std::ios::binary | std::ios::ate);
    auto size = in.tellg(); if (size <= 0 || size > 4*16000*60 || size % 4) return 2;
    std::vector<float> pcm(static_cast<size_t>(size)/4); in.seekg(0);
    if (!in.read(reinterpret_cast<char *>(pcm.data()), size)) return 2;
    whisper_log_set(status_only, nullptr); ggml_log_set(status_only, nullptr);
    auto cparams = whisper_context_default_params(); cparams.use_gpu = gpu; cparams.flash_attn = false;
    auto begin = Clock::now(); auto *ctx = whisper_init_from_file_with_params(argv[3], cparams);
    const auto init_ms = ms(begin);
    if (!ctx || (gpu && (!selected || failed))) { if (ctx) whisper_free(ctx); return 3; }
    std::printf("requested=%s selected=%s init_ms=%lld sample_count=%zu\n", gpu?"gpu":"cpu", selected?"Vulkan":"CPU", init_ms, pcm.size());
    auto p = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    p.n_threads = std::max(1u,std::min(4u,std::thread::hardware_concurrency()));
    p.language = "en"; p.translate=false; p.no_timestamps=true;
    p.print_progress=false; p.print_realtime=false; p.print_timestamps=false;
    p.suppress_blank=true; p.suppress_nst=true; p.temperature=0.0f;
    p.temperature_inc=0.2f; p.no_speech_thold=0.6f; p.initial_prompt=""; p.carry_initial_prompt=true;
    for (int run=0;run<runs;++run) {
        begin=Clock::now(); int rc=whisper_full(ctx,p,pcm.data(),static_cast<int>(pcm.size())); auto decode=ms(begin);
        if (rc != 0) { whisper_free(ctx); return 4; }
        uint64_t digest=14695981039346656037ull; size_t bytes=0;
        for (int i=0;i<whisper_full_n_segments(ctx);++i) {
            const char *s=whisper_full_get_segment_text(ctx,i);
            for (;s && *s;++s) { digest ^= static_cast<unsigned char>(*s); digest*=1099511628211ull; ++bytes; }
        }
        std::printf("run=%d decode_ms=%lld public_text_bytes=%zu compare_digest=%016llx\n",run+1,decode,bytes,(unsigned long long)digest);
    }
    whisper_free(ctx); std::fill(pcm.begin(),pcm.end(),0.f); return 0;
}

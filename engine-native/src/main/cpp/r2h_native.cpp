/**
 * r2h_native.cpp — JNI bridge between the Kotlin engine-native module and
 * the llama.cpp inference runtime.
 *
 * Threading contract (enforced by engine-core, not here):
 *   - generate() is called on Dispatchers.IO, never on the main thread.
 *   - cancel() may be called from any thread; uses a per-context atomic flag.
 *   - createContext / destroyContext are serialized by engine-core; never called
 *     concurrently with generate() on the same handle.
 *
 * Memory model:
 *   - createContext allocates an R2hContext on the heap and returns its address
 *     as a jlong handle. The caller (InferenceOrchestrator) owns the handle and
 *     must call destroyContext exactly once when done.
 *   - All JNI local references are explicitly deleted; no leaks in normal paths.
 *   - llama_batch objects are allocated per-operation and freed before return.
 */

#include <jni.h>
#include <android/log.h>
#include <atomic>
#include <cstring>
#include <mutex>
#include <string>
#include <vector>

#include "llama.h"

#define LOG_TAG "r2h_native"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO,  LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN,  LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)

// ─── Error codes: must match NativeErrorCode.kt ───────────────────────────────
static constexpr jint ERR_SUCCESS          = 0;
static constexpr jint ERR_INVALID_HANDLE   = 1;
static constexpr jint ERR_INVALID_PARAMS   = 2;
static constexpr jint ERR_INFERENCE_FAILED = 3;
static constexpr jint ERR_CANCELLED        = 4;

// ─── Finish codes: must match NativeFinishCode.kt ────────────────────────────
static constexpr jint FINISH_COMPLETE   = 0;
static constexpr jint FINISH_MAX_TOKENS = 1;
static constexpr jint FINISH_CANCELLED  = 2;
static constexpr jint FINISH_ERROR      = 3;

// ─── Per-context state ────────────────────────────────────────────────────────
struct R2hContext {
    llama_model*      model = nullptr;
    llama_context*    ctx   = nullptr;
    std::atomic<bool> cancel{false};
};

// ─── llama.cpp backend initialisation ────────────────────────────────────────
static std::once_flag g_backend_init_flag;

static void ensure_backend_init() {
    std::call_once(g_backend_init_flag, []() {
        llama_backend_init();
        LOGI("llama_backend_init complete");
    });
}

// ─── JNI class/method ID cache ───────────────────────────────────────────────
static jclass    g_result_class   = nullptr;
static jmethodID g_result_ctor    = nullptr;  // (IIII)V
static jclass    g_metadata_class = nullptr;
static jmethodID g_metadata_ctor  = nullptr;  // (JIILjava/lang/String;)V

static bool ensure_result_class(JNIEnv* env) {
    if (g_result_class) return true;
    jclass local = env->FindClass("io/r2h/engine/nativebridge/NativeGenerateResult");
    if (!local) {
        LOGE("FindClass NativeGenerateResult failed");
        return false;
    }
    g_result_class = reinterpret_cast<jclass>(env->NewGlobalRef(local));
    env->DeleteLocalRef(local);

    g_result_ctor = env->GetMethodID(g_result_class, "<init>", "(IIII)V");
    if (!g_result_ctor) {
        LOGE("GetMethodID NativeGenerateResult.<init>(IIII)V failed");
        return false;
    }
    return true;
}

static bool ensure_metadata_class(JNIEnv* env) {
    if (g_metadata_class) return true;
    jclass local = env->FindClass("io/r2h/engine/nativebridge/NativeModelMetadata");
    if (!local) {
        LOGE("FindClass NativeModelMetadata failed");
        return false;
    }
    g_metadata_class = reinterpret_cast<jclass>(env->NewGlobalRef(local));
    env->DeleteLocalRef(local);

    g_metadata_ctor = env->GetMethodID(
        g_metadata_class, "<init>", "(JIILjava/lang/String;)V");
    if (!g_metadata_ctor) {
        LOGE("GetMethodID NativeModelMetadata ctor failed");
        return false;
    }
    return true;
}

static jobject make_result(JNIEnv* env, jint err, jint prompt_toks, jint gen_toks, jint finish) {
    if (!ensure_result_class(env)) return nullptr;
    return env->NewObject(g_result_class, g_result_ctor, err, prompt_toks, gen_toks, finish);
}

// ─── Batch helpers ────────────────────────────────────────────────────────────
static inline void batch_add_token(
        llama_batch& batch,
        llama_token  token,
        llama_pos    pos,
        bool         compute_logits) {
    batch.token[batch.n_tokens]     = token;
    batch.pos[batch.n_tokens]       = pos;
    batch.n_seq_id[batch.n_tokens]  = 1;
    batch.seq_id[batch.n_tokens][0] = 0;
    batch.logits[batch.n_tokens]    = compute_logits ? 1 : 0;
    ++batch.n_tokens;
}

extern "C" {

JNIEXPORT jlong JNICALL
Java_io_r2h_engine_nativebridge_NativeInferenceEngine_createContext(
        JNIEnv* env,
        jobject /* thiz */,
        jstring j_model_path,
        jstring /* j_mmproj_path */,   // reserved for multimodal — unused in this build
        jint    max_context_length,
        jint    threads) {

    ensure_backend_init();

    const char* path_cstr = env->GetStringUTFChars(j_model_path, nullptr);
    if (!path_cstr) {
        LOGE("createContext: GetStringUTFChars returned null");
        return 0L;
    }

    const std::string model_path(path_cstr);
    env->ReleaseStringUTFChars(j_model_path, path_cstr);

    LOGI("createContext: path=%s ctx=%d threads=%d",
         model_path.c_str(), max_context_length, threads);

    llama_model_params mparams = llama_model_default_params();
    mparams.n_gpu_layers = 0;

    llama_model* model = llama_model_load_from_file(model_path.c_str(), mparams);
    if (!model) {
        LOGE("createContext: llama_model_load_from_file failed for: %s", model_path.c_str());
        return 0L;
    }

    llama_context_params cparams = llama_context_default_params();
    cparams.n_ctx           = static_cast<uint32_t>(max_context_length);
    cparams.n_threads       = static_cast<int32_t>(threads);
    cparams.n_threads_batch = static_cast<int32_t>(threads);

    llama_context* ctx = llama_init_from_model(model, cparams);
    if (!ctx) {
        LOGE("createContext: llama_init_from_model failed");
        llama_model_free(model);
        return 0L;
    }

    auto* r2h = new R2hContext();
    r2h->model = model;
    r2h->ctx   = ctx;

    LOGI("createContext: success handle=%p n_ctx=%d",
         static_cast<void*>(r2h), llama_n_ctx(ctx));
    return reinterpret_cast<jlong>(r2h);
}

JNIEXPORT void JNICALL
Java_io_r2h_engine_nativebridge_NativeInferenceEngine_destroyContext(
        JNIEnv* /* env */,
        jobject /* thiz */,
        jlong   handle) {

    if (!handle) return;

    auto* r2h = reinterpret_cast<R2hContext*>(handle);
    LOGI("destroyContext: handle=%p", static_cast<void*>(r2h));

    if (r2h->ctx) {
        llama_free(r2h->ctx);
    }
    if (r2h->model) {
        llama_model_free(r2h->model);
    }
    delete r2h;
}

JNIEXPORT jobject JNICALL
Java_io_r2h_engine_nativebridge_NativeInferenceEngine_generate(
        JNIEnv* env,
        jobject /* thiz */,
        jlong   handle,
        jstring j_prompt,
        jint    max_tokens,
        jfloat  temperature,
        jobject token_callback) {

    if (!handle) {
        LOGE("generate: called with null handle");
        return make_result(env, ERR_INVALID_HANDLE, -1, 0, FINISH_ERROR);
    }

    auto* r2h = reinterpret_cast<R2hContext*>(handle);
    if (!r2h->model || !r2h->ctx) {
        LOGE("generate: invalid context internals");
        return make_result(env, ERR_INVALID_HANDLE, -1, 0, FINISH_ERROR);
    }

    r2h->cancel.store(false, std::memory_order_release);

    const char* prompt_cstr = env->GetStringUTFChars(j_prompt, nullptr);
    if (!prompt_cstr) {
        LOGE("generate: GetStringUTFChars(prompt) failed");
        return make_result(env, ERR_INVALID_PARAMS, -1, 0, FINISH_ERROR);
    }

    const std::string prompt(prompt_cstr);
    env->ReleaseStringUTFChars(j_prompt, prompt_cstr);

    if (prompt.empty()) {
        LOGE("generate: empty prompt");
        return make_result(env, ERR_INVALID_PARAMS, 0, 0, FINISH_ERROR);
    }

    LOGI("generate: handle=%p prompt_len=%zu max_tokens=%d temp=%.2f",
         static_cast<void*>(r2h), prompt.size(), max_tokens, temperature);

    jclass cb_class = env->GetObjectClass(token_callback);
    if (!cb_class) {
        LOGE("generate: token_callback class is null");
        return make_result(env, ERR_INVALID_PARAMS, -1, 0, FINISH_ERROR);
    }

    jmethodID on_tok = env->GetMethodID(cb_class, "onToken", "(Ljava/lang/String;)V");
    env->DeleteLocalRef(cb_class);
    if (!on_tok) {
        LOGE("generate: could not find TokenCallback.onToken(String)");
        return make_result(env, ERR_INVALID_PARAMS, -1, 0, FINISH_ERROR);
    }

    const int n_ctx = static_cast<int>(llama_n_ctx(r2h->ctx));
    const llama_vocab* vocab = llama_model_get_vocab(r2h->model);
    if (!vocab) {
        LOGE("generate: llama_model_get_vocab returned null");
        return make_result(env, ERR_INFERENCE_FAILED, -1, 0, FINISH_ERROR);
    }

    std::vector<llama_token> prompt_tokens(static_cast<size_t>(n_ctx));
    const int n_prompt = llama_tokenize(
        vocab,
        prompt.c_str(),
        static_cast<int32_t>(prompt.size()),
        prompt_tokens.data(),
        static_cast<int32_t>(prompt_tokens.size()),
        true,
        true
    );

    if (n_prompt < 0) {
        LOGE("generate: llama_tokenize failed (returned %d)", n_prompt);
        return make_result(env, ERR_INVALID_PARAMS, -1, 0, FINISH_ERROR);
    }
    if (n_prompt >= n_ctx) {
        LOGE("generate: prompt too long: %d tokens >= ctx %d", n_prompt, n_ctx);
        return make_result(env, ERR_INVALID_PARAMS, n_prompt, 0, FINISH_ERROR);
    }

    prompt_tokens.resize(static_cast<size_t>(n_prompt));
    LOGI("generate: tokenised prompt to %d tokens (n_ctx=%d)", n_prompt, n_ctx);

    llama_batch batch = llama_batch_init(n_prompt, 0, 1);
    for (int i = 0; i < n_prompt; ++i) {
        batch_add_token(batch, prompt_tokens[static_cast<size_t>(i)], static_cast<llama_pos>(i), i == n_prompt - 1);
    }

    const int prefill_ret = llama_decode(r2h->ctx, batch);
    llama_batch_free(batch);

    if (prefill_ret < 0) {
        LOGE("generate: llama_decode (prefill) error: %d", prefill_ret);
        llama_kv_self_clear(r2h->ctx);
        return make_result(env, ERR_INFERENCE_FAILED, n_prompt, 0, FINISH_ERROR);
    }

    llama_sampler_chain_params sparams = llama_sampler_chain_default_params();
    llama_sampler* smpl = llama_sampler_chain_init(sparams);

    llama_sampler_chain_add(smpl, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(smpl, llama_sampler_init_top_p(0.95f, 1));
    llama_sampler_chain_add(smpl, llama_sampler_init_temp(temperature));
    llama_sampler_chain_add(smpl, llama_sampler_init_dist(42));

    int n_gen = 0;
    int n_cur = n_prompt;
    int finish = FINISH_COMPLETE;

    char piece_buf[256];

    while (n_gen < max_tokens) {
        if (r2h->cancel.load(std::memory_order_acquire)) {
            LOGI("generate: cancelled by caller after %d tokens", n_gen);
            finish = FINISH_CANCELLED;
            break;
        }

        const llama_token token_id = llama_sampler_sample(smpl, r2h->ctx, -1);
        llama_sampler_accept(smpl, token_id);

        if (llama_vocab_is_eog(vocab, token_id)) {
            LOGI("generate: EOG token after %d generated tokens", n_gen);
            finish = FINISH_COMPLETE;
            break;
        }

        const int32_t piece_len = llama_token_to_piece(
            vocab,
            token_id,
            piece_buf,
            static_cast<int32_t>(sizeof(piece_buf) - 1),
            0,
            false
        );

        if (piece_len > 0) {
            piece_buf[piece_len] = '\0';

            jstring j_piece = env->NewStringUTF(piece_buf);
            if (j_piece) {
                env->CallVoidMethod(token_callback, on_tok, j_piece);
                env->DeleteLocalRef(j_piece);

                if (env->ExceptionCheck()) {
                    LOGW("generate: exception in onToken callback at token %d; stopping generation", n_gen);
                    env->ExceptionClear();
                    finish = FINISH_CANCELLED;
                    break;
                }
            }
        }

        ++n_gen;
        ++n_cur;

        if (n_cur >= n_ctx) {
            LOGI("generate: context full at %d tokens (n_cur=%d)", n_gen, n_cur);
            finish = FINISH_MAX_TOKENS;
            break;
        }

        llama_batch next_batch = llama_batch_init(1, 0, 1);
        batch_add_token(next_batch, token_id, static_cast<llama_pos>(n_cur - 1), true);

        const int decode_ret = llama_decode(r2h->ctx, next_batch);
        llama_batch_free(next_batch);

        if (decode_ret < 0) {
            LOGE("generate: llama_decode error at token %d: %d", n_gen, decode_ret);
            finish = FINISH_ERROR;
            break;
        }
    }

    if (n_gen >= max_tokens && finish == FINISH_COMPLETE) {
        finish = FINISH_MAX_TOKENS;
    }

    llama_sampler_free(smpl);
    llama_kv_self_clear(r2h->ctx);

    LOGI("generate: done — n_prompt=%d n_gen=%d finish=%d", n_prompt, n_gen, finish);

    const jint err_code =
        (finish == FINISH_ERROR)     ? ERR_INFERENCE_FAILED :
        (finish == FINISH_CANCELLED) ? ERR_CANCELLED :
                                       ERR_SUCCESS;

    return make_result(env, err_code, n_prompt, n_gen, finish);
}

JNIEXPORT void JNICALL
Java_io_r2h_engine_nativebridge_NativeInferenceEngine_cancel(
        JNIEnv* /* env */,
        jobject /* thiz */,
        jlong   handle) {

    if (!handle) return;
    auto* r2h = reinterpret_cast<R2hContext*>(handle);
    r2h->cancel.store(true, std::memory_order_release);
    LOGI("cancel: handle=%p", static_cast<void*>(r2h));
}

JNIEXPORT jobject JNICALL
Java_io_r2h_engine_nativebridge_NativeInferenceEngine_readModelMetadata(
        JNIEnv* env,
        jobject /* thiz */,
        jstring j_model_path) {

    ensure_backend_init();

    if (!ensure_metadata_class(env)) return nullptr;

    const char* path_cstr = env->GetStringUTFChars(j_model_path, nullptr);
    if (!path_cstr) return nullptr;

    const std::string model_path(path_cstr);
    env->ReleaseStringUTFChars(j_model_path, path_cstr);

    LOGI("readModelMetadata: %s", model_path.c_str());

    llama_model_params mparams = llama_model_default_params();
    mparams.vocab_only = true;

    llama_model* model = llama_model_load_from_file(model_path.c_str(), mparams);
    if (!model) {
        LOGE("readModelMetadata: failed to load metadata from %s", model_path.c_str());
        return nullptr;
    }

    const jint context_length   = static_cast<jint>(llama_model_n_ctx_train(model));
    const jint embedding_length = static_cast<jint>(llama_model_n_embd(model));

    jlong param_count = 0;
    char meta_buf[128];

    if (llama_model_meta_val_str(model, "general.parameter_count", meta_buf, sizeof(meta_buf)) > 0) {
        try {
            param_count = static_cast<jlong>(std::stoll(meta_buf));
        } catch (...) {
        }
    }

    const char* quant_cstr = "UNKNOWN";
    if (llama_model_meta_val_str(model, "general.quantization_version", meta_buf, sizeof(meta_buf)) > 0) {
        quant_cstr = meta_buf;
    }

    jstring j_quant = env->NewStringUTF(quant_cstr);

    jobject result = env->NewObject(
        g_metadata_class,
        g_metadata_ctor,
        param_count,
        context_length,
        embedding_length,
        j_quant
    );

    env->DeleteLocalRef(j_quant);
    llama_model_free(model);

    LOGI("readModelMetadata: ctx=%d embd=%d params=%lld",
         context_length, embedding_length, static_cast<long long>(param_count));

    return result;
}

} // extern "C"
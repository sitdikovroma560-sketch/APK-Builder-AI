#include <jni.h>
#include <string>
#include <vector>
#include <mutex>
#include <algorithm>
#include <exception>
#include <stdexcept>
#include "llama.h"

struct LocalModel {
    llama_model * model = nullptr;
    llama_context * context = nullptr;
    const llama_vocab * vocab = nullptr;
};

static std::once_flag backend_once;

static void throw_java(JNIEnv * env, const char * message) {
    jclass cls = env->FindClass("java/lang/IllegalStateException");
    if (cls) env->ThrowNew(cls, message ? message : "Native inference error");
}

extern "C" JNIEXPORT jlong JNICALL
Java_ru_roman_apkbuilderai_LocalLlm_nativeLoad(JNIEnv * env, jclass, jstring model_path, jint context_size, jint threads) {
    const char * path = env->GetStringUTFChars(model_path, nullptr);
    if (!path) return 0;
    try {
        std::call_once(backend_once, [](){ llama_backend_init(); });
        auto state = new LocalModel();
        llama_model_params model_params = llama_model_default_params();
        model_params.n_gpu_layers = 0;
        state->model = llama_model_load_from_file(path, model_params);
        env->ReleaseStringUTFChars(model_path, path);
        path = nullptr;
        if (!state->model) {
            delete state;
            throw std::runtime_error("Не удалось прочитать GGUF-модель");
        }
        llama_context_params context_params = llama_context_default_params();
        context_params.n_ctx = static_cast<uint32_t>(std::max(512, static_cast<int>(context_size)));
        context_params.n_batch = 2048;
        context_params.n_ubatch = 128;
        context_params.n_threads = std::max(1, static_cast<int>(threads));
        context_params.n_threads_batch = std::max(1, static_cast<int>(threads));
        context_params.offload_kqv = false;
        state->context = llama_init_from_model(state->model, context_params);
        if (!state->context) {
            llama_model_free(state->model);
            delete state;
            throw std::runtime_error("Не удалось создать контекст модели");
        }
        state->vocab = llama_model_get_vocab(state->model);
        return reinterpret_cast<jlong>(state);
    } catch (const std::exception & e) {
        if (path) env->ReleaseStringUTFChars(model_path, path);
        throw_java(env, e.what());
        return 0;
    }
}

extern "C" JNIEXPORT jstring JNICALL
Java_ru_roman_apkbuilderai_LocalLlm_nativeGenerate(JNIEnv * env, jclass, jlong handle, jstring user_prompt, jint max_tokens) {
    auto state = reinterpret_cast<LocalModel *>(handle);
    if (!state || !state->context || !state->vocab) {
        throw_java(env, "Модель не загружена");
        return nullptr;
    }
    const char * user = env->GetStringUTFChars(user_prompt, nullptr);
    if (!user) return nullptr;
    try {
        std::string prompt =
            "<|im_start|>system\n"
            "You are the offline app generator inside APK Builder AI. Return ONLY one complete HTML5 document, with no markdown fences and no explanations. "
            "Build a polished, responsive mobile-first app matching the user's request. Put all CSS and JavaScript inline. "
            "Every visible control must work. Use localStorage for persistence when useful. Use Russian UI labels unless the user asks otherwise. "
            "Do not use external scripts, CDNs, remote APIs, external fonts, or server dependencies. "
            "Use semantic HTML, accessible labels, safe DOM updates with textContent, and sensible empty states. "
            "Keep the implementation compact and robust. Finish with </body></html>."
            "<|im_end|>\n<|im_start|>user\n";
        prompt += user;
        prompt += "<|im_end|>\n<|im_start|>assistant\n";
        env->ReleaseStringUTFChars(user_prompt, user);
        user = nullptr;

        llama_memory_clear(llama_get_memory(state->context), true);
        int32_t needed = llama_tokenize(state->vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()), nullptr, 0, true, true);
        if (needed >= 0) throw std::runtime_error("Не удалось определить длину запроса");
        std::vector<llama_token> tokens(static_cast<size_t>(-needed));
        int32_t token_count = llama_tokenize(state->vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()), tokens.data(), static_cast<int32_t>(tokens.size()), true, true);
        if (token_count <= 0) throw std::runtime_error("Не удалось разбить запрос на токены");
        tokens.resize(static_cast<size_t>(token_count));
        if (tokens.size() >= llama_n_ctx(state->context) - 64) {
            throw std::runtime_error("Описание слишком длинное для локальной модели. Сократи запрос.");
        }
        if (llama_decode(state->context, llama_batch_get_one(tokens.data(), static_cast<int32_t>(tokens.size()))) != 0) {
            throw std::runtime_error("Ошибка обработки запроса моделью");
        }

        llama_sampler_chain_params sampler_params = llama_sampler_chain_default_params();
        llama_sampler * sampler = llama_sampler_chain_init(sampler_params);
        if (!sampler) throw std::runtime_error("Не удалось запустить генератор токенов");
        llama_sampler_chain_add(sampler, llama_sampler_init_top_k(40));
        llama_sampler_chain_add(sampler, llama_sampler_init_top_p(0.90f, 1));
        llama_sampler_chain_add(sampler, llama_sampler_init_temp(0.18f));
        llama_sampler_chain_add(sampler, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

        std::string output;
        const int limit = std::max(64, std::min(static_cast<int>(max_tokens), 1400));
        for (int i = 0; i < limit; ++i) {
            llama_token token = llama_sampler_sample(sampler, state->context, -1);
            if (llama_vocab_is_eog(state->vocab, token)) break;
            char piece[512];
            int32_t piece_len = llama_token_to_piece(state->vocab, token, piece, sizeof(piece), 0, false);
            if (piece_len < 0) {
                std::vector<char> large(static_cast<size_t>(-piece_len) + 1);
                piece_len = llama_token_to_piece(state->vocab, token, large.data(), static_cast<int32_t>(large.size()), 0, false);
                if (piece_len > 0) output.append(large.data(), static_cast<size_t>(piece_len));
            } else if (piece_len > 0) {
                output.append(piece, static_cast<size_t>(piece_len));
            }
            if (llama_decode(state->context, llama_batch_get_one(&token, 1)) != 0) break;
            if (output.size() > 180000) break;
        }
        llama_sampler_free(sampler);
        return env->NewStringUTF(output.c_str());
    } catch (const std::exception & e) {
        if (user) env->ReleaseStringUTFChars(user_prompt, user);
        throw_java(env, e.what());
        return nullptr;
    }
}

extern "C" JNIEXPORT void JNICALL
Java_ru_roman_apkbuilderai_LocalLlm_nativeFree(JNIEnv *, jclass, jlong handle) {
    auto state = reinterpret_cast<LocalModel *>(handle);
    if (!state) return;
    if (state->context) llama_free(state->context);
    if (state->model) llama_model_free(state->model);
    delete state;
}

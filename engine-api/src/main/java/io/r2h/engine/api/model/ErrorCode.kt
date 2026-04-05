package io.r2h.engine.api.model

/**
 * Machine-readable failure codes carried inside [EngineError].
 * Callers should switch on this enum to decide recovery strategy rather than
 * parsing the human-readable [EngineError.message] string.
 */
enum class ErrorCode {

    /**
     * The engine's request queue (capacity 10) is at maximum depth.
     * The submitted request was rejected. Caller should back off and retry
     * after a short delay, or surface a "busy" state to the user.
     */
    QUEUE_FULL,

    /**
     * No model is currently loaded in the engine process.
     * Caller should call [io.r2h.engine.api.IR2hEngineService.warmup] with the
     * desired modelId and wait for [EngineStatus.state] to become IDLE before
     * retrying.
     */
    MODEL_NOT_LOADED,

    /**
     * The [GenerateRequest.modelId] does not match any installed model.
     * Caller should call [io.r2h.engine.api.IR2hEngineService.listInstalledModels]
     * to refresh the available model list.
     */
    MODEL_NOT_FOUND,

    /**
     * The engine did not produce the first token within the allowed timeout window.
     * This is a recoverable error; the caller may retry the request.
     */
    INFERENCE_TIMEOUT,

    /**
     * An unexpected error occurred inside the engine process. Details are in
     * [EngineError.message]. This code covers JNI crashes, out-of-memory conditions,
     * and other unclassified failures. The engine remains operational after returning
     * this error; the failed request is simply discarded.
     */
    INTERNAL_ERROR,
}

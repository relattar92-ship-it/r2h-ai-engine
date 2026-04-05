// Primary IPC interface between client apps and the R2H AI Engine service.
//
// Version history:
//   API_VERSION 1 — initial release
//
// Versioning rules:
//   - Adding new methods is allowed. New methods must be added at the END of the
//     interface so that existing clients linked against older versions remain binary
//     compatible (Binder assigns method ordinals by declaration order).
//   - Removing or reordering existing methods is a BREAKING CHANGE and requires
//     incrementing API_VERSION and a migration path for all bound clients.
//   - Clients should call getApiVersion() before using any method added after V1.
//
// Binding permission: r2h.permission.BIND_ENGINE (signature-level).
// All methods may throw SecurityException if the calling UID is not registered.
package io.r2h.engine.api;

import io.r2h.engine.api.IR2hGenerateCallback;
import io.r2h.engine.api.model.GenerateRequest;
import io.r2h.engine.api.model.EngineStatus;
import io.r2h.engine.api.model.ModelInfo;

interface IR2hEngineService {

    // The integer API version baked into this build of engine-api.
    // Clients compare this with their own compiled-in constant to detect mismatches.
    const int API_VERSION = 1;

    // Returns API_VERSION as declared above. Safe to call immediately after binding.
    int getApiVersion();

    // Returns a snapshot of the engine's current operational state.
    // Never blocks. Returns UNAVAILABLE state if the engine is mid-initialization.
    EngineStatus getEngineStatus();

    // Returns the list of GGUF model files currently known to the model-manager.
    // An empty list is returned (not null) if no models are installed.
    List<ModelInfo> listInstalledModels();

    // Submits a generation request. The engine queues it and begins processing
    // asynchronously. Progress and results are delivered via callback.
    //
    // Preconditions:
    //   - request.modelId must match a loaded model (isLoaded == true in ModelInfo).
    //   - request.requestId must be unique per client session. Duplicate IDs are
    //     rejected with EngineError(INTERNAL_ERROR).
    //   - Queue capacity is 10. Requests beyond capacity are rejected immediately
    //     with EngineError(QUEUE_FULL); callback.onError is called before return.
    //
    // The callback binder is held weakly. If the client process dies, the engine
    // detects the dead binder and cancels the associated request internally.
    oneway void generate(in GenerateRequest request, IR2hGenerateCallback callback);

    // Requests cancellation of an in-progress or queued generation.
    // If the request is found, the engine will deliver callback.onComplete with
    // finishReason == CANCELLED as the terminal event. No-op if requestId is unknown.
    oneway void cancel(String requestId);

    // Instructs the engine to load the specified model into memory if not already
    // loaded, so that the first generate() call on that model is faster.
    // Fire-and-forget. No callback. Errors during warmup are silently absorbed;
    // they will surface as typed errors on the first generate() call.
    oneway void warmup(String modelId);
}

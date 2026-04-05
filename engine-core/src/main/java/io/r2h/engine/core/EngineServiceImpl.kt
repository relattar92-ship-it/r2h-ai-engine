package io.r2h.engine.core

import android.os.Binder
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import io.r2h.engine.api.IR2hEngineService
import io.r2h.engine.api.IR2hGenerateCallback
import io.r2h.engine.api.model.EngineError
import io.r2h.engine.api.model.EngineStatus
import io.r2h.engine.api.model.ErrorCode
import io.r2h.engine.api.model.GenerateRequest
import io.r2h.engine.api.model.ModelInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val TAG = "EngineServiceImpl"

/**
 * Implementation of the [IR2hEngineService] AIDL interface.
 *
 * All dependencies are injected via constructor so `:engine-core` remains
 * decoupled from `:security`, `:telemetry`, and `:model-manager`. The `:app`
 * module wires concrete implementations at service start time.
 *
 * @param scope          CoroutineScope cancelled when the hosting service is destroyed.
 * @param callerValidator Port to the security module. Defaults to allow-all (for testing only).
 * @param eventSink       Port to the telemetry module. Defaults to no-op.
 * @param modelResolver   Port to model-manager for path resolution. Defaults to null-returning stub.
 * @param modelInfoSource Provides the list shown to clients via [listInstalledModels].
 */
class EngineServiceImpl(
    scope: CoroutineScope,
    private val callerValidator: CallerValidatorPort = CallerValidatorPort { true },
    private val eventSink: InferenceEventSink = InferenceEventSink.NoOp,
    private val modelResolver: ModelResolverPort = ModelResolverPort { null },
    private val modelInfoSource: suspend () -> List<ModelInfo> = { emptyList() },
) : IR2hEngineService.Stub() {

    private val queue        = RequestQueue()
    private val orchestrator = InferenceOrchestrator(scope, queue, eventSink)
    private val ioScope      = scope

    // Snapshot of installed models updated asynchronously by refreshModelList().
    // Returned synchronously by listInstalledModels() without blocking the Binder thread.
    @Volatile private var cachedModelList: List<ModelInfo> = emptyList()

    // Key: callback binder | Value: set of requestIds submitted from that binder.
    private val clientRequests = mutableMapOf<IBinder, MutableSet<String>>()
    private val lock = Any()

    init {
        // Populate the model cache immediately on construction.
        refreshModelList()
    }

    // ─── IR2hEngineService ────────────────────────────────────────────────────

    override fun getApiVersion(): Int = IR2hEngineService.API_VERSION

    override fun getEngineStatus(): EngineStatus = orchestrator.currentStatus()

    override fun listInstalledModels(): MutableList<ModelInfo> = cachedModelList.toMutableList()

    /**
     * Refreshes the in-memory model list from [modelInfoSource] on [Dispatchers.IO].
     * Call after model registration, removal, or disk sync operations.
     */
    fun refreshModelList() {
        ioScope.launch(Dispatchers.IO) {
            cachedModelList = modelInfoSource()
        }
    }

    override fun generate(request: GenerateRequest, callback: IR2hGenerateCallback) {
        val callerUid = Binder.getCallingUid()

        if (!callerValidator.isAuthorized(callerUid)) {
            Log.w(TAG, "Security rejection: uid=$callerUid not authorized")
            eventSink.onSecurityRejection(callerUid, "UID_NOT_AUTHORIZED")
            deliverError(callback, request.requestId, ErrorCode.INTERNAL_ERROR, "Not authorized")
            return
        }

        // Reject blank prompts before they reach the native layer. llama_tokenize
        // on an empty string returns 1 (BOS only) which would yield an empty response
        // rather than a useful error message.
        if (request.prompt.isBlank()) {
            Log.w(TAG, "generate: empty prompt rejected for requestId=${request.requestId}")
            deliverError(callback, request.requestId, ErrorCode.INTERNAL_ERROR,
                "Prompt must not be empty")
            return
        }

        val internalRequest = InferenceRequest(request, callback, callerUid)
        trackClient(callback, request.requestId)

        if (!queue.tryEnqueue(internalRequest)) {
            Log.w(TAG, "Queue full, rejecting requestId=${request.requestId} uid=$callerUid")
            eventSink.onQueueFull(callerUid)
            deliverError(callback, request.requestId, ErrorCode.QUEUE_FULL, "Request queue is full")
            untrackRequest(callback.asBinder(), request.requestId)
        }
    }

    override fun cancel(requestId: String) {
        queue.cancel(requestId)
        orchestrator.cancelActive(requestId)
    }

    override fun warmup(modelId: String) {
        ioScope.launch(Dispatchers.IO) {
            val path = modelResolver.resolveValidatedPath(modelId)
            if (path == null) {
                Log.e(TAG, "warmup: could not resolve validated path for modelId=$modelId")
                return@launch
            }
            // Use platform thread count heuristic: leave one core for the OS.
            val threads = (Runtime.getRuntime().availableProcessors() - 1).coerceAtLeast(1)
            orchestrator.loadModel(
                modelPath        = path,
                modelId          = modelId,
                maxContextLength = DEFAULT_CONTEXT_LENGTH,
                threads          = threads,
            )
        }
    }

    // ─── Client liveness tracking ─────────────────────────────────────────────

    private fun trackClient(callback: IR2hGenerateCallback, requestId: String) {
        val binder = callback.asBinder()
        synchronized(lock) {
            if (!clientRequests.containsKey(binder)) linkDeathRecipient(binder)
            clientRequests.getOrPut(binder) { mutableSetOf() }.add(requestId)
        }
    }

    private fun linkDeathRecipient(binder: IBinder) {
        try {
            binder.linkToDeath(object : IBinder.DeathRecipient {
                override fun binderDied() = onClientDied(binder)
            }, 0)
        } catch (e: RemoteException) {
            onClientDied(binder)
        }
    }

    private fun onClientDied(binder: IBinder) {
        Log.i(TAG, "Client binder died — cancelling its pending requests")
        val ids: Set<String>
        synchronized(lock) { ids = clientRequests.remove(binder) ?: emptySet() }
        for (id in ids) {
            queue.cancel(id)
            orchestrator.cancelActive(id)
        }
    }

    private fun untrackRequest(binder: IBinder, requestId: String) {
        synchronized(lock) {
            clientRequests[binder]?.remove(requestId)
            if (clientRequests[binder]?.isEmpty() == true) clientRequests.remove(binder)
        }
    }

    private fun deliverError(
        callback: IR2hGenerateCallback,
        requestId: String,
        code: ErrorCode,
        message: String,
    ) {
        try {
            callback.onError(requestId, EngineError(code, message))
        } catch (e: RemoteException) {
            Log.w(TAG, "Client died before error could be delivered for $requestId")
        }
    }

    private companion object {
        // 2048 tokens is a safe default for mid-range devices; warmup callers can
        // override by loading a model directly via ModelRepository in the future.
        const val DEFAULT_CONTEXT_LENGTH = 2048
    }
}

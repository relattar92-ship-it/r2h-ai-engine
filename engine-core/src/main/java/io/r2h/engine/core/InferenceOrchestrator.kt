package io.r2h.engine.core

import android.os.RemoteException
import android.util.Log
import io.r2h.engine.api.model.EngineError
import io.r2h.engine.api.model.EngineStateCode
import io.r2h.engine.api.model.EngineStatus
import io.r2h.engine.api.model.ErrorCode
import io.r2h.engine.api.model.ErrorStage
import io.r2h.engine.api.model.FinishReason
import io.r2h.engine.api.model.GenerateResponse
import io.r2h.engine.api.model.ModelLoadStatus
import io.r2h.engine.nativebridge.NativeErrorCode
import io.r2h.engine.nativebridge.NativeFinishCode
import io.r2h.engine.nativebridge.NativeGenerateResult
import io.r2h.engine.nativebridge.NativeInferenceEngine
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val TAG = "InferenceOrchestrator"
private const val DEFAULT_MAX_TOKENS = 512
private const val DEFAULT_TEMPERATURE = 0.7f

internal class InferenceOrchestrator(
    private val scope: CoroutineScope,
    private val queue: RequestQueue,
    private val runtimeRegistry: RuntimeRegistry,
    private val taskRouter: TaskRouter,
    private val eventSink: InferenceEventSink = InferenceEventSink.NoOp,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _state = MutableStateFlow<OrchestratorState>(OrchestratorState.Unavailable)
    val state: StateFlow<OrchestratorState> = _state.asStateFlow()

    // Legacy native context handle (used by the generate() path)
    private var contextHandle: Long = 0L

    @Volatile private var activeDescriptor: ModelDescriptor? = null
    @Volatile private var loadedModelIdInternal: String? = null
    @Volatile private var loadStatusState: String = "Idle"
    @Volatile private var loadProgressPercent: Int = 0
    @Volatile private var loadErrorMessage: String? = null
    @Volatile private var lastSuccessfulInferenceEpochMs: Long? = null
    @Volatile private var lastErrorInternal: EngineError? = null
    @Volatile private var loadStartEpochMs: Long = 0L

    init {
        scope.launch(dispatcher) { consumeLoop() }
    }

    // region Status accessors

    fun activeModelId(): String? = activeDescriptor?.id ?: loadedModelIdInternal

    fun activeBackendId(): String? = activeDescriptor?.backendKey

    fun activeBackendLabel(): String? = activeDescriptor?.backendKey?.let { key ->
        runtimeRegistry.getRuntime(key)?.descriptor?.displayName
    }

    fun isReadyForInference(): Boolean {
        val state = _state.value
        return (state == OrchestratorState.Idle) && (activeDescriptor != null || contextHandle != 0L)
    }

    fun lastSuccessfulInferenceEpochMs(): Long? = lastSuccessfulInferenceEpochMs

    fun lastError(): EngineError? = lastErrorInternal

    fun currentLoadStatus(): ModelLoadStatus = ModelLoadStatus(
        modelId = activeDescriptor?.id ?: loadedModelIdInternal,
        state = loadStatusState,
        progressPercent = loadProgressPercent,
        errorMessage = loadErrorMessage,
    )

    fun currentStatus(): EngineStatus = EngineStatus(
        state = when (_state.value) {
            is OrchestratorState.Idle -> EngineStateCode.IDLE
            is OrchestratorState.Generating -> EngineStateCode.GENERATING
            is OrchestratorState.LoadingModel -> EngineStateCode.LOADING_MODEL
            is OrchestratorState.Unavailable -> EngineStateCode.UNAVAILABLE
        },
        loadedModelId = activeDescriptor?.id ?: loadedModelIdInternal,
        activeRequestCount = queue.pendingCount,
    )

    // endregion

    // region Model loading

    fun loadModel(descriptor: ModelDescriptor) {
        val modelId = descriptor.id
        loadStartEpochMs = System.currentTimeMillis()
        _state.value = OrchestratorState.LoadingModel(modelId)
        loadStatusState = "Loading"
        loadProgressPercent = 0
        loadErrorMessage = null

        val runtime = runtimeRegistry.getRuntime(descriptor.backendKey)
        if (runtime == null) {
            val msg = "No runtime registered for backend '${descriptor.backendKey}'"
            Log.e(TAG, "loadModel: $msg")
            _state.value = OrchestratorState.Unavailable
            loadStatusState = "Failed"
            loadErrorMessage = msg
            lastErrorInternal = EngineError(ErrorStage.ENGINE, ErrorCode.NO_ACTIVE_RUNTIME, msg)
            eventSink.onModelLoadFailed(modelId, msg)
            return
        }

        scope.launch(Dispatchers.IO) {
            val result = runtime.loadModel(descriptor)
            val elapsed = System.currentTimeMillis() - loadStartEpochMs
            when (result) {
                is LoadResult.Success -> {
                    activeDescriptor = descriptor
                    loadedModelIdInternal = modelId
                    loadStatusState = "Loaded"
                    loadProgressPercent = 100
                    _state.value = OrchestratorState.Idle
                    lastErrorInternal = null
                    eventSink.onModelLoaded(modelId, elapsed)
                    Log.i(TAG, "Model loaded via BackendRuntime: $modelId (${elapsed}ms)")

                    // Also initialise legacy native context if this is a llama-cpp backend
                    if (descriptor.backendKey == "llama-cpp") {
                        val source = descriptor.source
                        if (source is ModelDescriptor.Source.Local) {
                            val handle = NativeInferenceEngine.createContext(
                                source.artifactRef,
                                descriptor.constraints.maxContextWindow,
                                4,
                            )
                            if (handle != 0L) {
                                contextHandle = handle
                                Log.i(TAG, "Native context created for legacy generate() path")
                            }
                        }
                    }
                }
                is LoadResult.Failure -> {
                    _state.value = OrchestratorState.Unavailable
                    loadStatusState = "Failed"
                    loadErrorMessage = result.message
                    lastErrorInternal = EngineError(
                        ErrorStage.MODEL_LOADING,
                        ErrorCode.MODEL_NOT_LOADABLE,
                        result.message,
                    )
                    eventSink.onModelLoadFailed(modelId, result.message)
                    Log.e(TAG, "loadModel failed for $modelId: ${result.message}")
                }
            }
        }
    }

    // endregion

    // region Legacy generate() queue path

    private suspend fun consumeLoop() {
        for (internalRequest in queue.receiveChannel) {
            try {
                processOne(internalRequest)
            } finally {
                queue.markConsumed()
            }
        }
    }

    private fun processOne(ir: InferenceRequest) {
        val requestId = ir.request.requestId

        if (queue.isCancelledAndClear(requestId)) {
            deliverCancelled(ir)
            return
        }
        if (contextHandle == 0L) {
            deliverError(ir, ErrorCode.MODEL_NOT_LOADED, "No model is currently loaded")
            return
        }

        _state.value = OrchestratorState.Generating(requestId)
        try {
            runInference(ir)
        } finally {
            _state.value = OrchestratorState.Idle
        }
    }

    private fun runInference(ir: InferenceRequest) {
        val req = ir.request
        val config = req.sessionConfig
        val maxTokens = config?.maxTokens ?: DEFAULT_MAX_TOKENS
        val temperature = config?.temperature ?: DEFAULT_TEMPERATURE
        val startMs = System.currentTimeMillis()
        var firstTokenMs = -1L

        val collectedText = StringBuilder()

        val nativeResult: NativeGenerateResult = NativeInferenceEngine.generate(
            contextHandle = contextHandle,
            prompt = req.prompt,
            maxTokens = maxTokens,
            temperature = temperature,
            tokenCallback = { token ->
                if (firstTokenMs < 0) firstTokenMs = System.currentTimeMillis() - startMs

                if (req.streaming) {
                    deliverToken(ir, token)
                } else {
                    collectedText.append(token)
                }
            },
        )

        val totalMs = System.currentTimeMillis() - startMs
        if (nativeResult.errorCode == NativeErrorCode.SUCCESS) {
            lastSuccessfulInferenceEpochMs = System.currentTimeMillis()
        }
        dispatchResult(
            ir = ir,
            result = nativeResult,
            firstTokenMs = firstTokenMs.coerceAtLeast(0),
            totalMs = totalMs,
            finalText = if (req.streaming) "" else collectedText.toString(),
        )
    }

    private fun dispatchResult(
        ir: InferenceRequest,
        result: NativeGenerateResult,
        firstTokenMs: Long,
        totalMs: Long,
        finalText: String,
    ) {
        when (result.errorCode) {
            NativeErrorCode.SUCCESS, NativeErrorCode.CANCELLED -> {
                val finishReason = mapFinishReason(result.finishReasonCode)
                emitCompletedEvent(ir, result, finishReason, firstTokenMs, totalMs)
                deliverComplete(ir, result, finishReason, finalText)
            }
            NativeErrorCode.INVALID_HANDLE ->
                deliverError(ir, ErrorCode.INTERNAL_ERROR, "Invalid native context handle")
            NativeErrorCode.OOM ->
                deliverError(ir, ErrorCode.INTERNAL_ERROR, "Out of memory during inference")
            else ->
                deliverError(ir, ErrorCode.INTERNAL_ERROR, "Native error code: ${result.errorCode}")
        }
    }

    private fun emitCompletedEvent(
        ir: InferenceRequest,
        result: NativeGenerateResult,
        reason: FinishReason,
        firstTokenMs: Long,
        totalMs: Long,
    ) {
        eventSink.onInferenceCompleted(
            modelId = activeDescriptor?.id ?: loadedModelIdInternal ?: "unknown",
            callerUid = ir.callerUid,
            promptTokenCount = result.promptTokenCount,
            generatedTokenCount = result.generatedTokenCount,
            firstTokenMs = firstTokenMs,
            totalMs = totalMs,
            finishReason = reason.name,
        )
    }

    private fun mapFinishReason(code: Int): FinishReason = when (code) {
        NativeFinishCode.MAX_TOKENS -> FinishReason.MAX_TOKENS
        NativeFinishCode.CANCELLED -> FinishReason.CANCELLED
        else -> FinishReason.COMPLETE
    }

    private fun deliverToken(ir: InferenceRequest, token: String) {
        try {
            ir.callback.onToken(ir.request.requestId, token)
        } catch (e: RemoteException) {
            Log.w(TAG, "Client died during token delivery for ${ir.request.requestId}")
            NativeInferenceEngine.cancel(contextHandle)
        }
    }

    private fun deliverComplete(
        ir: InferenceRequest,
        result: NativeGenerateResult,
        reason: FinishReason,
        finalText: String,
    ) {
        val response = GenerateResponse(
            requestId = ir.request.requestId,
            outputText = finalText,
            finishReason = reason,
            promptTokenCount = result.promptTokenCount,
            generatedTokenCount = result.generatedTokenCount,
        )
        try {
            ir.callback.onComplete(ir.request.requestId, response)
        } catch (e: RemoteException) {
            Log.w(TAG, "Client died before onComplete for ${ir.request.requestId}")
        }
    }

    private fun deliverCancelled(ir: InferenceRequest) {
        val response = GenerateResponse(
            requestId = ir.request.requestId,
            outputText = "",
            finishReason = FinishReason.CANCELLED,
            promptTokenCount = 0,
            generatedTokenCount = 0,
        )
        try {
            ir.callback.onComplete(ir.request.requestId, response)
        } catch (e: RemoteException) {
            Log.w(TAG, "Client died before cancelled onComplete for ${ir.request.requestId}")
        }
    }

    private fun deliverError(ir: InferenceRequest, code: ErrorCode, message: String) {
        try {
            ir.callback.onError(ir.request.requestId, EngineError(ErrorStage.INFERENCE, code, message))
        } catch (e: RemoteException) {
            Log.w(TAG, "Client died before onError for ${ir.request.requestId}")
        }
    }

    fun cancelActive(requestId: String) {
        val current = _state.value
        if (current is OrchestratorState.Generating && current.requestId == requestId) {
            NativeInferenceEngine.cancel(contextHandle)
        }
    }

    // endregion
}

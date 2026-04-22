package com.r2h.twinklevoice.orchestration

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.DeadObjectException
import android.os.IBinder
import android.os.RemoteException
import android.util.Log
import io.r2h.engine.api.ISessionOrchestratorCallback
import io.r2h.engine.api.IR2hEngineService
import io.r2h.engine.api.model.AiDecisionResult
import io.r2h.engine.api.model.ClientSessionRegistration
import io.r2h.engine.api.model.EngineError
import io.r2h.engine.api.model.ErrorCode
import io.r2h.engine.api.model.ErrorStage
import io.r2h.engine.api.model.SessionContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "TwinkleEngineSession"

/** Engine service package. Must match the engine app's applicationId. */
private const val ENGINE_PACKAGE  = "io.r2h.engine"
private const val ENGINE_SERVICE  = "io.r2h.engine.app.EngineService"
private const val CLIENT_APP_ID   = "com.r2h.twinklevoice"

/**
 * Manages the IPC connection to the R2H AI Engine service for TwinkleVoice.
 *
 * Responsibilities:
 *  - Bind and unbind from [IR2hEngineService]
 *  - Expose a [connectionState] flow for the ViewModel to observe
 *  - Provide a single [orchestrate] method that wraps [IR2hEngineService.orchestrateSession]
 *  - Register and maintain a client session heartbeat
 *  - Guard against [DeadObjectException] on every IPC call — never throw across the boundary
 *
 * One instance per ViewModel. Create in [TwinkleOrchestrationViewModel] and
 * call [disconnect] from [ViewModel.onCleared].
 */
class TwinkleEngineSession(private val context: Context) {

    private val _connectionState = MutableStateFlow(false)
    val connectionState: StateFlow<Boolean> = _connectionState.asStateFlow()

    private var engineService: IR2hEngineService? = null
    private var sessionId: String? = null
    private val binding = AtomicBoolean(false)

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            Log.d(TAG, "onServiceConnected: $name")
            engineService = IR2hEngineService.Stub.asInterface(binder)
            registerClientSession()
            _connectionState.value = true
        }

        override fun onServiceDisconnected(name: ComponentName) {
            Log.w(TAG, "onServiceDisconnected: $name — will not auto-rebind")
            engineService = null
            sessionId = null
            binding.set(false)
            _connectionState.value = false
        }

        override fun onBindingDied(name: ComponentName) {
            Log.w(TAG, "onBindingDied: $name")
            engineService = null
            sessionId = null
            binding.set(false)
            _connectionState.value = false
        }

        override fun onNullBinding(name: ComponentName) {
            Log.e(TAG, "onNullBinding: $name — engine returned null IBinder (security check failed?)")
            binding.set(false)
        }
    }

    /** Binds to the engine service. Safe to call multiple times — only binds once. */
    fun connect() {
        if (binding.getAndSet(true)) return
        Log.d(TAG, "connect: binding to engine service")
        val intent = Intent().apply {
            setClassName(ENGINE_PACKAGE, ENGINE_SERVICE)
        }
        val bound = context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        if (!bound) {
            Log.w(TAG, "connect: bindService returned false — engine app not installed?")
            binding.set(false)
        }
    }

    /** Unbinds from the engine and cleans up the session record. */
    fun disconnect() {
        unregisterClientSession()
        engineService = null
        if (binding.getAndSet(false)) {
            try {
                context.unbindService(serviceConnection)
            } catch (e: IllegalArgumentException) {
                Log.w(TAG, "disconnect: service was not bound", e)
            }
        }
        _connectionState.value = false
    }

    /**
     * Submits [context] to the engine's orchestration pipeline.
     *
     * [listener] receives async callbacks: [OrchestrationListener.onThinking]
     * for streaming chunks, [OrchestrationListener.onDecision] for the final
     * decision, and [OrchestrationListener.onError] on failure.
     *
     * If the engine is not connected, [OrchestrationListener.onError] is
     * called immediately with [ErrorCode.NO_ACTIVE_RUNTIME].
     */
    fun orchestrate(context: SessionContext, listener: OrchestrationListener) {
        val service = engineService
        if (service == null) {
            Log.w(TAG, "orchestrate: engine not connected, delivering immediate error")
            listener.onError(
                EngineError(
                    stage   = ErrorStage.IPC,
                    code    = ErrorCode.NO_ACTIVE_RUNTIME,
                    message = "Engine service not connected. Bind first.",
                ),
            )
            return
        }

        val callback = object : ISessionOrchestratorCallback.Stub() {
            override fun onDecision(result: AiDecisionResult) {
                listener.onDecision(result)
            }

            override fun onThinkingChunk(chunk: String) {
                listener.onThinking(chunk)
            }

            override fun onError(error: EngineError) {
                listener.onError(error)
            }
        }

        try {
            service.orchestrateSession(context, callback)
        } catch (e: DeadObjectException) {
            Log.e(TAG, "orchestrate: engine died during call", e)
            engineService = null
            _connectionState.value = false
            listener.onError(
                EngineError(
                    stage   = ErrorStage.IPC,
                    code    = ErrorCode.NO_ACTIVE_RUNTIME,
                    message = "Engine process died unexpectedly.",
                ),
            )
        } catch (e: RemoteException) {
            Log.e(TAG, "orchestrate: RemoteException", e)
            listener.onError(
                EngineError(
                    stage   = ErrorStage.IPC,
                    code    = ErrorCode.INTERNAL_ERROR,
                    message = e.message ?: "IPC error.",
                ),
            )
        }
    }

    /** Returns true if the engine is connected and the API version is compatible (≥ 2). */
    fun isAvailable(): Boolean {
        return try {
            val service = engineService ?: return false
            service.apiVersion >= 2
        } catch (e: RemoteException) {
            false
        }
    }

    private fun registerClientSession() {
        val service = engineService ?: return
        try {
            val registration = ClientSessionRegistration(
                appId       = CLIENT_APP_ID,
                displayName = "R2H TwinkleVoice",
                sessionTag  = "twinkle_main",
            )
            sessionId = service.registerClientSession(registration)
            Log.d(TAG, "registerClientSession: id=$sessionId")
        } catch (e: RemoteException) {
            Log.w(TAG, "registerClientSession: failed", e)
        }
    }

    private fun unregisterClientSession() {
        val service = engineService ?: return
        val id = sessionId ?: return
        try {
            service.unregisterClientSession(id)
            sessionId = null
        } catch (_: RemoteException) {
            // Engine may already be dead — ignore
        }
    }
}

/** Listener for async callbacks from the engine's orchestration pipeline. */
interface OrchestrationListener {
    /** Called zero or more times as the model streams reasoning text. */
    fun onThinking(chunk: String)

    /** Called exactly once on success. */
    fun onDecision(result: AiDecisionResult)

    /** Called exactly once on failure. [onDecision] is NOT called. */
    fun onError(error: EngineError)
}

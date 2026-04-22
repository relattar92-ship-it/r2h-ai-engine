package com.r2h.twinklevoice.orchestration

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.r2h.engine.api.model.AiDecisionResult
import io.r2h.engine.api.model.ConversationTurn
import io.r2h.engine.api.model.EngineError
import io.r2h.engine.api.model.ErrorCode
import io.r2h.engine.api.model.SessionContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "TwinkleOrchVM"

/**
 * The AI orchestration brain for R2H-TwinkleVoice.
 *
 * This ViewModel is THE source of truth for all AI-directed state. Every
 * visible UI surface — hero card, primary CTA, plan progress, active stage,
 * degraded engine banner, last-action summary — derives its content from
 * [state] and renders nothing that [state] does not mandate.
 *
 * Flow ownership:
 *  - User interaction → [submitUserRequest] or [processVoiceRecording]
 *  - [TwinkleEngineSession] → engine IPC
 *  - [TwinkleToolExecutor] → real tool execution
 *  - [_state] → Compose UI via [state] StateFlow
 *
 * Multi-step plan execution:
 *  When the model returns a MULTI_STEP decision, [executePlan] walks through
 *  the steps sequentially. Each step updates [_state] so the hero card's
 *  progress list reflects real-time execution status.
 *
 * Multimodal voice chain:
 *  [processVoiceRecording] is the entry point for the audio → STT →
 *  orchestration → action chain. The audio file is transcribed by
 *  [TwinkleToolExecutor.execute("transcribe_audio", ...)] and the resulting
 *  text is fed back to [submitUserRequest] to get the next AI decision.
 */
class TwinkleOrchestrationViewModel(
    application: Application,
) : AndroidViewModel(application) {

    // ── Public state ───────────────────────────────────────────────────────────

    private val _state = MutableStateFlow<TwinkleOrchestrationState>(
        TwinkleOrchestrationState.Idle
    )
    val state: StateFlow<TwinkleOrchestrationState> = _state.asStateFlow()

    // ── Internal dependencies ──────────────────────────────────────────────────

    private val engineSession = TwinkleEngineSession(application.applicationContext)
    private val toolExecutor  = TwinkleToolExecutor(application.applicationContext)

    // Conversation history for multi-turn context
    private val conversationHistory = mutableListOf<ConversationTurn>()

    // ── Lifecycle ──────────────────────────────────────────────────────────────

    init {
        _state.value = TwinkleOrchestrationState.Connecting

        // Reflect engine connection state immediately
        engineSession.connectionState
            .onEach { connected ->
                Log.d(TAG, "engine connection changed: connected=$connected")
                when {
                    connected && _state.value is TwinkleOrchestrationState.Connecting -> {
                        _state.value = TwinkleOrchestrationState.Ready()
                    }
                    connected && _state.value is TwinkleOrchestrationState.EngineUnavailable -> {
                        _state.value = TwinkleOrchestrationState.Ready()
                    }
                    !connected -> {
                        _state.value = TwinkleOrchestrationState.EngineUnavailable(
                            reason     = "انقطع الاتصال بالمحرك.",
                            isRetrying = false,
                        )
                    }
                }
            }
            .launchIn(viewModelScope)

        engineSession.connect()
    }

    override fun onCleared() {
        super.onCleared()
        engineSession.disconnect()
    }

    // ── User-facing API ────────────────────────────────────────────────────────

    /**
     * Primary entry point: submit a text request for AI orchestration.
     *
     * The model receives [userMessage] plus the current [conversationHistory]
     * and the full [TwinkleToolRegistry.allTools] catalog, then returns a
     * typed [AiDecisionResult] that drives the next state transition.
     *
     * @param userMessage  The user's intent in natural language.
     * @param appStateJson Optional JSON blob describing the current UI state
     *                     (active screen, selected character, etc.).
     * @param toolSubset   Override which tools are visible to the model.
     *                     Defaults to the full catalog.
     */
    fun submitUserRequest(
        userMessage: String,
        appStateJson: String = "",
        toolSubset: List<io.r2h.engine.api.model.ToolDefinition> = TwinkleToolRegistry.allTools(),
    ) {
        val requestId = UUID.randomUUID().toString()
        Log.d(TAG, "submitUserRequest: id=$requestId msg='${userMessage.take(60)}'")

        _state.value = TwinkleOrchestrationState.Thinking(requestId)

        conversationHistory.add(
            ConversationTurn(role = ConversationTurn.ROLE_USER, content = userMessage)
        )

        val context = SessionContext(
            requestId           = requestId,
            appId               = APP_ID,
            userMessage         = userMessage,
            appState            = appStateJson,
            conversationHistory = conversationHistory.takeLast(MAX_HISTORY_TURNS),
            availableTools      = toolSubset,
        )

        engineSession.orchestrate(context, object : OrchestrationListener {
            override fun onThinking(chunk: String) {
                val current = _state.value
                if (current is TwinkleOrchestrationState.Thinking && current.requestId == requestId) {
                    _state.value = current.copy(chunks = current.chunks + chunk)
                }
            }

            override fun onDecision(result: AiDecisionResult) {
                Log.d(TAG, "onDecision: type=${result.decisionType} tool=${result.toolName}")
                if (result.decisionType == AiDecisionResult.TYPE_TEXT_RESPONSE ||
                    result.decisionType == AiDecisionResult.TYPE_CLARIFICATION
                ) {
                    conversationHistory.add(
                        ConversationTurn(
                            role    = ConversationTurn.ROLE_ASSISTANT,
                            content = result.textResponse,
                        )
                    )
                }
                handleDecision(result)
            }

            override fun onError(error: EngineError) {
                Log.e(TAG, "onError: stage=${error.stage} code=${error.code} msg='${error.message}'")
                _state.value = TwinkleOrchestrationState.Error(
                    requestId     = requestId,
                    message       = error.message,
                    isRecoverable = error.code != ErrorCode.MODEL_NOT_LOADABLE &&
                                    error.code != ErrorCode.PERMISSION_DENIED,
                )
            }
        })
    }

    /**
     * Multimodal voice-to-action chain.
     *
     * 1. Invokes the [TwinkleToolRegistry.TRANSCRIBE_AUDIO] tool on [audioFilePath].
     * 2. On success, feeds the transcript into [submitUserRequest].
     * 3. On failure, transitions to [TwinkleOrchestrationState.Error].
     *
     * This is the full audio → STT → AI-orchestration → action chain.
     *
     * @param audioFilePath Absolute path to the recorded WAV/M4A/MP3 file.
     * @param appStateJson  Optional UI context JSON sent alongside the transcript.
     */
    fun processVoiceRecording(audioFilePath: String, appStateJson: String = "") {
        val requestId = UUID.randomUUID().toString()
        Log.d(TAG, "processVoiceRecording: file=$audioFilePath")

        _state.value = TwinkleOrchestrationState.ExecutingTool(
            requestId   = requestId,
            toolName    = TwinkleToolRegistry.TRANSCRIBE_AUDIO,
            displayHint = "جارٍ تحليل الصوت...",
        )

        viewModelScope.launch {
            val result = toolExecutor.execute(
                TwinkleToolRegistry.TRANSCRIBE_AUDIO,
                mapOf("audio_path" to audioFilePath, "language" to "ar"),
            )

            when (result) {
                is TwinkleToolResult.AudioTranscription -> {
                    Log.i(TAG, "processVoiceRecording: transcription='${result.text.take(60)}'")
                    // Feed the transcript into the orchestration pipeline
                    submitUserRequest(
                        userMessage  = result.text,
                        appStateJson = appStateJson,
                        // Use voice-optimised tool subset: no need to offer audio tools again
                        toolSubset   = TwinkleToolRegistry.allTools().filter {
                            it.name != TwinkleToolRegistry.TRANSCRIBE_AUDIO
                        },
                    )
                }
                is TwinkleToolResult.Failure -> {
                    _state.value = TwinkleOrchestrationState.Error(
                        requestId     = requestId,
                        message       = result.reason,
                        isRecoverable = result.isRetryable,
                    )
                }
                else -> {
                    // Unexpected result type
                    _state.value = TwinkleOrchestrationState.Error(
                        requestId     = requestId,
                        message       = "نتيجة غير متوقعة من تحليل الصوت.",
                        isRecoverable = true,
                    )
                }
            }
        }
    }

    /** Dismiss an error and return to [TwinkleOrchestrationState.Ready]. */
    fun dismissError() {
        if (_state.value is TwinkleOrchestrationState.Error) {
            _state.value = if (engineSession.isAvailable()) {
                TwinkleOrchestrationState.Ready()
            } else {
                TwinkleOrchestrationState.EngineUnavailable("المحرك غير متصل.")
            }
        }
    }

    /** Retry connection to the engine service. */
    fun retryConnection() {
        if (_state.value is TwinkleOrchestrationState.EngineUnavailable) {
            _state.value = TwinkleOrchestrationState.Connecting
            engineSession.connect()
        }
    }

    /** Clears conversation history and returns to [TwinkleOrchestrationState.Ready]. */
    fun resetSession() {
        conversationHistory.clear()
        _state.value = if (engineSession.isAvailable()) {
            TwinkleOrchestrationState.Ready()
        } else {
            TwinkleOrchestrationState.Connecting
        }
    }

    // ── Decision dispatch ──────────────────────────────────────────────────────

    private fun handleDecision(result: AiDecisionResult) {
        when (result.decisionType) {
            AiDecisionResult.TYPE_TOOL_CALL -> {
                _state.value = TwinkleOrchestrationState.ToolCallReady(
                    requestId  = result.requestId,
                    toolName   = result.toolName,
                    args       = result.toolArgs,
                    reasoning  = result.reasoning,
                    confidence = result.confidence,
                )
                executeSingleTool(result.requestId, result.toolName, result.toolArgs)
            }

            AiDecisionResult.TYPE_MULTI_STEP -> {
                val steps = result.steps.map { s ->
                    TwinkleOrchestrationState.PlanStep(
                        index       = s.stepIndex,
                        toolName    = s.toolName,
                        args        = s.toolArgs,
                        description = s.description,
                    )
                }
                _state.value = TwinkleOrchestrationState.PlanReady(
                    requestId = result.requestId,
                    steps     = steps,
                    reasoning = result.reasoning,
                )
                executePlan(result.requestId, steps)
            }

            AiDecisionResult.TYPE_TEXT_RESPONSE -> {
                _state.value = TwinkleOrchestrationState.TextAnswer(
                    requestId = result.requestId,
                    text      = result.textResponse,
                )
            }

            AiDecisionResult.TYPE_CLARIFICATION -> {
                _state.value = TwinkleOrchestrationState.NeedsClarification(
                    requestId = result.requestId,
                    question  = result.textResponse,
                )
            }

            AiDecisionResult.TYPE_NO_OP -> {
                _state.value = TwinkleOrchestrationState.Ready(
                    suggestedAction = "ماذا تريد أن تفعل؟",
                )
            }

            else -> {
                Log.w(TAG, "handleDecision: unknown type '${result.decisionType}'")
                _state.value = TwinkleOrchestrationState.Ready()
            }
        }
    }

    private fun executeSingleTool(requestId: String, toolName: String, args: Map<String, String>) {
        viewModelScope.launch {
            _state.value = TwinkleOrchestrationState.ExecutingTool(
                requestId   = requestId,
                toolName    = toolName,
                displayHint = TwinkleToolRegistry.allTools()
                    .find { it.name == toolName }?.description?.take(60) ?: toolName,
            )

            val result = toolExecutor.execute(toolName, args)
            Log.d(TAG, "executeSingleTool: result=${result::class.simpleName}")

            if (result is TwinkleToolResult.Failure) {
                _state.value = TwinkleOrchestrationState.Error(
                    requestId     = requestId,
                    message       = result.reason,
                    isRecoverable = result.isRetryable,
                )
            } else {
                _state.value = TwinkleOrchestrationState.ToolResult(
                    requestId         = requestId,
                    toolName          = toolName,
                    result            = result,
                    nextRecommendation = nextActionHint(toolName, result),
                )
            }
        }
    }

    /**
     * Executes a multi-step plan sequentially.
     *
     * Each step's status is updated in [_state] as it transitions from
     * PENDING → EXECUTING → DONE (or FAILED). The UI plan progress list
     * reads these statuses to show real-time execution state.
     *
     * If a step fails, the plan execution is halted and the state transitions
     * to [TwinkleOrchestrationState.Error] so the user can decide to retry.
     */
    private fun executePlan(requestId: String, initialSteps: List<TwinkleOrchestrationState.PlanStep>) {
        viewModelScope.launch {
            var currentSteps = initialSteps.toMutableList()

            currentSteps.forEachIndexed { i, step ->
                // Update current step index
                _state.value = TwinkleOrchestrationState.PlanReady(
                    requestId        = requestId,
                    steps            = currentSteps.map { if (it.index == i) it.copy(status = TwinkleOrchestrationState.StepStatus.EXECUTING) else it },
                    currentStepIndex = i,
                )
                currentSteps[i] = step.copy(status = TwinkleOrchestrationState.StepStatus.EXECUTING)

                val result = toolExecutor.execute(step.toolName, step.args)

                val finalStatus = if (result is TwinkleToolResult.Failure) {
                    TwinkleOrchestrationState.StepStatus.FAILED
                } else {
                    TwinkleOrchestrationState.StepStatus.DONE
                }
                currentSteps[i] = step.copy(status = finalStatus)

                _state.value = TwinkleOrchestrationState.PlanReady(
                    requestId        = requestId,
                    steps            = currentSteps.toList(),
                    currentStepIndex = i,
                )

                if (finalStatus == TwinkleOrchestrationState.StepStatus.FAILED) {
                    Log.w(TAG, "executePlan: step $i failed — halting plan")
                    _state.value = TwinkleOrchestrationState.Error(
                        requestId     = requestId,
                        message       = (result as TwinkleToolResult.Failure).reason,
                        isRecoverable = result.isRetryable,
                    )
                    return@launch
                }
            }

            // All steps completed
            Log.i(TAG, "executePlan: all ${currentSteps.size} steps completed")
            _state.value = TwinkleOrchestrationState.ToolResult(
                requestId         = requestId,
                toolName          = currentSteps.lastOrNull()?.toolName ?: "",
                result            = TwinkleToolResult.ProjectRevealed("plan_${requestId.take(8)}", "✦"),
                nextRecommendation = "مشاهدة النتيجة",
            )
        }
    }

    private fun nextActionHint(toolName: String, result: TwinkleToolResult): String = when {
        toolName == TwinkleToolRegistry.TRANSCRIBE_AUDIO -> "قل ما تريد فعله"
        toolName == TwinkleToolRegistry.SUGGEST_SCENARIO -> "إنشاء السرد"
        toolName == TwinkleToolRegistry.CREATE_NARRATION -> "إنشاء الفيديو"
        toolName == TwinkleToolRegistry.CREATE_CHARACTER -> "اختر المشهد"
        toolName == TwinkleToolRegistry.GENERATE_VIDEO   -> "مشاهدة النتيجة"
        toolName == TwinkleToolRegistry.REVEAL_PROJECT   -> "مشاركة المشروع"
        else -> "التالي"
    }

    companion object {
        private const val APP_ID           = "com.r2h.twinklevoice"
        private const val MAX_HISTORY_TURNS = 8
    }
}

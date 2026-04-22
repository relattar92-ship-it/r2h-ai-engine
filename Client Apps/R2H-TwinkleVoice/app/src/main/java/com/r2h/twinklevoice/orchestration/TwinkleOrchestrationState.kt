package com.r2h.twinklevoice.orchestration

/**
 * The single source of truth for all AI-directed state in R2H-TwinkleVoice.
 *
 * Every visible surface — the hero card, primary CTA, plan progress bar, tool
 * priority list, active stage indicator, fallback messaging, and last-action
 * banner — is derived exclusively from this sealed hierarchy. No screen reads
 * static UI data or button state directly.
 *
 * State machine transitions (simplified):
 *
 *   Idle ──► Connecting ──► Ready ──► Thinking ──► ToolCallReady
 *                                              └──► PlanReady ──► ExecutingStep
 *                                              └──► TextAnswer
 *                                              └──► NeedsClarification
 *   Any state ──► EngineUnavailable (on disconnect)
 *   Any state ──► Error (on failure)
 */
sealed interface TwinkleOrchestrationState {

    // ── Pre-session ────────────────────────────────────────────────────────────

    /** No session is active and no request is in flight. */
    data object Idle : TwinkleOrchestrationState

    /** Service bind in progress. UI shows engine-connecting indicator. */
    data object Connecting : TwinkleOrchestrationState

    /**
     * Engine is bound and healthy. The hero card shows the "ready to create"
     * prompt. CTA is enabled with the default action label.
     */
    data class Ready(
        val engineVersion: Int = 2,
        val suggestedAction: String = "",
    ) : TwinkleOrchestrationState

    // ── Session active ─────────────────────────────────────────────────────────

    /**
     * The model is generating a decision. UI shows a thinking animation.
     * [chunks] accumulates partial thinking output for a streaming indicator.
     */
    data class Thinking(
        val requestId: String,
        val chunks: String = "",
    ) : TwinkleOrchestrationState

    /**
     * The model chose a single tool. UI transitions immediately to execution.
     * [reasoning] may be shown as a subtle annotation on the hero card.
     */
    data class ToolCallReady(
        val requestId: String,
        val toolName: String,
        val args: Map<String, String>,
        val reasoning: String = "",
        val confidence: Float = 1.0f,
    ) : TwinkleOrchestrationState

    /**
     * The model produced a multi-step plan. UI shows the plan steps as a
     * progress list in the hero card; the CTA label becomes the active step.
     *
     * [currentStepIndex] is the index of the step being executed (0-based).
     */
    data class PlanReady(
        val requestId: String,
        val steps: List<PlanStep>,
        val currentStepIndex: Int = 0,
        val reasoning: String = "",
    ) : TwinkleOrchestrationState {

        val activeStep: PlanStep? get() = steps.getOrNull(currentStepIndex)
        val completedCount: Int get() = steps.count { it.status == StepStatus.DONE }
        val progressFraction: Float
            get() = if (steps.isEmpty()) 0f else completedCount.toFloat() / steps.size
    }

    /** A single step in a multi-step AI plan. */
    data class PlanStep(
        val index: Int,
        val toolName: String,
        val args: Map<String, String>,
        val description: String = "",
        val status: StepStatus = StepStatus.PENDING,
    )

    enum class StepStatus { PENDING, EXECUTING, DONE, FAILED }

    /**
     * A tool is being executed. UI shows the tool's display hint as the active
     * hero card subtitle and disables the primary CTA.
     */
    data class ExecutingTool(
        val requestId: String,
        val toolName: String,
        val displayHint: String,
    ) : TwinkleOrchestrationState

    /**
     * A tool execution returned a result. UI updates the hero card with the
     * result summary. [nextRecommendation] may be used as the new CTA label.
     */
    data class ToolResult(
        val requestId: String,
        val toolName: String,
        val result: TwinkleToolResult,
        val nextRecommendation: String = "",
    ) : TwinkleOrchestrationState

    /**
     * The model answered the user directly without invoking a tool.
     * UI shows the text in the hero card body and resets CTA to default.
     */
    data class TextAnswer(
        val requestId: String,
        val text: String,
    ) : TwinkleOrchestrationState

    /**
     * The model needs more input before it can decide. UI presents [question]
     * as an input prompt or dialog and disables the primary CTA until answered.
     */
    data class NeedsClarification(
        val requestId: String,
        val question: String,
    ) : TwinkleOrchestrationState

    // ── Degraded / error ───────────────────────────────────────────────────────

    /**
     * The engine service is not reachable. UI shows the degraded banner and
     * disables all AI-driven CTAs. Non-AI features remain available.
     */
    data class EngineUnavailable(
        val reason: String,
        val isRetrying: Boolean = false,
    ) : TwinkleOrchestrationState

    /**
     * A recoverable or fatal error occurred. [isRecoverable] controls whether
     * the UI offers a "Retry" action or navigates back to Idle.
     */
    data class Error(
        val requestId: String,
        val message: String,
        val isRecoverable: Boolean = true,
    ) : TwinkleOrchestrationState

    // ── Derived UI helpers ─────────────────────────────────────────────────────

    /** Returns true while the engine is actively computing something. */
    fun isWorking(): Boolean = this is Thinking || this is ExecutingTool

    /** Returns the label for the primary CTA button, or null to disable it. */
    fun primaryCtaLabel(): String? = when (this) {
        is Idle, is Connecting -> null
        is Ready -> if (suggestedAction.isNotBlank()) suggestedAction else "ابدأ الآن"
        is Thinking -> null
        is ToolCallReady -> "تنفيذ"
        is PlanReady -> activeStep?.description?.ifBlank { "التالي" } ?: "تنفيذ الخطة"
        is ExecutingTool -> null
        is ToolResult -> nextRecommendation.ifBlank { "التالي" }
        is TextAnswer -> "حسناً"
        is NeedsClarification -> "إجابة"
        is EngineUnavailable -> if (isRetrying) null else "إعادة الاتصال"
        is Error -> if (isRecoverable) "إعادة المحاولة" else null
    }

    /** Returns the hero card headline text. */
    fun heroHeadline(): String = when (this) {
        is Idle -> "مرحباً!"
        is Connecting -> "جارٍ الاتصال..."
        is Ready -> "جاهز للإبداع ✦"
        is Thinking -> "أفكر..."
        is ToolCallReady -> toolDisplayName(toolName)
        is PlanReady -> activeStep?.description ?: "جارٍ التخطيط"
        is ExecutingTool -> displayHint
        is ToolResult -> toolSuccessHeadline(toolName)
        is TextAnswer -> text.take(60).let { if (text.length > 60) "$it…" else it }
        is NeedsClarification -> "أحتاج مزيداً من المعلومات"
        is EngineUnavailable -> "المحرك غير متاح"
        is Error -> "حدث خطأ"
    }

    /** Returns the hero card subtitle (secondary text). */
    fun heroSubtitle(): String = when (this) {
        is Idle -> "اضغط لبدء تجربتك"
        is Connecting -> "يتصل بمحرك الذكاء الاصطناعي"
        is Ready -> suggestedAction.ifBlank { "ماذا تريد أن تفعل اليوم؟" }
        is Thinking -> chunks.takeLast(80).ifBlank { "يحلل طلبك..." }
        is ToolCallReady -> reasoning.ifBlank { "" }
        is PlanReady -> "${completedCount}/${steps.size} خطوة"
        is ExecutingTool -> "يعمل..."
        is ToolResult -> "تم بنجاح"
        is TextAnswer -> ""
        is NeedsClarification -> question
        is EngineUnavailable -> reason
        is Error -> message
    }

    private fun toolDisplayName(toolName: String): String = when (toolName) {
        "transcribe_audio"  -> "تحويل الصوت"
        "generate_video"    -> "إنشاء الفيديو"
        "create_character"  -> "إنشاء الشخصية"
        "suggest_scenario"  -> "اقتراح السيناريو"
        "create_narration"  -> "إنشاء السرد"
        "reveal_project"    -> "عرض المشروع"
        else                -> toolName
    }

    private fun toolSuccessHeadline(toolName: String): String = when (toolName) {
        "transcribe_audio"  -> "تم تحويل الصوت ✓"
        "generate_video"    -> "يتم إنشاء الفيديو ✦"
        "create_character"  -> "تم إنشاء الشخصية ✓"
        "suggest_scenario"  -> "السيناريو جاهز ✦"
        "create_narration"  -> "النص جاهز ✓"
        "reveal_project"    -> "المشروع جاهز ✦"
        else                -> "تم ✓"
    }
}

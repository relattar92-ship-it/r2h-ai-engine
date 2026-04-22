package com.r2h.twinklevoice.orchestration

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [TwinkleOrchestrationState] derived UI helpers.
 *
 * All helpers are pure functions — no Android APIs, no coroutines.
 * These tests verify that every state variant produces the expected
 * label, headline, subtitle, and working status so the UI always
 * has truthful content.
 */
class TwinkleOrchestrationStateTest {

    // ── isWorking ──────────────────────────────────────────────────────────────

    @Test
    fun `isWorking returns true for Thinking`() {
        val state = TwinkleOrchestrationState.Thinking(requestId = "r1")
        assertTrue(state.isWorking())
    }

    @Test
    fun `isWorking returns true for ExecutingTool`() {
        val state = TwinkleOrchestrationState.ExecutingTool(
            requestId   = "r1",
            toolName    = "generate_video",
            displayHint = "...",
        )
        assertTrue(state.isWorking())
    }

    @Test
    fun `isWorking returns false for Ready`() {
        assertFalse(TwinkleOrchestrationState.Ready().isWorking())
    }

    @Test
    fun `isWorking returns false for Idle`() {
        assertFalse(TwinkleOrchestrationState.Idle.isWorking())
    }

    @Test
    fun `isWorking returns false for ToolResult`() {
        val state = TwinkleOrchestrationState.ToolResult(
            requestId = "r1",
            toolName  = "generate_video",
            result    = TwinkleToolResult.VideoGeneration(
                jobId = "j1", estimatedMs = 30_000L
            ),
        )
        assertFalse(state.isWorking())
    }

    @Test
    fun `isWorking returns false for Error`() {
        assertFalse(TwinkleOrchestrationState.Error(requestId = "r1", message = "oops").isWorking())
    }

    // ── primaryCtaLabel ────────────────────────────────────────────────────────

    @Test
    fun `primaryCtaLabel is null for Idle`() {
        assertNull(TwinkleOrchestrationState.Idle.primaryCtaLabel())
    }

    @Test
    fun `primaryCtaLabel is null for Connecting`() {
        assertNull(TwinkleOrchestrationState.Connecting.primaryCtaLabel())
    }

    @Test
    fun `primaryCtaLabel returns default CTA for Ready with blank suggestion`() {
        val label = TwinkleOrchestrationState.Ready(suggestedAction = "").primaryCtaLabel()
        assertEquals("ابدأ الآن", label)
    }

    @Test
    fun `primaryCtaLabel returns suggestedAction when present`() {
        val label = TwinkleOrchestrationState.Ready(suggestedAction = "سجّل الآن").primaryCtaLabel()
        assertEquals("سجّل الآن", label)
    }

    @Test
    fun `primaryCtaLabel is null for Thinking`() {
        assertNull(TwinkleOrchestrationState.Thinking(requestId = "r1").primaryCtaLabel())
    }

    @Test
    fun `primaryCtaLabel is null for ExecutingTool`() {
        assertNull(
            TwinkleOrchestrationState.ExecutingTool(
                requestId   = "r1",
                toolName    = "generate_video",
                displayHint = "...",
            ).primaryCtaLabel()
        )
    }

    @Test
    fun `primaryCtaLabel returns nextRecommendation for ToolResult`() {
        val state = TwinkleOrchestrationState.ToolResult(
            requestId          = "r1",
            toolName           = "create_character",
            result             = TwinkleToolResult.CharacterCreated("c1", "🦊", "الثعلب"),
            nextRecommendation = "اختر المشهد",
        )
        assertEquals("اختر المشهد", state.primaryCtaLabel())
    }

    @Test
    fun `primaryCtaLabel falls back to default for ToolResult with blank recommendation`() {
        val state = TwinkleOrchestrationState.ToolResult(
            requestId = "r1",
            toolName  = "create_character",
            result    = TwinkleToolResult.CharacterCreated("c1", "🦊", "الثعلب"),
        )
        assertEquals("التالي", state.primaryCtaLabel())
    }

    @Test
    fun `primaryCtaLabel is retry for recoverable Error`() {
        val label = TwinkleOrchestrationState.Error(
            requestId     = "r1",
            message       = "oops",
            isRecoverable = true,
        ).primaryCtaLabel()
        assertEquals("إعادة المحاولة", label)
    }

    @Test
    fun `primaryCtaLabel is null for non-recoverable Error`() {
        val label = TwinkleOrchestrationState.Error(
            requestId     = "r1",
            message       = "fatal",
            isRecoverable = false,
        ).primaryCtaLabel()
        assertNull(label)
    }

    @Test
    fun `primaryCtaLabel for EngineUnavailable not retrying returns reconnect label`() {
        val label = TwinkleOrchestrationState.EngineUnavailable(
            reason     = "انقطع الاتصال",
            isRetrying = false,
        ).primaryCtaLabel()
        assertEquals("إعادة الاتصال", label)
    }

    @Test
    fun `primaryCtaLabel for EngineUnavailable while retrying is null`() {
        val label = TwinkleOrchestrationState.EngineUnavailable(
            reason     = "...",
            isRetrying = true,
        ).primaryCtaLabel()
        assertNull(label)
    }

    // ── heroHeadline ───────────────────────────────────────────────────────────

    @Test
    fun `heroHeadline for Ready returns ready string`() {
        val headline = TwinkleOrchestrationState.Ready().heroHeadline()
        assertEquals("جاهز للإبداع ✦", headline)
    }

    @Test
    fun `heroHeadline for Thinking is thinking string`() {
        val headline = TwinkleOrchestrationState.Thinking(requestId = "r1").heroHeadline()
        assertEquals("أفكر...", headline)
    }

    @Test
    fun `heroHeadline for TextAnswer is truncated to 60 chars with ellipsis`() {
        val longText = "أ".repeat(80)
        val headline = TwinkleOrchestrationState.TextAnswer(requestId = "r1", text = longText).heroHeadline()
        assertTrue(headline.endsWith("…"))
        assertTrue(headline.length <= 61) // 60 chars + ellipsis
    }

    @Test
    fun `heroHeadline for TextAnswer uses full text when under 60 chars`() {
        val shortText = "مرحباً!"
        val headline = TwinkleOrchestrationState.TextAnswer(requestId = "r1", text = shortText).heroHeadline()
        assertEquals(shortText, headline)
    }

    @Test
    fun `heroHeadline for EngineUnavailable is unavailable string`() {
        val headline = TwinkleOrchestrationState.EngineUnavailable(reason = "x").heroHeadline()
        assertEquals("المحرك غير متاح", headline)
    }

    @Test
    fun `heroHeadline for Error is error string`() {
        val headline = TwinkleOrchestrationState.Error(requestId = "r1", message = "x").heroHeadline()
        assertEquals("حدث خطأ", headline)
    }

    // ── heroSubtitle ───────────────────────────────────────────────────────────

    @Test
    fun `heroSubtitle for Ready returns suggestedAction when present`() {
        val subtitle = TwinkleOrchestrationState.Ready(suggestedAction = "ابدأ هنا").heroSubtitle()
        assertEquals("ابدأ هنا", subtitle)
    }

    @Test
    fun `heroSubtitle for Ready falls back to default when suggestedAction is blank`() {
        val subtitle = TwinkleOrchestrationState.Ready(suggestedAction = "").heroSubtitle()
        assertEquals("ماذا تريد أن تفعل اليوم؟", subtitle)
    }

    @Test
    fun `heroSubtitle for Thinking uses last 80 chars of chunks`() {
        val chunks = "أ".repeat(100)
        val subtitle = TwinkleOrchestrationState.Thinking(requestId = "r1", chunks = chunks).heroSubtitle()
        assertEquals(chunks.takeLast(80), subtitle)
    }

    @Test
    fun `heroSubtitle for Thinking with blank chunks returns fallback`() {
        val subtitle = TwinkleOrchestrationState.Thinking(requestId = "r1").heroSubtitle()
        assertEquals("يحلل طلبك...", subtitle)
    }

    @Test
    fun `heroSubtitle for Error returns the message`() {
        val subtitle = TwinkleOrchestrationState.Error(
            requestId = "r1",
            message   = "تعذّر الاتصال",
        ).heroSubtitle()
        assertEquals("تعذّر الاتصال", subtitle)
    }

    @Test
    fun `heroSubtitle for NeedsClarification returns the question`() {
        val subtitle = TwinkleOrchestrationState.NeedsClarification(
            requestId = "r1",
            question  = "ما اسم المستقبل؟",
        ).heroSubtitle()
        assertEquals("ما اسم المستقبل؟", subtitle)
    }

    // ── PlanReady computed properties ──────────────────────────────────────────

    @Test
    fun `PlanReady progressFraction is 0 when all steps pending`() {
        val steps = List(4) { i ->
            TwinkleOrchestrationState.PlanStep(index = i, toolName = "tool_$i")
        }
        val state = TwinkleOrchestrationState.PlanReady(requestId = "r1", steps = steps)
        assertEquals(0f, state.progressFraction, 0.001f)
    }

    @Test
    fun `PlanReady progressFraction is 1 when all steps done`() {
        val steps = List(3) { i ->
            TwinkleOrchestrationState.PlanStep(
                index   = i,
                toolName = "tool_$i",
                status  = TwinkleOrchestrationState.StepStatus.DONE,
            )
        }
        val state = TwinkleOrchestrationState.PlanReady(requestId = "r1", steps = steps)
        assertEquals(1f, state.progressFraction, 0.001f)
    }

    @Test
    fun `PlanReady progressFraction is 0_5 when half done`() {
        val steps = listOf(
            TwinkleOrchestrationState.PlanStep(0, "t0", mapOf(), status = TwinkleOrchestrationState.StepStatus.DONE),
            TwinkleOrchestrationState.PlanStep(1, "t1", mapOf(), status = TwinkleOrchestrationState.StepStatus.DONE),
            TwinkleOrchestrationState.PlanStep(2, "t2", mapOf(), status = TwinkleOrchestrationState.StepStatus.PENDING),
            TwinkleOrchestrationState.PlanStep(3, "t3", mapOf(), status = TwinkleOrchestrationState.StepStatus.PENDING),
        )
        val state = TwinkleOrchestrationState.PlanReady(requestId = "r1", steps = steps)
        assertEquals(0.5f, state.progressFraction, 0.001f)
    }

    @Test
    fun `PlanReady activeStep returns step at currentStepIndex`() {
        val steps = List(3) { i ->
            TwinkleOrchestrationState.PlanStep(index = i, toolName = "tool_$i")
        }
        val state = TwinkleOrchestrationState.PlanReady(
            requestId        = "r1",
            steps            = steps,
            currentStepIndex = 1,
        )
        assertNotNull(state.activeStep)
        assertEquals("tool_1", state.activeStep?.toolName)
    }

    @Test
    fun `PlanReady activeStep is null for out-of-bounds index`() {
        val steps = listOf(
            TwinkleOrchestrationState.PlanStep(index = 0, toolName = "tool_0"),
        )
        val state = TwinkleOrchestrationState.PlanReady(
            requestId        = "r1",
            steps            = steps,
            currentStepIndex = 5, // out of bounds
        )
        assertNull(state.activeStep)
    }

    @Test
    fun `PlanReady progressFraction is 0 for empty steps list`() {
        val state = TwinkleOrchestrationState.PlanReady(requestId = "r1", steps = emptyList())
        assertEquals(0f, state.progressFraction, 0.001f)
    }
}

package com.r2h_twinklevoice.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.r2h.twinklevoice.orchestration.TwinkleOrchestrationState
import com.r2h.twinklevoice.orchestration.TwinkleOrchestrationViewModel
import com.r2h.twinklevoice.orchestration.TwinkleToolResult
import com.r2h_twinklevoice.R
import com.r2h_twinklevoice.ui.components.*
import com.r2h_twinklevoice.ui.theme.TwinklePalette
import com.r2h_twinklevoice.ui.theme.TwinkleVoiceTheme

/**
 * AI-directed dashboard. All dynamic content — hero headline, subtitle, CTA label,
 * avatar, plan progress, tool results, and degraded-mode banners — derives exclusively
 * from [TwinkleOrchestrationState]. Nothing is hardcoded.
 *
 * The split into a stateful wrapper ([DashboardScreen]) and a stateless inner
 * composable ([DashboardScreenContent]) allows the inner composable to be
 * previewed with any arbitrary state without a real ViewModel.
 */
@Composable
fun DashboardScreen(
    viewModel: TwinkleOrchestrationViewModel,
    modifier: Modifier = Modifier,
    onNavigateToVoice: () -> Unit = {},
    onNavigateToStudio: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()

    DashboardScreenContent(
        state          = state,
        modifier       = modifier,
        onVoiceRecord  = onNavigateToVoice,
        onStudioOpen   = onNavigateToStudio,
        onCtaClick     = {
            when (state) {
                is TwinkleOrchestrationState.Ready              -> onNavigateToVoice()
                is TwinkleOrchestrationState.ToolResult         -> onNavigateToStudio()
                is TwinkleOrchestrationState.TextAnswer         -> viewModel.resetSession()
                is TwinkleOrchestrationState.NeedsClarification -> { /* handled by inline input */ }
                is TwinkleOrchestrationState.EngineUnavailable  -> viewModel.retryConnection()
                is TwinkleOrchestrationState.Error              -> viewModel.dismissError()
                else -> {}
            }
        },
        onDismissError = viewModel::dismissError,
        onRetryEngine  = viewModel::retryConnection,
    )
}

@Composable
internal fun DashboardScreenContent(
    state: TwinkleOrchestrationState,
    modifier: Modifier = Modifier,
    onVoiceRecord: () -> Unit = {},
    onStudioOpen: () -> Unit = {},
    onCtaClick: () -> Unit = {},
    onDismissError: () -> Unit = {},
    onRetryEngine: () -> Unit = {},
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            modifier       = modifier.fillMaxSize(),
            topBar         = { DashboardTopBar(state) },
            bottomBar      = { DashboardBottomNavigation(onVoiceRecord, onStudioOpen) },
            containerColor = TwinklePalette.BgBase,
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // Degraded-mode banner — above hero so user sees it immediately
                if (state is TwinkleOrchestrationState.EngineUnavailable) {
                    EngineUnavailableBanner(state, onRetryEngine)
                }

                // Primary AI-directed hero card — every piece of dynamic content from state
                OrchestrationHeroCard(
                    state      = state,
                    onCtaClick = onCtaClick,
                    onClose    = onDismissError,
                )

                // Multi-step plan progress — only present during plan execution
                if (state is TwinkleOrchestrationState.PlanReady) {
                    PlanProgressCard(state)
                }

                // Last-tool result summary — only present after a tool completes
                if (state is TwinkleOrchestrationState.ToolResult) {
                    ToolResultCard(state, onNextAction = onStudioOpen)
                }

                SectionHeader(title = stringResource(R.string.section_discover), icon = "✦")

                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    FeatureCard(
                        title    = stringResource(R.string.feature_mirror_title),
                        subtitle = stringResource(R.string.feature_mirror_subtitle),
                        icon     = "✦",
                        onClick  = onVoiceRecord,
                    )
                    FeatureCard(
                        title    = stringResource(R.string.feature_cartoon_title),
                        subtitle = stringResource(R.string.feature_cartoon_subtitle),
                        icon     = "🎨",
                        onClick  = onStudioOpen,
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

// ── Hero card ──────────────────────────────────────────────────────────────────

/**
 * The hero card is the single most visible surface. Its headline, subtitle, CTA,
 * and avatar all derive from [state] — nothing is static.
 */
@Composable
private fun OrchestrationHeroCard(
    state: TwinkleOrchestrationState,
    onCtaClick: () -> Unit,
    onClose: () -> Unit,
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), tier = GlassTier.HERO) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.Top,
            ) {
                TwinkleIconBubble(size = 28.dp, onClick = onClose) {
                    Text("✕", color = TwinklePalette.White40, fontSize = 12.sp)
                }
                OrchestrationStatusPill(state)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Headline: animated cross-fade on every state change
            AnimatedContent(
                targetState  = state.heroHeadline(),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label        = "heroHeadline",
            ) { headline ->
                Text(
                    text          = headline,
                    color         = TwinklePalette.Pink400,
                    fontSize      = 24.sp,
                    fontWeight    = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Subtitle: animated; blank subtitle collapses the space cleanly
            AnimatedContent(
                targetState  = state.heroSubtitle(),
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label        = "heroSubtitle",
            ) { subtitle ->
                if (subtitle.isNotBlank()) {
                    Text(
                        text       = subtitle,
                        color      = TwinklePalette.White70,
                        fontSize   = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier              = Modifier.fillMaxWidth(),
                verticalAlignment     = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                HeroAvatarFromState(state)

                val ctaLabel = state.primaryCtaLabel()
                when {
                    ctaLabel != null -> {
                        TwinklePrimaryButton(
                            label       = ctaLabel,
                            onClick     = onCtaClick,
                            leadingIcon = { Text("▶", color = Color.White, fontSize = 14.sp) },
                            modifier    = Modifier.weight(1f).padding(start = 16.dp),
                        )
                    }
                    state.isWorking() -> {
                        // Indeterminate progress bar while engine is active
                        LinearProgressIndicator(
                            modifier     = Modifier
                                .weight(1f)
                                .padding(start = 16.dp)
                                .height(4.dp)
                                .clip(CircleShape),
                            color        = TwinklePalette.Pink400,
                            trackColor   = TwinklePalette.White22,
                        )
                    }
                }
            }
        }
    }
}

/** Resolves the avatar emoji from the current state; falls back to the default character. */
@Composable
private fun HeroAvatarFromState(state: TwinkleOrchestrationState) {
    val emoji = when {
        state is TwinkleOrchestrationState.ToolResult &&
                state.result is TwinkleToolResult.CharacterCreated ->
            (state.result as TwinkleToolResult.CharacterCreated).avatarEmoji

        state is TwinkleOrchestrationState.ToolResult &&
                state.result is TwinkleToolResult.ProjectRevealed ->
            (state.result as TwinkleToolResult.ProjectRevealed).thumbnailEmoji

        else -> "👱‍♀️"
    }
    TwinkleAvatarFrame(size = 64.dp) {
        Text(emoji, fontSize = 32.sp)
    }
}

// ── Status pill ────────────────────────────────────────────────────────────────

@Composable
private fun OrchestrationStatusPill(state: TwinkleOrchestrationState) {
    val label = when (state) {
        is TwinkleOrchestrationState.Connecting        -> "يتصل..."
        is TwinkleOrchestrationState.Thinking          -> "يفكر..."
        is TwinkleOrchestrationState.ExecutingTool     -> "ينفذ"
        is TwinkleOrchestrationState.EngineUnavailable -> "غير متصل"
        is TwinkleOrchestrationState.Error             -> "خطأ"
        is TwinkleOrchestrationState.ToolResult        -> "تم ✓"
        else -> stringResource(R.string.dashboard_greeting)
    }
    TwinkleStatusPill(label = label, variant = StatusPillVariant.PINK, icon = "✦")
}

// ── Plan progress card ─────────────────────────────────────────────────────────

/**
 * Shown during multi-step plan execution. Each step's status is reflected in
 * real-time as the ViewModel executes them sequentially.
 */
@Composable
private fun PlanProgressCard(state: TwinkleOrchestrationState.PlanReady) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier            = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically,
            ) {
                Text(
                    text       = "خطة الإنشاء",
                    color      = TwinklePalette.White,
                    fontWeight = FontWeight.Bold,
                    fontSize   = 16.sp,
                )
                Text(
                    text       = "${state.completedCount}/${state.steps.size}",
                    color      = TwinklePalette.Pink400,
                    fontSize   = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            LinearProgressIndicator(
                progress   = { state.progressFraction },
                modifier   = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color      = TwinklePalette.Pink400,
                trackColor = TwinklePalette.White22,
            )

            state.steps.forEach { step -> PlanStepRow(step) }
        }
    }
}

@Composable
private fun PlanStepRow(step: TwinkleOrchestrationState.PlanStep) {
    val (icon, color) = when (step.status) {
        TwinkleOrchestrationState.StepStatus.DONE      -> "✓" to TwinklePalette.Pink400
        TwinkleOrchestrationState.StepStatus.EXECUTING -> "⟳" to TwinklePalette.White
        TwinkleOrchestrationState.StepStatus.FAILED    -> "✕" to Color.Red
        TwinkleOrchestrationState.StepStatus.PENDING   -> "○" to TwinklePalette.White40
    }
    Row(
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(icon, color = color, fontSize = 14.sp)
        Text(
            text     = step.description.ifBlank { step.toolName },
            color    = TwinklePalette.White70,
            fontSize = 13.sp,
        )
    }
}

// ── Tool result card ───────────────────────────────────────────────────────────

/** Brief summary of the last completed tool action and a nudge toward the next step. */
@Composable
private fun ToolResultCard(
    state: TwinkleOrchestrationState.ToolResult,
    onNextAction: () -> Unit,
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier            = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("آخر إجراء", color = TwinklePalette.White40, fontSize = 12.sp)
            Text(
                text       = state.toolName.replace("_", " ").replaceFirstChar { it.uppercase() },
                color      = TwinklePalette.White,
                fontWeight = FontWeight.SemiBold,
                fontSize   = 15.sp,
            )
            if (state.nextRecommendation.isNotBlank()) {
                TwinkleGhostButton(
                    label    = state.nextRecommendation,
                    onClick  = onNextAction,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

// ── Engine unavailable banner ─────────────────────────────────────────────────

/** Degraded-mode banner. Shown above the hero card when engine IPC is down. */
@Composable
private fun EngineUnavailableBanner(
    state: TwinkleOrchestrationState.EngineUnavailable,
    onRetry: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x44FF4444))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text("المحرك غير متاح", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(state.reason, color = TwinklePalette.White70, fontSize = 12.sp)
        }
        if (state.isRetrying) {
            CircularProgressIndicator(
                modifier    = Modifier.size(20.dp),
                color       = TwinklePalette.Pink400,
                strokeWidth = 2.dp,
            )
        } else {
            TwinkleGhostButton(label = "إعادة الاتصال", onClick = onRetry)
        }
    }
}

// ── Structural composables ────────────────────────────────────────────────────

@Composable
private fun DashboardTopBar(state: TwinkleOrchestrationState) {
    val avatarEmoji = if (state is TwinkleOrchestrationState.ToolResult &&
        state.result is TwinkleToolResult.CharacterCreated)
        (state.result as TwinkleToolResult.CharacterCreated).avatarEmoji
    else "🦊"

    TwinkleTopBar(
        title       = stringResource(R.string.dashboard_title),
        leftAction  = {
            TwinkleIconBubble(size = 36.dp) { Text(avatarEmoji, fontSize = 18.sp) }
        },
        rightAction = {
            TwinkleIconBubble(size = 36.dp) {
                Text("⚙", fontSize = 18.sp, color = TwinklePalette.White70)
            }
        },
    )
}

@Composable
private fun DashboardBottomNavigation(onVoiceRecord: () -> Unit, onStudioOpen: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .background(Color(0xD11C0A16)),
    ) {
        Row(
            modifier              = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            NavigationItem(icon = "✦",  label = "الرئيسية",  active = true,  onClick = {})
            NavigationItem(icon = "🎬", label = "صناعة",     active = false, onClick = onStudioOpen)

            // Centre orb — primary voice-record entry point
            Box(modifier = Modifier.offset(y = (-10).dp)) {
                TwinkleOrbButton(onClick = onVoiceRecord, size = 56.dp) {
                    Text("✦", color = Color.Black, fontSize = 24.sp)
                }
            }

            NavigationItem(icon = "📚", label = "مكتبي",    active = false, onClick = {})
            NavigationItem(icon = "🛡",  label = "البطاقات", active = false, onClick = {})
        }
    }
}

@Composable
private fun NavigationItem(icon: String, label: String, active: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(bottom = 8.dp),
    ) {
        TwinkleIconBubble(
            size     = 36.dp,
            onClick  = onClick,
            modifier = if (active)
                Modifier.background(PrimaryGradient, CircleShape).padding(2.dp)
            else Modifier,
        ) { Text(icon, fontSize = 16.sp) }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text       = label,
            fontSize   = 10.sp,
            color      = if (active) TwinklePalette.Pink400 else TwinklePalette.White40,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SectionHeader(title: String, icon: String, modifier: Modifier = Modifier) {
    Row(
        modifier              = modifier.fillMaxWidth(),
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text       = title,
            style      = MaterialTheme.typography.headlineMedium,
            color      = TwinklePalette.White,
            fontWeight = FontWeight.Bold,
        )
        Text(text = icon, color = TwinklePalette.Pink400, fontSize = 18.sp)
    }
}

@Composable
private fun FeatureCard(
    title: String,
    subtitle: String,
    icon: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Column(
            modifier            = Modifier.fillMaxWidth().padding(16.dp),
            horizontalAlignment = Alignment.End,
        ) {
            TwinkleIconBubble(size = 40.dp) {
                Text(icon, fontSize = 18.sp, color = TwinklePalette.Pink400)
            }
            Spacer(modifier = Modifier.height(40.dp))
            Text(text = title,    fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TwinklePalette.White)
            Text(text = subtitle, fontSize = 12.sp, color = TwinklePalette.White40)
        }
    }
}

// ── Previews ──────────────────────────────────────────────────────────────────

@Preview
@Composable
private fun DashboardReadyPreview() {
    TwinkleVoiceTheme {
        DashboardScreenContent(state = TwinkleOrchestrationState.Ready(suggestedAction = "سجّل رسالتك"))
    }
}

@Preview
@Composable
private fun DashboardThinkingPreview() {
    TwinkleVoiceTheme {
        DashboardScreenContent(
            state = TwinkleOrchestrationState.Thinking(requestId = "preview", chunks = "يحلل طلبك...")
        )
    }
}

@Preview
@Composable
private fun DashboardEngineUnavailablePreview() {
    TwinkleVoiceTheme {
        DashboardScreenContent(
            state = TwinkleOrchestrationState.EngineUnavailable(reason = "انقطع الاتصال بالمحرك.")
        )
    }
}

package com.r2h_twinklevoice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.r2h.twinklevoice.orchestration.TwinkleOrchestrationState
import com.r2h.twinklevoice.orchestration.TwinkleOrchestrationViewModel
import com.r2h.twinklevoice.orchestration.TwinkleToolResult
import com.r2h_twinklevoice.ui.components.GlassCard
import com.r2h_twinklevoice.ui.components.TwinkleGhostButton
import com.r2h_twinklevoice.ui.components.TwinklePrimaryButton
import com.r2h_twinklevoice.ui.theme.TwinklePalette
import com.r2h_twinklevoice.ui.theme.TwinkleType
import com.r2h_twinklevoice.ui.theme.TwinkleVoiceTheme

/**
 * Video generation screen. Driven entirely by [TwinkleOrchestrationState]:
 *
 *  - [ExecutingTool] with tool = generate_video → indeterminate progress + status text
 *  - [ToolResult]    with result = VideoGeneration → job queued confirmation + ETA
 *  - [ToolResult]    with result = ProjectRevealed → video ready to view
 *  - [Error]         → error message with retry
 *
 * The screen does NOT hard-code a progress float; all display text is derived
 * from state so the UI is always truthful about what the engine is doing.
 */
@Composable
fun VideoGenerationScreen(
    viewModel: TwinkleOrchestrationViewModel,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onProjectRevealed: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()

    // Auto-navigate once project is revealed
    LaunchedEffect(state) {
        if (state is TwinkleOrchestrationState.ToolResult &&
            (state as TwinkleOrchestrationState.ToolResult).result is TwinkleToolResult.ProjectRevealed
        ) {
            onProjectRevealed()
        }
    }

    VideoGenerationScreenContent(
        state        = state,
        modifier     = modifier,
        onBack       = onBack,
        onRetry      = viewModel::dismissError,
    )
}

@Composable
internal fun VideoGenerationScreenContent(
    state: TwinkleOrchestrationState,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onRetry: () -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TwinklePalette.BgBase),
        contentAlignment = Alignment.Center,
    ) {
        // Background sparkles
        SparkleBackground()

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier            = Modifier.padding(horizontal = 24.dp),
        ) {
            // Central progress ring
            VideoProgressRing(state)

            Spacer(modifier = Modifier.height(48.dp))

            // Status headline from orchestration state
            Text(
                text      = state.heroHeadline(),
                style     = TwinkleType.headlineLg.copy(
                    color      = TwinklePalette.White,
                    fontWeight = FontWeight.Bold,
                    fontSize   = 24.sp,
                ),
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Status badge
            if (state.heroSubtitle().isNotBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(TwinklePalette.PlumDeep)
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                ) {
                    Text(
                        text      = state.heroSubtitle(),
                        style     = TwinkleType.labelMd.copy(
                            color      = TwinklePalette.Pink400,
                            fontWeight = FontWeight.Bold,
                        ),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Action row — depends on state
            VideoGenerationActions(state, onBack, onRetry)
        }
    }
}

@Composable
private fun VideoProgressRing(state: TwinkleOrchestrationState) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(200.dp)) {
        // Outer glow
        Box(
            modifier = Modifier
                .size(180.dp)
                .blur(30.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            TwinklePalette.Pink400.copy(alpha = 0.2f),
                            Color.Transparent,
                        )
                    ),
                    shape = CircleShape,
                ),
        )

        when (state) {
            is TwinkleOrchestrationState.ExecutingTool -> {
                // Indeterminate spinner while the tool is running
                CircularProgressIndicator(
                    modifier    = Modifier.size(140.dp),
                    color       = TwinklePalette.Pink400,
                    strokeWidth = 6.dp,
                    trackColor  = TwinklePalette.White22,
                )
                Text("✦", color = TwinklePalette.Pink400, fontSize = 32.sp)
            }

            is TwinkleOrchestrationState.ToolResult -> {
                // Video generation job queued — show estimated time
                val estimatedSec = if (state.result is TwinkleToolResult.VideoGeneration)
                    (state.result as TwinkleToolResult.VideoGeneration).estimatedMs / 1000
                else 0L

                // Sweep gradient showing "in progress" state
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.sweepGradient(
                                0f to TwinklePalette.Pink400,
                                0.6f to TwinklePalette.Pink400,
                                0.6f to Color.Transparent,
                                1f to Color.Transparent,
                            )
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(TwinklePalette.BgBase),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (estimatedSec > 0) {
                                Text(
                                    text       = "${estimatedSec}s",
                                    color      = TwinklePalette.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize   = 28.sp,
                                )
                            }
                            Text("✦", color = TwinklePalette.Pink400, fontSize = 16.sp)
                        }
                    }
                }
            }

            is TwinkleOrchestrationState.Error -> {
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .clip(CircleShape)
                        .background(Color(0x44FF4444)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("✕", color = Color.Red, fontSize = 40.sp)
                }
            }

            else -> {
                // Connecting / Ready / other — show neutral ring
                CircularProgressIndicator(
                    modifier    = Modifier.size(140.dp),
                    color       = TwinklePalette.White22,
                    strokeWidth = 6.dp,
                    trackColor  = Color.Transparent,
                )
                Text("⌛", color = TwinklePalette.White40, fontSize = 32.sp)
            }
        }
    }
}

@Composable
private fun VideoGenerationActions(
    state: TwinkleOrchestrationState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    when (state) {
        is TwinkleOrchestrationState.Error -> {
            if (state.isRecoverable) {
                TwinklePrimaryButton(
                    label       = "إعادة المحاولة",
                    onClick     = onRetry,
                    leadingIcon = { Text("↻", color = Color.White, fontSize = 14.sp) },
                    modifier    = Modifier.fillMaxWidth(),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            TwinkleGhostButton(label = "العودة", onClick = onBack, modifier = Modifier.fillMaxWidth())
        }

        is TwinkleOrchestrationState.ToolResult -> {
            // Progress step dots showing job is queued
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment     = Alignment.CenterVertically,
            ) {
                repeat(5) { index ->
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(if (index >= 2) 24.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (index == 4) TwinklePalette.Pink400 else TwinklePalette.White40),
                    )
                }
            }
        }

        else -> {
            // Progress dots while working
            LinearProgressIndicator(
                modifier   = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                color      = TwinklePalette.Pink400,
                trackColor = TwinklePalette.White22,
            )
        }
    }
}

@Composable
private fun SparkleBackground() {
    Box(modifier = Modifier.fillMaxSize()) {
        val positions = listOf(
            Alignment.TopStart, Alignment.TopEnd,
            Alignment.BottomStart, Alignment.BottomEnd,
        )
        repeat(10) { index ->
            Text(
                text     = "✦",
                color    = TwinklePalette.Pink400.copy(alpha = 0.3f),
                fontSize = 12.sp,
                modifier = Modifier
                    .align(positions[index % 4])
                    .padding(
                        start  = (20 + index * 30).dp,
                        top    = (40 + index * 50).dp,
                        end    = (20 + index * 20).dp,
                        bottom = (40 + index * 40).dp,
                    ),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun VideoGenerationExecutingPreview() {
    TwinkleVoiceTheme {
        VideoGenerationScreenContent(
            state = TwinkleOrchestrationState.ExecutingTool(
                requestId   = "preview",
                toolName    = "generate_video",
                displayHint = "جارٍ إنشاء الفيديو...",
            )
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun VideoGenerationQueuedPreview() {
    TwinkleVoiceTheme {
        VideoGenerationScreenContent(
            state = TwinkleOrchestrationState.ToolResult(
                requestId         = "preview",
                toolName          = "generate_video",
                result            = TwinkleToolResult.VideoGeneration(
                    jobId       = "job_abc123",
                    estimatedMs = 45_000L,
                    songType    = "standard",
                    scene       = "stars",
                ),
                nextRecommendation = "مشاهدة النتيجة",
            )
        )
    }
}

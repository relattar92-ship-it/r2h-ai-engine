package com.r2h_twinklevoice.ui

import android.media.MediaRecorder
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.r2h.twinklevoice.orchestration.TwinkleOrchestrationState
import com.r2h.twinklevoice.orchestration.TwinkleOrchestrationViewModel
import com.r2h_twinklevoice.ui.theme.TwinklePalette
import com.r2h_twinklevoice.ui.theme.TwinkleType
import com.r2h_twinklevoice.ui.theme.TwinkleVoiceTheme

/**
 * Voice recording screen — the entry point for the full multimodal chain:
 *   record audio → [TwinkleOrchestrationViewModel.processVoiceRecording] →
 *   STT transcription → orchestrateSession → AI decision → UI update.
 *
 * The recording lifecycle (start/stop) is managed locally. When the user
 * stops recording the audio file path is handed to the ViewModel, which
 * owns the rest of the chain from transcription through tool execution.
 *
 * Once the ViewModel reaches a terminal state (ToolCallReady, PlanReady,
 * TextAnswer) [onNavigateToDashboard] is triggered so the result is visible
 * on the hero card.
 */
@Composable
fun VoiceRecordingScreen(
    viewModel: TwinkleOrchestrationViewModel,
    modifier: Modifier = Modifier,
    onClose: () -> Unit = {},
    onNavigateToDashboard: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    var isRecording by remember { mutableStateOf(false) }
    // Fixed output path per screen instance — cleared when the screen leaves composition
    val audioFilePath = remember {
        "${context.cacheDir.absolutePath}/twinkle_voice_${System.currentTimeMillis()}.m4a"
    }
    var recorderRef by remember { mutableStateOf<MediaRecorder?>(null) }

    // Navigate away once the orchestration chain delivers a concrete result
    LaunchedEffect(state) {
        when (state) {
            is TwinkleOrchestrationState.ToolCallReady,
            is TwinkleOrchestrationState.PlanReady,
            is TwinkleOrchestrationState.TextAnswer,
            is TwinkleOrchestrationState.NeedsClarification -> onNavigateToDashboard()
            else -> {}
        }
    }

    // Release MediaRecorder if the screen is removed mid-recording
    DisposableEffect(Unit) {
        onDispose {
            recorderRef?.runCatching { stop(); release() }
            recorderRef = null
        }
    }

    VoiceRecordingScreenContent(
        state        = state,
        isRecording  = isRecording,
        onStartRecord = {
            @Suppress("DEPRECATION")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(audioFilePath)
                prepare()
                start()
            }
            recorderRef = recorder
            isRecording = true
        },
        onStopRecord = {
            recorderRef?.runCatching { stop(); release() }
            recorderRef = null
            isRecording = false
            // Hand off to orchestration: STT → orchestrateSession → decision
            viewModel.processVoiceRecording(audioFilePath)
        },
        onClose = {
            recorderRef?.runCatching { stop(); release() }
            recorderRef = null
            onClose()
        },
    )
}

@Composable
internal fun VoiceRecordingScreenContent(
    state: TwinkleOrchestrationState,
    isRecording: Boolean,
    onStartRecord: () -> Unit,
    onStopRecord: () -> Unit,
    onClose: () -> Unit,
) {
    val isProcessing = state.isWorking()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(TwinklePalette.PlumDeep, TwinklePalette.BgBase)
                )
            ),
    ) {
        // Top header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 48.dp, start = 24.dp, end = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text  = "تسجيل صوتي",
                style = TwinkleType.headlineMd.copy(
                    color      = TwinklePalette.Pink400,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(TwinklePalette.White22.copy(alpha = 0.1f))
                    .border(1.dp, TwinklePalette.White22, CircleShape)
                    .clickable { onClose() },
                contentAlignment = Alignment.Center,
            ) {
                Text("—", color = TwinklePalette.White70, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // Status text — driven by orchestration state when processing
            val headline = when {
                isProcessing -> state.heroHeadline()
                isRecording  -> "جارٍ التسجيل..."
                else         -> "جاهز للتسجيل"
            }
            Text(
                text      = headline,
                style     = TwinkleType.displayLg.copy(
                    color      = TwinklePalette.White,
                    fontWeight = FontWeight.Bold,
                ),
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))

            val subtitle = when {
                isProcessing -> state.heroSubtitle()
                isRecording  -> "اضغط مرة أخرى للإيقاف"
                else         -> "سجّل رسالتك بصوتك"
            }
            Text(
                text      = subtitle,
                style     = TwinkleType.bodyLg.copy(color = TwinklePalette.White70),
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(48.dp))

            // Waveform / progress zone
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(TwinklePalette.PlumCard.copy(alpha = 0.6f))
                    .border(
                        1.dp,
                        TwinklePalette.White22.copy(alpha = 0.1f),
                        RoundedCornerShape(24.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    isProcessing -> {
                        CircularProgressIndicator(
                            color       = TwinklePalette.Pink400,
                            strokeWidth = 3.dp,
                            modifier    = Modifier.size(40.dp),
                        )
                    }
                    isRecording -> {
                        // Active waveform indicator: taller bars in the centre
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment     = Alignment.CenterVertically,
                        ) {
                            val heights = listOf(20, 36, 56, 72, 80, 72, 56, 36, 20)
                            heights.forEach { h ->
                                Box(
                                    modifier = Modifier
                                        .size(width = 6.dp, height = h.dp)
                                        .clip(CircleShape)
                                        .background(TwinklePalette.Pink400),
                                )
                            }
                        }
                    }
                    else -> {
                        // Idle dots
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment     = Alignment.CenterVertically,
                        ) {
                            repeat(20) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(TwinklePalette.White22),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(64.dp))

            // Record / stop button — disabled while orchestration is processing
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .background(
                        if (isProcessing)
                            Brush.radialGradient(colors = listOf(TwinklePalette.White22, TwinklePalette.White22))
                        else
                            Brush.radialGradient(
                                colors = listOf(TwinklePalette.Pink400, TwinklePalette.Pink600)
                            )
                    )
                    .then(
                        if (!isProcessing) Modifier.clickable {
                            if (isRecording) onStopRecord() else onStartRecord()
                        } else Modifier
                    ),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    isProcessing -> CircularProgressIndicator(
                        color       = TwinklePalette.White,
                        strokeWidth = 3.dp,
                        modifier    = Modifier.size(32.dp),
                    )
                    isRecording  -> Text("⏹", color = Color.Black, fontSize = 32.sp)
                    else         -> Text("🎤", color = Color.Black, fontSize = 32.sp)
                }
            }

            // Clarification prompt from the AI
            if (state is TwinkleOrchestrationState.NeedsClarification) {
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text      = state.question,
                    color     = TwinklePalette.Pink400,
                    fontSize  = 15.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun VoiceRecordingIdlePreview() {
    TwinkleVoiceTheme {
        VoiceRecordingScreenContent(
            state        = TwinkleOrchestrationState.Ready(),
            isRecording  = false,
            onStartRecord = {},
            onStopRecord = {},
            onClose      = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun VoiceRecordingActivePreview() {
    TwinkleVoiceTheme {
        VoiceRecordingScreenContent(
            state        = TwinkleOrchestrationState.Ready(),
            isRecording  = true,
            onStartRecord = {},
            onStopRecord = {},
            onClose      = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun VoiceRecordingProcessingPreview() {
    TwinkleVoiceTheme {
        VoiceRecordingScreenContent(
            state        = TwinkleOrchestrationState.Thinking(requestId = "preview"),
            isRecording  = false,
            onStartRecord = {},
            onStopRecord = {},
            onClose      = {},
        )
    }
}

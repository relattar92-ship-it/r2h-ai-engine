package com.r2h_twinklevoice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.r2h_twinklevoice.ui.theme.TwinkleType
import com.r2h_twinklevoice.ui.theme.TwinkleVoiceTheme

/**
 * Studio configuration screen. User selects song type and scene, then taps
 * "Generate Video". The tap calls [TwinkleOrchestrationViewModel.submitUserRequest]
 * with the selected configuration as a structured intent message. The model then
 * decides what tool to invoke (typically generate_video after confirming a character).
 *
 * While the ViewModel is working, the generate button is replaced by a progress
 * indicator so the user cannot submit duplicate requests.
 */
@Composable
fun StudioConfigScreen(
    viewModel: TwinkleOrchestrationViewModel,
    modifier: Modifier = Modifier,
    onNavigate: (String) -> Unit = {},
    onNavigateToVideoGeneration: () -> Unit = {},
) {
    val state by viewModel.state.collectAsState()

    var selectedSongType by remember { mutableStateOf("standard") }
    var selectedScene    by remember { mutableStateOf("stars") }

    // Navigate to generation screen once the model triggers video generation
    LaunchedEffect(state) {
        if (state is TwinkleOrchestrationState.ExecutingTool &&
            (state as TwinkleOrchestrationState.ExecutingTool).toolName == "generate_video"
        ) {
            onNavigateToVideoGeneration()
        }
    }

    StudioConfigScreenContent(
        state            = state,
        selectedSongType = selectedSongType,
        selectedScene    = selectedScene,
        modifier         = modifier,
        onSongTypeChange = { selectedSongType = it },
        onSceneChange    = { selectedScene = it },
        onNavigate       = onNavigate,
        onGenerate       = {
            // Build a natural-language intent so the model can plan
            // the full tool chain (character check → narration → generate_video)
            viewModel.submitUserRequest(
                userMessage  = "أريد إنشاء فيديو بنوع الأغنية: $selectedSongType والمشهد: $selectedScene",
                appStateJson = """{"screen":"studio","songType":"$selectedSongType","scene":"$selectedScene"}""",
                toolSubset   = com.r2h.twinklevoice.orchestration.TwinkleToolRegistry.studioSessionTools(),
            )
        },
    )
}

@Composable
internal fun StudioConfigScreenContent(
    state: TwinkleOrchestrationState,
    selectedSongType: String,
    selectedScene: String,
    modifier: Modifier = Modifier,
    onSongTypeChange: (String) -> Unit = {},
    onSceneChange: (String) -> Unit = {},
    onNavigate: (String) -> Unit = {},
    onGenerate: () -> Unit = {},
) {
    val isWorking = state.isWorking()

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            modifier       = modifier.fillMaxSize(),
            topBar         = {
                TwinkleTopBar(
                    title       = stringResource(R.string.studio_config_title),
                    leftAction  = {
                        TwinkleIconBubble(size = 36.dp) { Text("🦊", fontSize = 18.sp) }
                    },
                    rightAction = {
                        TwinkleIconBubble(size = 36.dp) {
                            Text("⚙", fontSize = 18.sp, color = TwinklePalette.White70)
                        }
                    },
                )
            },
            bottomBar      = {
                TwinkleBottomNav(currentRoute = "studio", onNavigate = onNavigate)
            },
            containerColor = TwinklePalette.BgBase,
        ) { paddingValues ->
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                // Background glow
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    TwinklePalette.Pink400.copy(alpha = 0.15f),
                                    Color.Transparent,
                                )
                            )
                        ),
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(32.dp),
                ) {
                    // AI status card — shown while engine is thinking/executing
                    if (isWorking) {
                        AiStatusCard(state)
                    }

                    // Character preview
                    CharacterPreviewSection(state)

                    // Song type selection (user config fed into the AI request)
                    SongTypeSection(selectedSongType, onSongTypeChange)

                    // Scene selection (user config fed into the AI request)
                    SceneSection(selectedScene, onSceneChange)

                    // Generate button / progress indicator
                    GenerateSection(
                        state       = state,
                        isWorking   = isWorking,
                        onGenerate  = onGenerate,
                    )
                }
            }
        }
    }
}

// ── AI status card ─────────────────────────────────────────────────────────────

/** Shown at the top of the screen while the ViewModel is working. */
@Composable
private fun AiStatusCard(state: TwinkleOrchestrationState) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier              = Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment     = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(
                modifier    = Modifier.size(24.dp),
                color       = TwinklePalette.Pink400,
                strokeWidth = 3.dp,
            )
            Column {
                Text(
                    text       = state.heroHeadline(),
                    color      = TwinklePalette.White,
                    fontWeight = FontWeight.Bold,
                    fontSize   = 14.sp,
                )
                if (state.heroSubtitle().isNotBlank()) {
                    Text(text = state.heroSubtitle(), color = TwinklePalette.White70, fontSize = 12.sp)
                }
            }
        }
    }
}

// ── Character preview ──────────────────────────────────────────────────────────

@Composable
private fun CharacterPreviewSection(state: TwinkleOrchestrationState) {
    val (avatarEmoji, characterName) = when {
        state is TwinkleOrchestrationState.ToolResult &&
                state.result is TwinkleToolResult.CharacterCreated -> {
            val c = state.result as TwinkleToolResult.CharacterCreated
            c.avatarEmoji to c.displayName
        }
        else -> "🦊" to stringResource(R.string.character_smart_fox)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TwinkleAvatarFrame(size = 140.dp, glow = true) {
            Text(avatarEmoji, fontSize = 80.sp)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text      = characterName,
                style     = TwinkleType.displayLg.copy(color = TwinklePalette.White, fontSize = 24.sp),
                textAlign = TextAlign.Center,
            )
            Text(
                text      = stringResource(R.string.character_selected_label),
                style     = TwinkleType.labelMd.copy(color = TwinklePalette.White40),
                textAlign = TextAlign.Center,
            )
        }
        TwinkleGhostButton(
            label    = stringResource(R.string.change_character),
            onClick  = {},
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

// ── Song type selection ────────────────────────────────────────────────────────

@Composable
private fun SongTypeSection(selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text     = stringResource(R.string.song_type_title),
            style    = TwinkleType.headlineMd.copy(color = TwinklePalette.White),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SongTypeCard(
                icon       = "▶",
                label      = stringResource(R.string.song_type_standard),
                isSelected = selected == "standard",
                onClick    = { onSelect("standard") },
                modifier   = Modifier.weight(1f),
            )
            SongTypeCard(
                icon       = "😄",
                label      = stringResource(R.string.song_type_fun),
                isSelected = selected == "fun",
                onClick    = { onSelect("fun") },
                modifier   = Modifier.weight(1f),
            )
            SongTypeCard(
                icon       = "🎵",
                label      = stringResource(R.string.song_type_name),
                isSelected = selected == "name",
                onClick    = { onSelect("name") },
                modifier   = Modifier.weight(1f),
            )
        }
    }
}

// ── Scene selection ────────────────────────────────────────────────────────────

@Composable
private fun SceneSection(selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text     = stringResource(R.string.scene_selection_title),
            style    = TwinkleType.headlineMd.copy(color = TwinklePalette.White),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SceneCard(
                icon       = "🎨",
                label      = stringResource(R.string.scene_colors_hall),
                isSelected = selected == "colors",
                onClick    = { onSelect("colors") },
                modifier   = Modifier.weight(1f),
            )
            SceneCard(
                icon       = "⭐",
                label      = stringResource(R.string.scene_stars_garden),
                isSelected = selected == "stars",
                onClick    = { onSelect("stars") },
                modifier   = Modifier.weight(1f),
            )
        }
    }
}

// ── Generate section ───────────────────────────────────────────────────────────

@Composable
private fun GenerateSection(
    state: TwinkleOrchestrationState,
    isWorking: Boolean,
    onGenerate: () -> Unit,
) {
    Column(
        modifier            = Modifier.padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state is TwinkleOrchestrationState.Error) {
            Text(
                text       = state.message,
                color      = Color.Red,
                fontSize   = 13.sp,
                textAlign  = TextAlign.Center,
                modifier   = Modifier.fillMaxWidth(),
            )
        }

        TwinklePrimaryButton(
            label       = if (isWorking) "جارٍ المعالجة..." else stringResource(R.string.generate_video),
            onClick     = { if (!isWorking) onGenerate() },
            leadingIcon = {
                if (isWorking) {
                    CircularProgressIndicator(
                        modifier    = Modifier.size(18.dp),
                        color       = Color.White,
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("🎬", fontSize = 18.sp)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ── Card sub-components ────────────────────────────────────────────────────────

@Composable
private fun SongTypeCard(
    icon: String,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier = modifier.aspectRatio(1f), active = isSelected, onClick = onClick) {
        Column(
            modifier            = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(icon, fontSize = 24.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text      = label,
                style     = TwinkleType.labelMd.copy(
                    color      = if (isSelected) TwinklePalette.Pink400 else TwinklePalette.White,
                    fontWeight = FontWeight.Bold,
                ),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SceneCard(
    icon: String,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassCard(modifier = modifier.height(100.dp), active = isSelected, onClick = onClick) {
        Column(
            modifier            = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(icon, fontSize = 24.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text      = label,
                style     = TwinkleType.labelMd.copy(
                    color      = if (isSelected) TwinklePalette.Pink400 else TwinklePalette.White,
                    fontWeight = FontWeight.Bold,
                ),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Preview
@Composable
private fun StudioConfigIdlePreview() {
    TwinkleVoiceTheme {
        StudioConfigScreenContent(
            state            = TwinkleOrchestrationState.Ready(),
            selectedSongType = "standard",
            selectedScene    = "stars",
        )
    }
}

@Preview
@Composable
private fun StudioConfigWorkingPreview() {
    TwinkleVoiceTheme {
        StudioConfigScreenContent(
            state            = TwinkleOrchestrationState.Thinking(requestId = "preview"),
            selectedSongType = "fun",
            selectedScene    = "colors",
        )
    }
}

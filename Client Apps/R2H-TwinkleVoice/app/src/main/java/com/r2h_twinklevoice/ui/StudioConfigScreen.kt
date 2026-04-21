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
import com.example.r2h_twinklevoice.R
import com.r2h_twinklevoice.ui.components.*
import com.r2h_twinklevoice.ui.theme.TwinklePalette
import com.r2h_twinklevoice.ui.theme.TwinkleType
import com.r2h_twinklevoice.ui.theme.TwinkleVoiceTheme

@Composable
fun StudioConfigScreen(
    modifier: Modifier = Modifier,
    onNavigate: (String) -> Unit = {}
) {
    var selectedSongType by remember { mutableStateOf("standard") }
    var selectedScene by remember { mutableStateOf("stars") }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            topBar = {
                TwinkleTopBar(
                    title = stringResource(R.string.studio_config_title),
                    leftAction = {
                        TwinkleIconBubble(size = 36.dp) {
                            Text("🦊", fontSize = 18.sp)
                        }
                    },
                    rightAction = {
                        TwinkleIconBubble(size = 36.dp) {
                            Text("⚙", fontSize = 18.sp, color = TwinklePalette.White70)
                        }
                    }
                )
            },
            bottomBar = {
                TwinkleBottomNav(
                    currentRoute = "studio",
                    onNavigate = onNavigate
                )
            },
            containerColor = TwinklePalette.BgBase
        ) { paddingValues ->
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                // Background Glow
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    TwinklePalette.Pink400.copy(alpha = 0.15f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(32.dp)
                ) {
                    // Character Section
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TwinkleAvatarFrame(size = 140.dp, glow = true) {
                            Text("🦊", fontSize = 80.sp)
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.character_smart_fox),
                                style = TwinkleType.displayLg.copy(
                                    color = TwinklePalette.White,
                                    fontSize = 24.sp
                                ),
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.character_selected_label),
                                style = TwinkleType.labelMd.copy(color = TwinklePalette.White40),
                                textAlign = TextAlign.Center
                            )
                        }

                        TwinkleGhostButton(
                            label = stringResource(R.string.change_character),
                            onClick = {},
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }

                    // Song Type Selection
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            text = stringResource(R.string.song_type_title),
                            style = TwinkleType.headlineMd.copy(color = TwinklePalette.White),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SongTypeCard(
                                icon = "▶",
                                label = stringResource(R.string.song_type_standard),
                                isSelected = selectedSongType == "standard",
                                onClick = { selectedSongType = "standard" },
                                modifier = Modifier.weight(1f)
                            )
                            SongTypeCard(
                                icon = "😄",
                                label = stringResource(R.string.song_type_fun),
                                isSelected = selectedSongType == "fun",
                                onClick = { selectedSongType = "fun" },
                                modifier = Modifier.weight(1f)
                            )
                            SongTypeCard(
                                icon = "🎵",
                                label = stringResource(R.string.song_type_name),
                                isSelected = selectedSongType == "name",
                                onClick = { selectedSongType = "name" },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Scene Selection
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(
                            text = stringResource(R.string.scene_selection_title),
                            style = TwinkleType.headlineMd.copy(color = TwinklePalette.White),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SceneCard(
                                icon = "🎨",
                                label = stringResource(R.string.scene_colors_hall),
                                isSelected = selectedScene == "colors",
                                onClick = { selectedScene = "colors" },
                                modifier = Modifier.weight(1f)
                            )
                            SceneCard(
                                icon = "⭐",
                                label = stringResource(R.string.scene_stars_garden),
                                isSelected = selectedScene == "stars",
                                onClick = { selectedScene = "stars" },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Generate Button
                    TwinklePrimaryButton(
                        label = stringResource(R.string.generate_video),
                        onClick = {},
                        leadingIcon = {
                            Text("🎬", fontSize = 18.sp)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SongTypeCard(
    icon: String,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.aspectRatio(1f),
        active = isSelected,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(icon, fontSize = 24.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = TwinkleType.labelMd.copy(
                    color = if (isSelected) TwinklePalette.Pink400 else TwinklePalette.White,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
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
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.height(100.dp),
        active = isSelected,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(icon, fontSize = 24.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = TwinkleType.labelMd.copy(
                    color = if (isSelected) TwinklePalette.Pink400 else TwinklePalette.White,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Preview
@Composable
fun StudioConfigScreenPreview() {
    TwinkleVoiceTheme {
        StudioConfigScreen()
    }
}

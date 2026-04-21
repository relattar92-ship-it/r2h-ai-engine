package com.r2h_twinklevoice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.r2h_twinklevoice.R
import com.r2h_twinklevoice.ui.components.GlassCard
import com.r2h_twinklevoice.ui.components.TwinkleIconBubble
import com.r2h_twinklevoice.ui.components.TwinkleToggle
import com.r2h_twinklevoice.ui.theme.TwinklePalette
import com.r2h_twinklevoice.ui.theme.TwinkleType
import com.r2h_twinklevoice.ui.theme.TwinkleVoiceTheme

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TwinklePalette.BgBase)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SettingsHeader(onBackClick = onBackClick)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Personal Section
                item {
                    SettingsSection(title = stringResource(R.string.section_personal)) {
                        SettingsNavigationItem(
                            title = stringResource(R.string.current_character),
                            subtitle = stringResource(R.string.character_smart_fox),
                            icon = "🦊"
                        )
                        Divider(color = TwinklePalette.White22.copy(alpha = 0.05f), thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsNavigationItem(
                            title = stringResource(R.string.profile),
                            subtitle = stringResource(R.string.user_name),
                            icon = "👤"
                        )
                    }
                }

                // Preferences Section
                item {
                    SettingsSection(title = stringResource(R.string.section_preferences)) {
                        SettingsToggleItem(
                            title = stringResource(R.string.notifications),
                            icon = "🔔",
                            checked = true
                        )
                        SettingsToggleItem(
                            title = stringResource(R.string.sounds),
                            icon = "🔊",
                            checked = true
                        )
                        SettingsToggleItem(
                            title = stringResource(R.string.language_arabic),
                            icon = "🌐",
                            checked = true
                        )
                        SettingsToggleItem(
                            title = stringResource(R.string.high_video_quality),
                            icon = "📺",
                            checked = false
                        )
                    }
                }

                // Account Section
                item {
                    SettingsSection(title = stringResource(R.string.section_account)) {
                        SettingsNavigationItem(
                            title = stringResource(R.string.security_privacy),
                            icon = "🛡️"
                        )
                        Divider(color = TwinklePalette.White22.copy(alpha = 0.05f), thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsNavigationItem(
                            title = stringResource(R.string.support_help),
                            icon = "📞"
                        )
                        Divider(color = TwinklePalette.White22.copy(alpha = 0.05f), thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsNavigationItem(
                            title = stringResource(R.string.rate_app),
                            icon = "⭐"
                        )
                    }
                }
                
                item {
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}

@Composable
fun SettingsHeader(
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 48.dp, start = 24.dp, end = 24.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Placeholder to balance the row
        Box(modifier = Modifier.size(44.dp))

        Text(
            text = stringResource(R.string.settings_title),
            style = TwinkleType.headlineLg.copy(
                color = TwinklePalette.White,
                fontWeight = FontWeight.Bold
            )
        )

        TwinkleIconBubble(onClick = onBackClick, size = 44.dp) {
            Text("－", color = TwinklePalette.White, fontSize = 18.sp)
        }
    }
}

@Composable
fun SettingsSection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = TwinkleType.titleMd.copy(
                color = TwinklePalette.White,
                fontWeight = FontWeight.Bold
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            textAlign = TextAlign.End
        )

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(content = content)
        }
    }
}

@Composable
fun SettingsNavigationItem(
    title: String,
    icon: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onClick: () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End
    ) {
        Text(
            text = "－",
            color = TwinklePalette.White40,
            fontSize = 16.sp,
            modifier = Modifier.padding(end = 8.dp)
        )

        Spacer(modifier = Modifier.weight(1f))

        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = TwinkleType.bodyLg.copy(
                    color = TwinklePalette.White,
                    fontWeight = FontWeight.SemiBold
                ),
                textAlign = TextAlign.End
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = TwinkleType.bodyMd.copy(color = TwinklePalette.White40),
                    textAlign = TextAlign.End
                )
            }
        }

        Text(icon, fontSize = 24.sp)
    }
}

@Composable
fun SettingsToggleItem(
    title: String,
    icon: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onCheckedChange: (Boolean) -> Unit = {}
) {
    var isChecked by remember { mutableStateOf(checked) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End
    ) {
        TwinkleToggle(
            checked = isChecked,
            onCheckedChange = {
                isChecked = it
                onCheckedChange(it)
            }
        )

        Spacer(modifier = Modifier.weight(1f))

        Text(
            text = title,
            style = TwinkleType.bodyLg.copy(
                color = TwinklePalette.White,
                fontWeight = FontWeight.SemiBold
            ),
            modifier = Modifier.padding(end = 12.dp),
            textAlign = TextAlign.End
        )

        Text(icon, fontSize = 24.sp)
    }
}

@Preview
@Composable
fun SettingsScreenPreview() {
    TwinkleVoiceTheme {
        SettingsScreen()
    }
}

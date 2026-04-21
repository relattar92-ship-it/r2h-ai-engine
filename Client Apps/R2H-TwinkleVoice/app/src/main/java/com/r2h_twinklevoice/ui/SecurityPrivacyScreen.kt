package com.r2h_twinklevoice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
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
fun SecurityPrivacyScreen(
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TwinklePalette.BgBase)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            SecurityPrivacyHeader(onBackClick = onBackClick)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Hero Status Card
                item {
                    SecurityHeroCard()
                }

                // Security Settings Section
                item {
                    SecuritySection(title = stringResource(R.string.security_settings_title)) {
                        SecurityToggleItem(
                            title = stringResource(R.string.safe_mode_label),
                            subtitle = stringResource(R.string.safe_mode_sub),
                            icon = "🛡️",
                            checked = true
                        )
                        Divider(color = TwinklePalette.White22.copy(alpha = 0.05f), thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                        SecurityToggleItem(
                            title = stringResource(R.string.local_storage_label),
                            subtitle = stringResource(R.string.local_storage_sub),
                            icon = "🔒",
                            checked = true
                        )
                        Divider(color = TwinklePalette.White22.copy(alpha = 0.05f), thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                        SecurityToggleItem(
                            title = stringResource(R.string.age_filter_label),
                            subtitle = stringResource(R.string.age_filter_sub),
                            icon = "👶",
                            checked = true
                        )
                        Divider(color = TwinklePalette.White22.copy(alpha = 0.05f), thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                        SecurityToggleItem(
                            title = stringResource(R.string.face_blur_label),
                            subtitle = stringResource(R.string.face_blur_sub),
                            icon = "🎭",
                            checked = false
                        )
                    }
                }

                // Activity Log Section
                item {
                    SecuritySection(title = stringResource(R.string.activity_log_title)) {
                        ActivityLogItem(
                            title = stringResource(R.string.activity_log_item1),
                            time = stringResource(R.string.time_today)
                        )
                        Divider(color = TwinklePalette.White22.copy(alpha = 0.05f), thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                        ActivityLogItem(
                            title = stringResource(R.string.activity_log_item2),
                            time = stringResource(R.string.time_yesterday)
                        )
                        Divider(color = TwinklePalette.White22.copy(alpha = 0.05f), thickness = 1.dp, modifier = Modifier.padding(horizontal = 16.dp))
                        ActivityLogItem(
                            title = stringResource(R.string.activity_log_item3),
                            time = "الثلاثاء"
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
fun SecurityPrivacyHeader(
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
            text = stringResource(R.string.security_privacy_title),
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
fun SecurityHeroCard(modifier: Modifier = Modifier) {
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .height(260.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Shield Icon with Glow
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .shadow(
                        elevation = 20.dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = TwinklePalette.Emerald400.copy(alpha = 0.4f),
                        spotColor = TwinklePalette.Emerald400.copy(alpha = 0.4f)
                    )
                    .clip(CircleShape)
                    .border(2.dp, TwinklePalette.Emerald400.copy(alpha = 0.3f), CircleShape)
                    .background(TwinklePalette.BgElevated),
                contentAlignment = Alignment.Center
            ) {
                Text("🛡️", fontSize = 32.sp)
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.app_in_safe_mode),
                style = TwinkleType.headlineMd.copy(
                    color = TwinklePalette.White,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.safe_mode_desc),
                style = TwinkleType.bodyMd.copy(color = TwinklePalette.White70),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Active Badge
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(TwinklePalette.Emerald400.copy(alpha = 0.12f))
                    .border(1.dp, TwinklePalette.Emerald400.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "✓",
                        color = TwinklePalette.Emerald400,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(end = 4.dp)
                    )
                    Text(
                        text = stringResource(R.string.protection_active),
                        style = TwinkleType.labelMd.copy(
                            color = TwinklePalette.Emerald400,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun SecuritySection(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = TwinkleType.headlineMd.copy(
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
fun SecurityToggleItem(
    title: String,
    subtitle: String,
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

        Column(
            horizontalAlignment = Alignment.End,
            modifier = Modifier.padding(end = 12.dp)
        ) {
            Text(
                text = title,
                style = TwinkleType.titleMd.copy(
                    color = TwinklePalette.White,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.End
            )
            Text(
                text = subtitle,
                style = TwinkleType.bodyMd.copy(color = TwinklePalette.White40),
                textAlign = TextAlign.End
            )
        }

        Text(icon, fontSize = 24.sp)
    }
}

@Composable
fun ActivityLogItem(
    title: String,
    time: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.End
    ) {
        Text(
            text = time,
            style = TwinkleType.bodyMd.copy(color = TwinklePalette.White40),
            modifier = Modifier.padding(end = 12.dp)
        )

        Spacer(modifier = Modifier.weight(1f))

        Text(
            text = title,
            style = TwinkleType.titleMd.copy(
                color = TwinklePalette.White,
                fontWeight = FontWeight.SemiBold
            ),
            textAlign = TextAlign.End,
            modifier = Modifier.padding(end = 12.dp)
        )

        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(TwinklePalette.Emerald400)
        )
    }
}

@Preview
@Composable
fun SecurityPrivacyScreenPreview() {
    TwinkleVoiceTheme {
        SecurityPrivacyScreen()
    }
}

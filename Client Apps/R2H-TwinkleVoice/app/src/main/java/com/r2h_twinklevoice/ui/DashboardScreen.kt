package com.r2h_twinklevoice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import com.r2h_twinklevoice.R
import com.r2h_twinklevoice.ui.components.*
import com.r2h_twinklevoice.ui.theme.TwinklePalette
import com.r2h_twinklevoice.ui.theme.TwinkleVoiceTheme

@Composable
fun DashboardScreen(
    modifier: Modifier = Modifier
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            topBar = {
                TwinkleTopBar(
                    title = stringResource(R.string.dashboard_title),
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
                DashboardBottomNavigation()
            },
            containerColor = TwinklePalette.BgBase
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                DashboardHeroCard()

                SectionHeader(
                    title = stringResource(R.string.section_discover),
                    icon = "✦"
                )

                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    FeatureCard(
                        title = stringResource(R.string.feature_mirror_title),
                        subtitle = stringResource(R.string.feature_mirror_subtitle),
                        icon = "✦",
                        onClick = {}
                    )
                    FeatureCard(
                        title = stringResource(R.string.feature_cartoon_title),
                        subtitle = stringResource(R.string.feature_cartoon_subtitle),
                        icon = "🎨",
                        onClick = {}
                    )
                }
                
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun DashboardHeroCard() {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        tier = GlassTier.HERO
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                TwinkleIconBubble(
                    size = 28.dp,
                    onClick = {},
                    modifier = Modifier.background(Color.Transparent)
                ) {
                    Text("✕", color = TwinklePalette.White40, fontSize = 12.sp)
                }

                TwinkleStatusPill(
                    label = stringResource(R.string.dashboard_greeting),
                    variant = StatusPillVariant.PINK,
                    icon = "✦"
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.dashboard_hello),
                color = Color(0xFFC54B3E),
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.dashboard_hero_subtitle),
                color = TwinklePalette.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TwinkleAvatarFrame(size = 64.dp) {
                    Text("👱‍♀️", fontSize = 32.sp)
                }

                TwinklePrimaryButton(
                    label = stringResource(R.string.dashboard_cta),
                    onClick = {},
                    leadingIcon = {
                        Text("▶", color = Color.White, fontSize = 14.sp)
                    },
                    modifier = Modifier.weight(1f).padding(start = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    icon: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = TwinklePalette.White,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = icon,
            color = TwinklePalette.Pink400,
            fontSize = 18.sp
        )
    }
}

@Composable
private fun FeatureCard(
    title: String,
    subtitle: String,
    icon: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.End
        ) {
            TwinkleIconBubble(size = 40.dp) {
                Text(icon, fontSize = 18.sp, color = TwinklePalette.Pink400)
            }
            
            Spacer(modifier = Modifier.height(40.dp))

            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TwinklePalette.White
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = TwinklePalette.White40
            )
        }
    }
}

@Composable
private fun DashboardBottomNavigation() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(84.dp)
            .background(Color(0xD11C0A16))
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            NavigationItem(icon = "✦", label = "الرئيسية", active = true)
            NavigationItem(icon = "🎬", label = "صناعة", active = false)
            
            // Center Orb Button
            Box(modifier = Modifier.offset(y = (-10).dp)) {
                TwinkleOrbButton(onClick = {}, size = 56.dp) {
                    Text("✦", color = Color.Black, fontSize = 24.sp)
                }
            }
            
            NavigationItem(icon = "📚", label = "مكتبي", active = false)
            NavigationItem(icon = "🛡", label = "البطاقات", active = false)
        }
    }
}

@Composable
private fun NavigationItem(
    icon: String,
    label: String,
    active: Boolean
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier.padding(bottom = 8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .then(
                    if (active) Modifier
                        .background(PrimaryGradient, CircleShape)
                        .padding(2.dp)
                    else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(icon, fontSize = 16.sp)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            fontSize = 10.sp,
            color = if (active) TwinklePalette.Pink400 else TwinklePalette.White40,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Preview
@Composable
fun DashboardScreenPreview() {
    TwinkleVoiceTheme {
        DashboardScreen()
    }
}

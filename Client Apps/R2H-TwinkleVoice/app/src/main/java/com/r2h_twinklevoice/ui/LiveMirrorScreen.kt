package com.r2h_twinklevoice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.r2h_twinklevoice.R
import com.r2h_twinklevoice.ui.theme.TwinkleColors
import com.r2h_twinklevoice.ui.theme.TwinkleType
import com.r2h_twinklevoice.ui.theme.TwinkleVoiceTheme

@Composable
fun LiveMirrorScreen(
    modifier: Modifier = Modifier,
    onCloseClick: () -> Unit = {},
    onSwitchCameraClick: () -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TwinkleColors.BgBase)
    ) {
        // Top Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 40.dp, start = 20.dp, end = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Close Button
            IconButton(
                onClick = onCloseClick,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.1f))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
            ) {
                Text("✕", color = Color.White, fontSize = 18.sp)
            }

            // Live Mirror Badge
            Row(
                modifier = Modifier
                    .height(36.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF3C0F2D).copy(alpha = 0.6f))
                    .border(1.dp, TwinkleColors.Primary.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(TwinkleColors.Primary, CircleShape)
                )
                Text(
                    text = stringResource(R.string.live_mirror),
                    style = TwinkleType.labelLg.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            // Camera Switch Button
            IconButton(
                onClick = onSwitchCameraClick,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.1f))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
            ) {
                Text("🔄", color = Color.White, fontSize = 18.sp)
            }
        }

        // Center Content (Placeholder for Camera Feed)
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            // Smile Detected Badge
            Box(
                modifier = Modifier
                    .offset(x = 80.dp, y = (-100).dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF3C0F2D).copy(alpha = 0.8f))
                    .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("😄", fontSize = 14.sp)
                    Text(
                        text = stringResource(R.string.smile_detected),
                        color = Color.White.copy(alpha = 0.7f),
                        style = TwinkleType.labelMd
                    )
                }
            }

            // Camera Circle and Glow
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .blur(40.dp)
                        .background(TwinkleColors.Primary.copy(alpha = 0.15f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.15f), CircleShape)
                )
                
                // Camera Icon Placeholder
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.1f))
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("📷", fontSize = 48.sp)
                }
            }

            // Wave for Sparkles Badge
            Box(
                modifier = Modifier
                    .offset(x = (-60).dp, y = 80.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF3C0F2D).copy(alpha = 0.8f))
                    .border(1.dp, TwinkleColors.Primary.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("👋", fontSize = 14.sp)
                    Text(
                        text = stringResource(R.string.wave_for_sparkles),
                        color = Color.White,
                        style = TwinkleType.labelMd,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Right Side Actions
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 24.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SideActionButton(text = "✨")
            SideActionButton(text = "🎵")
            SideActionButton(text = "🛡️")
        }

        // Bottom Slider
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 60.dp, start = 24.dp, end = 24.dp)
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(Color(0xFF3C0F2D).copy(alpha = 0.6f))
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(32.dp)),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("✦", color = Color.White.copy(alpha = 0.5f))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.1f), CircleShape)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .fillMaxHeight()
                            .background(TwinkleColors.Primary, CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset(x = 180.dp) // Approximate position
                            .size(16.dp)
                            .background(TwinkleColors.Primary, CircleShape)
                            .border(2.dp, Color.White, CircleShape)
                    )
                }
                Text("✦", color = Color.White.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
fun SideActionButton(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color(0xFF3C0F2D).copy(alpha = 0.6f))
            .border(1.dp, TwinkleColors.Primary.copy(alpha = 0.3f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(text, fontSize = 18.sp, color = TwinkleColors.Primary)
    }
}

@Preview(showBackground = true)
@Composable
fun LiveMirrorScreenPreview() {
    TwinkleVoiceTheme {
        LiveMirrorScreen()
    }
}

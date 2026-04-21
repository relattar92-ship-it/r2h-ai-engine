package com.r2h_twinklevoice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.r2h_twinklevoice.R
import com.r2h_twinklevoice.ui.theme.TwinklePalette
import com.r2h_twinklevoice.ui.theme.TwinkleType
import com.r2h_twinklevoice.ui.theme.TwinkleVoiceTheme

@Composable
fun VideoGenerationScreen(
    modifier: Modifier = Modifier,
    progress: Float = 0.52f
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TwinklePalette.BgBase),
        contentAlignment = Alignment.Center
    ) {
        // Background Stars/Sparkles (Placeholders)
        Box(modifier = Modifier.fillMaxSize()) {
            repeat(10) { index ->
                Text(
                    text = "✦",
                    color = TwinklePalette.Pink400.copy(alpha = 0.3f),
                    fontSize = 12.sp,
                    modifier = Modifier
                        .align(
                            when (index % 4) {
                                0 -> Alignment.TopStart
                                1 -> Alignment.TopEnd
                                2 -> Alignment.BottomStart
                                else -> Alignment.BottomEnd
                            }
                        )
                        .padding(
                            start = (20 + index * 30).dp,
                            top = (40 + index * 50).dp,
                            end = (20 + index * 20).dp,
                            bottom = (40 + index * 40).dp
                        )
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Circular Progress Indicator
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(200.dp)
            ) {
                // Outer Glow
                Box(
                    modifier = Modifier
                        .size(180.dp)
                        .blur(30.dp)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    TwinklePalette.Pink400.copy(alpha = 0.2f),
                                    Color.Transparent
                                )
                            ),
                            shape = CircleShape
                        )
                )

                // Background Ring
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .graphicsLayer {
                            alpha = 0.1f
                        }
                        .background(Color.Transparent, CircleShape)
                        .padding(4.dp)
                        .clip(CircleShape)
                        .background(TwinklePalette.White22)
                ) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(CircleShape)
                            .background(TwinklePalette.BgBase)
                    )
                }

                // Progress Arc (Simplified with a Box and Clip for prototype)
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.sweepGradient(
                                0f to TwinklePalette.Pink400,
                                progress to TwinklePalette.Pink400,
                                progress to Color.Transparent,
                                1f to Color.Transparent
                            )
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                            .clip(CircleShape)
                            .background(TwinklePalette.BgBase),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${(progress * 100).toInt()}%",
                                style = TwinkleType.displayLg.copy(
                                    color = TwinklePalette.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 32.sp
                                )
                            )
                            Text(
                                text = "✦",
                                color = TwinklePalette.Black,
                                fontSize = 16.sp,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(48.dp))

            // Text Labels
            Text(
                text = stringResource(R.string.processing_video),
                style = TwinkleType.headlineLg.copy(
                    color = TwinklePalette.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(TwinklePalette.PlumDeep)
                    .padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.processing_audio),
                    style = TwinkleType.labelMd.copy(
                        color = TwinklePalette.Pink400,
                        fontWeight = FontWeight.Bold
                    ),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Bottom Progress Dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(5) { index ->
                    val isLong = index >= 2
                    val isActive = index == 4
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(if (isLong) 24.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (isActive) TwinklePalette.Pink400
                                else TwinklePalette.White40
                            )
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun VideoGenerationScreenPreview() {
    TwinkleVoiceTheme {
        VideoGenerationScreen()
    }
}

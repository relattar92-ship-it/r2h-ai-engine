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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.r2h_twinklevoice.R
import com.r2h_twinklevoice.ui.theme.TwinkleVoiceTheme
import com.r2h_twinklevoice.ui.theme.TwinklePalette

@Composable
fun OnboardingScreen(
    modifier: Modifier = Modifier,
    onSkipClick: () -> Unit = {},
    onNextClick: () -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TwinklePalette.BgBase)
    ) {
        // Background Glows
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(300.dp)
                .blur(100.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            TwinklePalette.Pink600.copy(alpha = 0.2f),
                            Color.Transparent
                        )
                    ),
                    shape = CircleShape
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Skip Button
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopStart
            ) {
                TextButton(
                    onClick = onSkipClick,
                    modifier = Modifier
                        .border(1.dp, TwinklePalette.White22, RoundedCornerShape(20.dp))
                        .padding(horizontal = 8.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.skip),
                        color = TwinklePalette.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Central Illustration (Star)
            Box(
                modifier = Modifier
                    .size(240.dp)
                    .clip(CircleShape)
                    .background(TwinklePalette.PlumDeep)
                    .border(1.dp, TwinklePalette.White22, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                // Outer glow for the star
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .blur(40.dp)
                        .background(TwinklePalette.Amber400.copy(alpha = 0.3f), CircleShape)
                )
                
                // Star Icon (Placeholder as requested)
                Box(
                    modifier = Modifier.size(80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Main Star body
                    Text(
                        text = "⭐",
                        fontSize = 64.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(48.dp))

            // Title
            Text(
                text = stringResource(R.string.onboarding_title),
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                ),
                color = TwinklePalette.White
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Description
            Text(
                text = stringResource(R.string.onboarding_description),
                style = MaterialTheme.typography.bodyLarge.copy(
                    textAlign = TextAlign.Center,
                    lineHeight = 24.sp
                ),
                color = TwinklePalette.White70
            )

            Spacer(modifier = Modifier.weight(0.5f))

            // Pager Indicators
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(8.dp).background(TwinklePalette.White40, CircleShape))
                Box(modifier = Modifier.size(8.dp).background(TwinklePalette.White40, CircleShape))
                Box(modifier = Modifier.width(24.dp).height(8.dp).background(TwinklePalette.Pink600, RoundedCornerShape(4.dp)))
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Next Button
            Button(
                onClick = onNextClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = TwinklePalette.Pink600
                ),
                shape = RoundedCornerShape(32.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.next),
                        style = MaterialTheme.typography.titleMedium,
                        color = TwinklePalette.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "←",
                        fontSize = 20.sp,
                        color = TwinklePalette.White
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun OnboardingScreenPreview() {
    TwinkleVoiceTheme {
        OnboardingScreen()
    }
}

package com.r2h_twinklevoice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
fun VoiceRecordingScreen(
    modifier: Modifier = Modifier,
    onClose: () -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        TwinklePalette.PlumDeep,
                        TwinklePalette.BgBase
                    )
                )
            )
    ) {
        // Top Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 48.dp, start = 24.dp, end = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.voice_recording_title),
                style = TwinkleType.headlineMd.copy(
                    color = TwinklePalette.Pink400,
                    fontWeight = FontWeight.Bold
                )
            )
            
            // Close Button
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(TwinklePalette.White22.copy(alpha = 0.1f))
                    .border(1.dp, TwinklePalette.White22, CircleShape)
                    .clickable { onClose() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "—",
                    color = TwinklePalette.White70,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(R.string.ready_to_record),
                style = TwinkleType.displayLg.copy(
                    color = TwinklePalette.White,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = stringResource(R.string.record_love_words),
                style = TwinkleType.bodyLg.copy(
                    color = TwinklePalette.White70
                ),
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(48.dp))
            
            // Waveform Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(TwinklePalette.PlumCard.copy(alpha = 0.6f))
                    .border(1.dp, TwinklePalette.White22.copy(alpha = 0.1f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(20) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(TwinklePalette.White22)
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(64.dp))
            
            // Recording Button
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                TwinklePalette.Pink400,
                                TwinklePalette.Pink600
                            )
                        )
                    )
                    .clickable { /* Start Recording */ },
                contentAlignment = Alignment.Center
            ) {
                // Microphone Icon Placeholder
                Icon(
                    modifier = Modifier.size(32.dp),
                    imageVector = androidx.compose.ui.graphics.vector.ImageVector.vectorResource(id = android.R.drawable.ic_btn_speak_now), // Fallback if no custom icon
                    contentDescription = "Record",
                    tint = Color.Black
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun VoiceRecordingScreenPreview() {
    TwinkleVoiceTheme {
        VoiceRecordingScreen()
    }
}

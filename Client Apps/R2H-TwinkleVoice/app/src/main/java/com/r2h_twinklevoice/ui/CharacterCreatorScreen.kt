package com.r2h_twinklevoice.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.r2h_twinklevoice.R
import com.r2h_twinklevoice.ui.theme.TwinkleColors
import com.r2h_twinklevoice.ui.theme.TwinkleRadius
import com.r2h_twinklevoice.ui.theme.TwinkleSpacing
import com.r2h_twinklevoice.ui.theme.TwinkleType
import com.r2h_twinklevoice.ui.theme.TwinkleVoiceTheme

@Composable
fun CharacterCreatorScreen(
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit = {},
    onNextClick: () -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(2) } // 2 is "Upload Image" (rightmost)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TwinkleColors.BgBase)
            .padding(horizontal = TwinkleSpacing.xl)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(TwinkleSpacing.xxxl))
            
            CreatorHeader(onBackClick = onBackClick)
            
            Spacer(modifier = Modifier.height(TwinkleSpacing.xl))
            
            CreatorTabs(
                selectedTabIndex = selectedTab,
                onTabSelected = { selectedTab = it }
            )
            
            Spacer(modifier = Modifier.height(TwinkleSpacing.xxl))
            
            UploadArea()
            
            Spacer(modifier = Modifier.height(TwinkleSpacing.xl))
            
            PrivacyInfoCard()
            
            Spacer(modifier = Modifier.weight(1f))
            
            NextButton(onClick = onNextClick)
            
            Spacer(modifier = Modifier.height(TwinkleSpacing.xxxl))
        }
    }
}

@Composable
fun CreatorHeader(
    modifier: Modifier = Modifier,
    onBackClick: () -> Unit = {}
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(TwinkleColors.BgElevated)
                .border(1.dp, TwinkleColors.GlassBorder, CircleShape)
                .clickable { onBackClick() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "✕", // Close icon
                color = TwinkleColors.TextPrimary,
                fontSize = 18.sp
            )
        }

        Text(
            text = stringResource(R.string.character_creator_title),
            style = TwinkleType.displayLg.copy(
                color = TwinkleColors.TextPrimary,
                fontWeight = FontWeight.Bold
            ),
            textAlign = TextAlign.End,
            modifier = Modifier.padding(end = 8.dp)
        )
    }
}

@Composable
fun CreatorTabs(
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf(
        stringResource(R.string.tab_customize),
        stringResource(R.string.tab_choose_style),
        stringResource(R.string.tab_upload_image)
    )
    
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .border(1.dp, TwinkleColors.GlassBorder, RoundedCornerShape(28.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tabs.forEachIndexed { index, title ->
            val isSelected = index == selectedTabIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        if (isSelected) Brush.horizontalGradient(
                            listOf(TwinkleColors.PrimaryDeep, TwinkleColors.Primary)
                        ) else Color.Transparent
                    )
                    .clickable { onTabSelected(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    style = TwinkleType.labelLg.copy(
                        color = if (isSelected) TwinkleColors.TextPrimary else TwinkleColors.TextMuted,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                )
            }
        }
    }
}

@Composable
fun UploadArea(modifier: Modifier = Modifier) {
    val borderColor = TwinkleColors.Primary.copy(alpha = 0.3f)
    
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp)
            .drawBehind {
                val stroke = Stroke(
                    width = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                )
                drawRoundRect(
                    color = borderColor,
                    style = stroke,
                    cornerRadius = CornerRadius(24.dp.toPx())
                )
            }
            .clip(RoundedCornerShape(24.dp))
            .background(TwinkleColors.BgCard),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(TwinkleColors.Primary.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Text("📷", fontSize = 32.sp) // Camera icon placeholder
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Text(
                text = stringResource(R.string.upload_image_hint),
                style = TwinkleType.headlineMd.copy(
                    color = TwinkleColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
            
            Spacer(modifier = Modifier.height(4.dp))
            
            Text(
                text = stringResource(R.string.upload_image_specs),
                style = TwinkleType.bodyMd.copy(color = TwinkleColors.TextMuted)
            )
        }
    }
}

@Composable
fun PrivacyInfoCard(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(TwinkleColors.BgElevated)
            .padding(20.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.End
        ) {
            Column(
                horizontalAlignment = Alignment.End,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = stringResource(R.string.local_processing_title),
                    style = TwinkleType.titleMd.copy(
                        color = TwinkleColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    ),
                    textAlign = TextAlign.End
                )
                Text(
                    text = stringResource(R.string.local_processing_desc),
                    style = TwinkleType.bodyMd.copy(color = TwinkleColors.TextMuted),
                    textAlign = TextAlign.End
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(TwinkleColors.Success.copy(alpha = 0.1f))
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.secure_badge),
                        style = TwinkleType.labelMd.copy(color = TwinkleColors.Success)
                    )
                }
            }
            
            Spacer(modifier = Modifier.width(16.dp))
            
            Text(
                text = "🛡️", // Shield icon placeholder
                fontSize = 24.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
fun NextButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .drawBehind {
                drawRoundRect(
                    color = TwinkleColors.Primary.copy(alpha = 0.3f),
                    cornerRadius = CornerRadius(32.dp.toPx()),
                    style = Stroke(width = 24.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f, 1f), 0f))
                )
            }
            .clip(RoundedCornerShape(32.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(TwinkleColors.PrimaryDeep, TwinkleColors.Primary)
                )
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "←", // Arrow icon
                color = TwinkleColors.TextPrimary,
                fontSize = 20.sp,
                modifier = Modifier.padding(end = 8.dp)
            )
            Text(
                text = stringResource(R.string.next),
                style = TwinkleType.btnLabel.copy(
                    color = TwinkleColors.TextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun CharacterCreatorScreenPreview() {
    TwinkleVoiceTheme {
        CharacterCreatorScreen()
    }
}

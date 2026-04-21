package com.r2h_twinklevoice.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.r2h_twinklevoice.ui.components.TwinkleBottomNav
import com.r2h_twinklevoice.ui.theme.TwinklePalette
import com.r2h_twinklevoice.ui.theme.TwinkleType
import com.r2h_twinklevoice.ui.theme.TwinkleVoiceTheme

data class LibraryItem(
    val id: String,
    val title: String,
    val duration: String,
    val date: String,
    val icon: String
)

@Composable
fun LibraryScreen(
    modifier: Modifier = Modifier,
    onNavigate: (String) -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val items = listOf(
        LibraryItem("1", "أغنية ثعلوب", "٠:٤٥", stringResource(R.string.time_today), "🦊"),
        LibraryItem("2", "مغامرة القطة", "٠:١٢", stringResource(R.string.time_yesterday), "🐱"),
        LibraryItem("3", "التنين السحري", "٠:٥٨", "الثلاثاء", "🐉"),
        LibraryItem("4", "نجمة الليل", "٤:٠٠", "الاثنين", "🌟")
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TwinklePalette.BgBase)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 72.dp) // Space for bottom nav
        ) {
            LibraryHeader(modifier = Modifier.padding(top = 48.dp, start = 24.dp, end = 24.dp))
            
            Spacer(modifier = Modifier.height(24.dp))
            
            LibraryTabs(
                selectedTabIndex = selectedTab,
                onTabSelected = { selectedTab = it },
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(items) { item ->
                    LibraryItemCard(item = item)
                }
            }
        }

        TwinkleBottomNav(
            currentRoute = "videos",
            onNavigate = onNavigate,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

@Composable
fun LibraryHeader(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "✦",
            color = TwinklePalette.Pink400,
            fontSize = 18.sp,
            modifier = Modifier.padding(end = 8.dp)
        )
        Text(
            text = stringResource(R.string.library_title),
            style = TwinkleType.displayLg.copy(
                color = TwinklePalette.White,
                fontWeight = FontWeight.Bold
            ),
            textAlign = TextAlign.End
        )
    }
}

@Composable
fun LibraryTabs(
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf(
        stringResource(R.string.tab_recent),
        stringResource(R.string.tab_favorites),
        stringResource(R.string.tab_all)
    )
    
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .border(1.dp, TwinklePalette.White22, RoundedCornerShape(24.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tabs.forEachIndexed { index, title ->
            val isSelected = (2 - index) == selectedTabIndex // Reverse for RTL look in tabs
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (isSelected) Brush.horizontalGradient(
                            listOf(TwinklePalette.Pink600, TwinklePalette.Pink400)
                        ) else Color.Transparent
                    )
                    .clickable { onTabSelected(2 - index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    style = TwinkleType.labelLg.copy(
                        color = if (isSelected) TwinklePalette.White else TwinklePalette.White40,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                    )
                )
            }
        }
    }
}

@Composable
fun LibraryItemCard(
    item: LibraryItem,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(TwinklePalette.PlumCard)
            .border(1.dp, TwinklePalette.White22.copy(alpha = 0.1f), RoundedCornerShape(24.dp))
    ) {
        // Character Icon in top right
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(TwinklePalette.White22),
            contentAlignment = Alignment.Center
        ) {
            Text(item.icon, fontSize = 24.sp)
        }

        // Play Button in bottom right
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .size(36.dp)
                .clip(CircleShape)
                .background(TwinklePalette.White22),
            contentAlignment = Alignment.Center
        ) {
            Text("▶", color = TwinklePalette.Pink400, fontSize = 14.sp)
        }

        // Text Content
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(top = 70.dp, end = 16.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = item.title,
                style = TwinkleType.titleLg.copy(
                    color = TwinklePalette.White,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.End
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.date,
                    style = TwinkleType.labelMedium.copy(color = TwinklePalette.White40)
                )
                Text(
                    text = "•",
                    style = TwinkleType.labelMedium.copy(color = TwinklePalette.White40)
                )
                Text(
                    text = item.duration,
                    style = TwinkleType.labelMedium.copy(color = TwinklePalette.White40)
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun LibraryScreenPreview() {
    TwinkleVoiceTheme {
        LibraryScreen()
    }
}

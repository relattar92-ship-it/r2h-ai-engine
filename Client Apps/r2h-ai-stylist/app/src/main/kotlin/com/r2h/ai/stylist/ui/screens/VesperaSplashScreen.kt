package com.r2h.ai.stylist.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOutBack
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────
//  Vespera Splash Screen
//  Animated splash that matches the brand image:
//    • Lightning bolts flicker on a black background
//    • V-logo pops in with a spring bounce + neon glow
//    • "R2H / Vespera / YOUR STYLE, REIMAGINED" animate into view
//    • Whole screen fades to black before handing off to the app
// ─────────────────────────────────────────────────────────────────────────────
@Composable
fun VesperaSplashScreen(onComplete: () -> Unit) {

    val density = LocalDensity.current
    val titleInitialOffsetPx = remember { with(density) { 60.dp.toPx() } }

    // --- Animated values ---------------------------------------------------
    val lightningAlpha = remember { Animatable(0f) }
    val logoScale      = remember { Animatable(0f) }
    val logoAlpha      = remember { Animatable(0f) }
    val glowPulse      = remember { Animatable(0f) }
    val r2hAlpha       = remember { Animatable(0f) }
    val titleAlpha     = remember { Animatable(0f) }
    val titleSlide     = remember { Animatable(titleInitialOffsetPx) }
    val taglineAlpha   = remember { Animatable(0f) }
    val screenAlpha    = remember { Animatable(1f) }

    LaunchedEffect(Unit) {

        // ① Lightning burst sequence — runs indefinitely until composable dies
        launch {
            listOf(0.9f, 0.12f, 0.85f, 0.10f, 0.78f, 0.22f, 0.68f, 0.35f)
                .forEach { target ->
                    lightningAlpha.animateTo(target, tween(if (target > 0.5f) 65 else 110))
                }
            lightningAlpha.animateTo(0.42f, tween(340))
            // Random flicker loop
            while (true) {
                delay((750L..2600L).random())
                lightningAlpha.animateTo(0.88f, tween(50))
                lightningAlpha.animateTo(0.12f, tween(75))
                lightningAlpha.animateTo(0.82f, tween(50))
                lightningAlpha.animateTo(0.36f, tween(210))
            }
        }

        // ② V-Logo springs in
        delay(140)
        launch { logoAlpha.animateTo(1f, tween(270)) }
        logoScale.animateTo(
            targetValue = 1f,
            animationSpec = tween(520, easing = EaseOutBack)
        )

        // ③ Continuous neon glow pulse
        launch {
            while (true) {
                glowPulse.animateTo(1f, tween(860, easing = EaseInOut))
                glowPulse.animateTo(0f, tween(860, easing = EaseInOut))
            }
        }

        // ④ R2H label fades in
        r2hAlpha.animateTo(1f, tween(370))

        // ⑤ "Vespera" slides down + fades in
        delay(110)
        launch { titleSlide.animateTo(0f, tween(510, easing = EaseOutCubic)) }
        titleAlpha.animateTo(1f, tween(460))

        // ⑥ Tagline fades in
        delay(240)
        taglineAlpha.animateTo(1f, tween(460))

        // ⑦ Hold → screen fade-out → hand off
        delay(1100)
        screenAlpha.animateTo(0f, tween(460))
        onComplete()
    }

    // ─── Root container ───────────────────────────────────────────────────────
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .graphicsLayer { alpha = screenAlpha.value }
    ) {

        // ── Background: ambient glow + lightning bolts ───────────────────────
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawPurpleAmbient()
            drawLightning(lightningAlpha.value)
        }

        // ── V-Logo (center, shifted slightly below mid-screen) ────────────────
        Canvas(
            modifier = Modifier
                .size(282.dp)
                .align(Alignment.Center)
                .offset(y = 60.dp)
                .graphicsLayer {
                    scaleX = logoScale.value
                    scaleY = logoScale.value
                    alpha  = logoAlpha.value
                }
        ) {
            drawVesperaLogo(glowPulse.value)
        }

        // ── Text block (top area) ─────────────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(top = 72.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // R2H
            Text(
                text = "R2H",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                letterSpacing = 5.sp,
                color = Color.White,
                modifier = Modifier.graphicsLayer { alpha = r2hAlpha.value }
            )

            Spacer(Modifier.height(6.dp))

            // Vespera
            Text(
                text = "Vespera",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 58.sp,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer {
                    alpha        = titleAlpha.value
                    translationY = titleSlide.value
                }
            )

            Spacer(Modifier.height(6.dp))

            // Tagline
            Text(
                text = "YOUR STYLE, REIMAGINED",
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                letterSpacing = 3.sp,
                color = Color(0xFFDDDDDD),
                textAlign = TextAlign.Center,
                modifier = Modifier.graphicsLayer { alpha = taglineAlpha.value }
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
//  Background drawing
// ─────────────────────────────────────────────────────────────────────────────

/** Deep purple radial glow centred on the logo area. */
private fun DrawScope.drawPurpleAmbient() {
    val gx = size.width * 0.50f
    val gy = size.height * 0.70f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                Color(0x568B3EC1),
                Color(0x22660099),
                Color.Transparent
            ),
            center = Offset(gx, gy),
            radius = size.minDimension * 0.88f
        ),
        radius = size.minDimension * 0.88f,
        center = Offset(gx, gy)
    )
}

/** Draws all lightning bolts with halos and a white hot-core. */
private fun DrawScope.drawLightning(alpha: Float) {
    // Right main bolt
    drawBolt(
        listOf(
            Offset(size.width * 0.88f, 0f),
            Offset(size.width * 0.83f, size.height * 0.110f),
            Offset(size.width * 0.92f, size.height * 0.210f),
            Offset(size.width * 0.76f, size.height * 0.375f),
            Offset(size.width * 0.85f, size.height * 0.495f),
            Offset(size.width * 0.70f, size.height * 0.670f),
            Offset(size.width * 0.78f, size.height * 0.820f),
            Offset(size.width * 0.64f, size.height * 1.000f)
        ),
        color = Color(0xFFCC88FF), alpha = alpha, strokeWidth = 2.8f
    )
    // Branch off right bolt
    drawBolt(
        listOf(
            Offset(size.width * 0.76f, size.height * 0.375f),
            Offset(size.width * 0.93f, size.height * 0.500f),
            Offset(size.width * 0.87f, size.height * 0.640f),
            Offset(size.width * 0.98f, size.height * 0.760f)
        ),
        color = Color(0xFFAA55EE), alpha = alpha * 0.62f, strokeWidth = 1.6f
    )
    // Left mid bolt
    drawBolt(
        listOf(
            Offset(size.width * 0.04f, size.height * 0.525f),
            Offset(size.width * 0.15f, size.height * 0.612f),
            Offset(size.width * 0.03f, size.height * 0.700f),
            Offset(size.width * 0.17f, size.height * 0.790f),
            Offset(size.width * 0.06f, size.height * 0.902f),
            Offset(size.width * 0.15f, size.height * 1.000f)
        ),
        color = Color(0xFF9933CC), alpha = alpha * 0.70f, strokeWidth = 1.8f
    )
    // Bottom-left scatter
    drawBolt(
        listOf(
            Offset(size.width * 0.36f, size.height * 0.875f),
            Offset(size.width * 0.26f, size.height * 0.940f),
            Offset(size.width * 0.19f, size.height * 1.000f)
        ),
        color = Color(0xFF8822BB), alpha = alpha * 0.46f, strokeWidth = 1.2f
    )
    // Bottom centre scatter
    drawBolt(
        listOf(
            Offset(size.width * 0.54f, size.height * 0.915f),
            Offset(size.width * 0.46f, size.height * 1.000f)
        ),
        color = Color(0xFF9933CC), alpha = alpha * 0.36f, strokeWidth = 1.0f
    )
}

/** Renders a jagged bolt with outer glow halos and a white hot-core line. */
private fun DrawScope.drawBolt(
    points: List<Offset>,
    color: Color,
    alpha: Float,
    strokeWidth: Float
) {
    if (points.size < 2) return
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        points.drop(1).forEach { lineTo(it.x, it.y) }
    }
    val round = Stroke(strokeWidth * 9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawPath(path, color.copy(alpha = alpha * 0.13f), style = round.copy(miter = 4f, width = strokeWidth * 9f))
    drawPath(path, color.copy(alpha = alpha * 0.26f),
        style = Stroke(strokeWidth * 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, color.copy(alpha = alpha * 0.90f),
        style = Stroke(strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, Color.White.copy(alpha = alpha * 0.52f),
        style = Stroke(strokeWidth * 0.33f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

// ─────────────────────────────────────────────────────────────────────────────
//  V-Logo drawing
// ─────────────────────────────────────────────────────────────────────────────

/**
 * Draws the Vespera glyph:
 *   • Teal outer arc  (~300° sweep)
 *   • V shape with teal→purple→pink gradient + neon glow
 *   • Diagonal arrow (↗) through the V
 *   • White sparkle dot at the V's bottom tip
 */
private fun DrawScope.drawVesperaLogo(glowPulse: Float) {
    val cx   = size.width  / 2f
    val cy   = size.height / 2f
    val r    = size.minDimension * 0.43f
    val glow = 0.78f + glowPulse * 0.22f   // range: 0.78 … 1.00

    // ── Teal outer arc ────────────────────────────────────────────────────
    val arcTeal = Color(0xFF00E5FF)
    for (layer in 4 downTo 1) {
        val lr = r + layer * 7.5f * glow
        drawArc(
            color = arcTeal.copy(alpha = 0.09f * layer * glow),
            startAngle = 130f, sweepAngle = 280f, useCenter = false,
            topLeft = Offset(cx - lr, cy - lr),
            size = Size(lr * 2, lr * 2),
            style = Stroke(width = 4.5f * layer)
        )
    }
    drawArc(
        color = arcTeal.copy(alpha = 0.86f),
        startAngle = 130f, sweepAngle = 280f, useCenter = false,
        topLeft = Offset(cx - r, cy - r),
        size = Size(r * 2, r * 2),
        style = Stroke(width = 5f, cap = StrokeCap.Round)
    )

    // ── V shape ───────────────────────────────────────────────────────────
    val vLeft   = Offset(cx - r * 0.60f, cy - r * 0.46f)
    val vRight  = Offset(cx + r * 0.60f, cy - r * 0.46f)
    val vBottom = Offset(cx,             cy + r * 0.36f)
    val vPath   = Path().apply {
        moveTo(vLeft.x, vLeft.y)
        lineTo(vBottom.x, vBottom.y)
        lineTo(vRight.x, vRight.y)
    }
    // Glow halos
    data class GlowLayer(val color: Color, val width: Float)
    listOf(
        GlowLayer(Color(0xFF7B1FA2).copy(alpha = 0.44f * glow), 22f),
        GlowLayer(Color(0xFF4055C8).copy(alpha = 0.30f * glow), 13f),
        GlowLayer(Color(0xFF00CFFF).copy(alpha = 0.18f * glow),  7f)
    ).forEach { layer ->
        drawPath(vPath, layer.color,
            style = Stroke(layer.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    // Gradient core
    val vBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color(0xFF00E5FF),
            0.48f to Color(0xFFCC55FF),
            1.00f to Color(0xFFFF77BB)
        ),
        start = vBottom, end = vRight
    )
    drawPath(vPath, brush = vBrush,
        style = Stroke(5.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))

    // ── Diagonal arrow ↗ through the V ───────────────────────────────────
    val aStart  = Offset(cx - r * 0.22f, cy + r * 0.25f)
    val aEnd    = Offset(cx + r * 0.50f, cy - r * 0.60f)
    val angle   = atan2(aEnd.y - aStart.y, aEnd.x - aStart.x)
    val headLen = r * 0.19f
    val wingAng = (PI / 5.5).toFloat()

    val arrowPath = Path().apply {
        moveTo(aStart.x, aStart.y)
        lineTo(aEnd.x,   aEnd.y)
        // left wing
        moveTo(aEnd.x, aEnd.y)
        lineTo(aEnd.x - headLen * cos(angle - wingAng),
               aEnd.y - headLen * sin(angle - wingAng))
        // right wing
        moveTo(aEnd.x, aEnd.y)
        lineTo(aEnd.x - headLen * cos(angle + wingAng),
               aEnd.y - headLen * sin(angle + wingAng))
    }
    val arrowBrush = Brush.linearGradient(
        colorStops = arrayOf(
            0.00f to Color(0xFF00E5FF),
            0.50f to Color(0xFFFFFFFF),
            1.00f to Color(0xFFFF99CC)
        ),
        start = aStart, end = aEnd
    )
    drawPath(arrowPath, Color(0xFF9944CC).copy(alpha = 0.42f),
        style = Stroke(13f, cap = StrokeCap.Round))
    drawPath(arrowPath, Color(0xFF55AAFF).copy(alpha = 0.26f),
        style = Stroke(7f,  cap = StrokeCap.Round))
    drawPath(arrowPath, brush = arrowBrush,
        style = Stroke(3.2f, cap = StrokeCap.Round))

    // ── Sparkle at V bottom tip ───────────────────────────────────────────
    val sparkR = r * 0.07f * glow
    drawCircle(Color(0xFF00E5FF).copy(alpha = 0.55f * glow), sparkR * 1.8f, vBottom)
    drawCircle(Color.White.copy(alpha = 0.90f * glow), sparkR, vBottom)
}


package com.chill.box.core

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import com.chill.box.BuildConfig
import java.time.LocalDate
import java.time.MonthDay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal object WinterEvent {
    // Set to false to remove winter art and the seasonal greeting from every screen.
    private const val ENABLED = true

    fun visible(date: LocalDate, preview: Boolean = BuildConfig.BUILD_TYPE == "preview"): Boolean {
        val day = MonthDay.from(date)
        return ENABLED && (preview || day >= MonthDay.of(12, 15) || day <= MonthDay.of(1, 15))
    }
}

private val gold = Color(0xFFFFD792)
private val pearl = Color(0xFFFFF7DA)
private val snow = Color(0xFFDDF3FF)
private val bronze = Color(0xFFB4743F)
private val fir = Color(0xFF185846)
private val jade = Color(0xFF3F9674)
private val cranberry = Color(0xFFD95F72)
private val lights = listOf(gold, cranberry, Color(0xFF9BE5D4), Color(0xFFBBDFFF))

/** Decorative background only. No touch handling, frame loop or effect preference. */
@Composable
internal fun WinterDecoration(palette: AppPalette, splash: Boolean) {
    Canvas(Modifier.fillMaxSize().safeDrawingPadding()) {
        if (size.minDimension < 1f) return@Canvas
        val opacity = if (palette.isHighContrast && !splash) 0.55f else 1f
        val unit = (size.minDimension / 390f).coerceAtMost(density * 1.45f)
        val glowCenter = Offset(size.width * 0.5f, if (splash) size.height * 0.28f else 0f)
        val glow = if (palette.isDarkSurface) Color(0xFF459DBE) else Color(0xFF3D92B6)
        drawRect(Brush.radialGradient(listOf(glow.copy(alpha = (if (splash) .28f else .17f) * opacity),
            Color.Transparent), glowCenter, size.maxDimension * .53f))
        drawGarland(unit, opacity, splash)
        drawSnowEdges(unit, opacity, splash)
        if (splash) {
            val treeScale = minOf(unit, size.height / 580f)
            withTransform({ translate(size.width - 71 * treeScale, size.height - 28 * treeScale); scale(treeScale, treeScale, Offset.Zero) }) {
                drawWinterTree()
            }
        }
    }
}

private fun DrawScope.drawGarland(unit: Float, opacity: Float, splash: Boolean) {
    val depth = unit * if (splash) 41f else 23f
    val wire = Path().apply {
        moveTo(0f, 0f)
        quadraticTo(size.width * .5f, depth * 2, size.width, 0f)
    }
    drawPath(wire, bronze.copy(alpha = .73f * opacity), style = androidx.compose.ui.graphics.drawscope.Stroke(unit * 1.4f))
    val count = if (splash) 13 else 11
    for (i in 1..count) {
        val fraction = i.toFloat() / (count + 1)
        val attachment = Offset(size.width * fraction, depth * 4 * fraction * (1 - fraction))
        val isStar = i % 4 == 2
        val stem = unit * if (isStar) 13f else 7f
        val center = attachment + Offset(0f, stem)
        val color = lights[(i - 1) % lights.size]
        drawLine(bronze.copy(alpha = opacity), attachment, center, unit, StrokeCap.Round)
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = .30f * opacity), Color.Transparent), center,
            unit * 15), radius = unit * 15, center = center)
        if (isStar) {
            drawPath(star(center, 7.2f * unit, 4), gold.copy(alpha = opacity))
            drawPath(star(center, 4.5f * unit, 4), pearl.copy(alpha = opacity))
        } else {
            drawCircle(color.copy(alpha = .95f * opacity), unit * 4.5f, center)
            drawCircle(pearl.copy(alpha = .90f * opacity), 1.6f * unit, center - Offset(unit, unit))
        }
    }
}

private fun DrawScope.drawSnowEdges(unit: Float, opacity: Float, splash: Boolean) {
    repeat(if (splash) 56 else 30) { i ->
        val row = ((i * 251 + 31) % 733) / 733f
        val drift = ((i * 73 + 7) % 211) / 211f
        val side = if (i % 2 == 0) drift else 1 - drift
        val x = if (splash) side else if (i % 2 == 0) side * .16f else .84f + side * .16f
        val center = Offset(size.width * x, size.height * row)
        val radius = (1.1f + i % 6 * .52f) * unit
        drawCircle(Color(0xFF578BAC).copy(alpha = .18f * opacity), radius + unit * .65f, center)
        drawCircle(snow.copy(alpha = (.40f + (i % 5) * .09f) * opacity), radius, center)
        if (i % 9 == 0) drawPath(star(center, radius * 2.8f, 4), Color.White.copy(alpha = .8f * opacity))
    }
}

private fun DrawScope.drawWinterTree() {
    drawOval(Color(0xFF315D78).copy(alpha = .23f), Offset(-64f, -5f), Size(128f, 16f))
    drawOval(snow.copy(alpha = .91f), Offset(-61f, -9f), Size(122f, 14f))
    drawRoundRect(bronze, Offset(-7f, -30f), Size(14f, 27f), CornerRadius(3f))
    for (tier in 0..3) {
        val top = -92f - tier * 28
        val base = -17f - tier * 30
        val half = 56f - tier * 11
        val branch = Path().apply {
            moveTo(0f, top)
            cubicTo(-half * .35f, base - 34, -half * .62f, base - 13, -half, base - 4)
            quadraticTo(-half * .4f, base + 10, 0f, base + 3)
            quadraticTo(half * .5f, base + 10, half, base - 4)
            cubicTo(half * .6f, base - 14, half * .28f, base - 38, 0f, top)
            close()
        }
        drawPath(branch, Brush.horizontalGradient(listOf(jade, fir), -half, half))
        val snowcap = Path().apply {
            moveTo(-half * .84f, base - 8)
            quadraticTo(-half * .5f, base + 2, 0f, base - 4)
            quadraticTo(half * .44f, base + 3, half * .82f, base - 9)
            quadraticTo(half * .52f, base - 2, 0f, base - 10)
            quadraticTo(-half * .35f, base - 2, -half * .84f, base - 8)
            close()
        }
        drawPath(snowcap, snow.copy(alpha = .84f))
        if (tier < 3) {
            val first = Offset(-half * .38f, base - 20)
            val second = Offset(half * .39f, base - 14)
            drawCircle(cranberry, 4.6f, first)
            drawCircle(gold, 4.2f, second)
            drawCircle(pearl, 1.4f, first - Offset(1f, 1f))
            drawCircle(pearl, 1.3f, second - Offset(1f, 1f))
        }
    }
    val topper = Offset(0f, -175f)
    drawCircle(Brush.radialGradient(listOf(gold.copy(alpha = .45f), Color.Transparent), topper, 28f), 28f, topper)
    drawPath(star(topper, 13f, 5), gold)
    drawPath(star(topper, 8f, 5), pearl)
    drawGift(-53f, -20f, 30f, cranberry)
    drawGift(22f, -16f, 26f, Color(0xFF3678A4))
}

private fun DrawScope.drawGift(x: Float, y: Float, width: Float, color: Color) {
    drawRoundRect(color, Offset(x, y), Size(width, 18f), CornerRadius(3f))
    drawRoundRect(color, Offset(x - 2, y - 3), Size(width + 4, 7f), CornerRadius(2f))
    drawRect(gold, Offset(x + width * .43f, y - 3), Size(width * .14f, 21f))
    drawOval(gold, Offset(x + width * .25f, y - 7), Size(8f, 4f))
    drawOval(pearl, Offset(x + width * .50f, y - 7), Size(8f, 4f))
}

private fun star(center: Offset, radius: Float, points: Int): Path = Path().apply {
    repeat(points * 2) { i ->
        val angle = PI * i / points - PI / 2
        val length = if (i % 2 == 0) radius else radius * .42f
        val x = center.x + cos(angle).toFloat() * length
        val y = center.y + sin(angle).toFloat() * length
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

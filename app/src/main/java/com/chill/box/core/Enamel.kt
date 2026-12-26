package com.chill.box.core

import android.util.LruCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp

// Use local coordinates for lighting. Translation, scaling and opacity of falling/dragged
// pieces don't invalidate a material or allocate a new shader for each square.
private class Enamel(t: TileVisualStyle) {
    private val deep = lerp(t.side, Color(0xFF241550), 0.29f)
    private val rim = lerp(t.rim, Color.White, 0.36f)
    val wall = Brush.horizontalGradient(
        0f to deep, .13f to t.side, .23f to lerp(t.side, t.top, .40f),
        .46f to t.side, .86f to deep, 1f to t.side, endX = 100f
    )
    val face = Brush.linearGradient(
        0f to lerp(t.top, rim, .68f),
        .20f to lerp(t.top, rim, .24f),
        .48f to t.top,
        .83f to lerp(t.top, t.side, .27f),
        1f to lerp(t.top, deep, .64f),
        start = Offset(12f, 0f), end = Offset(55f, 88f)
    )
    val bevel = Brush.verticalGradient(
        0f to Color.White.copy(alpha = .82f), .35f to rim.copy(alpha = .19f),
        .76f to deep.copy(alpha = .24f), 1f to rim.copy(alpha = .75f),
        startY = 3f, endY = 83f
    )
    val sphere = Brush.radialGradient(
        0f to rim, .31f to t.top, .62f to lerp(t.top, t.side, .5f),
        .82f to deep, 1f to lerp(t.side, t.top, .30f),
        center = Offset(-25f, -32f), radius = 142f
    )
    val bounce = Brush.radialGradient(
        0f to rim.copy(alpha = .88f), .38f to t.top.copy(alpha = .68f),
        1f to t.top.copy(alpha = 0f), center = Offset(17f, 60f), radius = 73f
    )
}
private val finishes = object : LruCache<TileVisualStyle, Enamel>(48) {
    override fun create(key: TileVisualStyle) = Enamel(key)
}

private val pocket = Brush.verticalGradient(
    0f to Color(0x5E101C4B), .16f to Color(0x16101C4B),
    .56f to Color.Transparent, 1f to Color(0x18B8DFFF), endY = 100f
)
private val reflection = Brush.verticalGradient(
    0f to Color(0xAAFFFFFF), 1f to Color(0x12FFFFFF), startY = -88f, endY = -17f
)

internal fun DrawScope.enamelWell(x: Float, y: Float, side: Float, p: AppPalette) {
    if (side <= 0f) return
    withTransform({
        translate(x, y)
        scale(side / 100f, side / 100f, Offset.Zero)
    }) {
        val curve = CornerRadius(23f, 23f)
        drawRoundRect(p.recessedShadow, Offset.Zero, Size(100f, 100f), curve)
        drawRoundRect(p.recessedFill, Offset(1f, 5f), Size(98f, 95f), curve)
        drawRoundRect(pocket, Offset.Zero, Size(100f, 100f), curve)
        drawLine(p.surfaceHighlight.copy(alpha = if (p.isDarkSurface) .18f else .57f),
            Offset(23f, 98f), Offset(77f, 98f), 2f, StrokeCap.Round)
    }
}

internal fun DrawScope.enamelBlock(
    x: Float, y: Float, side: Float, t: TileVisualStyle,
    p: AppPalette, opacity: Float, highlight: Boolean
) {
    val m = finishes.get(t)
    val lineWidth = if (highlight) 3.4f else (side * .033f).coerceIn(1f, 2.6f)
    withTransform({
        translate(x, y)
        scale(side / 100f, side / 100f, Offset.Zero)
    }) {
        val curve = CornerRadius(25f, 25f)
        if (opacity > .6f && side > 14f) {
            drawRoundRect(p.shadowColor, Offset(3f, 19f), Size(94f, 86f), curve, alpha = .25f * opacity)
        }
        drawRoundRect(m.wall, Offset(0f, 13f), Size(100f, 87f), curve, alpha = opacity)
        drawRoundRect(m.face, Offset.Zero, Size(100f, 86f), curve, alpha = opacity)
        if (side > 10f) {
            drawRoundRect(m.bevel, Offset(4f, 4f), Size(92f, 78f), CornerRadius(21f, 21f),
                alpha = opacity, style = Stroke(5f))
            drawLine(Color.White, Offset(23f, 13f), Offset(40f, 13f), 5.5f,
                StrokeCap.Round, alpha = opacity * .71f)
            drawCircle(Color.White, 2.5f, Offset(50f, 13f), alpha = opacity * .82f)
            drawLine(t.rim, Offset(29f, 78f), Offset(69f, 78f), 2.7f,
                StrokeCap.Round, alpha = opacity * .46f)
        }
        drawRoundRect(if (highlight) Color.White else p.comicInk, Offset.Zero,
            Size(100f, 100f), curve, alpha = opacity * (if (highlight) 1f else .63f),
            style = Stroke(lineWidth * 100f / side))
    }
}

internal fun DrawScope.enamelMarble(
    at: Offset, r: Float, t: TileVisualStyle, p: AppPalette, opacity: Float, ground: Boolean,
    softSpecular: Boolean = false
) {
    if (r <= 0f) return
    val m = finishes.get(t)
    withTransform({
        translate(at.x, at.y)
        scale(r / 100f, r / 100f, Offset.Zero)
    }) {
        if (ground) {
            drawOval(p.shadowColor, Offset(-88f, 62f), Size(176f, 58f), alpha = opacity * .29f)
        }
        drawCircle(m.sphere, 100f, Offset.Zero, opacity)
        drawCircle(m.bounce, 98f, Offset.Zero, opacity)
        if (softSpecular && r > 4f) {
            drawOval(reflection, Offset(-64f, -80f), Size(103f, 50f), alpha = opacity * .48f)
            drawOval(Color.White, Offset(-52f, -62f), Size(27f, 12f), alpha = opacity * .70f)
            drawArc(t.rim, 25f, 84f, false, Offset(-82f, -82f), Size(164f, 164f),
                alpha = opacity * .59f, style = Stroke(4f, cap = StrokeCap.Round))
        } else if (r > 4f) {
            drawOval(reflection, Offset(-65f, -87f), Size(126f, 69f), alpha = opacity * .81f)
            drawOval(Color.White, Offset(-52f, -67f), Size(41f, 22f), alpha = opacity * .92f)
            drawCircle(Color.White, 7f, Offset(5f, -56f), alpha = opacity * .86f)
            drawArc(t.rim, 46f, 67f, false, Offset(-81f, -81f), Size(162f, 162f),
                alpha = opacity * .64f, style = Stroke(6f, cap = StrokeCap.Round))
        }
        drawCircle(p.comicInk, 100f, Offset.Zero, opacity * .69f,
            style = Stroke((r * .068f).coerceIn(1.1f, 2.6f) * 100f / r))
    }
}

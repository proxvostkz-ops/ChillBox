package com.chill.box.core

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp

// Use the same normalized geometry at board, tray and drag-preview sizes.
private val bevelLight = Brush.verticalGradient(
    0f to Color.White.copy(alpha = 0.36f),
    0.52f to Color.Transparent,
    1f to Color.Black.copy(alpha = 0.19f),
    startY = 0f, endY = 100f
)
private val blockFace = polygon(18f, 8f, 80f, 8f, 92f, 21f, 92f, 75f, 80f, 85f, 18f, 85f, 8f, 75f, 8f, 21f)
private val topFacet = polygon(18f, 8f, 80f, 8f, 92f, 21f, 8f, 21f)
private val baseFacet = polygon(8f, 75f, 92f, 75f, 80f, 85f, 18f, 85f)

private fun polygon(vararg xy: Float): Path = Path().apply {
    moveTo(xy[0], xy[1])
    for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1])
    close()
}

internal fun DrawScope.drawGameTile(
    x: Float, y: Float, side: Float, style: TileVisualStyle, palette: AppPalette,
    alpha: Float, highlight: Boolean, showGlint: Boolean = true
) {
    if (side <= 1f || alpha <= 0f) return

    val face = if (highlight && !palette.isHighContrast) lerp(style.top, Color.White, .22f) else style.top
    val rim = if (highlight) Color.White else style.rim
    val edge = style.side
    withTransform({
        translate(x, y)
        scale(side / 100f, side / 100f, Offset.Zero)
    }) {
        when (palette.visualStyle) {
            VisualStyle.RETRO_8BIT -> {
                drawRect(edge, Offset(8f, 0f), Size(84f, 100f), alpha)
                drawRect(edge, Offset(0f, 8f), Size(100f, 84f), alpha)
                drawRect(face, Offset(8f, 8f), Size(84f, 78f), alpha)
                drawRect(rim, Offset(16f, 8f), Size(68f, 7f), alpha * .82f)
                drawRect(rim, Offset(8f, 16f), Size(7f, 58f), alpha * .65f)
            }
            VisualStyle.ARCADE_16BIT -> {
                drawRect(edge, Offset(4f, 4f), Size(92f, 94f), alpha)
                drawRect(face, Offset(9f, 8f), Size(82f, 74f), alpha)
                drawRect(rim, Offset(13f, 8f), Size(74f, 7f), alpha * .88f)
                drawRect(rim, Offset(13f, 15f), Size(58f, 5f), alpha * .46f)
                drawRect(rim, Offset(9f, 22f), Size(6f, 48f), alpha * .52f)
                if (showGlint) drawRect(Color.White, Offset(19f, 21f), Size(14f, 5f), alpha * .56f)
                drawRect(rim, Offset(79f, 87f), Size(8f, 5f), alpha * .55f)
            }
            VisualStyle.LOW_POLY_3D -> {
                withTransform({ translate(0f, 10f) }) { drawPath(blockFace, edge, alpha) }
                drawPath(blockFace, face, alpha)
                drawPath(topFacet, rim, alpha * .74f)
                drawPath(baseFacet, edge, alpha * .55f)
            }
            VisualStyle.CARTOON -> {
                val corner = CornerRadius(20f)
                drawRoundRect(edge, Offset(0f, 6f), Size(100f, 94f), corner, alpha = alpha)
                drawRoundRect(face, Offset(2f, 0f), Size(96f, 84f), corner, alpha = alpha)
                if (!palette.isHighContrast) drawRoundRect(bevelLight, Offset(2f, 0f), Size(96f, 84f), corner, alpha = alpha)
                drawRoundRect(rim, Offset(4f, 3f), Size(92f, 78f), CornerRadius(17f),
                    alpha = alpha * .68f, style = Stroke(3f))
                if (showGlint) drawRoundRect(Color.White, Offset(16f, 12f), Size(30f, 6f), CornerRadius(3f), alpha = alpha * .53f)
            }
        }
        if (palette.isHighContrast) {
            val outline = if (highlight) palette.accentSage else Color.White
            when (palette.visualStyle) {
                VisualStyle.LOW_POLY_3D -> drawPath(blockFace, outline, alpha, style = Stroke(3f))
                VisualStyle.RETRO_8BIT -> drawRect(outline, Offset(6f, 6f), Size(88f, 88f), alpha, style = Stroke(3f))
                else -> drawRoundRect(outline, Offset(3f, 3f), Size(94f, 94f),
                    CornerRadius(if (palette.isCartoon) 20f else 6f), alpha = alpha, style = Stroke(3f))
            }
        }
        if (highlight) {
            val corner = CornerRadius(if (palette.isCartoon) 17f else 0f)
            drawRoundRect(Color.White, Offset(8f, 8f), Size(84f, 75f), corner, alpha = alpha * .88f, style = Stroke(3f))
        }
    }
}

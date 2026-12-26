package com.chill.box.games.blockblast

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.chill.box.core.AppPalette
import com.chill.box.core.TileColor
import com.chill.box.core.drawGameTile
import com.chill.box.core.drawStyledWell

internal fun DrawScope.drawBlockBlastWell(x: Float, y: Float, side: Float, palette: AppPalette) {
    if (side <= 1f) return
    if (palette.isHighContrast || palette.isPixelFamily) {
        drawStyledWell(x, y, side, palette)
        return
    }
    val corner = CornerRadius(if (palette.isLowPoly) side * 0.055f else side * 0.20f)
    val inset = side * 0.06f
    drawRoundRect(palette.recessedShadow, Offset(x, y), Size(side, side), corner)
    drawRoundRect(
        palette.recessedFill,
        Offset(x + inset, y + inset * 1.8f),
        Size(side - 2 * inset, side - 3 * inset),
        corner
    )
    drawLine(
        palette.surfaceHighlight.copy(alpha = if (palette.isDarkSurface) .16f else .29f),
        Offset(x + side * .25f, y + side * .93f),
        Offset(x + side * .75f, y + side * .93f),
        strokeWidth = (side * .027f).coerceAtLeast(1f)
    )
}

// This adapter keeps tile color selection with the game.
internal fun DrawScope.drawBlockBlastPiece(
    x: Float, y: Float, side: Float, color: TileColor, palette: AppPalette,
    alpha: Float, highlight: Boolean
) = drawGameTile(x, y, side, palette.tileStyle(color), palette, alpha, highlight)

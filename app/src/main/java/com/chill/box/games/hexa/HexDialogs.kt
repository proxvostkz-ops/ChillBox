package com.chill.box.games.hexa

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.chill.box.core.LocalAppPalette
import com.chill.box.core.TileColor

@Composable
fun HexaLogoGraphic(size: Dp, modifier: Modifier = Modifier) {
    val palette = LocalAppPalette.current
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension * 0.42f
        val cx = this.size.width / 2f
        val baseY = this.size.height * 0.65f
        val step = r * 0.34f
        val thickness = r * 0.22f

        if (!palette.isHighContrast) {
            drawPath(
                path = HexMath.buildHexPath(Offset(cx, baseY + thickness * 1.4f), r * 0.96f),
                color = palette.shadowColor.copy(alpha = if (palette.isDarkSurface) 0.32f else 0.16f)
            )
        }

        val layers = listOf(
            TileColor.POWDER_BLUE,
            TileColor.DUSTY_ROSE,
            TileColor.SAGE
        )

        layers.forEachIndexed { idx, color ->
            val style = palette.tileStyle(color)
            val center = Offset(cx, baseY - idx * step)
            val sidePath = HexMath.buildHexPath(center + Offset(0f, thickness), r)
            drawPath(sidePath, color = style.side)

            val topPath = HexMath.buildHexPath(center, r)
            drawPath(topPath, color = style.top)
            drawPath(
                topPath,
                color = style.rim.copy(alpha = if (palette.isHighContrast) 1f else 0.75f),
                style = Stroke(width = if (palette.isHighContrast) 4f else 3f)
            )
        }
    }
}

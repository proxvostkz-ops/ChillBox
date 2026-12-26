package com.chill.box.core

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.chill.box.R
import kotlin.math.roundToInt

// Orthographic renders have transparent bounds. The existing Canvas controls measurement,
// even in the small inline previews in the duel lobby and the tour.
@Composable
internal fun ToyPreview(game: HubGame, palette: AppPalette, modifier: Modifier) {
    val art = ImageBitmap.imageResource(when (game) {
        HubGame.HEXA_SORT -> R.drawable.toy_hex
        HubGame.BLOCK_BLAST -> R.drawable.toy_blocks
        HubGame.WATER_SORT -> R.drawable.toy_flasks
        HubGame.TETRIS -> R.drawable.toy_brix
        HubGame.ARROWS -> R.drawable.toy_arrows
        HubGame.GAME_2048 -> R.drawable.toy_numbers
        HubGame.MATCH_THREE -> R.drawable.toy_gems
        HubGame.LINES_98 -> R.drawable.toy_lines
    })
    Canvas(modifier.drawWithCache {
        val fit = minOf(size.width / art.width, size.height / art.height) * 0.92f
        val w = (art.width * fit).roundToInt()
        val h = (art.height * fit).roundToInt()
        val origin = IntOffset(((size.width - w) / 2).roundToInt(), ((size.height - h) / 2).roundToInt())
        val contact = Offset(size.width * 0.51f, size.height / 2 + h * 0.435f)
        val radius = (w * 0.52f).coerceAtLeast(1f)
        val ink = palette.shadowColor
        val shade = Brush.radialGradient(
            listOf(ink.copy(alpha = if (palette.isDarkSurface) 0.82f else 0.42f), ink.copy(alpha = 0f)),
            center = contact, radius = radius
        )
        onDrawBehind {
            if (w > 0 && h > 0) {
                scale(1f, 0.135f, contact) { drawCircle(shade, radius, contact) }
                drawImage(art, dstOffset = origin, dstSize = IntSize(w, h), filterQuality = FilterQuality.Medium)
            }
        }
    }) {}
}

// Only paints inside the preview clip. Graphic motifs follow each of the four art styles.
internal fun Modifier.showcaseLighting(p: AppPalette, accent: Color, index: Int): Modifier {
    if (p.isHighContrast || !p.areEffectsEnabled) return this
    return drawWithCache {
        val w = size.width
        val h = size.height
        val s = size.minDimension
        val dark = p.isDarkSurface
        val light = if (dark) lerp(accent, Color.White, 0.48f) else Color.White
        val halo = Brush.radialGradient(
            listOf(light.copy(alpha = if (dark) 0.22f else 0.43f), light.copy(alpha = 0f)),
            Offset(w * 0.38f, h * 0.32f), (s * 0.78f).coerceAtLeast(1f)
        )
        val edge = Brush.verticalGradient(
            0f to p.shadowColor.copy(alpha = 0.22f),
            0.11f to Color.Transparent,
            0.80f to Color.Transparent,
            1f to light.copy(alpha = 0.23f)
        )
        val flip = index % 2 == 0
        val glint = lerp(accent, Color.White, 0.72f).copy(alpha = if (dark) 0.62f else 0.76f)
        onDrawBehind {
            if (s > 1f) {
                if (!p.isPixelFamily) drawRect(halo)
                if (w > h * 1.22f) {
                    val cy = h * 0.53f
                    val axis = Offset(w * 0.5f, cy)
                    val tint = light.copy(alpha = if (dark) 0.10f else 0.17f)
                    if (p.isCartoon) {
                        drawCircle(tint, h * 0.62f, axis)
                        drawCircle(tint, h * 0.68f, axis, style = Stroke(1.2f * density))
                        drawCircle(tint, h * 0.84f, axis, style = Stroke(0.7f * density))
                    } else if (p.isLowPoly) {
                        for (i in 0..2) {
                            val dx = (i + 1) * 0.074f * w
                            drawLine(tint, Offset(dx, 0f), Offset(dx - h * 0.42f, h), s * 0.075f)
                            drawLine(tint, Offset(w - dx, h), Offset(w - dx + h * 0.42f, 0f), s * 0.075f)
                        }
                    } else {
                        val px = (density * 1.4f).coerceAtLeast(1f)
                        for (i in 0..4) for (j in 0..3) {
                            val x = (i * 2 + j % 2 + 2) * px
                            if (x < w * 0.20f) {
                                drawRect(tint, Offset(x, h - (j * 2 + 3) * px), Size(px, px))
                                drawRect(tint, Offset(w - x, (j * 2 + 2) * px), Size(px, px))
                            }
                        }
                    }
                    drawCuteSparkle(Offset(w * 0.14f, h * (if (flip) 0.32f else 0.63f)), s * 0.076f, glint, p.isPixelFamily)
                    drawCuteSparkle(Offset(w * 0.84f, h * (if (flip) 0.68f else 0.27f)), s * 0.054f, glint, p.isPixelFamily)
                    if (p.isCartoon) {
                        drawCircle(glint.copy(alpha = 0.56f), s * 0.029f, Offset(w * 0.09f, h * 0.79f))
                        drawCircle(glint, s * 0.022f, Offset(w * 0.9f, h * 0.42f))
                    }
                }
                drawRect(edge)
            }
        }
    }
}

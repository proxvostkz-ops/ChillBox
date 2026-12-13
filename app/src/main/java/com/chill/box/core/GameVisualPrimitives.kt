package com.chill.box.core

import android.graphics.Paint
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// Main-thread reusable scratch paths for zero-allocation 90/120 Hz Canvas drawing
private val gvpPathA = Path()
private val gvpPathB = Path()

private fun buildChamferRectPath(
    out: Path,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    cut: Float
): Path {
    val c = cut.coerceIn(0f, minOf(width, height) * 0.42f)
    out.rewind()
    out.moveTo(left + c, top)
    out.lineTo(left + width - c, top)
    out.lineTo(left + width, top + c)
    out.lineTo(left + width, top + height - c)
    out.lineTo(left + width - c, top + height)
    out.lineTo(left + c, top + height)
    out.lineTo(left, top + height - c)
    out.lineTo(left, top + c)
    out.close()
    return out
}

// =========================================================================
// 4-STYLE ZERO-IDLE-POWER SCENIC BACKDROPS (drawWithCache — 0 IDLE FPS!)
// 4 distinct graphic style themes:
//   1. 8-Bit Retro Pixel Art (NES sky, blocky clouds, dotted hills, brick floor & pipe)
//   2. 16-Bit Arcade (SNES lush jungle ruins, vines, mossy stone, waterfall & shafts of light)
//   3. Low-Poly 3D (Faceted alpine peaks, flat-shaded floating islands & geometric clouds)
//   4. Modern Cartoon 2D (Layered clouds, pennants and stardust)
// =========================================================================

@Composable
fun CuteAmbientEffectsOverlay(
    palette: AppPalette,
    modifier: Modifier = Modifier
) {
    if (!palette.areEffectsEnabled || palette.isHighContrast) return

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width
                val h = size.height
                val maxDim = size.maxDimension.coerceAtLeast(1f)
                val vigColor = if (palette.isDarkSurface) {
                    Color(0xFF04060F).copy(alpha = 0.44f)
                } else {
                    palette.shadowColor.copy(alpha = 0.11f)
                }
                val vignetteBrush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color.Transparent, vigColor),
                    center = Offset(w * 0.5f, h * 0.48f),
                    radius = (maxDim * 0.78f).coerceAtLeast(1f)
                )

                when (palette.visualStyle) {
                    // ---------------------------------------------------------
                    // 1. 8-BIT RETRO PIXEL ART (NES WORLD 1-1 / UNDERGROUND)
                    // ---------------------------------------------------------
                    VisualStyle.RETRO_8BIT -> {
                        val px = (4f * density).coerceIn(3f, 7f)
                        val needCanvasScanlines = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                        val scanStep = (4.5f * density).coerceAtLeast(4f)
                        val scanColor = if (palette.isDarkSurface) Color.Black.copy(alpha = 0.14f) else Color(0xFF1B243B).copy(alpha = 0.04f)
                        val hillFill = if (palette.isDarkSurface) Color(0xFF1A3A5C).copy(alpha = 0.42f) else Color(0xFF47BD58).copy(alpha = 0.34f)
                        val hillDot = if (palette.isDarkSurface) Color(0xFF0D2038).copy(alpha = 0.48f) else Color(0xFF1F7A32).copy(alpha = 0.38f)
                        val brickFill = if (palette.isDarkSurface) Color(0xFF22356B).copy(alpha = 0.52f) else Color(0xFFC4642C).copy(alpha = 0.32f)
                        val brickLine = if (palette.isDarkSurface) Color(0xFF0C142B).copy(alpha = 0.65f) else Color(0xFF6E3010).copy(alpha = 0.38f)
                        val pipeFill = if (palette.isDarkSurface) Color(0xFF1F6E52).copy(alpha = 0.40f) else Color(0xFF34A847).copy(alpha = 0.32f)
                        val pipeHi = if (palette.isDarkSurface) Color(0xFF56C99E).copy(alpha = 0.35f) else Color(0xFF9DF2A5).copy(alpha = 0.42f)
                        val cloudFill = Color.White.copy(alpha = if (palette.isDarkSurface) 0.14f else 0.56f)
                        val cloudEdge = if (palette.isDarkSurface) Color(0xFF425A9E).copy(alpha = 0.30f) else Color(0xFF3976B0).copy(alpha = 0.28f)
                        val starColor = if (palette.isDarkSurface) Color(0xFFFFEA70) else Color(0xFFFFF49C)

                        onDrawBehind {
                            if (needCanvasScanlines) {
                                var y = 0f
                                while (y < h) {
                                    drawLine(scanColor, Offset(0f, y), Offset(w, y), strokeWidth = 1.2f)
                                    y += scanStep
                                }
                            }
                            // Blocky NES pixel clouds in upper sky
                            if (!palette.isDarkSurface) {
                                val clouds = arrayOf(
                                    Triple(0.16f, 0.13f, 1.0f),
                                    Triple(0.80f, 0.18f, 0.9f),
                                    Triple(0.52f, 0.09f, 0.72f)
                                )
                                for ((fx, fy, sc) in clouds) {
                                    val cx = fx * w
                                    val cy = fy * h
                                    val u = px * 2.1f * sc
                                    drawRect(cloudEdge, Offset(cx - u * 2.2f, cy + u * 0.2f), Size(u * 4.4f, u * 1.15f))
                                    drawRect(cloudFill, Offset(cx - u * 2.1f, cy), Size(u * 4.2f, u * 1.1f))
                                    drawRect(cloudFill, Offset(cx - u * 1.25f, cy - u * 0.95f), Size(u * 2.5f, u * 1.1f))
                                }
                            }

                            // Stepped NES green pixel hills near bottom
                            val floorH = px * 4.2f
                            val floorY = h - floorH
                            val hillSpecs = arrayOf(
                                Triple(w * 0.16f, px * 11f, px * 16f),
                                Triple(w * 0.72f, px * 8.5f, px * 13f)
                            )
                            for ((hcx, hh, hw) in hillSpecs) {
                                for (step in 0..4) {
                                    val frac = step / 4f
                                    val sw = hw * (1f - frac * 0.65f)
                                    val sh = hh * 0.24f
                                    val sy = floorY - (step + 1) * sh
                                    drawRect(hillFill, Offset(hcx - sw, sy), Size(sw * 2f, sh + 1f))
                                }
                                // Iconic stipple pixel dots on the hill
                                drawRect(hillDot, Offset(hcx - px * 2.5f, floorY - hh * 0.45f), Size(px, px * 1.5f))
                                drawRect(hillDot, Offset(hcx + px * 1.5f, floorY - hh * 0.30f), Size(px, px * 1.5f))
                            }

                            // Subtle pixel warp-pipe silhouette on bottom-right
                            val pipeW = px * 6.5f
                            val pipeH = px * 9.5f
                            val pipeX = w - pipeW - px * 3f
                            val pipeY = floorY - pipeH
                            drawRect(pipeFill, Offset(pipeX + px * 0.6f, pipeY + px * 2.4f), Size(pipeW - px * 1.2f, pipeH - px * 2.4f))
                            drawRect(pipeHi, Offset(pipeX + px * 1.4f, pipeY + px * 2.4f), Size(px * 1.1f, pipeH - px * 2.4f))
                            drawRect(pipeFill, Offset(pipeX, pipeY), Size(pipeW, px * 2.6f))
                            drawRect(pipeHi, Offset(pipeX + px * 0.9f, pipeY + px * 0.3f), Size(px * 1.2f, px * 2.0f))

                            // Classic NES brick floor strip at the very bottom
                            drawRect(brickFill, Offset(0f, floorY), Size(w, floorH))
                            drawLine(brickLine, Offset(0f, floorY), Offset(w, floorY), strokeWidth = 2f)
                            val midY = floorY + floorH * 0.5f
                            drawLine(brickLine, Offset(0f, midY), Offset(w, midY), strokeWidth = 1.6f)
                            val brickW = px * 4.5f
                            var bx = 0f
                            while (bx < w) {
                                drawLine(brickLine, Offset(bx, floorY), Offset(bx, midY), strokeWidth = 1.6f)
                                drawLine(brickLine, Offset(bx + brickW * 0.5f, midY), Offset(bx + brickW * 0.5f, h), strokeWidth = 1.6f)
                                bx += brickW
                            }

                            // Twinkling 8-bit pixel plus-stars
                            val stars = arrayOf(
                                Triple(0.09f, 0.22f, 0.85f),
                                Triple(0.89f, 0.14f, 0.72f),
                                Triple(0.18f, 0.55f, 0.62f),
                                Triple(0.86f, 0.60f, 0.78f)
                            )
                            for ((sx, sy, st) in stars) {
                                drawCuteSparkle(
                                    center = Offset(sx * w, sy * h),
                                    radius = px * (1.2f + st * 0.6f),
                                    color = starColor.copy(alpha = st * (if (palette.isDarkSurface) 0.60f else 0.75f)),
                                    isRetro = true
                                )
                            }
                            drawRect(brush = vignetteBrush, topLeft = Offset.Zero, size = size)
                        }
                    }

                    // ---------------------------------------------------------
                    // 2. 16-BIT ARCADE (SNES JUNGLE TEMPLE RUINS & WATERFALL)
                    // ---------------------------------------------------------
                    VisualStyle.ARCADE_16BIT -> {
                        val px = (3.5f * density).coerceIn(2.5f, 6f)
                        val shaftCol = if (palette.isDarkSurface) Color(0xFF4CE0B3).copy(alpha = 0.06f) else Color(0xFFFFF8C4).copy(alpha = 0.24f)
                        val shaftBrush = Brush.verticalGradient(
                            colors = listOf(shaftCol, Color.Transparent),
                            startY = 0f,
                            endY = (h * 0.80f).coerceAtLeast(1f)
                        )
                        val shafts = List(2) { i ->
                            val sx = w * (0.10f + i * 0.36f)
                            val sw = w * (0.14f + i * 0.04f)
                            Path().apply {
                                moveTo(sx, 0f)
                                lineTo(sx + sw, 0f)
                                lineTo(sx + sw + w * 0.24f, h * 0.85f)
                                lineTo(sx + w * 0.12f, h * 0.85f)
                                close()
                            }
                        }
                        val deepFoliage = if (palette.isDarkSurface) Color(0xFF0A2E26).copy(alpha = 0.62f) else Color(0xFF287854).copy(alpha = 0.26f)
                        val midFoliage = if (palette.isDarkSurface) Color(0xFF144A3D).copy(alpha = 0.56f) else Color(0xFF3CA36B).copy(alpha = 0.28f)
                        val mossGold = if (palette.isDarkSurface) Color(0xFFFFB833).copy(alpha = 0.42f) else Color(0xFFE09E28).copy(alpha = 0.34f)
                        val stoneCol = if (palette.isDarkSurface) Color(0xFF233B3F).copy(alpha = 0.58f) else Color(0xFF6B7D74).copy(alpha = 0.28f)
                        val waterCol = if (palette.isDarkSurface) Color(0xFF3CC2D6).copy(alpha = 0.22f) else Color(0xFF63D9F0).copy(alpha = 0.32f)
                        val waterFoam = Color.White.copy(alpha = if (palette.isDarkSurface) 0.24f else 0.48f)

                        onDrawBehind {
                            for (sp in shafts) drawPath(sp, brush = shaftBrush)

                            // Hanging 16-bit stepped jungle vines from upper corners
                            val vineXs = floatArrayOf(w * 0.05f, w * 0.11f, w * 0.89f, w * 0.94f)
                            val vineLens = floatArrayOf(h * 0.17f, h * 0.11f, h * 0.13f, h * 0.20f)
                            for (i in vineXs.indices) {
                                val vx = vineXs[i]
                                val vLen = vineLens[i]
                                drawRect(deepFoliage, Offset(vx, 0f), Size(px * 1.1f, vLen))
                                var vy = px * 4f
                                var side = 1
                                while (vy < vLen) {
                                    drawRect(midFoliage, Offset(vx + side * px * 1.0f, vy), Size(px * 2.2f, px * 1.4f))
                                    vy += px * 4.5f
                                    side = -side
                                }
                            }

                            // Ancient carved stone temple monolith silhouette (bottom-left)
                            val stW = px * 11f
                            val stH = px * 16f
                            val stX = px * 2.5f
                            val stY = h - stH
                            drawRect(stoneCol, Offset(stX, stY), Size(stW, stH))
                            drawRect(stoneCol.copy(alpha = stoneCol.alpha * 1.3f), Offset(stX - px, stY), Size(stW + px * 2f, px * 2.6f))
                            // Glowing amber temple rune glyph inside stone
                            drawRect(mossGold, Offset(stX + stW * 0.34f, stY + px * 5f), Size(stW * 0.32f, px * 1.4f))
                            drawRect(mossGold, Offset(stX + stW * 0.44f, stY + px * 6.4f), Size(stW * 0.14f, px * 3.2f))

                            // Stepped 16-bit waterfall ribbon (bottom-right)
                            val wfW = px * 9.5f
                            val wfH = px * 18f
                            val wfX = w - wfW - px * 4f
                            val wfY = h - wfH
                            drawRect(waterCol, Offset(wfX, wfY), Size(wfW, wfH))
                            drawRect(waterFoam, Offset(wfX + px * 1.5f, wfY + px * 1.5f), Size(px * 1.4f, wfH * 0.72f))
                            drawRect(waterFoam, Offset(wfX + wfW - px * 3.0f, wfY + px * 4.0f), Size(px * 1.2f, wfH * 0.52f))
                            // Waterfall splash mist blocks at bottom
                            drawRect(waterFoam, Offset(wfX - px * 1.5f, h - px * 2.8f), Size(wfW + px * 3f, px * 2.4f))

                            // Layered stepped 16-bit emerald canopy bushes along bottom edge
                            val bushDefs = arrayOf(
                                Triple(0.06f, 0.95f, 1.2f),
                                Triple(0.24f, 0.97f, 0.95f),
                                Triple(0.50f, 0.98f, 1.05f),
                                Triple(0.76f, 0.96f, 0.95f),
                                Triple(0.94f, 0.94f, 1.15f)
                            )
                            for ((bx, by, sc) in bushDefs) {
                                val cx = bx * w
                                val cy = by * h
                                val bw = px * 12f * sc
                                val bh = px * 5.2f * sc
                                drawRect(deepFoliage, Offset(cx - bw, cy - bh), Size(bw * 2f, bh * 2f))
                                drawRect(midFoliage, Offset(cx - bw * 0.75f, cy - bh * 1.45f), Size(bw * 1.5f, bh * 1.2f))
                            }

                            // Floating golden 16-bit firefly/sparkle motes
                            val motes = arrayOf(
                                Offset(w * 0.14f, h * 0.30f),
                                Offset(w * 0.85f, h * 0.28f),
                                Offset(w * 0.18f, h * 0.68f),
                                Offset(w * 0.82f, h * 0.72f)
                            )
                            for (m in motes) {
                                drawCuteSparkle(m, px * 1.6f, mossGold.copy(alpha = 0.65f), isRetro = true)
                            }
                            drawRect(brush = vignetteBrush, topLeft = Offset.Zero, size = size)
                        }
                    }

                    // ---------------------------------------------------------
                    // 3. LOW-POLY 3D (FACETED FLOATING ISLANDS & ALPINE PEAKS)
                    // ---------------------------------------------------------
                    VisualStyle.LOW_POLY_3D -> {
                        val litPeak = if (palette.isDarkSurface) Color(0xFF28466E).copy(alpha = 0.50f) else Color(0xFF7AD696).copy(alpha = 0.34f)
                        val darkPeak = if (palette.isDarkSurface) Color(0xFF192D4A).copy(alpha = 0.56f) else Color(0xFF4CA872).copy(alpha = 0.30f)
                        val farPeakLit = if (palette.isDarkSurface) Color(0xFF223659).copy(alpha = 0.38f) else Color(0xFF9AC9E8).copy(alpha = 0.36f)
                        val farPeakDark = if (palette.isDarkSurface) Color(0xFF162440).copy(alpha = 0.44f) else Color(0xFF74ABD4).copy(alpha = 0.32f)
                        val islandTop = if (palette.isDarkSurface) Color(0xFF33665E).copy(alpha = 0.44f) else Color(0xFF6CD68E).copy(alpha = 0.40f)
                        val islandRockLit = if (palette.isDarkSurface) Color(0xFF384766).copy(alpha = 0.48f) else Color(0xFFC2A382).copy(alpha = 0.36f)
                        val islandRockDark = if (palette.isDarkSurface) Color(0xFF222C42).copy(alpha = 0.54f) else Color(0xFF94775A).copy(alpha = 0.34f)
                        val polyCloudLit = Color.White.copy(alpha = if (palette.isDarkSurface) 0.10f else 0.52f)
                        val polyCloudShade = if (palette.isDarkSurface) Color(0xFF5D7BB0).copy(alpha = 0.14f) else Color(0xFFC4DFF2).copy(alpha = 0.48f)

                        // Pre-build triangular polygon paths once in cache!
                        val polyTris = mutableListOf<Pair<Path, Color>>()

                        fun addTri(x1: Float, y1: Float, x2: Float, y2: Float, x3: Float, y3: Float, col: Color) {
                            polyTris.add(
                                Path().apply {
                                    moveTo(x1, y1); lineTo(x2, y2); lineTo(x3, y3); close()
                                } to col
                            )
                        }

                        // Far background alpine peak pair
                        addTri(w * 0.22f, h * 0.96f, w * 0.46f, h * 0.72f, w * 0.48f, h * 0.96f, farPeakLit)
                        addTri(w * 0.46f, h * 0.72f, w * 0.70f, h * 0.96f, w * 0.48f, h * 0.96f, farPeakDark)

                        // Foreground left & right faceted green low-poly mountains
                        addTri(-w * 0.08f, h, w * 0.18f, h * 0.76f, w * 0.20f, h, litPeak)
                        addTri(w * 0.18f, h * 0.76f, w * 0.44f, h, w * 0.20f, h, darkPeak)

                        addTri(w * 0.58f, h, w * 0.84f, h * 0.74f, w * 0.82f, h, litPeak)
                        addTri(w * 0.84f, h * 0.74f, w * 1.08f, h, w * 0.82f, h, darkPeak)

                        // Floating Low-Poly Island 1 (upper left)
                        val ix1 = w * 0.16f; val iy1 = h * 0.22f; val iw1 = w * 0.13f; val ih1 = iw1 * 0.85f
                        addTri(ix1 - iw1, iy1, ix1, iy1 - ih1 * 0.28f, ix1 + iw1, iy1, islandTop)
                        addTri(ix1 - iw1, iy1, ix1, iy1 + ih1 * 0.24f, ix1 + iw1, iy1, islandTop.copy(alpha = islandTop.alpha * 0.85f))
                        addTri(ix1 - iw1, iy1, ix1, iy1 + ih1 * 0.24f, ix1 - iw1 * 0.15f, iy1 + ih1, islandRockLit)
                        addTri(ix1 + iw1, iy1, ix1, iy1 + ih1 * 0.24f, ix1 - iw1 * 0.15f, iy1 + ih1, islandRockDark)

                        // Floating Low-Poly Island 2 (upper right)
                        val ix2 = w * 0.84f; val iy2 = h * 0.29f; val iw2 = w * 0.10f; val ih2 = iw2 * 0.90f
                        addTri(ix2 - iw2, iy2, ix2, iy2 - ih2 * 0.26f, ix2 + iw2, iy2, islandTop)
                        addTri(ix2 - iw2, iy2, ix2, iy2 + ih2 * 0.22f, ix2 + iw2, iy2, islandTop.copy(alpha = islandTop.alpha * 0.85f))
                        addTri(ix2 - iw2, iy2, ix2, iy2 + ih2 * 0.22f, ix2 + iw2 * 0.10f, iy2 + ih2, islandRockLit)
                        addTri(ix2 + iw2, iy2, ix2, iy2 + ih2 * 0.22f, ix2 + iw2 * 0.10f, iy2 + ih2, islandRockDark)

                        // Angular geometric low-poly sky cloud
                        val cx1 = w * 0.56f; val cy1 = h * 0.13f; val cw1 = w * 0.16f
                        addTri(cx1 - cw1, cy1, cx1 - cw1 * 0.2f, cy1 - cw1 * 0.34f, cx1 + cw1 * 0.4f, cy1, polyCloudLit)
                        addTri(cx1 - cw1 * 0.2f, cy1 - cw1 * 0.34f, cx1 + cw1 * 0.9f, cy1, cx1 + cw1 * 0.4f, cy1, polyCloudShade)

                        onDrawBehind {
                            for ((triPath, col) in polyTris) {
                                drawPath(path = triPath, color = col)
                            }
                            drawRect(brush = vignetteBrush, topLeft = Offset.Zero, size = size)
                        }
                    }

                    // ---------------------------------------------------------
                    // 4. MODERN CARTOON 2D (PENNANTS, SUNBEAMS, CLOUDS & SPARKLES)
                    // ---------------------------------------------------------
                    VisualStyle.CARTOON -> {
                        val rayAlpha = if (palette.isDarkSurface) 0.06f else 0.22f
                        val rayCol = if (palette.isDarkSurface) palette.accentBlue else Color.White
                        val rayBrush = Brush.verticalGradient(
                            colors = listOf(rayCol.copy(alpha = rayAlpha), Color.Transparent),
                            startY = 0f,
                            endY = (h * 0.85f).coerceAtLeast(1f)
                        )
                        val beamPaths = List(2) { rIdx ->
                            val baseStartX = w * (0.06f + rIdx * 0.34f)
                            val topW = w * (0.16f + rIdx * 0.05f)
                            Path().apply {
                                moveTo(baseStartX, 0f)
                                lineTo(baseStartX + topW, 0f)
                                lineTo(baseStartX + topW + w * 0.34f, h)
                                lineTo(baseStartX + w * 0.20f, h)
                                close()
                            }
                        }

                        // Festive cartoon party bunting pennants draped in top-left & top-right corners (like Panel 4!)
                        val pennantAlpha = if (palette.isDarkSurface) 0.13f else 0.19f
                        val flagColors = arrayOf(
                            Color(0xFFFF6688).copy(alpha = pennantAlpha),
                            Color(0xFFFFD84D).copy(alpha = pennantAlpha),
                            Color(0xFF56CCF2).copy(alpha = pennantAlpha),
                            Color(0xFF6FCF97).copy(alpha = pennantAlpha)
                        )
                        val buntingFlags = mutableListOf<Pair<Path, Color>>()
                        val flagCount = 4
                        // Top-left draped garland
                        for (i in 0 until flagCount) {
                            val t0 = i / flagCount.toFloat()
                            val t1 = (i + 1) / flagCount.toFloat()
                            val x0 = w * 0.30f * t0
                            val x1 = w * 0.30f * t1
                            val y0 = h * 0.09f * (1f - t0)
                            val y1 = h * 0.09f * (1f - t1)
                            val mx = (x0 + x1) * 0.5f + 4f * density
                            val my = (y0 + y1) * 0.5f + 16f * density
                            buntingFlags.add(
                                Path().apply { moveTo(x0, y0); lineTo(x1, y1); lineTo(mx, my); close() } to flagColors[i % flagColors.size]
                            )
                        }
                        // Top-right draped garland
                        for (i in 0 until flagCount) {
                            val t0 = i / flagCount.toFloat()
                            val t1 = (i + 1) / flagCount.toFloat()
                            val x0 = w - w * 0.30f * t0
                            val x1 = w - w * 0.30f * t1
                            val y0 = h * 0.09f * (1f - t0)
                            val y1 = h * 0.09f * (1f - t1)
                            val mx = (x0 + x1) * 0.5f - 4f * density
                            val my = (y0 + y1) * 0.5f + 16f * density
                            buntingFlags.add(
                                Path().apply { moveTo(x0, y0); lineTo(x1, y1); lineTo(mx, my); close() } to flagColors[(i + 2) % flagColors.size]
                            )
                        }

                        val bokehCol = if (palette.isDarkSurface) palette.accentBlue else Color.White
                        val bokehAlpha = if (palette.isDarkSurface) 0.08f else 0.26f
                        val bokehOrbs = listOf(
                            Triple(0.14f, 0.26f, 46f),
                            Triple(0.86f, 0.32f, 58f),
                            Triple(0.24f, 0.72f, 40f),
                            Triple(0.78f, 0.76f, 52f)
                        ).map { (bx, by, radDp) ->
                            val c = Offset(bx * w, by * h)
                            val r = (radDp * density).coerceAtLeast(1f)
                            Triple(
                                c,
                                r,
                                Brush.radialGradient(
                                    colors = listOf(bokehCol.copy(alpha = bokehAlpha), Color.Transparent),
                                    center = c,
                                    radius = r
                                )
                            )
                        }

                        // Two banks of cloud, lit along the top and cooler at the horizon.
                        // All paths and gradients are built once per size or palette change.
                        val night = palette.isDarkSurface
                        val cloudBanks = List(2) { layer ->
                            val base = h * (.84f + .09f * layer)
                            val reach = minOf(w * .22f, h * .17f)
                            val shape = Path().apply {
                                moveTo(0f, base - reach * .64f)
                                cubicTo(.11f * w, base - reach, .19f * w, base - reach * .4f, .21f * w, base)
                                cubicTo(.32f * w, base - reach * .22f, .42f * w, base, .47f * w, base + reach * .5f)
                                cubicTo(.58f * w, base, .67f * w, base + reach * .14f, .71f * w, base + reach * .2f)
                                cubicTo(.74f * w, base - reach * .6f, .84f * w, base - reach * .6f, .88f * w, base - reach * .44f)
                                cubicTo(.91f * w, base - reach, .98f * w, base - reach, w, base - reach * .90f)
                                lineTo(w, h)
                                lineTo(0f, h)
                                close()
                            }
                            val crest = if (night) Color(0xFF788BE6) else Color.White
                            val baseColor = if (night) Color(0xFF333780) else Color(0xFF77C8FB)
                            val brush = Brush.verticalGradient(
                                listOf(crest.copy(alpha = if (night) .24f else .67f),
                                    baseColor.copy(alpha = if (night) .33f else .36f)),
                                startY = base - reach, endY = h.coerceAtLeast(1f)
                            )
                            shape to brush
                        }
                        val stardust = List(52) { i ->
                            Offset(((i * 71 + 17) % 113) / 113f * w, ((i * i * 17 + 5) % 101) / 101f * h)
                        }
                        val sparkleCol = if (palette.isDarkSurface) Color(0xFFFFE57F) else Color(0xFFFFD54F)
                        val bubbleCol = if (palette.isDarkSurface) Color(0xFF7CB7FF) else Color.White
                        val sparklePts = listOf(
                            Triple(0.11f, 0.18f, 8.5f),
                            Triple(0.18f, 0.48f, 7.2f),
                            Triple(0.12f, 0.79f, 8.0f),
                            Triple(0.89f, 0.44f, 7.6f)
                        ).map { (sx, sy, rDp) ->
                            val cx = sx * w
                            val cy = sy * h
                            val r = rDp * density
                            val inner = r * 0.28f
                            Path().apply {
                                moveTo(cx, cy - r); lineTo(cx + inner, cy - inner)
                                lineTo(cx + r, cy); lineTo(cx + inner, cy + inner)
                                lineTo(cx, cy + r); lineTo(cx - inner, cy + inner)
                                lineTo(cx - r, cy); lineTo(cx - inner, cy - inner)
                                close()
                            }
                        }

                        onDrawBehind {
                            for (bp in beamPaths) drawPath(path = bp, brush = rayBrush)
                            for ((fp, fc) in buntingFlags) drawPath(path = fp, color = fc)
                            for ((c, r, b) in bokehOrbs) drawCircle(brush = b, center = c, radius = r)

                            for ((i, point) in stardust.withIndex()) {
                                drawCircle(Color.White.copy(alpha = if (night) .39f else .57f),
                                    density * (.55f + (i % 4) * .25f), point)
                            }
                            for ((shape, brush) in cloudBanks) {
                                drawPath(shape, brush)
                                drawPath(shape, Color.White.copy(alpha = if (night) .12f else .50f),
                                    style = Stroke(1.2f * density))
                            }

                            for (sp in sparklePts) drawPath(path = sp, color = sparkleCol.copy(alpha = 0.64f))
                            val bPts = arrayOf(Offset(w * 0.87f, h * 0.21f), Offset(w * 0.82f, h * 0.82f))
                            for (bp in bPts) {
                                val br = 6.2f * density
                                drawCircle(bubbleCol.copy(alpha = 0.26f), br, bp)
                                drawCircle(bubbleCol.copy(alpha = 0.44f), br, bp, style = Stroke(1.4f * density))
                            }
                            drawRect(brush = vignetteBrush, topLeft = Offset.Zero, size = size)
                        }
                    }
                }
            }
    )
}

// =========================================================================
// SHARED 4-STYLE CANVAS PRIMITIVES (8-BIT, 16-BIT, LOW-POLY 3D, CARTOON)
// =========================================================================

fun DrawScope.drawCuteSparkle(
    center: Offset,
    radius: Float,
    color: Color,
    isRetro: Boolean,
    scratchPath: Path? = null
) {
    if (radius <= 0.5f) return
    if (isRetro) {
        val p = (radius * 0.42f).coerceAtLeast(1.5f)
        drawRect(color = color, topLeft = Offset(center.x - p / 2f, center.y - radius), size = Size(p, radius * 2f))
        drawRect(color = color, topLeft = Offset(center.x - radius, center.y - p / 2f), size = Size(radius * 2f, p))
    } else {
        val inner = radius * 0.28f
        val path = scratchPath?.also { it.rewind() } ?: gvpPathA.also { it.rewind() }
        path.moveTo(center.x, center.y - radius)
        path.lineTo(center.x + inner, center.y - inner)
        path.lineTo(center.x + radius, center.y)
        path.lineTo(center.x + inner, center.y + inner)
        path.lineTo(center.x, center.y + radius)
        path.lineTo(center.x - inner, center.y + inner)
        path.lineTo(center.x - radius, center.y)
        path.lineTo(center.x - inner, center.y - inner)
        path.close()
        drawPath(path, color = color)
    }
}

fun DrawScope.drawStyledBoardFrame(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    palette: AppPalette,
    cartoonCornerDp: Float = 24f
) {
    val lipOffset = if (palette.isHighContrast) 0f else (if (palette.isRetro) 5.5f else 6.5f) * density
    val borderW = (if (palette.isHighContrast || palette.isRetro) 2.6f else if (palette.isArcade16) 2.4f else 2.1f) * density

    if (palette.isLowPoly) {
        // Authentic chamfered octagonal Low-Poly 3D board tray!
        val cut = (cartoonCornerDp * 0.45f).coerceIn(8f, 16f) * density
        if (!palette.isHighContrast) {
            buildChamferRectPath(gvpPathA, left - 1.5f * density, top + lipOffset + 3f * density, width + 3f * density, height, cut)
            drawPath(gvpPathA, color = palette.shadowColor.copy(alpha = if (palette.isDarkSurface) 0.42f else 0.16f))
            buildChamferRectPath(gvpPathA, left, top + lipOffset, width, height, cut)
            drawPath(gvpPathA, color = palette.surfaceLip)
        }
        buildChamferRectPath(gvpPathA, left, top, width, height, cut)
        drawPath(
            gvpPathA,
            brush = Brush.verticalGradient(listOf(palette.surfaceTop, palette.surface), startY = top, endY = top + height)
        )
        // Subtle flat-shaded upper-left sunlit polygon accent across board frame
        if (!palette.isHighContrast) {
            gvpPathB.rewind()
            gvpPathB.moveTo(left + cut, top)
            gvpPathB.lineTo(left + width - cut, top)
            gvpPathB.lineTo(left + width * 0.35f, top + height * 0.25f)
            gvpPathB.lineTo(left, top + cut)
            gvpPathB.close()
            drawPath(gvpPathB, color = Color.White.copy(alpha = if (palette.isDarkSurface) 0.08f else 0.42f))
        }
        drawPath(gvpPathA, color = palette.border, style = Stroke(width = borderW, join = StrokeJoin.Miter))
        return
    }

    val corner = palette.cornerPx(cartoonCornerDp, density)
    if (!palette.isHighContrast && !palette.isPixelFamily) {
        drawRoundRect(
            color = palette.shadowColor.copy(alpha = if (palette.isDarkSurface) 0.42f else 0.16f),
            topLeft = Offset(left - 2f * density, top + lipOffset + 3.5f * density),
            size = Size(width + 4f * density, height),
            cornerRadius = corner
        )
    }

    if (lipOffset > 0f) {
        val shadowOffsetX = if (palette.isRetro) 4f * density else if (palette.isArcade16) 2.5f * density else 0f
        drawRoundRect(
            color = if (palette.isRetro) palette.comicInk.copy(alpha = 0.78f) else palette.surfaceLip,
            topLeft = Offset(left + shadowOffsetX, top + lipOffset),
            size = Size(width, height),
            cornerRadius = corner
        )
    }
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(palette.surfaceTop, palette.surface),
            startY = top,
            endY = top + height
        ),
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = corner
    )

    if (!palette.isHighContrast) {
        when (palette.visualStyle) {
            VisualStyle.RETRO_8BIT -> {
                val inset = 3f * density
                drawLine(
                    color = palette.surfaceHighlight.copy(alpha = 0.88f),
                    start = Offset(left + inset, top + inset),
                    end = Offset(left + width - inset, top + inset),
                    strokeWidth = 2.4f * density
                )
                drawLine(
                    color = palette.surfaceHighlight.copy(alpha = 0.88f),
                    start = Offset(left + inset, top + inset),
                    end = Offset(left + inset, top + height - inset),
                    strokeWidth = 2.4f * density
                )
            }
            VisualStyle.ARCADE_16BIT -> {
                // 16-Bit SNES stone/metallic inner bevel + 4 corner rivets!
                val inset = 3.5f * density
                drawRoundRect(
                    color = palette.surfaceHighlight.copy(alpha = if (palette.isDarkSurface) 0.34f else 0.75f),
                    topLeft = Offset(left + inset, top + inset),
                    size = Size((width - inset * 2f).coerceAtLeast(1f), (height - inset * 2f).coerceAtLeast(1f)),
                    cornerRadius = corner,
                    style = Stroke(width = 1.6f * density)
                )
                val rOff = 7.5f * density
                val rSz = 3.0f * density
                val rivCol = palette.border.copy(alpha = 0.65f)
                val rivHi = Color.White.copy(alpha = 0.62f)
                val corners = arrayOf(
                    Offset(left + rOff, top + rOff),
                    Offset(left + width - rOff, top + rOff),
                    Offset(left + rOff, top + height - rOff),
                    Offset(left + width - rOff, top + height - rOff)
                )
                for (pt in corners) {
                    drawRect(rivCol, Offset(pt.x - rSz * 0.5f, pt.y - rSz * 0.5f), Size(rSz, rSz))
                    drawRect(rivHi, Offset(pt.x - rSz * 0.5f, pt.y - rSz * 0.5f), Size(rSz * 0.5f, rSz * 0.5f))
                }
            }
            else -> {
                val inset = 3.4f * density
                if (width > 2f * inset && height > 2f * inset) {
                    val r = (corner.x - inset).coerceAtLeast(0f)
                    val rim = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = if (palette.isDarkSurface) .50f else .96f),
                            palette.surfaceHighlight.copy(alpha = .24f),
                            palette.surfaceLip.copy(alpha = .64f)
                        ),
                        Offset(left, top), Offset(left + width * .7f, top + height)
                    )
                    drawRoundRect(rim, Offset(left + inset, top + inset),
                        Size(width - 2f * inset, height - 2f * inset),
                        CornerRadius(r, r), style = Stroke(3.2f * density))
                }
            }
        }
    }

    drawRoundRect(
        color = palette.border,
        topLeft = Offset(left, top),
        size = Size(width, height),
        cornerRadius = corner,
        style = Stroke(width = borderW)
    )
}

fun DrawScope.drawStyledWell(
    x: Float,
    y: Float,
    size: Float,
    palette: AppPalette
) {
    when (palette.visualStyle) {
        VisualStyle.RETRO_8BIT -> {
            drawRect(color = palette.recessedFill, topLeft = Offset(x, y), size = Size(size, size))
            val bevel = (size * 0.09f).coerceIn(1.5f, 3.8f)
            drawRect(color = palette.recessedShadow.copy(alpha = 0.72f), topLeft = Offset(x, y), size = Size(size, bevel))
            drawRect(color = palette.recessedShadow.copy(alpha = 0.72f), topLeft = Offset(x, y), size = Size(bevel, size))
            if (palette.isHighContrast) {
                drawRect(color = palette.border.copy(alpha = 0.45f), topLeft = Offset(x, y), size = Size(size, size), style = Stroke(1.4f))
            }
        }

        VisualStyle.ARCADE_16BIT -> {
            val cr = CornerRadius(size * 0.11f, size * 0.11f)
            drawRoundRect(color = palette.recessedShadow, topLeft = Offset(x, y), size = Size(size, size), cornerRadius = cr)
            val b = (size * 0.06f).coerceIn(1.5f, 3f)
            drawRoundRect(
                color = palette.recessedFill,
                topLeft = Offset(x + b, y + b),
                size = Size((size - b * 1.4f).coerceAtLeast(1f), (size - b * 1.4f).coerceAtLeast(1f)),
                cornerRadius = cr
            )
            if (!palette.isHighContrast) {
                drawLine(
                    color = palette.surfaceHighlight.copy(alpha = 0.36f),
                    start = Offset(x + b, y + size - 1f),
                    end = Offset(x + size - b, y + size - 1f),
                    strokeWidth = 1.4f
                )
            }
        }

        VisualStyle.LOW_POLY_3D -> {
            val cut = size * 0.16f
            buildChamferRectPath(gvpPathA, x, y, size, size, cut)
            drawPath(gvpPathA, color = palette.recessedFill)
            if (!palette.isHighContrast) {
                // Crisp angular top-left inner shadow wedge
                gvpPathB.rewind()
                gvpPathB.moveTo(x + cut, y)
                gvpPathB.lineTo(x + size - cut, y)
                gvpPathB.lineTo(x + size - cut * 1.15f, y + size * 0.15f)
                gvpPathB.lineTo(x + cut * 1.15f, y + size * 0.15f)
                gvpPathB.lineTo(x + size * 0.15f, y + size - cut * 1.15f)
                gvpPathB.lineTo(x, y + size - cut)
                gvpPathB.lineTo(x, y + cut)
                gvpPathB.close()
                drawPath(gvpPathB, color = palette.recessedShadow.copy(alpha = 0.55f))
            } else {
                drawPath(gvpPathA, color = palette.border.copy(alpha = 0.50f), style = Stroke(1.4f))
            }
        }

        VisualStyle.CARTOON -> {
            if (palette.isHighContrast) {
                val corner = CornerRadius(size * 0.23f, size * 0.23f)
                drawRoundRect(palette.recessedFill, Offset(x, y), Size(size, size), corner)
                drawRoundRect(palette.border.copy(alpha = .45f), Offset(x, y), Size(size, size),
                    corner, style = Stroke(1.4f))
            } else {
                enamelWell(x, y, size, palette)
            }
        }
    }
}

fun DrawScope.drawStyledArcadeBlock(
    x: Float,
    y: Float,
    size: Float,
    color: TileColor,
    palette: AppPalette,
    alpha: Float = 1f,
    highlight: Boolean = false
) {
    drawStyledArcadeBlock(
        x = x,
        y = y,
        size = size,
        style = palette.tileStyle(color),
        palette = palette,
        alpha = alpha,
        highlight = highlight
    )
}

/**
 * Authentic 4-Style Block Renderer:
 * 1. RETRO_8BIT: Classic NES stepped pixel brick with bright top-left bevel, dark bottom-right shade & corner pixel rivets
 * 2. ARCADE_16BIT: Rich 4-tone SNES jewel-block with metallic outer bezel, bright inner gem table & specular pixel cluster
 * 3. LOW_POLY_3D: True 5-Face flat-shaded 3D frustum crystal block with crisp geometric facet lighting!
 * 4. CARTOON: Studio caramel-gloss 3D cartoon block with double specular pill & bold comic ink outline!
 */
fun DrawScope.drawStyledArcadeBlock(
    x: Float,
    y: Float,
    size: Float,
    style: TileVisualStyle,
    palette: AppPalette,
    alpha: Float = 1f,
    highlight: Boolean = false
) {
    if (size <= 1f) return

    when (palette.visualStyle) {
        VisualStyle.RETRO_8BIT -> {
            val bevel = (size * 0.14f).coerceIn(2f, 6f)
            drawRect(color = style.top.copy(alpha = alpha), topLeft = Offset(x, y), size = Size(size, size))

            val topBevelColor = if (highlight) Color.White else style.rim
            drawRect(color = topBevelColor.copy(alpha = alpha * 0.94f), topLeft = Offset(x, y), size = Size(size, bevel))
            drawRect(color = topBevelColor.copy(alpha = alpha * 0.84f), topLeft = Offset(x, y), size = Size(bevel, size))

            drawRect(color = style.side.copy(alpha = alpha), topLeft = Offset(x, y + size - bevel), size = Size(size, bevel))
            drawRect(color = style.side.copy(alpha = alpha), topLeft = Offset(x + size - bevel, y), size = Size(bevel, size))

            // Corner rivets with pixel highlights
            if (!palette.isHighContrast && size > 11f) {
                val dot = (size * 0.13f).coerceIn(2f, 5f)
                drawRect(
                    color = Color.White.copy(alpha = alpha * 0.78f),
                    topLeft = Offset(x + bevel * 1.1f, y + bevel * 1.1f),
                    size = Size(dot, dot)
                )
                if (size > 20f) {
                    val rv = (size * 0.085f).coerceIn(1.8f, 3.2f)
                    val rivCol = style.side.copy(alpha = alpha * 0.75f)
                    val px = (size * .056f).coerceAtLeast(1f)
                    // Stepped reflection along the inner edge, clear of tile labels.
                    drawRect(style.rim, Offset(x + bevel + dot, y + bevel), Size(px * 2f, px), alpha = .69f * alpha)
                    drawRect(style.rim, Offset(x + bevel, y + bevel + dot), Size(px, px * 2f), alpha = .65f * alpha)
                    drawRect(style.side, Offset(x + size - bevel - px * 3f, y + size - bevel - px),
                        Size(px * 3f, px), alpha = .55f * alpha)
                    drawRect(rivCol, Offset(x + size - bevel - rv * 1.3f, y + bevel * 1.15f), Size(rv, rv))
                    drawRect(rivCol, Offset(x + bevel * 1.15f, y + size - bevel - rv * 1.3f), Size(rv, rv))
                    drawRect(rivCol, Offset(x + size - bevel - rv * 1.3f, y + size - bevel - rv * 1.3f), Size(rv, rv))
                }
            }

            val strokeCol = if (highlight) Color.White else palette.comicInk
            drawRect(
                color = strokeCol.copy(alpha = alpha * (if (highlight) 1f else 0.94f)),
                topLeft = Offset(x, y),
                size = Size(size, size),
                style = Stroke(width = if (highlight) 3.2f else 2.0f)
            )
        }

        VisualStyle.ARCADE_16BIT -> {
            // 4-Tone Rich SNES Jewel / Carved Arcade Block!
            val cr = CornerRadius(size * 0.14f, size * 0.14f)
            val depth = (size * 0.11f).coerceAtLeast(2f)
            val faceH = (size - depth * 0.55f).coerceAtLeast(1f)
            val deepShade = if (palette.isHighContrast) style.side else lerp(style.side, Color.Black, 0.28f)
            val litTop = if (palette.isHighContrast) style.top else lerp(style.top, Color.White, 0.24f)

            // 1. Deep metallic pedestal base
            drawRoundRect(deepShade.copy(alpha = alpha), Offset(x, y + depth * 0.55f), Size(size, faceH), cr)
            // 2. Main beveled gem body
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(litTop.copy(alpha = alpha), style.top.copy(alpha = alpha), style.side.copy(alpha = alpha)),
                    startY = y,
                    endY = y + faceH
                ),
                topLeft = Offset(x, y),
                size = Size(size, faceH),
                cornerRadius = cr
            )
            // 3. Recessed inner SNES bevel table
            if (!palette.isHighContrast && size > 12f) {
                val m = (size * 0.15f).coerceIn(2.2f, 7f)
                val innerSize = (size - m * 2f).coerceAtLeast(2f)
                val innerH = (faceH - m * 1.85f).coerceAtLeast(2f)
                val icr = CornerRadius(size * 0.08f, size * 0.08f)
                drawRoundRect(
                    color = style.top.copy(alpha = alpha),
                    topLeft = Offset(x + m, y + m * 0.9f),
                    size = Size(innerSize, innerH),
                    cornerRadius = icr
                )
                // Bright top-left inner metallic rim
                drawLine(
                    color = style.rim.copy(alpha = alpha * 0.88f),
                    start = Offset(x + m, y + m * 0.9f),
                    end = Offset(x + size - m, y + m * 0.9f),
                    strokeWidth = (size * 0.055f).coerceIn(1.3f, 2.8f)
                )
                drawLine(
                    color = style.rim.copy(alpha = alpha * 0.72f),
                    start = Offset(x + m, y + m * 0.9f),
                    end = Offset(x + m, y + m * 0.9f + innerH),
                    strokeWidth = (size * 0.055f).coerceIn(1.3f, 2.8f)
                )
                val step = minOf(innerH, innerSize) * .09f
                drawRect(deepShade, Offset(x + m, y + m * .9f + innerH - step), Size(innerSize, step), alpha = alpha * .42f)
                drawRect(deepShade, Offset(x + m + innerSize - step, y + m * .9f),
                    Size(step, innerH - step), alpha = alpha * .29f)
                drawRect(style.rim, Offset(x + m + innerSize * .56f, y + faceH - m * .54f),
                    Size(innerSize * .29f, step * .60f), alpha = alpha * .58f)
                // Crisp 16-bit 2-step pixel specular sparkle in upper-left
                val p = (size * 0.11f).coerceIn(2f, 4.5f)
                drawRect(Color.White.copy(alpha = alpha * 0.82f), Offset(x + m * 1.15f, y + m * 1.1f), Size(p * 1.4f, p * 0.75f))
                drawRect(Color.White.copy(alpha = alpha * 0.68f), Offset(x + m * 1.15f, y + m * 1.1f + p * 0.75f), Size(p * 0.75f, p * 0.75f))
            }

            val outCol = if (highlight || palette.isHighContrast) Color.White else palette.comicInk
            drawRoundRect(
                color = outCol.copy(alpha = alpha * 0.92f),
                topLeft = Offset(x, y),
                size = Size(size, size),
                cornerRadius = cr,
                style = Stroke(width = if (highlight) 3.2f else (size * 0.055f).coerceIn(1.6f, 2.6f))
            )
        }

        VisualStyle.LOW_POLY_3D -> {
            // TRUE 5-FACE FLAT-SHADED LOW-POLY 3D FRUSTUM BLOCK!
            val cut = size * 0.15f
            val inset = size * 0.19f
            val leftIn = x + inset
            val topIn = y + inset * 0.88f
            val rightIn = x + size - inset
            val botIn = y + size - inset * 1.12f

            val topLit = if (palette.isHighContrast) style.top else lerp(style.top, Color.White, 0.34f)
            val leftLit = if (palette.isHighContrast) style.top else lerp(style.top, style.rim, 0.56f)
            val rightShade = if (palette.isHighContrast) style.side else lerp(style.top, style.side, 0.84f)
            val botShade = if (palette.isHighContrast) style.side else lerp(style.side, Color.Black, 0.22f)

            // Soft angular drop shadow
            if (!palette.isHighContrast && alpha > 0.6f && size > 14f) {
                buildChamferRectPath(gvpPathA, x + size * 0.03f, y + size * 0.06f, size * 0.96f, size * 0.96f, cut)
                drawPath(gvpPathA, color = palette.shadowColor.copy(alpha = alpha * (if (palette.isDarkSurface) 0.36f else 0.18f)))
            }

            // Outer chamfered base fill
            buildChamferRectPath(gvpPathA, x, y, size, size, cut)
            drawPath(gvpPathA, color = style.top.copy(alpha = alpha))

            if (!palette.isHighContrast && size > 10f) {
                // Top bright sunlit trapezoid facet
                gvpPathB.rewind()
                gvpPathB.moveTo(x + cut, y)
                gvpPathB.lineTo(x + size - cut, y)
                gvpPathB.lineTo(rightIn, topIn)
                gvpPathB.lineTo(leftIn, topIn)
                gvpPathB.close()
                drawPath(gvpPathB, color = topLit.copy(alpha = alpha))

                // Left sunlit trapezoid facet
                gvpPathB.rewind()
                gvpPathB.moveTo(x, y + cut)
                gvpPathB.lineTo(x + cut, y)
                gvpPathB.lineTo(leftIn, topIn)
                gvpPathB.lineTo(leftIn, botIn)
                gvpPathB.lineTo(x, y + size - cut)
                gvpPathB.close()
                drawPath(gvpPathB, color = leftLit.copy(alpha = alpha))

                // Right shaded trapezoid facet
                gvpPathB.rewind()
                gvpPathB.moveTo(x + size - cut, y)
                gvpPathB.lineTo(x + size, y + cut)
                gvpPathB.lineTo(x + size, y + size - cut)
                gvpPathB.lineTo(x + size - cut, y + size)
                gvpPathB.lineTo(rightIn, botIn)
                gvpPathB.lineTo(rightIn, topIn)
                gvpPathB.close()
                drawPath(gvpPathB, color = rightShade.copy(alpha = alpha))

                // Bottom deep-shadow trapezoid facet
                gvpPathB.rewind()
                gvpPathB.moveTo(x, y + size - cut)
                gvpPathB.lineTo(leftIn, botIn)
                gvpPathB.lineTo(rightIn, botIn)
                gvpPathB.lineTo(x + size - cut, y + size)
                gvpPathB.lineTo(x + cut, y + size)
                gvpPathB.close()
                drawPath(gvpPathB, color = botShade.copy(alpha = alpha))

                // Crisp flat-shaded inner center table with diagonal light split!
                drawRect(
                    color = style.top.copy(alpha = alpha),
                    topLeft = Offset(leftIn, topIn),
                    size = Size((rightIn - leftIn).coerceAtLeast(1f), (botIn - topIn).coerceAtLeast(1f))
                )
                gvpPathB.rewind()
                gvpPathB.moveTo(leftIn, topIn)
                gvpPathB.lineTo(rightIn, topIn)
                gvpPathB.lineTo(leftIn, botIn)
                gvpPathB.close()
                drawPath(gvpPathB, color = Color.White.copy(alpha = alpha * 0.14f))

                // Split the two lower corners into separate reflection planes.
                gvpPathB.rewind()
                gvpPathB.moveTo(rightIn, botIn)
                gvpPathB.lineTo(x + size, y + size - cut)
                gvpPathB.lineTo(x + size - cut, y + size)
                gvpPathB.close()
                drawPath(gvpPathB, style.rim, alpha = .38f * alpha)
                gvpPathB.rewind()
                gvpPathB.moveTo(leftIn, botIn)
                gvpPathB.lineTo(x + cut, y + size)
                gvpPathB.lineTo(x, y + size - cut)
                gvpPathB.close()
                drawPath(gvpPathB, style.rim, alpha = .48f * alpha)

                // Crisp polygonal ridge highlight along top-left bevel
                val ridgeW = (size * 0.032f).coerceIn(1.0f, 1.8f)
                drawLine(Color.White.copy(alpha = alpha * 0.55f), Offset(leftIn, topIn), Offset(rightIn, topIn), ridgeW)
                drawLine(Color.White.copy(alpha = alpha * 0.42f), Offset(leftIn, topIn), Offset(leftIn, botIn), ridgeW)
            }

            val outlineCol = if (highlight || palette.isHighContrast) Color.White else palette.comicInk
            drawPath(
                gvpPathA,
                color = outlineCol.copy(alpha = alpha * (if (highlight || palette.isHighContrast) 1f else 0.78f)),
                style = Stroke(width = if (highlight) 3.2f else (size * 0.048f).coerceIn(1.4f, 2.4f), join = StrokeJoin.Miter)
            )
        }

        VisualStyle.CARTOON -> {
            if (palette.isHighContrast) {
                val corner = CornerRadius(size * .27f, size * .27f)
                val depth = (size * .145f).coerceAtLeast(2.4f)
                val face = Size(size, (size - depth).coerceAtLeast(1f))
                drawRoundRect(style.side.copy(alpha = alpha), Offset(x, y + depth), face, corner)
                drawRoundRect(style.top.copy(alpha = alpha), Offset(x, y), face, corner)
                drawRoundRect(Color.White.copy(alpha = alpha), Offset(x, y), Size(size, size),
                    corner, style = Stroke(if (highlight) 3.4f else 2.8f))
            } else {
                enamelBlock(x, y, size, style, palette, alpha, highlight)
            }
        }
    }
}

/**
 * Authentic 4-Style Marble / Orb Renderer:
 * 1. RETRO_8BIT: Stepped NES pixel orb with square highlight
 * 2. ARCADE_16BIT: Rich 16-bit SNES shaded pearl/gem orb with crescent shadow & pixel glint
 * 3. LOW_POLY_3D: 8-Facet flat-shaded octagonal low-poly crystal sphere!
 * 4. CARTOON: Glossy studio glass marble with internal caustic glow!
 */
fun DrawScope.drawStyledArcadeMarble(
    center: Offset,
    radius: Float,
    color: TileColor,
    palette: AppPalette,
    alpha: Float = 1f,
    showGroundShadow: Boolean = true,
    textPaint: Paint? = null
) {
    if (radius <= 0.5f) return
    val style = palette.tileStyle(color)

    when (palette.visualStyle) {
        VisualStyle.RETRO_8BIT -> {
            val step = (radius * 0.34f).coerceAtLeast(1.5f)
            val r = radius
            if (showGroundShadow && !palette.isHighContrast) {
                drawRect(
                    color = palette.shadowColor.copy(alpha = alpha * 0.32f),
                    topLeft = Offset(center.x - r * 0.72f, center.y + r * 0.72f),
                    size = Size(r * 1.44f, step * 0.9f)
                )
            }
            val ink = palette.comicInk.copy(alpha = alpha * 0.92f)
            val out = (r * 0.12f).coerceIn(1.5f, 3f)
            drawRect(ink, Offset(center.x - r - out, center.y - r + step), Size((r + out) * 2f, (r - step) * 2f))
            drawRect(ink, Offset(center.x - r + step, center.y - r - out), Size((r - step) * 2f, (r + out) * 2f))

            drawRect(style.side.copy(alpha = alpha), Offset(center.x - r, center.y - r + step), Size(r * 2f, (r - step) * 2f))
            drawRect(style.side.copy(alpha = alpha), Offset(center.x - r + step, center.y - r), Size((r - step) * 2f, r * 2f))

            drawRect(style.top.copy(alpha = alpha), Offset(center.x - r, center.y - r + step), Size(r * 1.82f, (r - step) * 1.82f))
            drawRect(style.top.copy(alpha = alpha), Offset(center.x - r + step, center.y - r), Size((r - step) * 1.82f, r * 1.82f))

            if (!palette.isHighContrast && r > 4f) {
                val px = (r * 0.36f).coerceAtLeast(2f)
                drawRect(
                    color = Color.White.copy(alpha = alpha * 0.86f),
                    topLeft = Offset(center.x - r * 0.56f, center.y - r * 0.56f),
                    size = Size(px, px)
                )
            }
        }

        VisualStyle.ARCADE_16BIT -> {
            // SNES multi-band shaded jewel orb with warm rim bounce & crisp pixel specular cluster
            if (showGroundShadow && !palette.isHighContrast) {
                drawOval(
                    color = palette.shadowColor.copy(alpha = alpha * 0.34f),
                    topLeft = Offset(center.x - radius * 0.85f, center.y + radius * 0.62f),
                    size = Size(radius * 1.70f, radius * 0.54f)
                )
            }
            val deepCol = if (palette.isHighContrast) style.side else lerp(style.side, Color.Black, 0.24f)
            drawCircle(deepCol.copy(alpha = alpha), radius, center)
            drawCircle(style.side.copy(alpha = alpha), radius * 0.92f, Offset(center.x - radius * 0.05f, center.y - radius * 0.05f))
            drawCircle(style.top.copy(alpha = alpha), radius * 0.78f, Offset(center.x - radius * 0.14f, center.y - radius * 0.14f))
            if (!palette.isHighContrast && radius > 4f) {
                drawCircle(style.rim.copy(alpha = alpha * 0.52f), radius * 0.36f, Offset(center.x - radius * 0.28f, center.y - radius * 0.28f))
                val p = (radius * 0.24f).coerceAtLeast(2f)
                drawRect(Color.White.copy(alpha = alpha * 0.92f), Offset(center.x - radius * 0.48f, center.y - radius * 0.52f), Size(p, p))
                drawRect(Color.White.copy(alpha = alpha * 0.62f), Offset(center.x - radius * 0.20f, center.y - radius * 0.54f), Size(p * 0.6f, p * 0.6f))
            }
            drawCircle(
                color = (if (palette.isHighContrast) Color.White else palette.comicInk).copy(alpha = alpha * 0.90f),
                radius = radius,
                center = center,
                style = Stroke(width = (radius * 0.14f).coerceIn(1.6f, 2.8f))
            )
        }

        VisualStyle.LOW_POLY_3D -> {
            // True 8-Facet Flat-Shaded Low-Poly Octagonal Crystal Sphere!
            if (showGroundShadow && !palette.isHighContrast) {
                drawOval(
                    color = palette.shadowColor.copy(alpha = alpha * (if (palette.isDarkSurface) 0.40f else 0.20f)),
                    topLeft = Offset(center.x - radius * 0.85f, center.y + radius * 0.65f),
                    size = Size(radius * 1.70f, radius * 0.50f)
                )
            }
            val crown = Offset(center.x - radius * 0.18f, center.y - radius * 0.20f)
            val shades = floatArrayOf(0.36f, 0.20f, -0.04f, -0.22f, -0.36f, -0.20f, 0.02f, 0.26f)
            gvpPathA.rewind()
            for (i in 0 until 8) {
                val a0 = ((i * 45.0) - 112.5) * PI / 180.0
                val a1 = (((i + 1) * 45.0) - 112.5) * PI / 180.0
                val x0 = center.x + cos(a0).toFloat() * radius
                val y0 = center.y + sin(a0).toFloat() * radius
                val x1 = center.x + cos(a1).toFloat() * radius
                val y1 = center.y + sin(a1).toFloat() * radius
                if (i == 0) gvpPathA.moveTo(x0, y0) else gvpPathA.lineTo(x0, y0)

                val s = shades[i]
                val facetCol = if (palette.isHighContrast) {
                    style.top
                } else if (s >= 0f) {
                    lerp(style.top, Color.White, s)
                } else {
                    lerp(style.top, style.side, (-s * 2.2f).coerceIn(0f, 1f))
                }
                gvpPathB.rewind()
                gvpPathB.moveTo(crown.x, crown.y)
                gvpPathB.lineTo(x0, y0)
                gvpPathB.lineTo(x1, y1)
                gvpPathB.close()
                drawPath(gvpPathB, color = facetCol.copy(alpha = alpha))
            }
            gvpPathA.close()
            drawPath(
                gvpPathA,
                color = (if (palette.isHighContrast) Color.White else palette.comicInk).copy(alpha = alpha * 0.82f),
                style = Stroke(width = (radius * 0.11f).coerceIn(1.4f, 2.5f), join = StrokeJoin.Miter)
            )
        }

        VisualStyle.CARTOON -> {
            if (palette.isHighContrast) {
                drawCircle(
                    Brush.radialGradient(
                        listOf(style.top.copy(alpha = alpha), style.top.copy(alpha = alpha), style.side.copy(alpha = alpha)),
                        Offset(center.x - radius * .26f, center.y - radius * .28f), radius * 1.32f
                    ), radius, center
                )
                drawCircle(Color.White.copy(alpha = alpha), radius, center, style = Stroke(2.6f))
            } else {
                enamelMarble(center, radius, style, palette, alpha, showGroundShadow)
            }
        }
    }

    if (palette.isHighContrast && radius > 12f && textPaint != null) {
        textPaint.color = style.textColor.toArgb()
        textPaint.textSize = radius * 1.05f
        drawContext.canvas.nativeCanvas.drawText(
            (color.ordinal + 1).toString(),
            center.x,
            center.y + textPaint.textSize * 0.35f,
            textPaint
        )
    }
}

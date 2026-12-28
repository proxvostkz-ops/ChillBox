package com.chill.box.core

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ImageCanvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

enum class BoosterIcon {
    HEX_CLEAR, HEX_MOVE, HEX_NEW,
    BLOCK_AREA, BLOCK_NEW, BLOCK_ROW,
    FLASK_EXTRA, FLASK_POUR, FLASK_MIX,
    BRIX_ROWS, BRIX_SLOW, BRIX_I,
    ARROW_REMOVE, ARROW_VOLLEY, ARROW_REDIRECT,
    NUMBER_REMOVE, NUMBER_UP, NUMBER_SWEEP,
    GEM_BREAK, GEM_BLAST, GEM_NEW,
    ORB_REMOVE, ORB_COLOR, ORB_GUARD
}

@Composable
internal fun BoosterArtwork(icon: BoosterIcon, size: Dp, active: Boolean, alpha: Float) {
    val palette = LocalAppPalette.current
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val sprite = if (palette.isRetro) remember(icon, palette, active, alpha, density, direction) {
        ImageBitmap(32, 32).also { bitmap ->
            CanvasDrawScope().draw(density, direction, ImageCanvas(bitmap), Size(32f, 32f)) {
                scale(.5f, .5f, pivot = Offset.Zero) { BoosterPainter(this, palette, alpha).paint(icon, active) }
            }
        }
    } else null
    Canvas(Modifier.size(size)) {
        if (sprite != null) {
            drawImage(sprite, dstSize = IntSize(this.size.width.roundToInt(), this.size.height.roundToInt()),
                filterQuality = FilterQuality.None)
        } else {
            scale(this.size.width / 64f, this.size.height / 64f, pivot = Offset.Zero) {
                BoosterPainter(this, palette, alpha).paint(icon, active)
            }
        }
    }
}

private class BoosterPainter(
    private val scope: DrawScope,
    private val palette: AppPalette,
    private val alpha: Float
) {
    private val amber = TileColor.BUTTER
    private val aqua = TileColor.CLAY
    private val blue = TileColor.POWDER_BLUE
    private val rose = TileColor.DUSTY_ROSE
    private val purple = TileColor.LAVENDER
    private val orange = TileColor.APRICOT
    private val green = TileColor.SAGE
    private val angular = palette.isRetro || palette.isLowPoly
    private val cap = if (angular) StrokeCap.Square else StrokeCap.Round
    private val border = Stroke(
        width = if (palette.isCartoon || palette.isHighContrast) 2.9f else 2.1f,
        join = if (angular) StrokeJoin.Miter else StrokeJoin.Round
    )
    private val ink = if (palette.isHighContrast) Color.White else lerp(palette.comicInk, Color.Black, .32f)
    private val silver = Color(0xFFEAF7FF)
    private fun faded(c: Color) = c.copy(alpha = c.alpha * alpha)

    fun paint(icon: BoosterIcon, active: Boolean) = with(scope) {
        if (active) {
            drawOval(faded(palette.accentSage.copy(alpha = .33f)), Offset(1f, 1f), Size(62f, 62f))
        }
        when (icon) {
            BoosterIcon.HEX_CLEAR -> {
                stack(27f, 32f, 16f, purple)
                hammer(35f, 23f, rose)
                shine(54f, 40f, amber, 5f)
            }
            BoosterIcon.HEX_MOVE -> {
                stack(21f, 34f, 13f, aqua)
                stack(45f, 20f, 10f, blue)
                arrow(37f, 45f, 54f, 33f, amber, 8f)
            }
            BoosterIcon.HEX_NEW -> {
                stack(20f, 34f, 13f, green)
                stack(42f, 27f, 13f, blue)
                cycle(45f, 43f, 14f, amber)
            }
            BoosterIcon.BLOCK_AREA -> {
                for (row in 0..2) for (col in 0..2) {
                    block(9f + col * 14, 17f + row * 14, 12f, if (row == 1 && col == 1) amber else blue)
                }
                shine(50f, 20f, silver, 10f)
            }
            BoosterIcon.BLOCK_NEW -> {
                block(8f, 15f, 17f, purple); block(8f, 33f, 17f, purple); block(26f, 33f, 17f, purple)
                advance(46f, 29f, aqua)
            }
            BoosterIcon.BLOCK_ROW -> {
                for (i in 0..3) block(5f + i * 14, 38f, 13f, orange)
                arrow(10f, 28f, 53f, 28f, amber, 11f)
                shine(16f, 15f, silver, 5f)
            }
            BoosterIcon.FLASK_EXTRA -> {
                flask(25f, 31f, blue, filled = false)
                line(43f, 30f, 58f, 30f, palette.tileStyle(green).top, 6f)
                line(50.5f, 22f, 50.5f, 38f, palette.tileStyle(green).top, 6f)
            }
            BoosterIcon.FLASK_POUR -> {
                rotate(-49f, Offset(23f, 24f)) { flask(23f, 24f, aqua) }
                flask(46f, 43f, blue, scale = .63f)
                droplet(42f, 24f, 6f, aqua)
            }
            BoosterIcon.FLASK_MIX -> {
                rotate(-14f, Offset(20f, 32f)) { flask(20f, 32f, rose, scale = .77f) }
                rotate(13f, Offset(45f, 32f)) { flask(45f, 32f, purple, scale = .77f) }
                cycle(32f, 47f, 11f, amber)
            }
            BoosterIcon.BRIX_ROWS -> {
                for (i in 0..3) block(5f + i * 14, 43f, 13f, orange)
                for (i in 0..2) block(11f + i * 14, 28f, 13f, rose)
                shine(47f, 22f, amber, 11f)
            }
            BoosterIcon.BRIX_SLOW -> {
                medallion(29f, 26f, 20f, blue)
                line(29f, 15f, 29f, 26f, silver, 4f)
                line(29f, 26f, 36f, 32f, silver, 4f)
                arrow(50f, 33f, 50f, 57f, aqua, 8f)
            }
            BoosterIcon.BRIX_I -> {
                rotate(-33f, Offset(32f, 32f)) {
                    for (i in 0..3) block(5f + i * 14, 25f, 14f, aqua)
                }
                shine(51f, 43f, silver, 7f)
            }
            BoosterIcon.ARROW_REMOVE -> {
                block(10f, 27f, 28f, blue)
                arrow(16f, 42f, 33f, 42f, aqua, 8f)
                hammer(42f, 25f, rose)
                shine(22f, 18f, amber, 7f)
            }
            BoosterIcon.ARROW_VOLLEY -> {
                arrow(10f, 49f, 36f, 31f, orange, 12f)
                arrow(13f, 35f, 43f, 14f, amber, 12f)
                arrow(30f, 51f, 58f, 32f, aqua, 12f)
                shine(53f, 14f, silver, 5f)
            }
            BoosterIcon.ARROW_REDIRECT -> {
                arrow(8f, 38f, 55f, 18f, aqua, 15f)
                arrow(54f, 29f, 10f, 50f, purple, 15f)
                shine(43f, 49f, silver, 5f)
            }
            BoosterIcon.NUMBER_REMOVE -> {
                block(10f, 25f, 30f, orange)
                crack(13f, 34f, 21f, 30f, 25f, 41f, 34f, 37f)
                hammer(41f, 24f, rose)
            }
            BoosterIcon.NUMBER_UP -> {
                block(9f, 29f, 23f, purple); block(32f, 16f, 24f, blue)
                arrow(18f, 45f, 43f, 24f, aqua, 11f)
                shine(48f, 46f, amber, 7f)
            }
            BoosterIcon.NUMBER_SWEEP -> {
                block(9f, 40f, 11f, purple); block(16f, 10f, 10f, blue)
                rotate(36f, Offset(34f, 32f)) {
                    facet(polygon(30f, 5f, 37f, 5f, 37f, 39f, 30f, 39f), orange, 7f)
                    facet(polygon(27f, 32f, 41f, 32f, 48f, 55f, 20f, 55f), amber, 21f)
                    for (x in 25..41 step 8) line(x.toFloat(), 52f, (x + 2).toFloat(), 40f, palette.tileStyle(orange).side, 2f)
                }
            }
            BoosterIcon.GEM_BREAK -> {
                jewel(25f, 37f, 17f, rose)
                crack(11f, 36f, 21f, 32f, 26f, 44f, 37f, 39f)
                hammer(42f, 22f, blue)
            }
            BoosterIcon.GEM_BLAST -> {
                bomb(29f, 36f, 18f, purple)
                shine(47f, 12f, amber, 9f)
                shine(54f, 45f, orange, 5f)
            }
            BoosterIcon.GEM_NEW -> {
                jewel(18f, 22f, 12f, rose); jewel(39f, 24f, 12f, aqua); jewel(29f, 42f, 12f, purple)
                cycle(45f, 44f, 12f, amber)
            }
            BoosterIcon.ORB_REMOVE -> {
                medallion(23f, 36f, 16f, blue)
                hammer(42f, 24f, rose)
                shine(17f, 16f, amber, 6f)
            }
            BoosterIcon.ORB_COLOR -> {
                medallion(14f, 22f, 8f, rose); medallion(44f, 43f, 9f, rose)
                bomb(30f, 34f, 15f, rose)
                shine(49f, 15f, amber, 9f)
            }
            BoosterIcon.ORB_GUARD -> {
                facet(polygon(11f, 15f, 32f, 8f, 53f, 15f, 52f, 36f, 46f, 46f, 32f, 57f, 18f, 46f, 12f, 36f), blue, 40f)
                medallion(32f, 30f, 11f, aqua)
                line(24f, 39f, 40f, 22f, silver, 4f)
            }
        }
    }

    private fun polygon(vararg xy: Float) = Path().apply {
        moveTo(xy[0], xy[1])
        for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1])
        close()
    }

    private fun facet(path: Path, color: TileColor, height: Float) = with(scope) {
        val m = palette.tileStyle(color)
        val bounds = path.getBounds()
        val depth = if (palette.isRetro) 3f else if (palette.isLowPoly) 4f else 3.8f
        translate(1f, depth) {
            drawPath(path, faded(ink), style = border)
            drawPath(path, faded(m.side))
        }
        when {
            palette.isRetro || palette.isLowPoly || palette.isHighContrast -> drawPath(path, faded(m.top))
            else -> drawPath(path, Brush.linearGradient(
                listOf(faded(m.rim), faded(m.top), faded(m.side)),
                Offset(bounds.left, bounds.top), Offset(bounds.right, bounds.top + height.coerceAtLeast(1f))
            ))
        }
        drawPath(path, faded(ink), style = border)
        if (!palette.isHighContrast && !palette.isCartoon) {
            drawPath(path, faded(m.rim.copy(alpha = if (palette.isRetro) .63f else .53f)), style = Stroke(1.05f))
        }
    }

    private fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Color, width: Float) = with(scope) {
        drawLine(faded(ink), Offset(x1, y1), Offset(x2, y2), width + 2.4f, cap)
        drawLine(faded(color), Offset(x1, y1), Offset(x2, y2), width, cap)
    }

    private fun block(x: Float, y: Float, n: Float, tint: TileColor) = with(scope) {
        val cut = if (palette.isLowPoly) n * .25f else if (palette.isRetro) 1f else 3f
        val face = if (palette.isCartoon || palette.isArcade16) {
            Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(
                androidx.compose.ui.geometry.Rect(x, y, x + n, y + n), CornerRadius(cut)
            )) }
        } else polygon(x, y + cut, x + cut, y, x + n, y, x + n, y + n - cut, x + n - cut, y + n, x, y + n)
        facet(face, tint, n)
        val m = palette.tileStyle(tint)
        drawLine(faded(m.rim), Offset(x + cut + 1, y + 3.3f), Offset(x + n - 3f, y + 3.3f), 1.65f, cap)
        if (palette.isLowPoly) drawPath(polygon(x + n, y + 1, x + n, y + n - cut, x + n - cut, y + n, x + 3, y + n), faded(m.side))
    }

    private fun arrow(x: Float, y: Float, endX: Float, endY: Float, tint: TileColor, width: Float) = with(scope) {
        val length = kotlin.math.hypot(endX - x, endY - y)
        val angle = kotlin.math.atan2(endY - y, endX - x) * 180f / kotlin.math.PI.toFloat()
        rotate(angle, Offset(x, y)) {
            val end = x + length
            val shoulder = end - minOf(length * .5f, width * .93f)
            val neck = width * .29f
            val head = width * .54f
            facet(polygon(x, y - neck, shoulder, y - neck, shoulder, y - head, end, y,
                shoulder, y + head, shoulder, y + neck, x, y + neck), tint, width)
            drawLine(faded(palette.tileStyle(tint).rim), Offset(x + 2.2f, y - neck * .42f),
                Offset(shoulder - 0.4f, y - neck * .42f), 1.5f, cap)
        }
    }

    private fun cycle(cx: Float, cy: Float, r: Float, tint: TileColor) = with(scope) {
        val topLeft = Offset(cx - r, cy - r)
        val size = Size(r * 2f, r * 2f)
        val m = palette.tileStyle(tint)
        if (angular) {
            line(cx - r, cy, cx - r, cy - r * .65f, m.top, 4f)
            line(cx - r, cy - r * .65f, cx + r * .64f, cy - r * .65f, m.top, 4f)
            line(cx + r, cy, cx + r, cy + r * .65f, m.top, 4f)
            line(cx + r, cy + r * .65f, cx - r * .64f, cy + r * .65f, m.top, 4f)
        } else {
            for (angle in listOf(12f, 192f)) {
                drawArc(faded(ink), angle, 133f, false, topLeft, size, style = Stroke(7f, cap = cap))
                drawArc(faded(m.top), angle, 133f, false, topLeft, size, style = Stroke(4.8f, cap = cap))
            }
        }
        facet(polygon(cx + r - 2f, cy - r - 1f, cx + r + 5f, cy - r * .35f, cx + r - 5f, cy - r * .28f), tint, 7f)
        facet(polygon(cx - r + 2f, cy + r + 1f, cx - r - 5f, cy + r * .35f, cx - r + 5f, cy + r * .28f), tint, 7f)
    }

    private fun advance(cx: Float, cy: Float, tint: TileColor) {
        arrow(cx - 8f, cy + 5f, cx + 11f, cy - 5f, tint, 10f)
        shine(cx + 4f, cy - 12f, silver, 5f)
    }

    private fun hammer(cx: Float, cy: Float, tint: TileColor) = with(scope) {
        rotate(35f, Offset(cx, cy)) {
            facet(polygon(cx - 4f, cy + 2f, cx + 4f, cy + 2f, cx + 3f, cy + 28f, cx - 3f, cy + 28f), orange, 24f)
            facet(polygon(cx - 16f, cy - 9f, cx - 12f, cy - 13f, cx + 14f, cy - 13f, cx + 17f, cy - 9f,
                cx + 17f, cy + 4f, cx + 13f, cy + 8f, cx - 16f, cy + 8f), tint, 21f)
            val m = palette.tileStyle(tint)
            drawLine(faded(m.rim), Offset(cx - 9f, cy - 9f), Offset(cx + 10f, cy - 9f), 2.3f, cap)
            drawPath(polygon(cx + 11f, cy - 10f, cx + 16f, cy - 8f, cx + 16f, cy + 4f, cx + 11f, cy + 6f), faded(m.side))
        }
    }

    private fun stack(cx: Float, cy: Float, r: Float, tint: TileColor) = with(scope) {
        val m = palette.tileStyle(tint)
        fun hex(y: Float) = polygon(cx - r, y, cx - r * .55f, y - r * .6f, cx + r * .55f, y - r * .6f,
            cx + r, y, cx + r * .55f, y + r * .6f, cx - r * .55f, y + r * .6f)
        for (row in 2 downTo 0) facet(hex(cy + row * r * .27f), tint, r * 1.2f)
        drawLine(faded(m.rim), Offset(cx - r * .46f, cy - r * .38f), Offset(cx + r * .42f, cy - r * .38f), 2f, cap)
    }

    private fun medallion(cx: Float, cy: Float, r: Float, tint: TileColor) = with(scope) {
        val face = if (angular) polygon(cx - r, cy - r * .4f, cx - r * .42f, cy - r, cx + r * .42f, cy - r,
            cx + r, cy - r * .4f, cx + r, cy + r * .4f, cx + r * .42f, cy + r, cx - r * .42f, cy + r, cx - r, cy + r * .4f)
        else Path().apply { addOval(androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r)) }
        facet(face, tint, r * 2f)
        val gleam = Offset(cx - r * .32f, cy - r * .34f)
        val light = faded(palette.tileStyle(tint).rim)
        if (angular) drawRect(light, gleam, Size(r * .36f, r * .24f))
        else drawOval(light, gleam - Offset(r * .25f, r * .13f), Size(r * .55f, r * .30f))
    }

    private fun jewel(cx: Float, cy: Float, r: Float, tint: TileColor) = with(scope) {
        val m = palette.tileStyle(tint)
        facet(polygon(cx, cy - r, cx + r, cy - r * .27f, cx + r * .72f, cy + r * .43f, cx, cy + r,
            cx - r * .72f, cy + r * .43f, cx - r, cy - r * .27f), tint, r * 2f)
        drawPath(polygon(cx, cy - r * .86f, cx - r * .75f, cy - r * .25f, cx, cy + r * .12f), faded(m.rim))
        drawPath(polygon(cx, cy + r * .12f, cx + r * .85f, cy - r * .24f, cx, cy + r * .87f), faded(m.side))
    }

    private fun flask(cx: Float, cy: Float, tint: TileColor, filled: Boolean = true, scale: Float = 1f) = with(scope) {
        scale(scale, scale, Offset(cx, cy)) {
            val frame = polygon(cx - 8f, cy - 20f, cx + 8f, cy - 20f, cx + 8f, cy - 5f,
                cx + 13f, cy + 5f, cx + 13f, cy + 15f, cx + 8f, cy + 21f, cx - 8f, cy + 21f,
                cx - 13f, cy + 15f, cx - 13f, cy + 5f, cx - 8f, cy - 5f)
            facet(frame, if (filled) tint else blue, 42f)
            val m = palette.tileStyle(tint)
            if (filled) {
                drawPath(polygon(cx - 11f, cy + 8f, cx - 4f, cy + 4f, cx + 5f, cy + 8f, cx + 11f, cy + 5f,
                    cx + 11f, cy + 14f, cx + 7f, cy + 17f, cx - 7f, cy + 17f, cx - 11f, cy + 14f), faded(m.side))
                drawCircle(faded(m.rim), 2f, Offset(cx + 5f, cy + 12f))
            } else {
                drawPath(polygon(cx - 5f, cy - 16f, cx + 5f, cy - 16f, cx + 5f, cy - 3f,
                    cx + 10f, cy + 7f, cx + 10f, cy + 14f, cx + 6f, cy + 17f, cx - 6f, cy + 17f,
                    cx - 10f, cy + 14f, cx - 10f, cy + 7f, cx - 5f, cy - 3f), faded(palette.recessedFill))
            }
            line(cx - 9f, cy - 19f, cx + 9f, cy - 19f, silver, 3.2f)
            drawLine(faded(silver.copy(alpha = .87f)), Offset(cx - 6f, cy + 3f), Offset(cx - 8f, cy + 12f), 2f, cap)
        }
    }

    private fun droplet(cx: Float, cy: Float, r: Float, tint: TileColor) {
        facet(polygon(cx, cy - r, cx + r * .7f, cy + r * .15f, cx + r * .52f, cy + r * .63f,
            cx, cy + r, cx - r * .52f, cy + r * .63f, cx - r * .7f, cy + r * .15f), tint, r * 2f)
    }

    private fun bomb(cx: Float, cy: Float, r: Float, tint: TileColor) {
        medallion(cx, cy, r, tint)
        block(cx + r * .24f, cy - r * .99f, r * .55f, orange)
        line(cx + r * .64f, cy - r, cx + r * .8f, cy - r * 1.23f, silver, 2.8f)
    }

    private fun crack(vararg xy: Float) = with(scope) {
        val path = Path().apply {
            moveTo(xy[0], xy[1])
            for (i in 2 until xy.size step 2) lineTo(xy[i], xy[i + 1])
        }
        drawPath(path, faded(ink), style = Stroke(4f, join = StrokeJoin.Round))
        drawPath(path, faded(silver), style = Stroke(1.8f, join = StrokeJoin.Round))
    }

    private fun shine(cx: Float, cy: Float, tint: TileColor, r: Float) = shine(cx, cy, palette.tileStyle(tint).rim, r)

    private fun shine(cx: Float, cy: Float, color: Color, r: Float) = with(scope) {
        val arm = if (palette.isRetro) r * .35f else r * .23f
        val star = polygon(cx, cy - r, cx + arm, cy - arm, cx + r, cy, cx + arm, cy + arm,
            cx, cy + r, cx - arm, cy + arm, cx - r, cy, cx - arm, cy - arm)
        drawPath(star, faded(ink), style = Stroke(2f, join = StrokeJoin.Round))
        drawPath(star, faded(color))
    }
}

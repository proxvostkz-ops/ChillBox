package com.chill.box.city

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.chill.box.core.*
import kotlin.math.*

internal enum class TownTool(val ru: String, val en: String, val hintRu: String, val hintEn: String) {
    HALL("Ратуша", "Hall", "Ратуша", "City Hall"),
    STATS("Данные", "Stats", "Показатели города", "City statistics"),
    LAND("Земля", "Land", "Расширить город", "Expand city"),
    CENTER("Обзор", "View", "Вернуть камеру в центр", "Recenter camera"),
    VISIT("В гости", "Visit", "В гости и поделиться городом", "Visit and share")
}

internal fun townTools(editable: Boolean, canExpand: Boolean) = TownTool.entries.filter {
    when (it) {
        TownTool.LAND -> editable && canExpand
        TownTool.VISIT -> editable
        else -> true
    }
}

// Balance rows while keeping buttons in reading order.
internal fun townDockRows(count: Int, width: Int, gap: Int, minimum: Int): List<Int> {
    val fit = ((width + gap) / (minimum + gap).coerceAtLeast(1)).coerceIn(1, count)
    val rows = (count + fit - 1) / fit
    return List(rows) { count / rows + if (it < count % rows) 1 else 0 }
}

@Composable
internal fun TownActionBar(editable: Boolean, canExpand: Boolean, busy: Boolean,
                           short: Boolean, onTool: (TownTool) -> Unit) {
    val p = LocalAppPalette.current
    val density = LocalDensity.current
    val tools = remember(editable, canExpand) { townTools(editable, canExpand) }
    val labels = tools.map { tr(it.ru, it.en) }
    val measure = rememberTextMeasurer(cacheSize = 20)
    val base = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp, textAlign = TextAlign.Center)
    val shape = p.shape(19.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().background(p.recessedFill, shape)
        .border(p.frameBorderDp(1.dp), p.border, shape).padding(5.dp)) {
        val available = maxWidth
        val w = constraints.maxWidth
        val gap = if (maxWidth < 345.dp) 3.dp else 5.dp
        val spacing = with(density) { gap.roundToPx() }
        val pad = with(density) { 9.dp.roundToPx() }
        val hit = with(density) { 48.dp.roundToPx() }
        val layout = remember(labels, w, base, density, measure, spacing) {
            val options = (13 downTo 10).map { n ->
                val style = base.copy(fontSize = n.sp, lineHeight = (n + 3).sp)
                val longest = labels.maxOf { measure.measure(it, style, softWrap = false).size.width }
                val rows = townDockRows(labels.size, w, spacing, maxOf(hit, longest + pad))
                style to rows
            }
            options.minBy { it.second.size }
        }
        val (style, rows) = layout
        val iconSize = when {
            short -> 26.dp
            rows.size > 1 -> 29.dp
            maxWidth >= 440.dp -> 40.dp
            else -> 34.dp
        }
        val horizontal = short && maxWidth / rows.first() >= 120.dp * density.fontScale.coerceAtLeast(1f)
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            var start = 0
            for (count in rows) {
                val first = start
                val rowWidth = (available + gap) / rows.first() * count - gap
                Row(Modifier.width(rowWidth).align(Alignment.CenterHorizontally).height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (i in first until first + count) {
                        val tool = tools[i]
                        val main = tool == TownTool.HALL
                        val hint = tr(tool.hintRu, tool.hintEn)
                        val ink = if (main) p.townAccentInk() else p.textPrimary
                        Volumetric3DSurface(
                            modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp)
                                .semantics { role = Role.Button; contentDescription = hint },
                            faceTop = if (!main) p.surfaceTop else if (p.isHighContrast) p.accentSage
                                else brightenForCap(p.accentSage, .16f),
                            faceBottom = if (main) p.accentSage else p.surface,
                            lipColor = if (main) p.accentSageLip else p.surfaceLip,
                            borderColor = if (main) p.accentSageLip else p.border,
                            cornerDp = 14.dp, depthDp = 4.dp, isAccentFace = main,
                            enabled = !busy || tool == TownTool.CENTER,
                            contentPadding = PaddingValues(horizontal = 3.dp, vertical = if (short) 2.dp else 5.dp),
                            onClick = { onTool(tool) }
                        ) {
                            @Composable fun caption() {
                                Text(labels[i], Modifier.clearAndSetSemantics {}, style = style, color = ink)
                            }
                            if (horizontal) Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                TownToolArt(tool, iconSize, p)
                                caption()
                            } else Column(horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                TownToolArt(tool, iconSize, p)
                                caption()
                            }
                        }
                    }
                }
                start += count
            }
        }
    }
}

// Paths are cached per size and palette. Pixel themes use stair-stepped contours.
private data class TownFacet(val path: Path, val fill: Color, val outline: Boolean)

@Composable
private fun TownToolArt(tool: TownTool, side: Dp, p: AppPalette) {
    Spacer(Modifier.size(side).drawWithCache {
        val pieces = mutableListOf<TownFacet>()
        val ink = if (p.isHighContrast) Color.Black else lerp(p.comicInk, Color.Black, .52f)
        val blue = p.tileStyle(TileColor.POWDER_BLUE)
        val mint = p.tileStyle(TileColor.CLAY)
        val gold = p.tileStyle(TileColor.BUTTER)
        val grass = p.tileStyle(TileColor.SAGE)
        val coral = p.tileStyle(TileColor.DUSTY_ROSE)
        val lilac = p.tileStyle(TileColor.LAVENDER)
        val ivory = lerp(gold.rim, Color.White, .76f)
        val pixel = if (p.isRetro) 2f else 1f
        fun face(tint: Color, vararg xy: Int, edge: Boolean = false) {
            val path = Path()
            var x = xy[0].toFloat()
            var y = xy[1].toFloat()
            path.moveTo(x, y)
            for (i in 2..xy.size step 2) {
                val u = xy[i % xy.size].toFloat()
                val v = xy[(i + 1) % xy.size].toFloat()
                if (p.isPixelFamily && x != u && y != v) {
                    val steps = ceil(minOf(abs(u-x), abs(v-y))/pixel).toInt()
                    for (j in 1..steps) {
                        val xx = x + (u-x)*j/steps
                        path.lineTo(xx, y+(v-y)*(j-1)/steps)
                        path.lineTo(xx, y+(v-y)*j/steps)
                    }
                } else path.lineTo(u, v)
                x = u
                y = v
            }
            path.close()
            pieces.add(TownFacet(path, tint, edge))
        }
        fun box(c: Color, x: Int, y: Int, w: Int, h: Int, edge: Boolean = false) =
            face(c, x,y, x+w,y, x+w,y+h, x,y+h, edge = edge)
        fun gem(x: Int, y: Int, r: Int, m: TileVisualStyle) {
            face(m.top, x,y-r, x+r,y, x,y+r, x-r,y, edge = true)
            face(m.side, x-r+1,y, x+r-1,y, x,y+r-1)
            if (!p.isRetro) face(m.rim, x,y-r+1, x,y, x-r+1,y)
        }
        fun house(x: Int, y: Int, roof: TileVisualStyle) {
            box(ivory,x+2,y+7,12,11,true)
            box(gold.side,x+10,y+8,3,9)
            box(ink,x+5,y+12,4,6)
            face(roof.top,x,y+9,x+8,y,x+16,y+9,edge=true)
            face(roof.side,x+8,y+2,x+14,y+8,x+8,y+8)
            if (!p.isRetro) box(roof.rim,x+6,y+6,3,2)
        }
        when (tool) {
            TownTool.HALL -> {
                box(ink,15,2,2,9)
                face(coral.top,17,2,25,3,22,5,25,7,17,7,edge=true)
                box(blue.side,5,15,22,12,true)
                for (x in listOf(6,13,21)) {
                    box(ivory,x,16,4,10)
                    box(gold.side,x+3,16,1,10)
                }
                face(blue.top,2,15,16,7,30,15,30,17,2,17,edge=true)
                face(blue.side,16,8,28,15,16,15)
                gem(16,13,3,gold)
                box(ivory,4,25,24,3,true)
                box(gold.top,2,28,28,2,true)
            }
            TownTool.STATS -> {
                for ((i,m) in listOf(blue,mint,gold).withIndex()) {
                    val x=3+9*i
                    val y=19-5*i
                    face(m.top,x,y,x+4,y-2,x+7,y,x+7,28,x,28,edge=true)
                    box(m.side,x+5,y+1,2,26-y)
                    face(m.rim,x,y,x+4,y-2,x+7,y,x+4,y+2)
                    if (!p.isRetro) box(m.rim,x+1,y+3,1,24-y)
                }
                box(ivory,2,27,28,3,true)
                face(coral.top,2,12,10,5,14,7,20,3,18,10,15,9,10,12,8,10,4,15,edge=true)
            }
            TownTool.LAND -> {
                face(gold.side,2,15,16,8,30,15,30,21,16,29,2,21,edge=true)
                face(gold.top,3,17,16,23,16,28,3,20)
                face(grass.top,2,15,16,7,30,15,16,23,edge=true)
                face(grass.side,16,9,28,15,16,22)
                face(grass.rim,4,15,16,8,16,15)
                face(ivory,19,2,30,2,30,13,26,9,19,16,16,13,23,6,edge=true)
            }
            TownTool.CENTER -> {
                for (i in 0..3) {
                    fun corner(x: Int,y: Int): IntArray = when(i) {
                        0 -> intArrayOf(x,y)
                        1 -> intArrayOf(32-x,y)
                        2 -> intArrayOf(32-x,32-y)
                        else -> intArrayOf(x,32-y)
                    }
                    face(mint.top,*corner(2,2),*corner(12,2),*corner(12,6),
                        *corner(6,6),*corner(6,12),*corner(2,12),edge=true)
                }
                gem(16,16,10,blue)
                gem(16,16,5,gold)
            }
            TownTool.VISIT -> {
                house(15,5,lilac)
                house(1,11,coral)
                face(mint.top,4,9,5,4,13,4,13,1,19,6,13,11,13,8,8,8,edge=true)
                box(grass.side,18,27,12,3,true)
                gem(24,23,5,grass)
            }
        }
        if (p.isLowPoly) {
            val glint = Color.White.copy(alpha = .36f)
            when (tool) {
                TownTool.HALL -> face(glint,5,14,15,9,12,14)
                TownTool.STATS -> face(glint,22,11,25,10,22,24)
                TownTool.LAND -> face(glint,4,15,13,10,10,16)
                TownTool.CENTER -> face(glint,9,16,15,9,12,16)
                TownTool.VISIT -> face(glint,4,19,9,13,8,19)
            }
        }
        val stroke = Stroke(width = when {
            p.isHighContrast -> 2f
            p.isRetro -> 1.8f
            p.isCartoon -> 1.65f
            else -> 1.15f
        }, join = if (p.isCartoon) StrokeJoin.Round else StrokeJoin.Bevel)
        val shine = when(tool) {
            TownTool.HALL -> Offset(10f, 13f)
            TownTool.STATS -> Offset(23f, 13f)
            TownTool.LAND -> Offset(10f, 14f)
            TownTool.CENTER -> Offset(5f, 5f)
            TownTool.VISIT -> Offset(7f, 18f)
        }
        val factor = size.minDimension / 32f
        onDrawBehind {
            scale(factor, factor, Offset.Zero) {
                for (piece in pieces) {
                    drawPath(piece.path, piece.fill)
                    if (piece.outline) drawPath(piece.path, ink, style = stroke)
                }
                if (p.isCartoon && !p.isHighContrast) drawCircle(Color.White.copy(alpha=.86f),1.15f,shine)
            }
        }
    })
}

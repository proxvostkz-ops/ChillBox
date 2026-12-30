package com.chill.box.core

import android.graphics.Paint
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.activity.compose.BackHandler
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.chill.box.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val DEADLOCK_TITLE: String get() = deadlockTitle()
val DEADLOCK_MESSAGE: String get() = deadlockMessage()

// =========================================================================
// DUAL-STYLE BACKGROUND (8-BIT RETRO & MODERN CARTOON) + CUTE AMBIENT FX
// =========================================================================

@Composable
fun TactileBackground(
    modifier: Modifier = Modifier,
    winterSplash: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalAppPalette.current
    val holiday = SeasonalCalendar.activeHoliday()
    Box(
        modifier = modifier
            .fillMaxSize()
            .studioRetroCrtShader(enabled = palette.isRetro && palette.useShaders)
            .drawBehind {
                drawBakedWallpaper(palette)
            }
    ) {
        if (holiday == HolidayTheme.NEW_YEAR) WinterDecoration(palette, winterSplash)
        content()
        SeasonalOverlayLayer(holiday, palette)
    }
}

@Composable
fun TactilePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    useRoseAccent: Boolean = false
) {
    val palette = LocalAppPalette.current
    val fill = if (useRoseAccent) palette.accentRose else palette.accentSage
    val lip = if (useRoseAccent) palette.accentRoseLip else palette.accentSageLip
    val fg = if (useRoseAccent) palette.onRose else palette.onAccent
    val borderCol = if (palette.isHighContrast || palette.isRetro) palette.border else palette.comicInk

    val (iconType, cleanLabel) = remember(text) { splitIconAndLabel(text) }
    Volumetric3DSurface(
        modifier = modifier,
        faceTop = if (palette.isHighContrast) fill else brightenForCap(fill, 0.16f),
        faceBottom = if (palette.isHighContrast) fill else darkenForLip(fill, 0.08f),
        lipColor = lip,
        borderColor = borderCol,
        cornerDp = 18.dp,
        depthDp = 6.dp,
        isAccentFace = true,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        onClick = onClick
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (iconType != null) {
                ChillVectorIcon(
                    type = iconType,
                    size = 17.dp,
                    tint = fg,
                    accent = fg
                )
                if (cleanLabel.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                }
            }
            Text(
                text = if (iconType != null) cleanLabel else text,
                color = fg,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TactileSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    fillWidth: Boolean = false,
    compact: Boolean = false
) {
    val palette = LocalAppPalette.current
    val alpha = if (enabled) 1f else 0.50f

    val (iconType, cleanLabel) = remember(text) { splitIconAndLabel(text) }
    Volumetric3DSurface(
        modifier = modifier.let { if (fillWidth) it.fillMaxWidth() else it },
        faceTop = palette.surfaceTop,
        faceBottom = palette.surface,
        lipColor = palette.surfaceLip,
        borderColor = palette.border,
        cornerDp = if (compact) 14.dp else 18.dp,
        depthDp = if (compact) 4.5.dp else 5.5.dp,
        enabled = enabled,
        contentPadding = PaddingValues(
            horizontal = if (compact) 11.dp else 15.dp,
            vertical = if (compact) 8.dp else 10.dp
        ),
        onClick = onClick
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (iconType != null) {
                ChillVectorIcon(
                    type = iconType,
                    size = if (compact) 15.dp else 17.dp,
                    tint = palette.textPrimary.copy(alpha = alpha)
                )
                if (cleanLabel.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                }
            }
            if (cleanLabel.isNotEmpty() || iconType == null) {
                Text(
                    text = if (iconType != null) cleanLabel else text,
                    color = palette.textPrimary.copy(alpha = alpha),
                    fontSize = if (compact) 13.sp else 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// =========================================================================
// DUAL-STYLE CHILLBOX LOGO (8-BIT PIXEL CHEST vs MODERN CARTOON 2D BOX)
// =========================================================================

@Composable
fun ChillBoxLogo(size: Dp, modifier: Modifier = Modifier) {
    val palette = LocalAppPalette.current
    val logo = if (palette.isCartoon && !palette.isHighContrast) {
        ImageBitmap.imageResource(R.drawable.toy_logo)
    } else null
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = minOf(w, h)
        val cx = w / 2f
        val cy = h * 0.56f

        if (logo != null) {
            val width = (s * .94f).toInt()
            val height = width * logo.height / logo.width
            if (width > 0 && height > 0) {
                drawOval(palette.shadowColor.copy(alpha = .22f), Offset(.28f * w, .84f * h), Size(.46f * w, .095f * h))
                drawImage(logo, dstOffset = IntOffset(((w - width) / 2).toInt(), ((h - height) / 2).toInt()),
                    dstSize = IntSize(width, height), filterQuality = FilterQuality.Medium)
            }
            return@Canvas
        }

        val blue = palette.tileStyle(TileColor.POWDER_BLUE)
        val rose = palette.tileStyle(TileColor.DUSTY_ROSE)
        val sage = palette.tileStyle(TileColor.SAGE)
        val butter = palette.tileStyle(TileColor.BUTTER)
        val apricot = palette.tileStyle(TileColor.APRICOT)

        if (palette.isRetro) {
            // Crisp 8-Bit Pixel Art Arcade Box + Floating Pixel Gem & Star!
            val p = (s / 14f).coerceAtLeast(2f)
            val left = cx - p * 5f
            val top = cy - p * 1.6f
            val boxW = p * 10f
            val boxH = p * 6.2f

            // Pixel drop shadow
            drawRect(palette.comicInk.copy(alpha = 0.65f), Offset(left + p * 0.7f, top + p * 0.7f), Size(boxW, boxH))
            // Two-tone pixel walls
            drawRect(blue.top, Offset(left, top), Size(boxW * 0.5f, boxH))
            drawRect(blue.side, Offset(left, top + boxH - p), Size(boxW * 0.5f, p))
            drawRect(rose.top, Offset(left + boxW * 0.5f, top), Size(boxW * 0.5f, boxH))
            drawRect(rose.side, Offset(left + boxW * 0.5f, top + boxH - p), Size(boxW * 0.5f, p))
            // Open pixel flaps
            drawRect(butter.top, Offset(left - p, top - p), Size(p * 5f, p * 1.4f))
            drawRect(apricot.top, Offset(cx + p, top - p), Size(p * 5f, p * 1.4f))
            // Dark pixel outline
            drawRect(palette.comicInk, Offset(left, top), Size(boxW, boxH), style = Stroke(width = p * 0.55f))
            // Center pixel clasp
            drawRect(butter.top, Offset(cx - p * 0.8f, top + p * 1.4f), Size(p * 1.6f, p * 1.6f))
            drawRect(palette.comicInk, Offset(cx - p * 0.8f, top + p * 1.4f), Size(p * 1.6f, p * 1.6f), style = Stroke(width = p * 0.35f))

            // Floating pixel diamond gem above box
            val gy = top - p * 3.1f
            drawRect(sage.side, Offset(cx - p * 1.6f, gy + p * 0.4f), Size(p * 3.2f, p * 2.4f))
            drawRect(sage.top, Offset(cx - p * 1.6f, gy), Size(p * 3.2f, p * 2.2f))
            drawRect(Color.White.copy(alpha = 0.75f), Offset(cx - p * 1.1f, gy + p * 0.3f), Size(p * 0.9f, p * 0.9f))
            drawRect(palette.comicInk, Offset(cx - p * 1.6f, gy), Size(p * 3.2f, p * 2.6f), style = Stroke(width = p * 0.4f))

            // Pixel plus-star above gem
            drawCuteSparkle(
                center = Offset(cx, gy - p * 1.6f),
                radius = p * 1.05f,
                color = Color(0xFFFFEA00),
                isRetro = true
            )
            return@Canvas
        }

        if (palette.isArcade16) {
            // 16-Bit SNES Golden-Trimmed Temple Treasure Chest with Emerald Gem & Rivets!
            val p = (s / 16f).coerceAtLeast(2f)
            val left = cx - p * 5.6f
            val top = cy - p * 1.4f
            val boxW = p * 11.2f
            val boxH = p * 6.8f
            val gold = Color(0xFFFFC933)
            val goldDark = Color(0xFFAB740E)
            val wood = Color(0xFF8C5328)
            val woodDark = Color(0xFF573014)

            drawRoundRect(palette.comicInk.copy(alpha = 0.55f), Offset(left + p * 0.6f, top + p * 0.7f), Size(boxW, boxH), CornerRadius(p, p))
            // Carved wooden chest body + horizontal planks
            drawRoundRect(wood, Offset(left, top), Size(boxW, boxH), CornerRadius(p * 0.8f, p * 0.8f))
            drawRect(woodDark, Offset(left, top + boxH * 0.52f), Size(boxW, boxH * 0.48f))
            // Metallic gold straps & central lock plate
            drawRect(gold, Offset(left + p * 1.2f, top), Size(p * 1.4f, boxH))
            drawRect(gold, Offset(left + boxW - p * 2.6f, top), Size(p * 1.4f, boxH))
            drawRect(goldDark, Offset(left, top + boxH * 0.44f), Size(boxW, p * 1.1f))
            drawRect(gold, Offset(cx - p * 1.3f, top + p * 1.4f), Size(p * 2.6f, p * 2.6f))
            drawRect(palette.comicInk, Offset(cx - p * 0.45f, top + p * 2.2f), Size(p * 0.9f, p * 1.2f))
            drawRoundRect(palette.comicInk, Offset(left, top), Size(boxW, boxH), CornerRadius(p * 0.8f, p * 0.8f), style = Stroke(p * 0.48f))
            // Floating 16-bit faceted emerald crystal above chest
            val gcy = top - p * 2.8f
            val gr = p * 2.3f
            val gp = Path().apply {
                moveTo(cx, gcy - gr); lineTo(cx + gr * 0.9f, gcy); lineTo(cx, gcy + gr); lineTo(cx - gr * 0.9f, gcy); close()
            }
            drawPath(gp, sage.top)
            drawPath(gp, palette.comicInk, style = Stroke(p * 0.42f))
            drawRect(Color.White.copy(alpha = 0.82f), Offset(cx - p * 0.6f, gcy - p * 1.1f), Size(p * 0.8f, p * 0.8f))
            drawCuteSparkle(Offset(cx, gcy - gr - p * 1.1f), p * 1.1f, gold, isRetro = true)
            return@Canvas
        }

        if (palette.isLowPoly) {
            // Faceted Low-Poly 3D Isometric Crystal Box with Crisp Flat-Shaded Triangular Faces!
            val rx = s * 0.30f
            val ry = s * 0.155f
            val wallH = s * 0.27f
            val ink = palette.comicInk
            val inkW = (s * 0.024f).coerceIn(1.5f, 3.2f)

            val topC = Offset(cx, cy - ry)
            val midC = Offset(cx, cy + ry)
            val lC = Offset(cx - rx, cy)
            val rC = Offset(cx + rx, cy)
            val bC = Offset(cx, cy + ry + wallH)
            val bL = Offset(cx - rx, cy + wallH)
            val bR = Offset(cx + rx, cy + wallH)

            // Split left wall into 2 flat-shaded triangles
            drawPath(Path().apply { moveTo(lC.x, lC.y); lineTo(midC.x, midC.y); lineTo(bL.x, bL.y); close() }, blue.top)
            drawPath(Path().apply { moveTo(midC.x, midC.y); lineTo(bC.x, bC.y); lineTo(bL.x, bL.y); close() }, blue.side)
            // Split right wall into 2 flat-shaded triangles
            drawPath(Path().apply { moveTo(midC.x, midC.y); lineTo(rC.x, rC.y); lineTo(bC.x, bC.y); close() }, rose.top)
            drawPath(Path().apply { moveTo(rC.x, rC.y); lineTo(bR.x, bR.y); lineTo(bC.x, bC.y); close() }, rose.side)
            // Split top lid into 2 sunlit triangles
            drawPath(Path().apply { moveTo(topC.x, topC.y); lineTo(rC.x, rC.y); lineTo(lC.x, lC.y); close() }, butter.rim)
            drawPath(Path().apply { moveTo(lC.x, lC.y); lineTo(rC.x, rC.y); lineTo(midC.x, midC.y); close() }, butter.top)

            // Outer polygonal wire outline
            val boxOutline = Path().apply {
                moveTo(topC.x, topC.y); lineTo(rC.x, rC.y); lineTo(bR.x, bR.y); lineTo(bC.x, bC.y); lineTo(bL.x, bL.y); lineTo(lC.x, lC.y); close()
            }
            drawPath(boxOutline, ink, style = Stroke(inkW, join = StrokeJoin.Miter))
            // Floating faceted low-poly octahedral gem above
            val gy = cy - ry * 1.95f
            val gr = rx * 0.56f
            drawPath(Path().apply { moveTo(cx, gy - gr); lineTo(cx + gr * 0.85f, gy); lineTo(cx, gy + gr * 0.35f); close() }, sage.top)
            drawPath(Path().apply { moveTo(cx, gy - gr); lineTo(cx - gr * 0.85f, gy); lineTo(cx, gy + gr * 0.35f); close() }, sage.rim)
            drawPath(Path().apply { moveTo(cx - gr * 0.85f, gy); lineTo(cx, gy + gr * 0.35f); lineTo(cx, gy + gr); close() }, sage.top)
            drawPath(Path().apply { moveTo(cx + gr * 0.85f, gy); lineTo(cx, gy + gr * 0.35f); lineTo(cx, gy + gr); close() }, sage.side)
            return@Canvas
        }

        // MODERN CARTOON 2D Isometric ChillBox with bold comic ink outline & sparkles!
        val rx = s * 0.28f
        val ry = s * 0.145f
        val wallH = s * 0.25f
        val ink = palette.comicInk
        val inkW = (s * 0.028f).coerceIn(1.6f, 3.8f)

        if (!palette.isHighContrast) {
            drawOval(
                color = palette.shadowColor.copy(alpha = if (palette.isDarkSurface) 0.42f else 0.18f),
                topLeft = Offset(cx - rx * 1.15f, cy + wallH - ry * 0.35f),
                size = Size(rx * 2.30f, ry * 1.35f)
            )
        }

        val topCenter = Offset(cx, cy - ry)
        val midCenter = Offset(cx, cy + ry)
        val leftCorner = Offset(cx - rx, cy)
        val rightCorner = Offset(cx + rx, cy)
        val botCenter = Offset(cx, cy + ry + wallH)
        val botLeft = Offset(cx - rx, cy + wallH)
        val botRight = Offset(cx + rx, cy + wallH)

        val cavityPath = Path().apply {
            moveTo(topCenter.x, topCenter.y)
            lineTo(rightCorner.x, rightCorner.y)
            lineTo(midCenter.x, midCenter.y)
            lineTo(leftCorner.x, leftCorner.y)
            close()
        }
        drawPath(cavityPath, color = if (palette.isDarkSurface) Color(0xFF0E131D) else Color(0xFF333D4D))

        val flapOutX = rx * 0.42f
        val flapUpY = ry * 0.56f
        val leftFlap = Path().apply {
            moveTo(leftCorner.x, leftCorner.y)
            lineTo(topCenter.x, topCenter.y)
            lineTo(topCenter.x - flapOutX, topCenter.y - flapUpY)
            lineTo(leftCorner.x - flapOutX, leftCorner.y - flapUpY)
            close()
        }
        drawPath(leftFlap, color = butter.top)
        drawPath(leftFlap, color = ink, style = Stroke(width = inkW * 0.85f, join = StrokeJoin.Round))

        val rightFlap = Path().apply {
            moveTo(topCenter.x, topCenter.y)
            lineTo(rightCorner.x, rightCorner.y)
            lineTo(rightCorner.x + flapOutX, rightCorner.y - flapUpY)
            lineTo(topCenter.x + flapOutX, topCenter.y - flapUpY)
            close()
        }
        drawPath(rightFlap, color = apricot.top)
        drawPath(rightFlap, color = ink, style = Stroke(width = inkW * 0.85f, join = StrokeJoin.Round))

        val leftWall = Path().apply {
            moveTo(leftCorner.x, leftCorner.y)
            lineTo(midCenter.x, midCenter.y)
            lineTo(botCenter.x, botCenter.y)
            lineTo(botLeft.x, botLeft.y)
            close()
        }
        drawPath(
            leftWall,
            brush = Brush.verticalGradient(listOf(blue.top, blue.side), startY = leftCorner.y, endY = botCenter.y)
        )
        drawPath(leftWall, color = ink, style = Stroke(width = inkW, join = StrokeJoin.Round))

        val rightWall = Path().apply {
            moveTo(midCenter.x, midCenter.y)
            lineTo(rightCorner.x, rightCorner.y)
            lineTo(botRight.x, botRight.y)
            lineTo(botCenter.x, botCenter.y)
            close()
        }
        drawPath(
            rightWall,
            brush = Brush.verticalGradient(listOf(rose.top, rose.side), startY = rightCorner.y, endY = botCenter.y)
        )
        drawPath(rightWall, color = ink, style = Stroke(width = inkW, join = StrokeJoin.Round))

        // Floating 3D Cartoon Sage Gem
        val gemCy = cy - ry * 1.18f
        val gemRx = rx * 0.68f
        val gemRy = ry * 0.68f
        val gemDepth = s * 0.085f

        val gemSide = Path().apply {
            moveTo(cx - gemRx, gemCy)
            lineTo(cx, gemCy + gemRy)
            lineTo(cx + gemRx, gemCy)
            lineTo(cx + gemRx, gemCy + gemDepth)
            lineTo(cx, gemCy + gemRy + gemDepth)
            lineTo(cx - gemRx, gemCy + gemDepth)
            close()
        }
        drawPath(gemSide, color = sage.side)
        drawPath(gemSide, color = ink, style = Stroke(width = inkW * 0.85f, join = StrokeJoin.Round))

        val gemTop = Path().apply {
            moveTo(cx, gemCy - gemRy)
            lineTo(cx + gemRx, gemCy)
            lineTo(cx, gemCy + gemRy)
            lineTo(cx - gemRx, gemCy)
            close()
        }
        drawPath(gemTop, color = sage.top)
        drawPath(gemTop, color = ink, style = Stroke(width = inkW * 0.85f, join = StrokeJoin.Round))

        // Cute golden cartoon sparkle above the gem
        drawCuteSparkle(
            center = Offset(cx, gemCy - gemRy - s * 0.085f),
            radius = s * 0.068f,
            color = if (palette.isHighContrast) Color(0xFFFFEA00) else Color(0xFFFFD54F),
            isRetro = false
        )
    }
}

// =========================================================================
// DUAL-STYLE MINI-ARTWORK FOR ALL 8 GAMES (HUB TILES & TUTORIALS)
// =========================================================================

@Composable
fun GamePreviewArtwork(
    game: HubGame,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    if (palette.isCartoon && !palette.isHighContrast) {
        ToyPreview(game, palette, modifier)
        return
    }
    val studioTypeface = rememberStudioTypeface(palette.isRetro)
    val textPaint = remember(studioTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = studioTypeface
        }
    }
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val s = minOf(w, h)
        val cx = w / 2f
        val cy = h / 2f
        val gentleWave = 0f

        when (game) {
            HubGame.HEXA_SORT -> {
                val r = s * 0.25f
                val isoY = 0.78f
                val step = r * 0.28f

                fun drawMiniHex(center: Offset, col: TileColor, layers: Int) {
                    val st = palette.tileStyle(col)
                    for (k in 0 until layers) {
                        val c = Offset(center.x, center.y - k * step)
                        val sideP = buildMiniHexPath(Offset(c.x, c.y + step * 1.1f), r, isoY)
                        val topP = buildMiniHexPath(c, r, isoY)
                        drawPath(sideP, color = st.side)
                        drawPath(topP, color = st.top)
                        drawPath(
                            topP,
                            color = if (palette.isHighContrast) Color.White else palette.comicInk,
                            style = Stroke(width = if (palette.isRetro) 2.2f else 1.8f, join = StrokeJoin.Round)
                        )
                    }
                }
                drawMiniHex(Offset(cx - r * 1.05f, cy + r * 0.35f), TileColor.POWDER_BLUE, 2)
                drawMiniHex(Offset(cx + r * 1.05f, cy + r * 0.35f), TileColor.DUSTY_ROSE, 3)
                drawMiniHex(Offset(cx, cy + r * 0.80f + gentleWave * s * 0.025f), TileColor.SAGE, 4)
            }

            HubGame.BLOCK_BLAST -> {
                val gridSide = s * 0.80f
                val cell = gridSide / 3f
                val gap = cell * 0.13f
                val ox = cx - gridSide / 2f
                val oy = cy - gridSide / 2f

                val layout = listOf(
                    TileColor.POWDER_BLUE, TileColor.POWDER_BLUE, null,
                    TileColor.POWDER_BLUE, TileColor.APRICOT, TileColor.APRICOT,
                    TileColor.SAGE, TileColor.APRICOT, TileColor.APRICOT
                )
                for (row in 0 until 3) {
                    for (col in 0 until 3) {
                        val x = ox + col * cell + gap / 2f
                        val y = oy + row * cell + gap / 2f
                        val cs = cell - gap
                        val tc = layout[row * 3 + col]
                        if (tc == null) {
                            drawStyledWell(x, y, cs, palette)
                        } else {
                            drawStyledArcadeBlock(x, y, cs, tc, palette)
                        }
                    }
                }
            }

            HubGame.WATER_SORT -> {
                val tubeW = s * 0.23f
                val tubeH = s * 0.76f
                val gap = s * 0.10f
                val startX = cx - (tubeW * 3f + gap * 2f) / 2f
                val baseY = cy - tubeH / 2f + s * 0.04f

                val contents = listOf(
                    listOf(TileColor.DUSTY_ROSE, TileColor.DUSTY_ROSE, TileColor.BUTTER),
                    listOf(TileColor.CLAY, TileColor.CLAY, TileColor.CLAY, TileColor.CLAY),
                    listOf(TileColor.BUTTER, TileColor.DUSTY_ROSE)
                )

                contents.forEachIndexed { i, layers ->
                    val left = startX + i * (tubeW + gap)
                    val top = baseY + (if (i == 1) -s * 0.06f + gentleWave * s * 0.025f else 0f)
                    val unitH = (tubeH * 0.84f) / 4f
                    if (palette.isRetro) {
                        // Pixel-art boxy retro test tube
                        drawRect(palette.surfaceTop.copy(alpha = 0.90f), Offset(left, top), Size(tubeW, tubeH))
                        layers.forEachIndexed { idx, col ->
                            val st = palette.tileStyle(col)
                            val segTop = top + tubeH - (idx + 1) * unitH
                            drawRect(st.top, Offset(left, segTop), Size(tubeW, unitH))
                            drawRect(st.rim.copy(alpha = 0.65f), Offset(left, segTop), Size(tubeW * 0.25f, unitH))
                        }
                        drawRect(palette.comicInk, Offset(left, top), Size(tubeW, tubeH), style = Stroke(width = 2.4f))
                        drawRect(palette.comicInk, Offset(left - 2.5f, top - 2.5f), Size(tubeW + 5f, 4.5f))
                    } else {
                        val br = tubeW * 0.48f
                        val path = Path().apply {
                            moveTo(left, top)
                            lineTo(left, top + tubeH - br)
                            quadraticTo(left, top + tubeH, left + br, top + tubeH)
                            lineTo(left + tubeW - br, top + tubeH)
                            quadraticTo(left + tubeW, top + tubeH, left + tubeW, top + tubeH - br)
                            lineTo(left + tubeW, top)
                            close()
                        }
                        drawPath(path, color = palette.surfaceTop.copy(alpha = 0.88f))
                        clipPath(path) {
                            layers.forEachIndexed { idx, col ->
                                val st = palette.tileStyle(col)
                                val segTop = top + tubeH - (idx + 1) * unitH
                                drawRect(st.top, Offset(left, segTop), Size(tubeW, unitH + 1f))
                            }
                            if (!palette.isHighContrast) {
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.42f),
                                    topLeft = Offset(left + tubeW * 0.16f, top + tubeH * 0.08f),
                                    size = Size(tubeW * 0.15f, tubeH * 0.72f),
                                    cornerRadius = CornerRadius(tubeW * 0.1f, tubeW * 0.1f)
                                )
                            }
                        }
                        drawPath(path, color = palette.comicInk, style = Stroke(width = 2.4f))
                        drawRoundRect(
                            color = palette.comicInk,
                            topLeft = Offset(left - 2.5f, top - 2f),
                            size = Size(tubeW + 5f, 4.5f),
                            cornerRadius = CornerRadius(3f, 3f)
                        )
                    }
                }
            }

            HubGame.TETRIS -> {
                val gridSide = s * 0.82f
                val cell = gridSide / 4f
                val ox = cx - gridSide / 2f
                val oy = cy - gridSide / 2f
                val gap = cell * 0.12f

                val layout = listOf(
                    null, TileColor.LAVENDER, null, null,
                    TileColor.LAVENDER, TileColor.LAVENDER, TileColor.LAVENDER, TileColor.CLAY,
                    TileColor.BUTTER, TileColor.BUTTER, TileColor.APRICOT, TileColor.CLAY,
                    TileColor.BUTTER, TileColor.BUTTER, TileColor.APRICOT, TileColor.APRICOT
                )

                for (r in 0 until 4) {
                    for (c in 0 until 4) {
                        val x = ox + c * cell + gap / 2f
                        val y = oy + r * cell + gap / 2f
                        val cs = cell - gap
                        val tc = layout[r * 4 + c]
                        if (tc == null) {
                            drawStyledWell(x, y, cs, palette)
                        } else {
                            drawStyledArcadeBlock(x, y, cs, tc, palette)
                        }
                    }
                }
            }

            HubGame.ARROWS -> {
                val gridSide = s * 0.78f
                val cell = gridSide / 2f
                val gap = cell * 0.14f
                val ox = cx - gridSide / 2f
                val oy = cy - gridSide / 2f
                val items = listOf(
                    Triple(0 to 0, TileColor.APRICOT, 1f to 0f),
                    Triple(1 to 0, TileColor.SAGE, 0f to -1f),
                    Triple(0 to 1, TileColor.DUSTY_ROSE, 0f to 1f),
                    Triple(1 to 1, TileColor.POWDER_BLUE, -1f to 0f)
                )
                for ((pos, col, dir) in items) {
                    val x = ox + pos.first * cell + gap / 2f
                    val y = oy + pos.second * cell + gap / 2f
                    val cs = cell - gap
                    val st = palette.tileStyle(col)
                    drawStyledArcadeBlock(x, y, cs, col, palette)

                    val acx = x + cs / 2f
                    val acy = y + cs * (if (palette.isRetro) 0.50f else 0.45f)
                    val arm = cs * 0.22f
                    val head = cs * 0.15f
                    val dx = dir.first
                    val dy = dir.second
                    val px = -dy
                    val py = dx
                    val tip = Offset(acx + dx * arm, acy + dy * arm)
                    val arrowP = Path().apply {
                        moveTo(acx - dx * arm, acy - dy * arm)
                        lineTo(tip.x, tip.y)
                        moveTo(tip.x - dx * head + px * head, tip.y - dy * head + py * head)
                        lineTo(tip.x, tip.y)
                        lineTo(tip.x - dx * head - px * head, tip.y - dy * head - py * head)
                    }
                    drawPath(
                        arrowP,
                        color = st.textColor,
                        style = Stroke(
                            width = (cs * 0.10f).coerceIn(2.5f, 4.5f),
                            cap = if (palette.isRetro) StrokeCap.Square else StrokeCap.Round,
                            join = if (palette.isRetro) StrokeJoin.Miter else StrokeJoin.Round
                        )
                    )
                }
            }

            HubGame.GAME_2048 -> {
                val gridSide = s * 0.78f
                val cell = gridSide / 2f
                val gap = cell * 0.14f
                val ox = cx - gridSide / 2f
                val oy = cy - gridSide / 2f
                val darkInk = Color(0xFF1F2633)
                val items = listOf(
                    Triple(0 to 0, TileVisualStyle(Color(0xFFF4F0E4), Color(0xFFCFC8B4), Color.White, darkInk), "2"),
                    Triple(1 to 0, TileVisualStyle(Color(0xFFF7CE8A), Color(0xFFCFA156), Color(0xFFFFEBC7), darkInk), "4"),
                    Triple(0 to 1, TileVisualStyle(Color(0xFFFF8A38), Color(0xFFCC5E14), Color(0xFFFFC194), darkInk), "8"),
                    Triple(1 to 1, TileVisualStyle(Color(0xFFEE3E38), Color(0xFFB3201B), Color(0xFFFF9692), Color.White), "16")
                )
                for ((pos, st, label) in items) {
                    val x = ox + pos.first * cell + gap / 2f
                    val y = oy + pos.second * cell + gap / 2f
                    val cs = cell - gap
                    drawStyledArcadeBlock(x, y, cs, st, palette)

                    textPaint.color = st.textColor.toArgb()
                    textPaint.textSize = cs * 0.44f
                    drawContext.canvas.nativeCanvas.drawText(
                        label,
                        x + cs / 2f,
                        y + cs * (if (palette.isRetro) 0.50f else 0.45f) + textPaint.textSize * 0.35f,
                        textPaint
                    )
                }
            }

            HubGame.MATCH_THREE -> {
                val gridSide = s * 0.80f
                val cell = gridSide / 3f
                val ox = cx - gridSide / 2f
                val oy = cy - gridSide / 2f
                val gap = cell * 0.12f

                for (r in 0 until 3) {
                    for (c in 0 until 3) {
                        val x = ox + c * cell + gap / 2f
                        val y = oy + r * cell + gap / 2f
                        val cs = cell - gap
                        if (r == 1 && !palette.isHighContrast) {
                            drawRoundRect(
                                color = palette.accentSageSoft.copy(alpha = 0.80f),
                                topLeft = Offset(x, y),
                                size = Size(cs, cs),
                                cornerRadius = if (palette.isRetro) CornerRadius.Zero else CornerRadius(cs * 0.22f, cs * 0.22f)
                            )
                        } else {
                            drawStyledWell(x, y, cs, palette)
                        }
                    }
                }

                val gems = listOf(
                    0 to 0 to Pair(TileColor.POWDER_BLUE, 1),
                    1 to 0 to Pair(TileColor.BUTTER, 2),
                    2 to 0 to Pair(TileColor.LAVENDER, 3),
                    0 to 1 to Pair(TileColor.DUSTY_ROSE, 0),
                    1 to 1 to Pair(TileColor.DUSTY_ROSE, 0),
                    2 to 1 to Pair(TileColor.DUSTY_ROSE, 0),
                    0 to 2 to Pair(TileColor.SAGE, 2),
                    1 to 2 to Pair(TileColor.APRICOT, 3),
                    2 to 2 to Pair(TileColor.POWDER_BLUE, 1)
                )
                val rad = cell * 0.34f
                for ((pos, info) in gems) {
                    val gcx = ox + (pos.first + 0.5f) * cell
                    val gcy = oy + (pos.second + 0.5f) * cell
                    val st = palette.tileStyle(info.first)
                    if (palette.isRetro) {
                        val sq = rad * 1.56f
                        drawStyledArcadeBlock(gcx - sq / 2f, gcy - sq / 2f, sq, info.first, palette)
                    } else {
                        val ink = palette.comicInk
                        when (info.second) {
                            0 -> {
                                val dp = Path().apply {
                                    moveTo(gcx, gcy - rad * 1.06f)
                                    lineTo(gcx + rad, gcy)
                                    lineTo(gcx, gcy + rad * 1.06f)
                                    lineTo(gcx - rad, gcy)
                                    close()
                                }
                                drawPath(dp, color = st.top)
                                drawPath(dp, color = ink, style = Stroke(width = 1.8f, join = StrokeJoin.Round))
                            }
                            1 -> {
                                val sq = rad * 1.66f
                                drawRoundRect(st.top, Offset(gcx - sq / 2f, gcy - sq / 2f), Size(sq, sq), CornerRadius(sq * 0.28f, sq * 0.28f))
                                drawRoundRect(ink, Offset(gcx - sq / 2f, gcy - sq / 2f), Size(sq, sq), CornerRadius(sq * 0.28f, sq * 0.28f), style = Stroke(width = 1.8f))
                            }
                            2 -> {
                                val hp = buildMiniHexPath(Offset(gcx, gcy), rad, 1.0f)
                                drawPath(hp, color = st.top)
                                drawPath(hp, color = ink, style = Stroke(width = 1.8f))
                            }
                            else -> {
                                drawStyledArcadeMarble(Offset(gcx, gcy), rad, info.first, palette, showGroundShadow = false)
                            }
                        }
                    }
                }
            }

            HubGame.LINES_98 -> {
                val gridSide = s * 0.80f
                val cell = gridSide / 3f
                val ox = cx - gridSide / 2f
                val oy = cy - gridSide / 2f
                val gap = cell * 0.12f

                for (r in 0 until 3) {
                    for (c in 0 until 3) {
                        drawStyledWell(ox + c * cell + gap / 2f, oy + r * cell + gap / 2f, cell - gap, palette)
                    }
                }

                fun drawMiniOrb(c: Int, r: Int, col: TileColor, rad: Float) {
                    drawStyledArcadeMarble(
                        center = Offset(ox + (c + 0.5f) * cell, oy + (r + 0.5f) * cell),
                        radius = rad,
                        color = col,
                        palette = palette,
                        showGroundShadow = false
                    )
                }

                val bigR = cell * 0.34f
                val smallR = cell * 0.16f
                drawMiniOrb(0, 0, TileColor.CLAY, bigR)
                drawMiniOrb(1, 1, TileColor.CLAY, bigR * (1f + gentleWave * 0.06f))
                drawMiniOrb(2, 2, TileColor.CLAY, bigR)
                drawMiniOrb(2, 0, TileColor.DUSTY_ROSE, bigR)
                drawMiniOrb(0, 2, TileColor.BUTTER, smallR)
                drawMiniOrb(1, 0, TileColor.SAGE, smallR)
            }
        }
    }
}

private fun buildMiniHexPath(center: Offset, radius: Float, isoY: Float): Path {
    val path = Path()
    for (i in 0 until 6) {
        val a = (60.0 * i) * PI / 180.0
        val x = center.x + radius * cos(a).toFloat()
        val y = center.y + radius * sin(a).toFloat() * isoY
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

// =========================================================================
// DUAL-STYLE SHARED HUD CONTROLS
// =========================================================================

@Composable
fun SharedHudPill(
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val palette = LocalAppPalette.current
    Volumetric3DSurface(
        modifier = modifier
            .let { if (fillWidth) it.fillMaxWidth() else it }
            .heightIn(min = if (compact) 40.dp else 46.dp),
        faceTop = palette.surfaceTop,
        faceBottom = palette.surface,
        lipColor = palette.surfaceLip,
        borderColor = palette.border,
        cornerDp = if (compact) 16.dp else 22.dp,
        depthDp = if (compact) 4.dp else 5.dp,
        contentPadding = PaddingValues(
            horizontal = if (compact) 8.dp else 14.dp,
            vertical = if (compact) 5.dp else 8.dp
        ),
        onClick = onClick
    ) {
        content()
    }
}

@Composable
fun SharedScoreHudPill(
    iconType: ChillIconType,
    score: Int,
    bestScore: Int,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    val animatedScore by animateIntAsState(
        targetValue = score,
        animationSpec = tween(durationMillis = 260),
        label = "hud_score_roll"
    )
    val animatedBest by animateIntAsState(
        targetValue = bestScore,
        animationSpec = tween(durationMillis = 260),
        label = "hud_best_roll"
    )
    SharedHudPill(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            ChillVectorIcon(type = iconType, size = 18.dp, tint = palette.textPrimary)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "$animatedScore",
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
            Text(
                text = "  •  ",
                color = palette.textSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            ChillVectorIcon(type = ChillIconType.TROPHY, size = 16.dp, tint = palette.textPrimary)
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "$animatedBest",
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SharedLevelHudPill(
    iconType: ChillIconType,
    text: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    SharedHudPill(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            ChillVectorIcon(type = iconType, size = 18.dp, tint = palette.textPrimary)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = text,
                color = palette.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun StudioStatusText(
    text: String,
    accent: Boolean,
    fontSizeSp: Int = 16,
    maxLines: Int = 1,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    val (iconType, cleanText) = remember(text) { splitIconAndLabel(text) }
    val color = if (accent) palette.accentSage else palette.textSecondary
    val effectiveSize = if (palette.isRetro && fontSizeSp >= 15) (fontSizeSp - 1).sp else fontSizeSp.sp
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (iconType != null) {
            ChillVectorIcon(type = iconType, size = (fontSizeSp + 2).dp, tint = palette.textPrimary)
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = if (iconType != null) cleanText else text,
            color = color,
            fontSize = effectiveSize,
            lineHeight = (fontSizeSp + 4).sp,
            letterSpacing = if (palette.isRetro) (-0.3).sp else 0.sp,
            fontWeight = if (accent) FontWeight.ExtraBold else FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            softWrap = maxLines > 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Fixed-height single-line status bar slot used above every game board so switching between
 * default hints and combo banners NEVER shifts the playfield vertically by even 1 pixel.
 */
@Composable
fun StudioStatusBannerSlot(
    text: String,
    accent: Boolean,
    modifier: Modifier = Modifier,
    fontSizeSp: Int = 16,
    allowWrap: Boolean = false
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(if (allowWrap) 50.dp else 34.dp),
        contentAlignment = Alignment.Center
    ) {
        StudioStatusText(
            text = text,
            accent = accent,
            fontSizeSp = fontSizeSp,
            maxLines = if (allowWrap) 2 else 1
        )
    }
}

@Composable
fun SharedIconButton(
    label: String,
    enabled: Boolean = true,
    buttonSize: Dp = 46.dp,
    onClick: () -> Unit
) {
    val palette = LocalAppPalette.current
    val alpha = if (enabled) 1f else 0.45f
    val (iconType, _) = remember(label) { splitIconAndLabel(label) }
    Volumetric3DSurface(
        modifier = Modifier.requiredSize(buttonSize),
        faceTop = palette.surfaceTop,
        faceBottom = palette.surface,
        lipColor = palette.surfaceLip,
        borderColor = palette.border,
        cornerDp = if (buttonSize < 42.dp) 13.dp else 16.dp,
        depthDp = if (buttonSize < 42.dp) 4.5.dp else 5.5.dp,
        enabled = enabled,
        onClick = onClick
    ) {
        if (iconType != null) {
            ChillVectorIcon(
                type = iconType,
                size = if (buttonSize < 42.dp) 19.dp else 22.dp,
                tint = palette.textPrimary.copy(alpha = alpha)
            )
        } else {
            Text(
                text = label,
                fontSize = if (buttonSize < 42.dp) 17.sp else 20.sp,
                color = palette.textPrimary.copy(alpha = alpha),
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun SharedActionRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val palette = LocalAppPalette.current
    Volumetric3DSurface(
        modifier = Modifier.fillMaxWidth(),
        faceTop = palette.surfaceTop,
        faceBottom = palette.surfaceAlt,
        lipColor = palette.surfaceLip,
        borderColor = palette.border,
        cornerDp = 16.dp,
        depthDp = 4.5.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = palette.textSecondary
                )
            }
            Text(
                text = "›",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
fun SharedToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = LocalAppPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = palette.textPrimary)
            Text(subtitle, fontSize = 12.sp, color = palette.textSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.switchCheckedThumb,
                checkedTrackColor = palette.accentSage,
                checkedBorderColor = palette.border,
                uncheckedThumbColor = palette.switchUncheckedThumb,
                uncheckedTrackColor = palette.switchUncheckedTrack,
                uncheckedBorderColor = palette.switchUncheckedBorder
            )
        )
    }
}

// =========================================================================
internal val settingsButtonHeight: Dp
    @Composable get() = with(androidx.compose.ui.platform.LocalDensity.current) {
        maxOf(48.dp, 30.dp + 20.sp.toDp())
    }
// =========================================================================

@Composable
fun SharedSettingsDialog(
    settings: HubSettingsState,
    maxSupportedRefreshHz: Int,
    showRestartButton: Boolean = false,
    extraActionTitle: String? = null,
    extraActionSubtitle: String? = null,
    onExtraAction: (() -> Unit)? = null,
    onOpenTutorial: (() -> Unit)? = null,
    onOpenAppTour: (() -> Unit)? = null,
    onSoundChange: (Boolean) -> Unit,
    onMusicChange: ((Boolean) -> Unit)? = null,
    musicTrackLabel: String? = null,
    onNextMusicTrack: (() -> Unit)? = null,
    onHapticChange: (Boolean) -> Unit,
    onPowerProfileChange: (PowerProfile) -> Unit,
    onVisualStyleChange: ((VisualStyle) -> Unit)? = null,
    onEffectsChange: ((Boolean) -> Unit)? = null,
    onThemeChange: (GameTheme) -> Unit,
    onLanguageChange: ((AppLanguage) -> Unit)? = null,
    onPlayerNameChange: ((String) -> Unit)? = null,
    onMascotWidgetChange: ((Boolean) -> Unit)? = null,
    onOpenAbout: () -> Unit,
    onRestart: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val palette = LocalAppPalette.current
    val cfg = LocalConfiguration.current
    val isWide = cfg.screenWidthDp >= 580 && (cfg.screenWidthDp > cfg.screenHeightDp || cfg.screenWidthDp >= 680)
    val isShortScreen = cfg.screenHeightDp < 520
    val context = androidx.compose.ui.platform.LocalContext.current
    val foxHub = LocalFoxHub.current
    var wardrobe by rememberSaveable { mutableStateOf(false) }
    var showChangelog by rememberSaveable { mutableStateOf(false) }
    val settingsScroll = rememberScrollState()

    val styleAndThemeBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (onVisualStyleChange != null) {
                Text(
                    text = tr("Стиль графики", "Graphic Style"),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    color = palette.textSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompactChoiceChip(
                        icon = "👾",
                        label = tr("8-Бит", "8-Bit"),
                        selected = settings.visualStyle == VisualStyle.RETRO_8BIT,
                        modifier = Modifier.weight(1f),
                        onClick = { onVisualStyleChange(VisualStyle.RETRO_8BIT) }
                    )
                    CompactChoiceChip(
                        icon = "🕹️",
                        label = tr("16-Бит", "16-Bit"),
                        selected = settings.visualStyle == VisualStyle.ARCADE_16BIT,
                        modifier = Modifier.weight(1f),
                        onClick = { onVisualStyleChange(VisualStyle.ARCADE_16BIT) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompactChoiceChip(
                        icon = "🧊",
                        label = tr("Лоу-Поли 3D", "Low-Poly 3D"),
                        selected = settings.visualStyle == VisualStyle.LOW_POLY_3D,
                        modifier = Modifier.weight(1f),
                        onClick = { onVisualStyleChange(VisualStyle.LOW_POLY_3D) }
                    )
                    CompactChoiceChip(
                        icon = "🎨",
                        label = tr("Мульт 2D", "Cartoon 2D"),
                        selected = settings.visualStyle == VisualStyle.CARTOON,
                        modifier = Modifier.weight(1f),
                        onClick = { onVisualStyleChange(VisualStyle.CARTOON) }
                    )
                }
            }

            Text(
                text = tr("Цветовая тема", "Color Theme"),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                color = palette.textSecondary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ThemeOptionChip(
                    label = tr("Светлая", "Light"),
                    swatchBg = Color(0xFFE3F5FF),
                    swatchAccent = Color(0xFF5AC972),
                    selected = settings.theme == GameTheme.PASTEL,
                    modifier = Modifier.weight(1f),
                    onClick = { onThemeChange(GameTheme.PASTEL) }
                )
                ThemeOptionChip(
                    label = tr("Тёмная", "Dark"),
                    swatchBg = Color(0xFF1A1E36),
                    swatchAccent = Color(0xFF58CA78),
                    selected = settings.theme == GameTheme.DARK,
                    modifier = Modifier.weight(1f),
                    onClick = { onThemeChange(GameTheme.DARK) }
                )
                ThemeOptionChip(
                    label = tr("Контраст", "Contrast"),
                    swatchBg = Color(0xFF000000),
                    swatchAccent = Color(0xFFFFEA00),
                    selected = settings.theme == GameTheme.HIGH_CONTRAST,
                    modifier = Modifier.weight(1f),
                    onClick = { onThemeChange(GameTheme.HIGH_CONTRAST) }
                )
            }
        }
    }

    val togglesAndActionsBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val isPremium = LocalPremium.current
            val openCloud = LocalCloud.current
            val openPremium = LocalOpenPremium.current
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactActionPill(
                    label = tr("☁️ Облако Google", "☁️ Google Cloud"),
                    modifier = Modifier.weight(1.35f),
                    onClick = {
                        onDismiss()
                        if (isPremium) openCloud() else openPremium()
                    }
                )
                if (onLanguageChange != null) {
                    CompactActionPill(
                        label = if (settings.language == AppLanguage.RU) "🌐 RU → EN" else "🌐 EN → RU",
                        modifier = Modifier.weight(0.95f),
                        onClick = {
                            val next = if (settings.language == AppLanguage.RU) AppLanguage.EN else AppLanguage.RU
                            onLanguageChange(next)
                        }
                    )
                }
            }

            Text(
                text = tr("Параметры", "Options"),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp,
                color = palette.textSecondary
            )

            // Compact 2-column grid of toggle chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactToggleChip(
                    icon = "🔊",
                    label = tr("Звук", "Sound"),
                    checked = settings.isSoundEnabled,
                    modifier = Modifier.weight(1f),
                    onClick = { onSoundChange(!settings.isSoundEnabled) }
                )
                if (onMusicChange != null) {
                    CompactToggleChip(
                        icon = "🎵",
                        label = tr("Музыка", "Music"),
                        checked = settings.isMusicEnabled,
                        modifier = Modifier.weight(1f),
                        onClick = { onMusicChange(!settings.isMusicEnabled) }
                    )
                } else {
                    CompactToggleChip(
                        icon = "📳",
                        label = tr("Вибро", "Haptic"),
                        checked = settings.isHapticEnabled,
                        modifier = Modifier.weight(1f),
                        onClick = { onHapticChange(!settings.isHapticEnabled) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onMusicChange != null) {
                    CompactToggleChip(
                        icon = "📳",
                        label = tr("Вибро", "Haptic"),
                        checked = settings.isHapticEnabled,
                        modifier = Modifier.weight(1f),
                        onClick = { onHapticChange(!settings.isHapticEnabled) }
                    )
                }
                if (onEffectsChange != null) {
                    CompactToggleChip(
                        icon = "✨",
                        label = tr("Эффекты", "Effects"),
                        checked = settings.areEffectsEnabled,
                        modifier = Modifier.weight(1f),
                        onClick = { onEffectsChange(!settings.areEffectsEnabled) }
                    )
                }
            }

            if (onMascotWidgetChange != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompactToggleChip(
                        icon = null,
                        label = tr("Лисёнок", "Foxy"),
                        checked = settings.isMascotWidgetVisible,
                        modifier = Modifier.weight(1f),
                        onClick = { onMascotWidgetChange(!settings.isMascotWidgetVisible) }
                    )
                    if (foxHub != null) {
                        FoxOutfitButton(Modifier.weight(1f)) { wardrobe = true }
                    }
                }
            }

            // Reuse the refresh control slot on all displays, including 60 Hz.
            val nextTrackAction = onNextMusicTrack
            val showSkip = musicTrackLabel != null && nextTrackAction != null
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PowerSelector(settings.powerProfile, palette.powerProfile, maxSupportedRefreshHz,
                    Modifier.weight(1f), onPowerProfileChange)
                if (showSkip) {
                    CompactActionPill(
                        label = "⏭ $musicTrackLabel",
                        modifier = Modifier.weight(1f),
                        onClick = nextTrackAction
                    )
                }
            }

            // Cleanly paired quick actions (Rules / Records / Tour / Changelog / About) — never leaves cramped rows
            AuthorSupportButton { context.startActivity(AuthorSupportActivity.intent(context, settings)) }
            val actionPills = buildList<Pair<String, () -> Unit>> {
                if (onOpenTutorial != null) add(tr("❓ Правила", "❓ Rules") to onOpenTutorial)
                if (onOpenAppTour != null) add(tr("✨ Тур", "✨ Tour") to onOpenAppTour)
                add(tr("✨ История", "✨ Log") to { showChangelog = true })
                add(tr("ℹ️ О проекте", "ℹ️ About") to onOpenAbout)
            }
            actionPills.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pair.forEach { (pillLabel, pillAction) ->
                        CompactActionPill(
                            label = pillLabel,
                            modifier = Modifier.weight(1f),
                            onClick = pillAction
                        )
                    }
                }
            }
        }
    }

    val contentMaxW = if (isWide) 920.dp else 540.dp
    val cardShape = palette.shape(24.dp)
    val screenBlocker = remember { MutableInteractionSource() }

    BackHandler(enabled = true) {
        when {
            showChangelog -> showChangelog = false
            else -> onDismiss()
        }
    }

    TactileBackground(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(60f)
            .clickable(
                interactionSource = screenBlocker,
                indication = null,
                onClick = {}
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(
                    horizontal = if (isWide) 24.dp else 14.dp,
                    vertical = if (isShortScreen) 6.dp else 10.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top App Bar
            Row(
                modifier = Modifier
                    .widthIn(max = contentMaxW)
                    .fillMaxWidth()
                    .padding(bottom = if (isShortScreen) 6.dp else 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SharedIconButton(
                        label = "←",
                        buttonSize = settingsButtonHeight,
                        onClick = onDismiss
                    )
                    Text(
                        text = tr("Настройки", "Settings"),
                        color = palette.textPrimary,
                        fontSize = if (isShortScreen) 20.sp else 23.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(palette.shape(11.dp))
                        .background(palette.accentSageSoft)
                        .border(1.4.dp, palette.accentSage, palette.shape(11.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = settings.visualStyle.badgeTag,
                        color = palette.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }

            // Main Settings Surface (fills available height cleanly, scrollable on very short displays)
            Column(
                modifier = Modifier
                    .widthIn(max = contentMaxW)
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(cardShape)
                    .background(palette.surface)
                    .border(palette.frameBorderDp(2.dp), palette.border, cardShape)
                    .padding(
                        horizontal = if (isWide) 18.dp else 14.dp,
                        vertical = if (isShortScreen) 10.dp else 14.dp
                    )
                    .verticalScroll(settingsScroll),
                verticalArrangement = Arrangement.spacedBy(if (isShortScreen) 8.dp else 10.dp)
            ) {
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(modifier = Modifier.weight(1f)) { styleAndThemeBlock() }
                        Box(modifier = Modifier.weight(1f)) { togglesAndActionsBlock() }
                    }
                } else {
                    styleAndThemeBlock()
                    HorizontalDivider(color = palette.border.copy(alpha = 0.35f), thickness = 1.dp)
                    togglesAndActionsBlock()
                }
            }

            Spacer(modifier = Modifier.height(if (isShortScreen) 6.dp else 10.dp))

            // Pinned Bottom Action Bar (always cleanly above system navigation bar!)
            Row(
                modifier = Modifier
                    .widthIn(max = contentMaxW)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showRestartButton) {
                    TactileSecondaryButton(
                        text = tr("🔄 Заново", "🔄 Restart"),
                        onClick = onRestart,
                        modifier = Modifier.weight(1f).height(settingsButtonHeight)
                    )
                }
                TactilePrimaryButton(
                    text = tr("Готово", "Done"),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(settingsButtonHeight)
                )
            }
        }
    }

    // Standard popup dialogs cleanly layered OVER the normal Settings screen
    if (wardrobe && foxHub != null) FoxWardrobe(foxHub) { wardrobe = false }
    if (showChangelog) {
        ChangelogDialog(onDismiss = { showChangelog = false })
    }
}


@Composable
private fun CompactChoiceChip(
    icon: String,
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalAppPalette.current
    val faceTop = if (selected) brightenForCap(palette.accentSageSoft, 0.25f) else palette.surfaceTop
    val faceBot = if (selected) palette.accentSageSoft else palette.surface
    val lip = if (selected) palette.accentSageLip else palette.surfaceLip
    val border = if (selected) palette.accentSage else palette.border

    Volumetric3DSurface(
        modifier = modifier.height(settingsButtonHeight),
        faceTop = faceTop,
        faceBottom = faceBot,
        lipColor = lip,
        borderColor = border,
        cornerDp = 14.dp,
        depthDp = 4.5.dp,
        isAccentFace = selected,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
        onClick = onClick
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val (iconType, _) = remember(icon) { splitIconAndLabel(icon) }
            if (iconType != null) {
                ChillVectorIcon(type = iconType, size = 18.dp, tint = palette.textPrimary)
            } else {
                Text(text = icon, fontSize = 17.sp)
            }
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactToggleChip(
    icon: String?,
    label: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalAppPalette.current
    val faceTop = if (checked) brightenForCap(palette.accentSageSoft, 0.22f) else palette.surfaceTop
    val faceBot = if (checked) palette.accentSageSoft else palette.surfaceAlt
    val lip = if (checked) palette.accentSageLip else palette.surfaceLip
    val border = if (checked) palette.accentSage else palette.border

    Volumetric3DSurface(
        modifier = modifier.height(settingsButtonHeight).semantics {
            role = Role.Switch
            toggleableState = androidx.compose.ui.state.ToggleableState(checked)
        },
        faceTop = faceTop,
        faceBottom = faceBot,
        lipColor = lip,
        borderColor = border,
        cornerDp = 14.dp,
        depthDp = 4.5.dp,
        isAccentFace = checked,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val iconType = remember(icon) { icon?.let { splitIconAndLabel(it).first } }
                if (icon == null) {
                    FoxPortrait(MascotPose.GREETING, Modifier.size(23.dp), FoxOutfit.CLASSIC)
                } else if (iconType != null) {
                    ChillVectorIcon(type = iconType, size = 16.dp, tint = palette.textPrimary)
                } else {
                    Text(text = icon, fontSize = 15.sp)
                }
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = label,
                    color = palette.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (checked) tr("ВКЛ", "ON") else tr("ВЫКЛ", "OFF"),
                color = if (checked) palette.accentSage else palette.textSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun CompactActionPill(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalAppPalette.current
    val (iconType, cleanLabel) = remember(label) { splitIconAndLabel(label) }
    Volumetric3DSurface(
        modifier = modifier.height(settingsButtonHeight),
        faceTop = palette.surfaceTop,
        faceBottom = palette.surface,
        lipColor = palette.surfaceLip,
        borderColor = palette.border,
        cornerDp = 13.dp,
        depthDp = 4.5.dp,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
        onClick = onClick
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (iconType != null) {
                ChillVectorIcon(type = iconType, size = 14.dp, tint = palette.textPrimary)
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = if (iconType != null) cleanLabel else label,
                color = palette.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ThemeOptionChip(
    label: String,
    swatchBg: Color,
    swatchAccent: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalAppPalette.current
    val faceTop = if (selected) brightenForCap(palette.accentSageSoft, 0.25f) else palette.surfaceTop
    val faceBot = if (selected) palette.accentSageSoft else palette.surface
    val lip = if (selected) palette.accentSageLip else palette.surfaceLip
    val border = if (selected) palette.accentSage else palette.border

    Volumetric3DSurface(
        modifier = modifier.height(settingsButtonHeight),
        faceTop = faceTop,
        faceBottom = faceBot,
        lipColor = lip,
        borderColor = border,
        cornerDp = 14.dp,
        depthDp = 4.5.dp,
        isAccentFace = selected,
        contentPadding = PaddingValues(vertical = 2.dp, horizontal = 4.dp),
        onClick = onClick
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            val swatchShape = if (palette.isRetro || palette.isLowPoly) palette.shape(4.dp) else CircleShape
            Box(
                modifier = Modifier
                    .size(17.dp)
                    .clip(swatchShape)
                    .background(swatchBg)
                    .border(1.5.dp, if (selected) palette.accentSage else palette.border, swatchShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(swatchShape)
                        .background(swatchAccent)
                )
            }
            Text(
                text = label,
                color = palette.textPrimary,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// =========================================================================
// PER-GAME FIRST-LAUNCH TUTORIAL DIALOG (COMPACT, ZERO-SCROLL)
// =========================================================================

private fun tutorialStepsFor(game: HubGame): List<String> = when (game) {
    HubGame.HEXA_SORT -> listOf(
        t("Перетаскивай стопки из лотка на свободные гексы поля.", "Drag hex stacks from the tray onto empty board tiles."),
        t("Одинаковые цвета сверху сливаются. Сгорают от 10 фишек сразу. Каждая даёт 1 очко.", "Matching top colors merge automatically. Clear 10 or more tiles for 1 point per tile."),
        t("Вращай поле пальцем по гексам или кнопками ↺ / ↻.", "Rotate the board with your finger or using ↺ / ↻ buttons.")
    )
    HubGame.BLOCK_BLAST -> listOf(
        t("Перетаскивай фигуры из 3 слотов на сетку 8×8. При наведении поле подсветит сгорающие линии.", "Drag shapes from 3 slots onto the 8×8 grid. Matching lines highlight on hover."),
        t("Заполни целиком ряд или столбец — он очистится. Очистки подряд дают комбо!", "Fill a full row or column to clear it. Consecutive clears build combos!"),
        t("Без таймера и спешки. Если застрянешь, попробуй бустер.", "Take your time. Try a booster if you get stuck.")
    )
    HubGame.WATER_SORT -> listOf(
        t("Нажми на колбу, а затем на другую — чтобы перелить верхний цвет.", "Tap one flask, then another to pour the top color."),
        t("Лить можно в пустую колбу или поверх такого же цвета, если есть место.", "Pour into an empty flask or onto the same color with room."),
        t("Собери в каждой колбе один цвет. Бустер «Пустая колба» освободит место.", "Sort one color per flask. The Empty Flask booster gives you extra room.")
    )
    HubGame.TETRIS -> listOf(
        t("Управляй кнопками (◀ ▶ ↻ ▼ ⤓) или прямо по полю: тап — поворот, свайп вбок — сдвиг, вниз — сброс.", "Use buttons (◀ ▶ ↻ ▼ ⤓) or gestures: tap to rotate, swipe to move, swipe down to drop."),
        t("Собери полную горизонтальную линию. Сразу 4 линии («Квадро») дают максимум очков!", "Clear full horizontal lines. Clearing 4 at once («Quad») scores huge!"),
        t("Нажми «Запас», чтобы отложить фигуру. Пауза ⏸ и автосохранение работают всегда.", "Tap «Hold» to store a piece. Pause ⏸ and autosave are always on.")
    )
    HubGame.ARROWS -> listOf(
        t("Тапай по стрелкам со свободным выходом до края поля — они улетят с доски.", "Tap arrows with a clear path to the edge — they fly right off!"),
        t("Если на пути стоит другая стрелка, блок отскочит — сначала убери мешающие.", "If another arrow blocks the path, clear the blockers first."),
        t("💡 Подсказка покажет свободную стрелку. В одиночной игре три ошибки перезапускают уровень.", "The 💡 hint shows an arrow you can clear. In solo play, three mistakes restart the level.")
    )
    HubGame.GAME_2048 -> listOf(
        t("Свайпай по полю в любую сторону — все плитки сдвинутся туда.", "Swipe in any direction to slide all tiles together."),
        t("Одинаковые плитки объединяются в удвоенное число (2+2→4, 4+4→8...).", "Matching tiles merge into double value (2+2→4, 4+4→8...)."),
        t("Собери 2048 и играй дальше!", "Reach 2048 and keep going!")
    )
    HubGame.MATCH_THREE -> listOf(
        t("Меняй соседние самоцветы свайпом или двумя касаниями, собирая 3+ в ряд.", "Swap adjacent gems by swiping or tapping to match 3+ in a row."),
        t("4 в ряд дают полосатую фишку (очищает линию), 5 или угол L/T — бомбу 3×3.", "Match 4 for a line-clearing gem, or 5 / L-shape for a 3×3 bomb."),
        t("В «Классике» собери ряд с бонусом по цвету или поменяй местами два соседних бонуса. Во «Льду» бонус можно активировать касанием.", "In Classic, match a special gem by color or swap two adjacent specials. In Ice, you can also tap a special to activate it.")
    )
    HubGame.LINES_98 -> listOf(
        t("Нажми на шарик, затем на свободную клетку — он прокатится туда по свободному пути.", "Tap an orb, then an empty cell to roll it along an open path."),
        t("Собери 5+ шаров одного цвета в линию (прямо или по диагонали) — они сгорят.", "Line up 5+ matching orbs horizontally, vertically, or diagonally."),
        t("Маленькие точки показывают следующие 3 шара.", "Small dots show the next three orbs.")
    )
}

@Composable
fun GameTutorialDialog(
    game: HubGame,
    initialDontShowAgain: Boolean = false,
    onDismiss: (dontShowAgain: Boolean) -> Unit
) {
    val palette = LocalAppPalette.current
    val cfg = LocalConfiguration.current
    val compact = cfg.screenHeightDp < 540
    var dontShowAgain by remember(game) { mutableStateOf(initialDontShowAgain) }
    val lang = LocalAppLanguage.current
    val steps = remember(game, lang) { tutorialStepsFor(game) }
    val itemShape = palette.shape(14.dp)
    val badgeShape = if (palette.isRetro) palette.shape(2.dp) else CircleShape

    AlertDialog(
        onDismissRequest = { onDismiss(dontShowAgain) },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        modifier = TabletDialogModifier(widePrefer = compact),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        shape = palette.shape(28.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(if (compact) 40.dp else 48.dp)
                        .clip(itemShape)
                        .background(palette.surfaceAlt)
                        .border(palette.frameBorderDp(1.6.dp), palette.border, itemShape)
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GamePreviewArtwork(game = game, modifier = Modifier.fillMaxSize())
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = game.title,
                        fontSize = if (compact) 18.sp else 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = tr("Коротко о правилах", "Quick Rules"),
                        fontSize = 12.sp,
                        color = palette.textSecondary
                    )
                }
                ChillMascotImage(pose = MascotPose.HINT, size = if (compact) 54.dp else 64.dp)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
            ) {
                steps.forEachIndexed { idx, stepText ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(itemShape)
                            .background(palette.surfaceAlt)
                            .border(
                                width = palette.frameBorderDp(1.4.dp),
                                color = palette.border,
                                shape = itemShape
                            )
                            .padding(horizontal = 10.dp, vertical = if (compact) 6.dp else 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(badgeShape)
                                .background(palette.accentSage)
                                .border(1.4.dp, palette.comicInk, badgeShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                color = palette.onAccent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        Text(
                            text = stepText,
                            color = palette.textPrimary,
                            fontSize = if (compact) 12.sp else 13.sp,
                            lineHeight = if (compact) 16.sp else 18.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(palette.shape(12.dp))
                        .clickable { dontShowAgain = !dontShowAgain },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = dontShowAgain,
                        onCheckedChange = { dontShowAgain = it },
                        colors = CheckboxDefaults.colors(
                            checkedColor = palette.accentSage,
                            checkmarkColor = palette.onAccent,
                            uncheckedColor = palette.textSecondary
                        )
                    )
                    Text(
                        text = tr("Не показывать в следующий раз", "Don't show next time"),
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        },
        confirmButton = {
            TactilePrimaryButton(
                text = tr("Понятно, играем!", "Got it, let's play!"),
                onClick = { onDismiss(dontShowAgain) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    )
}

// =========================================================================
// ABOUT & EXIT DIALOGS (ADAPTIVE, ZERO-SCROLL)
// =========================================================================

@Composable
fun SharedAboutDialog(onDismiss: () -> Unit) {
    var privacy by rememberSaveable { mutableStateOf(false) }
    val palette = LocalAppPalette.current
    val cfg = LocalConfiguration.current
    val isShortLandscape = cfg.screenHeightDp < 480 && cfg.screenWidthDp > cfg.screenHeightDp

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        modifier = TabletDialogModifier(widePrefer = isShortLandscape),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        shape = palette.shape(28.dp),
        title = {
            Text(
                text = if (privacy) tr("Конфиденциальность", "Privacy policy") else tr("О приложении", "About ChillBox"),
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            androidx.compose.runtime.key(privacy) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
            if (privacy) {
                Text(tr("Вячеслав Гау • ChillBox 3.0.72\n\nУстройство. Игры сохраняют настройки, прогресс, звёзды, достижения, образы Лисёнка и город на устройстве. Android может создавать системную резервную копию. Чтобы удалить местные данные, очистите хранилище приложения в настройках Android. Это не удалит копии в облаке.\n\nДуэли рядом. При игре по Wi-Fi или Bluetooth устройства обмениваются именами игроков, сведениями о комнате и ходах. Android 8–11 может потребовать разрешение на местоположение для поиска Bluetooth. Игра не использует координаты для отслеживания. Для одиночных игр эти разрешения не нужны.\n\nОблако. С вашего согласия ChillBox использует закрытую папку приложения на Google Диске. В копию входят имя игрока, игровые сохранения, достижения, баланс, ежедневные награды, город и его название. После подключения изменения могут сохраняться при выходе и после строительства. При восстановлении выбранная копия заменяет локальный прогресс.\n\nОтключить автосохранение можно в разделе «Облако Google». Доступ можно отозвать в аккаунте Google. Сохранённые копии остаются до удаления или замены. Удалить данные приложения на Диске можно через управление подключёнными приложениями Google Диска.\n\nПлатежи. В магазинной версии Google Play обрабатывает платежи и передаёт приложению статус и сведения о покупке для проверки доступа. Подтверждение покупки хранится отдельно от системной резервной копии. ChillBox не запрашивает реквизиты вашей карты. При добровольной поддержке автора реквизиты получателя копируются по вашей команде.\n\nОбмен. Вы можете скопировать код планировки города без баланса или передать открытку выбранному приложению. На переданные данные распространяются правила получателя. Для сервисов Google действует политика Google (policies.google.com/privacy).\n\nВопросы о данных можно направить Вячеславу Гау через контакт поддержки на странице ChillBox в Google Play.",
                    "Vyacheslav Gau • ChillBox 3.0.72\n\nOn your device. Settings, game progress, stars, achievements, Foxy outfits and your town are stored locally. Android may back up app data. Clear app storage in Android settings to delete local data. Cloud copies are separate.\n\nNearby duels. Players exchange names, room information and moves over Wi-Fi or Bluetooth. Android 8–11 may require location permission for Bluetooth discovery. ChillBox does not use coordinates to track you. Solo games do not need these permissions.\n\nCloud backup. With your authorization, ChillBox stores your player name, game saves, achievements, balance, daily rewards, town and town name in private app storage on Google Drive. Changes may sync when you leave the app or after building. Restoring a selected backup replaces local progress.\n\nTurn off automatic backup under Google Cloud. Revoke access in your Google account. Saved copies remain until replaced or deleted. To remove cloud data, use the connected app management controls in Google Drive.\n\nPayments. In the store version Google Play processes payments and supplies purchase status and details for access checks. Purchase proof is excluded from Android backup. ChillBox does not ask for your card details. Voluntary tips copy the recipient’s payment details at your request.\n\nSharing. You can copy a town layout code without the balance or send a postcard to an app of your choice. The recipient’s policies apply to shared data. Google services are subject to Google’s privacy policy (policies.google.com/privacy).\n\nFor privacy questions contact Vyacheslav Gau using the support contact on the ChillBox Google Play listing."), color = palette.textPrimary, fontSize = 14.sp, lineHeight = 19.sp)
            } else if (isShortLandscape) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChillMascotImage(pose = MascotPose.NOTIFICATION, size = 88.dp)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = tr("ChillBox • Вячеслав Гау", "ChillBox • Vyacheslav Gau"),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = tr("Версия ${ChillVersionInfo.CURRENT_VERSION_NAME} • Дуэли 2P • Саундтрек • Маскот", "Version ${ChillVersionInfo.CURRENT_VERSION_NAME} • 2P Duels • Soundtrack • Mascot"),
                            fontSize = 12.sp,
                            color = palette.textSecondary
                        )
                        Text(
                            text = tr("Восемь головоломок без рекламы. Играй в одиночку офлайн или вдвоём по Wi-Fi и Bluetooth.", "Eight ad-free puzzles. Play solo offline or with a friend over Wi-Fi or Bluetooth."),
                            fontSize = 13.sp,
                            color = palette.textSecondary,
                            lineHeight = 17.sp
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ChillMascotImage(pose = MascotPose.NOTIFICATION, size = 104.dp)
                    Text(
                        text = stringResource(R.string.app_name),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = tr("Версия ${ChillVersionInfo.CURRENT_VERSION_NAME} • Дуэли 2P • Саундтрек • Маскот", "Version ${ChillVersionInfo.CURRENT_VERSION_NAME} • 2P Duels • Soundtrack • Mascot"),
                        fontSize = 13.sp,
                        color = palette.textSecondary,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    HorizontalDivider(color = palette.border.copy(alpha = 0.45f), thickness = 1.dp)
                    Text(
                        text = tr("Автор: Вячеслав Гау", "Created by: Vyacheslav Gau"),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = tr("Восемь головоломок без рекламы. Играй в одиночку офлайн или вдвоём по Wi-Fi и Bluetooth.", "Eight ad-free puzzles. Play solo offline or with a friend over Wi-Fi or Bluetooth."),
                        fontSize = 13.sp,
                        color = palette.textSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                }
            }
            }
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = { privacy = !privacy }) {
                Text(if (privacy) tr("Назад", "Back") else tr("Конфиденциальность", "Privacy policy"), color = palette.textPrimary)
            }
        },
        confirmButton = {
            TactilePrimaryButton(
                text = tr("Закрыть", "Close"),
                onClick = onDismiss,
                modifier = Modifier.widthIn(min = 128.dp)
            )
        }
    )
}

@Composable
fun HubExitConfirmDialog(
    onConfirmExit: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAppPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        modifier = TabletDialogModifier(),
        containerColor = palette.surface,
        titleContentColor = palette.textPrimary,
        textContentColor = palette.textPrimary,
        shape = palette.shape(28.dp),
        title = {
            MascotDialogTitle(
                pose = MascotPose.TRY_AGAIN,
                title = tr("На сегодня всё?", "Calling it a day?"),
                subtitle = tr("Я пока свернусь клубочком.", "I’ll curl up here for a bit."),
                mascotSize = 72.dp
            )
        },
        text = {
            Text(
                text = tr("Твой прогресс сохранён. Закрыть ChillBox?", "Your progress is saved in every game. Close ChillBox?"),
                fontSize = 15.sp,
                color = palette.textSecondary,
                lineHeight = 20.sp
            )
        },
        confirmButton = {
            TactilePrimaryButton(
                text = tr("Выйти", "Exit"),
                onClick = onConfirmExit,
                useRoseAccent = true,
                modifier = Modifier.widthIn(min = 112.dp)
            )
        },
        dismissButton = {
            TactileSecondaryButton(
                text = tr("Остаться", "Stay"),
                onClick = onDismiss
            )
        }
    )
}

@Composable
private fun PowerSelector(
    selected: PowerProfile, effective: PowerProfile, maxHz: Int, modifier: Modifier,
    onChange: (PowerProfile) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val palette = LocalAppPalette.current
    val labels = listOf(tr("Экономия", "Eco"), tr("Баланс", "Balanced"), tr("Максимум", "Maximum"))
    val limited = selected != effective
    Box(modifier) {
        CompactChoiceChip(
            icon = "⚡",
            label = labels[effective.ordinal] + if (limited) " •" else " ▾",
            selected = open, modifier = Modifier.fillMaxWidth(), onClick = { open = true }
        )
        androidx.compose.material3.DropdownMenu(
            expanded = open, onDismissRequest = { open = false }, containerColor = palette.surface
        ) {
            PowerProfile.entries.forEach { profile ->
                val fps = minOf(profile.animationFps, maxHz)
                val suffix = when (profile) {
                    PowerProfile.ECO -> tr("меньше эффектов", "fewer effects")
                    PowerProfile.BALANCED -> tr("адаптивно", "adaptive")
                    PowerProfile.MAXIMUM -> tr("все частицы", "full particles")
                }
                androidx.compose.material3.DropdownMenuItem(
                    text = {
                        Column {
                            Text((if (selected == profile) "✓ " else "") + labels[profile.ordinal],
                                color = palette.textPrimary, fontWeight = FontWeight.Bold)
                            Text(tr("До $fps FPS • $suffix", "Up to $fps FPS • $suffix"),
                                color = palette.textSecondary, fontSize = 12.sp)
                        }
                    },
                    onClick = { open = false; onChange(profile) }
                )
            }
            if (limited) {
                Text(tr("Временная экономия энергии", "Temporary power saving"),
                    Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    color = palette.textSecondary, fontSize = 12.sp)
            }
        }
    }
}

enum class UniformDialogButtonTone { PRIMARY, BLUE, NEUTRAL }

/**
 * Full-width, fixed-height volumetric button for game modals so every action button
 * in Pause / Deadlock / Campaign / Win dialogs has the exact same width and height across all 4 styles & 3 themes.
 */
@Composable
fun UniformDialogButton(
    text: String,
    tone: UniformDialogButtonTone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compactHeight: Boolean = false
) {
    val palette = LocalAppPalette.current
    val (iconType, cleanText) = remember(text) { splitIconAndLabel(text) }
    val faceTop = when (tone) {
        UniformDialogButtonTone.PRIMARY -> if (palette.isHighContrast) palette.accentSage else brightenForCap(palette.accentSage, 0.16f)
        UniformDialogButtonTone.BLUE -> if (palette.isHighContrast) palette.accentBlue else brightenForCap(palette.accentBlue, 0.16f)
        UniformDialogButtonTone.NEUTRAL -> palette.surfaceTop
    }
    val faceBottom = when (tone) {
        UniformDialogButtonTone.PRIMARY -> if (palette.isHighContrast) palette.accentSage else darkenForLip(palette.accentSage, 0.08f)
        UniformDialogButtonTone.BLUE -> if (palette.isHighContrast) palette.accentBlue else darkenForLip(palette.accentBlue, 0.10f)
        UniformDialogButtonTone.NEUTRAL -> palette.surfaceAlt
    }
    val lipColor = when (tone) {
        UniformDialogButtonTone.PRIMARY -> palette.accentSageLip
        UniformDialogButtonTone.BLUE -> darkenForLip(palette.accentBlue, 0.28f)
        UniformDialogButtonTone.NEUTRAL -> palette.surfaceLip
    }
    val borderColor = when (tone) {
        UniformDialogButtonTone.PRIMARY -> if (palette.isHighContrast || palette.isRetro) palette.border else palette.comicInk
        UniformDialogButtonTone.BLUE -> palette.accentBlue
        UniformDialogButtonTone.NEUTRAL -> palette.border
    }
    val inkColor = when (tone) {
        UniformDialogButtonTone.PRIMARY -> palette.onAccent
        UniformDialogButtonTone.BLUE -> if (palette.isHighContrast) Color.Black else Color.White
        UniformDialogButtonTone.NEUTRAL -> palette.textPrimary
    }
    val btnHeight = if (compactHeight) 44.dp else 50.dp

    Volumetric3DSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(btnHeight),
        faceTop = faceTop,
        faceBottom = faceBottom,
        lipColor = lipColor,
        borderColor = borderColor,
        cornerDp = 18.dp,
        depthDp = if (compactHeight) 4.5.dp else 5.5.dp,
        isAccentFace = tone != UniformDialogButtonTone.NEUTRAL,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
        onClick = onClick
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (iconType != null) {
                ChillVectorIcon(
                    type = iconType,
                    size = if (compactHeight) 18.dp else 20.dp,
                    tint = inkColor,
                    accent = inkColor
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = cleanText,
                color = inkColor,
                fontSize = if (palette.isRetro) 12.sp else if (compactHeight) 14.sp else 15.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * In-game system Back popup across all 8 games:
 * Two equal-sized buttons ("Заново" and "Выйти из игры") + Foxy, styled for all 4 skins & 3 themes.
 */
@Composable
fun GameBackMenuDialog(
    gameTitle: String,
    onRestart: () -> Unit,
    onExitGame: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalAppPalette.current
    val cfg = LocalConfiguration.current
    val isShortH = cfg.screenHeightDp < 520
    val safePad = rememberSafeDialogPadding()
    val maxW = rememberDialogMaxWidth()
    val shape = palette.shape(28.dp)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        val backdropInteraction = remember { MutableInteractionSource() }
        val cardInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = backdropInteraction, indication = null, onClick = onDismiss)
                .padding(safePad),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = maxW)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(palette.surface)
                    .border(palette.frameBorderDp(2.2.dp), palette.border, shape)
                    .clickable(interactionSource = cardInteraction, indication = null, onClick = {})
                    .padding(horizontal = 18.dp, vertical = if (isShortH) 12.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (isShortH) 8.dp else 12.dp)
            ) {
                MascotDialogTitle(
                    pose = MascotPose.PAUSE,
                    title = gameTitle,
                    subtitle = tr("Что делаем дальше?", "What would you like to do?"),
                    mascotSize = if (isShortH) 56.dp else 76.dp
                )
                Text(
                    text = tr(
                        "Можно начать уровень с чистого листа или выйти в меню выбора режима.",
                        "Start fresh or head back to the mode menu."
                    ),
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UniformDialogButton(
                        text = tr("🔄 Заново", "🔄 Restart"),
                        tone = UniformDialogButtonTone.PRIMARY,
                        compactHeight = isShortH,
                        onClick = onRestart
                    )
                    UniformDialogButton(
                        text = tr("← Выйти из игры", "← Exit Game"),
                        tone = UniformDialogButtonTone.NEUTRAL,
                        compactHeight = isShortH,
                        onClick = onExitGame
                    )
                }
            }
        }
    }
}

/**
 * Unified Deadlock / Game Over dialog across all 8 games:
 * Always presents 3 equal-sized buttons:
 *  1) "🔄 Заново" (restart current level / game)
 *  2) "⚡ Бустер" (returns to the main game screen to pick a booster)
 *  3) "← Выйти из игры" (save and exit to mode menu)
 */
@Composable
fun GameDeadlockDialog(
    title: String,
    subtitle: String,
    message: String,
    onUseBooster: () -> Unit,
    onRestart: () -> Unit,
    onExitGame: () -> Unit
) {
    val palette = LocalAppPalette.current
    val cfg = LocalConfiguration.current
    val isShortH = cfg.screenHeightDp < 520
    val safePad = rememberSafeDialogPadding()
    val maxW = rememberDialogMaxWidth()
    val shape = palette.shape(28.dp)

    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(safePad),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = maxW)
                    .fillMaxWidth()
                    .clip(shape)
                    .background(palette.surface)
                    .border(palette.frameBorderDp(2.2.dp), palette.border, shape)
                    .padding(horizontal = 18.dp, vertical = if (isShortH) 12.dp else 16.dp),
                verticalArrangement = Arrangement.spacedBy(if (isShortH) 8.dp else 12.dp)
            ) {
                MascotDialogTitle(
                    pose = MascotPose.TRY_AGAIN,
                    title = title,
                    subtitle = subtitle,
                    mascotSize = if (isShortH) 56.dp else 76.dp
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = message,
                        color = palette.textPrimary,
                        fontSize = if (isShortH) 14.sp else 15.sp,
                        lineHeight = if (isShortH) 19.sp else 21.sp
                    )
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UniformDialogButton(
                        text = tr("⚡ Бустер", "⚡ Booster"),
                        tone = UniformDialogButtonTone.PRIMARY,
                        compactHeight = isShortH,
                        onClick = onUseBooster
                    )
                    UniformDialogButton(
                        text = tr("🔄 Заново", "🔄 Restart"),
                        tone = UniformDialogButtonTone.BLUE,
                        compactHeight = isShortH,
                        onClick = onRestart
                    )
                    UniformDialogButton(
                        text = tr("← Выйти из игры", "← Exit Game"),
                        tone = UniformDialogButtonTone.NEUTRAL,
                        compactHeight = isShortH,
                        onClick = onExitGame
                    )
                }
            }
        }
    }
}

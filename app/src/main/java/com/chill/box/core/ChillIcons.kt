package com.chill.box.core

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class ChillIconType {
    BACK,
    SETTINGS,
    HOME,
    UNDO,
    RESTART,
    PAUSE,
    PLAY,
    ROTATE_LEFT,
    ROTATE_RIGHT,
    HAMMER,
    MOVE_STACK,
    REFRESH_TRAY,
    TROPHY,
    STAR,
    BULB,
    TUBE_PLUS,
    SOUND,
    MUSIC,
    NEXT_TRACK,
    HAPTIC,
    SPARKLES,
    TABLET,
    BOLT,
    STYLE_RETRO,
    STYLE_ARCADE16,
    STYLE_LOWPOLY,
    STYLE_CARTOON,
    HELP,
    INFO,
    LOCK,
    TARGET,
    INFINITY,
    MEDAL_GOLD,
    MEDAL_SILVER,
    MEDAL_BRONZE,
    GEM,
    GRID_BLOCKS,
    ORB,
    ARROW_TILE,
    FLAME,
    NUMBERS,
    TETRIS_BRICK,
    GIFT,
    SHUFFLE,
    BOMB,
    SNOWFLAKE,
    DOUBLE_UP,
    BROOM,
    LINE_ZAP,
    STOP_SHIELD,
    DUEL_VS,
    WIFI,
    BLUETOOTH,
    LANGUAGE,
    USER_EDIT,
    FOX_ASSISTANT,
    NETWORK_PLAY,
    CLOUD
}

/**
 * Strips a known leading emoji/symbol prefix from UI labels and maps it to a crisp custom vector icon.
 */
fun splitIconAndLabel(raw: String): Pair<ChillIconType?, String> {
    val trimmed = raw.trim()
    val mapping = listOf(
        "←" to ChillIconType.BACK,
        "⚙️" to ChillIconType.SETTINGS,
        "⚙" to ChillIconType.SETTINGS,
        "🏠" to ChillIconType.HOME,
        "↩️" to ChillIconType.UNDO,
        "↩" to ChillIconType.UNDO,
        "🔄" to ChillIconType.RESTART,
        "⏸️" to ChillIconType.PAUSE,
        "⏸" to ChillIconType.PAUSE,
        "▶️" to ChillIconType.PLAY,
        "▶" to ChillIconType.PLAY,
        "↺" to ChillIconType.ROTATE_LEFT,
        "↻" to ChillIconType.ROTATE_RIGHT,
        "🔨" to ChillIconType.HAMMER,
        "↪️" to ChillIconType.MOVE_STACK,
        "↪" to ChillIconType.MOVE_STACK,
        "🌀" to ChillIconType.REFRESH_TRAY,
        "🏆" to ChillIconType.TROPHY,
        "⭐" to ChillIconType.STAR,
        "💡" to ChillIconType.BULB,
        "🧪" to ChillIconType.TUBE_PLUS,
        "🔊" to ChillIconType.SOUND,
        "🎵" to ChillIconType.MUSIC,
        "⏭️" to ChillIconType.NEXT_TRACK,
        "⏭" to ChillIconType.NEXT_TRACK,
        "📳" to ChillIconType.HAPTIC,
        "✨" to ChillIconType.SPARKLES,
        "📱" to ChillIconType.TABLET,
        "⚡" to ChillIconType.BOLT,
        "👾" to ChillIconType.STYLE_RETRO,
        "🕹️" to ChillIconType.STYLE_ARCADE16,
        "🕹" to ChillIconType.STYLE_ARCADE16,
        "🧊" to ChillIconType.STYLE_LOWPOLY,
        "🎨" to ChillIconType.STYLE_CARTOON,
        "❓" to ChillIconType.HELP,
        "ℹ️" to ChillIconType.INFO,
        "ℹ" to ChillIconType.INFO,
        "🔒" to ChillIconType.LOCK,
        "🎯" to ChillIconType.TARGET,
        "♾️" to ChillIconType.INFINITY,
        "♾" to ChillIconType.INFINITY,
        "🥇" to ChillIconType.MEDAL_GOLD,
        "🥈" to ChillIconType.MEDAL_SILVER,
        "🥉" to ChillIconType.MEDAL_BRONZE,
        "💎" to ChillIconType.GEM,
        "▣" to ChillIconType.GRID_BLOCKS,
        "⚪" to ChillIconType.ORB,
        "➤" to ChillIconType.ARROW_TILE,
        "🔥" to ChillIconType.FLAME,
        "🔢" to ChillIconType.NUMBERS,
        "🧱" to ChillIconType.TETRIS_BRICK,
        "🎁" to ChillIconType.GIFT,
        "🔀" to ChillIconType.SHUFFLE,
        "🎉" to ChillIconType.SPARKLES,
        "💣" to ChillIconType.BOMB,
        "❄️" to ChillIconType.SNOWFLAKE,
        "❄" to ChillIconType.SNOWFLAKE,
        "⬆️" to ChillIconType.DOUBLE_UP,
        "⬆" to ChillIconType.DOUBLE_UP,
        "🧹" to ChillIconType.BROOM,
        "🛡️" to ChillIconType.STOP_SHIELD,
        "🛡" to ChillIconType.STOP_SHIELD,
        "⚔️" to ChillIconType.DUEL_VS,
        "⚔" to ChillIconType.DUEL_VS,
        "📶" to ChillIconType.WIFI,
        "🛜" to ChillIconType.WIFI,
        "🔵" to ChillIconType.BLUETOOTH,
        "🌐" to ChillIconType.LANGUAGE,
        "👤" to ChillIconType.USER_EDIT,
        "🦊" to ChillIconType.FOX_ASSISTANT,
        "☁️" to ChillIconType.CLOUD,
        "☁" to ChillIconType.CLOUD
    )
    for ((prefix, iconType) in mapping) {
        if (trimmed == prefix) return iconType to ""
        if (trimmed.startsWith(prefix)) {
            val rest = trimmed.removePrefix(prefix).trimStart()
            return iconType to rest
        }
    }
    return null to raw
}

/**
 * Crisp custom vector arcade icon drawn on Compose Canvas.
 * Adapts stroke caps/joins automatically to Modern Cartoon 2D vs 8-Bit Retro!
 */
@Composable
fun ChillVectorIcon(
    type: ChillIconType,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color? = null,
    accent: Color? = null
) {
    val palette = LocalAppPalette.current
    val primary = tint ?: palette.textPrimary
    val accentCol = accent ?: palette.accentSage
    val cap = if (palette.isRetro) StrokeCap.Square else StrokeCap.Round
    val join = if (palette.isRetro) StrokeJoin.Miter else StrokeJoin.Round

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = minOf(w, h)
        val cx = w / 2f
        val cy = h / 2f
        val sw = (s * 0.125f).coerceIn(1.8f, 4.2f)
        val stroke = Stroke(width = sw, cap = cap, join = join)

        when (type) {
            ChillIconType.BACK -> {
                val p = Path().apply {
                    moveTo(cx + s * 0.30f, cy)
                    lineTo(cx - s * 0.26f, cy)
                    moveTo(cx - s * 0.02f, cy - s * 0.26f)
                    lineTo(cx - s * 0.28f, cy)
                    lineTo(cx - s * 0.02f, cy + s * 0.26f)
                }
                drawPath(p, color = primary, style = stroke)
            }

            ChillIconType.SETTINGS -> {
                val outerR = s * 0.38f
                val innerR = s * 0.27f
                val gearPath = Path()
                val teeth = 8
                for (i in 0 until teeth * 2) {
                    val rad = if (i % 2 == 0) outerR else innerR
                    val a = (i * PI / teeth)
                    val px = cx + rad * cos(a).toFloat()
                    val py = cy + rad * sin(a).toFloat()
                    if (i == 0) gearPath.moveTo(px, py) else gearPath.lineTo(px, py)
                }
                gearPath.close()
                drawPath(gearPath, color = primary.copy(alpha = 0.20f))
                drawPath(gearPath, color = primary, style = Stroke(width = sw * 0.92f, cap = cap, join = join))
                drawCircle(color = primary, radius = s * 0.12f, center = Offset(cx, cy), style = Stroke(width = sw * 0.85f))
            }

            ChillIconType.HOME -> {
                val roof = Path().apply {
                    moveTo(cx - s * 0.36f, cy - s * 0.02f)
                    lineTo(cx, cy - s * 0.34f)
                    lineTo(cx + s * 0.36f, cy - s * 0.02f)
                }
                val body = Path().apply {
                    moveTo(cx - s * 0.26f, cy - s * 0.06f)
                    lineTo(cx - s * 0.26f, cy + s * 0.32f)
                    lineTo(cx + s * 0.26f, cy + s * 0.32f)
                    lineTo(cx + s * 0.26f, cy - s * 0.06f)
                }
                drawPath(body, color = primary.copy(alpha = 0.16f))
                drawPath(body, color = primary, style = stroke)
                drawPath(roof, color = primary, style = stroke)
                drawRect(
                    color = accentCol,
                    topLeft = Offset(cx - s * 0.08f, cy + s * 0.10f),
                    size = Size(s * 0.16f, s * 0.22f)
                )
            }

            ChillIconType.UNDO -> {
                val arcRect = Rect(cx - s * 0.26f, cy - s * 0.14f, cx + s * 0.28f, cy + s * 0.32f)
                val p = Path().apply {
                    arcTo(arcRect, startAngleDegrees = 55f, sweepAngleDegrees = -215f, forceMoveTo = false)
                }
                drawPath(p, color = primary, style = stroke)
                val head = Path().apply {
                    moveTo(cx - s * 0.32f, cy - s * 0.22f)
                    lineTo(cx - s * 0.28f, cy - s * 0.02f)
                    lineTo(cx - s * 0.08f, cy - s * 0.06f)
                }
                drawPath(head, color = primary, style = stroke)
            }

            ChillIconType.RESTART -> {
                val r = s * 0.29f
                val rect = Rect(cx - r, cy - r, cx + r, cy + r)
                drawArc(
                    color = primary,
                    startAngle = -55f,
                    sweepAngle = 295f,
                    useCenter = false,
                    topLeft = rect.topLeft,
                    size = rect.size,
                    style = stroke
                )
                val head = Path().apply {
                    moveTo(cx + r * 0.42f, cy - r * 1.02f)
                    lineTo(cx + r * 0.88f, cy - r * 0.56f)
                    lineTo(cx + r * 0.30f, cy - r * 0.38f)
                }
                drawPath(head, color = primary, style = stroke)
            }

            ChillIconType.PAUSE -> {
                val barW = s * 0.17f
                val barH = s * 0.54f
                val cr = if (palette.isRetro) CornerRadius.Zero else CornerRadius(barW * 0.45f, barW * 0.45f)
                drawRoundRect(primary, Offset(cx - barW * 1.45f, cy - barH / 2f), Size(barW, barH), cr)
                drawRoundRect(primary, Offset(cx + barW * 0.45f, cy - barH / 2f), Size(barW, barH), cr)
            }

            ChillIconType.PLAY -> {
                val p = Path().apply {
                    moveTo(cx - s * 0.20f, cy - s * 0.30f)
                    lineTo(cx + s * 0.30f, cy)
                    lineTo(cx - s * 0.20f, cy + s * 0.30f)
                    close()
                }
                drawPath(p, color = accentCol)
                drawPath(p, color = primary, style = Stroke(width = sw * 0.85f, cap = cap, join = join))
            }

            ChillIconType.ROTATE_LEFT -> {
                val r = s * 0.28f
                drawArc(
                    color = primary,
                    startAngle = -140f,
                    sweepAngle = -265f,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2f, r * 2f),
                    style = stroke
                )
                val head = Path().apply {
                    moveTo(cx - r * 0.92f, cy - r * 0.96f)
                    lineTo(cx - r * 0.86f, cy - r * 0.36f)
                    lineTo(cx - r * 0.26f, cy - r * 0.46f)
                }
                drawPath(head, color = primary, style = stroke)
            }

            ChillIconType.ROTATE_RIGHT -> {
                val r = s * 0.28f
                drawArc(
                    color = primary,
                    startAngle = -40f,
                    sweepAngle = 265f,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2f, r * 2f),
                    style = stroke
                )
                val head = Path().apply {
                    moveTo(cx + r * 0.92f, cy - r * 0.96f)
                    lineTo(cx + r * 0.86f, cy - r * 0.36f)
                    lineTo(cx + r * 0.26f, cy - r * 0.46f)
                }
                drawPath(head, color = primary, style = stroke)
            }

            ChillIconType.HAMMER -> {
                // Chunky diagonal cartoon hammer
                val handleCol = Color(0xFFD98A4E)
                val headCol = palette.accentRose
                drawLine(
                    color = handleCol,
                    start = Offset(cx - s * 0.28f, cy + s * 0.30f),
                    end = Offset(cx + s * 0.08f, cy - s * 0.06f),
                    strokeWidth = sw * 1.55f,
                    cap = cap
                )
                drawLine(
                    color = primary,
                    start = Offset(cx - s * 0.28f, cy + s * 0.30f),
                    end = Offset(cx + s * 0.08f, cy - s * 0.06f),
                    strokeWidth = sw * 0.55f,
                    cap = cap
                )
                val headPath = Path().apply {
                    moveTo(cx - s * 0.08f, cy - s * 0.34f)
                    lineTo(cx + s * 0.34f, cy + s * 0.08f)
                    lineTo(cx + s * 0.16f, cy + s * 0.24f)
                    lineTo(cx - s * 0.24f, cy - s * 0.18f)
                    close()
                }
                drawPath(headPath, color = headCol)
                drawPath(headPath, color = primary, style = Stroke(width = sw * 0.8f, cap = cap, join = join))
            }

            ChillIconType.MOVE_STACK -> {
                val p = Path().apply {
                    moveTo(cx - s * 0.28f, cy + s * 0.24f)
                    quadraticTo(cx - s * 0.24f, cy - s * 0.22f, cx + s * 0.26f, cy - s * 0.14f)
                    moveTo(cx + s * 0.06f, cy - s * 0.30f)
                    lineTo(cx + s * 0.28f, cy - s * 0.14f)
                    lineTo(cx + s * 0.08f, cy + s * 0.06f)
                }
                drawPath(p, color = palette.accentBlue, style = Stroke(width = sw * 1.25f, cap = cap, join = join))
                drawCircle(color = accentCol, radius = s * 0.12f, center = Offset(cx - s * 0.28f, cy + s * 0.24f))
                drawCircle(color = primary, radius = s * 0.12f, center = Offset(cx - s * 0.28f, cy + s * 0.24f), style = Stroke(width = sw * 0.65f))
            }

            ChillIconType.REFRESH_TRAY -> {
                val r = s * 0.28f
                val col = palette.accentBlue
                drawArc(col, -35f, 145f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(sw * 1.1f, cap = cap))
                drawArc(accentCol, 145f, 145f, false, Offset(cx - r, cy - r), Size(r * 2f, r * 2f), style = Stroke(sw * 1.1f, cap = cap))
                drawCircle(Color(0xFFFFD54F), radius = s * 0.11f, center = Offset(cx, cy))
            }

            ChillIconType.TROPHY -> {
                val gold = Color(0xFFFFC933)
                val cup = Path().apply {
                    moveTo(cx - s * 0.24f, cy - s * 0.30f)
                    lineTo(cx + s * 0.24f, cy - s * 0.30f)
                    lineTo(cx + s * 0.18f, cy + s * 0.04f)
                    quadraticTo(cx, cy + s * 0.16f, cx - s * 0.18f, cy + s * 0.04f)
                    close()
                }
                drawPath(cup, color = gold)
                drawPath(cup, color = primary, style = Stroke(width = sw * 0.78f, cap = cap, join = join))
                // Handles
                drawArc(primary, 90f, 180f, false, Offset(cx - s * 0.36f, cy - s * 0.24f), Size(s * 0.18f, s * 0.22f), style = Stroke(sw * 0.72f, cap = cap))
                drawArc(primary, -90f, 180f, false, Offset(cx + s * 0.18f, cy - s * 0.24f), Size(s * 0.18f, s * 0.22f), style = Stroke(sw * 0.72f, cap = cap))
                // Stem & base
                drawLine(primary, Offset(cx, cy + s * 0.11f), Offset(cx, cy + s * 0.28f), strokeWidth = sw * 1.0f, cap = cap)
                drawLine(primary, Offset(cx - s * 0.20f, cy + s * 0.30f), Offset(cx + s * 0.20f, cy + s * 0.30f), strokeWidth = sw * 1.1f, cap = cap)
            }

            ChillIconType.STAR -> {
                val gold = Color(0xFFFFCA28)
                val p = Path()
                val outer = s * 0.39f
                val inner = s * 0.18f
                for (i in 0 until 10) {
                    val r = if (i % 2 == 0) outer else inner
                    val a = (i * 36.0 - 90.0) * PI / 180.0
                    val px = cx + r * cos(a).toFloat()
                    val py = cy + r * sin(a).toFloat()
                    if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                }
                p.close()
                drawPath(p, color = gold)
                drawPath(p, color = primary, style = Stroke(width = sw * 0.75f, cap = cap, join = join))
            }

            ChillIconType.BULB -> {
                val glow = Color(0xFFFFD94A)
                drawCircle(color = glow, radius = s * 0.25f, center = Offset(cx, cy - s * 0.08f))
                drawCircle(color = primary, radius = s * 0.25f, center = Offset(cx, cy - s * 0.08f), style = Stroke(sw * 0.85f))
                drawLine(primary, Offset(cx - s * 0.11f, cy + s * 0.22f), Offset(cx + s * 0.11f, cy + s * 0.22f), strokeWidth = sw * 0.9f, cap = cap)
                drawLine(primary, Offset(cx - s * 0.08f, cy + s * 0.33f), Offset(cx + s * 0.08f, cy + s * 0.33f), strokeWidth = sw * 0.9f, cap = cap)
            }

            ChillIconType.TUBE_PLUS -> {
                val tubeW = s * 0.30f
                val tubeH = s * 0.62f
                val left = cx - s * 0.26f
                val top = cy - tubeH / 2f
                val cr = CornerRadius(tubeW * 0.5f, tubeW * 0.5f)
                drawRoundRect(palette.accentBlue.copy(alpha = 0.75f), Offset(left, top + tubeH * 0.42f), Size(tubeW, tubeH * 0.58f), cr)
                drawRoundRect(primary, Offset(left, top), Size(tubeW, tubeH), cr, style = Stroke(sw * 0.82f))
                // Small plus on right
                val px = cx + s * 0.22f
                val py = cy
                drawLine(accentCol, Offset(px - s * 0.13f, py), Offset(px + s * 0.13f, py), strokeWidth = sw * 1.0f, cap = cap)
                drawLine(accentCol, Offset(px, py - s * 0.13f), Offset(px, py + s * 0.13f), strokeWidth = sw * 1.0f, cap = cap)
            }

            ChillIconType.SOUND -> {
                val spk = Path().apply {
                    moveTo(cx - s * 0.32f, cy - s * 0.12f)
                    lineTo(cx - s * 0.14f, cy - s * 0.12f)
                    lineTo(cx + s * 0.04f, cy - s * 0.28f)
                    lineTo(cx + s * 0.04f, cy + s * 0.28f)
                    lineTo(cx - s * 0.14f, cy + s * 0.12f)
                    lineTo(cx - s * 0.32f, cy + s * 0.12f)
                    close()
                }
                drawPath(spk, color = accentCol.copy(alpha = 0.45f))
                drawPath(spk, color = primary, style = Stroke(sw * 0.82f, cap = cap, join = join))
                drawArc(primary, -45f, 90f, false, Offset(cx + s * 0.04f, cy - s * 0.18f), Size(s * 0.22f, s * 0.36f), style = Stroke(sw * 0.80f, cap = cap))
                drawArc(primary, -50f, 100f, false, Offset(cx + s * 0.12f, cy - s * 0.28f), Size(s * 0.26f, s * 0.56f), style = Stroke(sw * 0.80f, cap = cap))
            }

            ChillIconType.MUSIC -> {
                val leftStemX = cx - s * 0.12f
                val rightStemX = cx + s * 0.24f
                drawLine(primary, Offset(leftStemX, cy + s * 0.18f), Offset(leftStemX, cy - s * 0.24f), strokeWidth = sw * 0.88f, cap = cap)
                drawLine(primary, Offset(rightStemX, cy + s * 0.12f), Offset(rightStemX, cy - s * 0.30f), strokeWidth = sw * 0.88f, cap = cap)
                drawLine(accentCol, Offset(leftStemX, cy - s * 0.24f), Offset(rightStemX, cy - s * 0.30f), strokeWidth = sw * 1.45f, cap = cap)
                drawLine(primary, Offset(leftStemX, cy - s * 0.24f), Offset(rightStemX, cy - s * 0.30f), strokeWidth = sw * 0.55f, cap = cap)
                drawCircle(accentCol, radius = s * 0.12f, center = Offset(leftStemX - s * 0.08f, cy + s * 0.20f))
                drawCircle(primary, radius = s * 0.12f, center = Offset(leftStemX - s * 0.08f, cy + s * 0.20f), style = Stroke(sw * 0.65f))
                drawCircle(accentCol, radius = s * 0.12f, center = Offset(rightStemX - s * 0.08f, cy + s * 0.14f))
                drawCircle(primary, radius = s * 0.12f, center = Offset(rightStemX - s * 0.08f, cy + s * 0.14f), style = Stroke(sw * 0.65f))
            }

            ChillIconType.NEXT_TRACK -> {
                val tri = Path().apply {
                    moveTo(cx - s * 0.28f, cy - s * 0.26f)
                    lineTo(cx + s * 0.10f, cy)
                    lineTo(cx - s * 0.28f, cy + s * 0.26f)
                    close()
                }
                drawPath(tri, color = accentCol)
                drawPath(tri, color = primary, style = Stroke(sw * 0.80f, cap = cap, join = join))
                drawLine(primary, Offset(cx + s * 0.24f, cy - s * 0.25f), Offset(cx + s * 0.24f, cy + s * 0.25f), strokeWidth = sw * 1.15f, cap = cap)
            }

            ChillIconType.HAPTIC -> {
                val pw = s * 0.36f
                val ph = s * 0.62f
                drawRoundRect(accentCol.copy(alpha = 0.28f), Offset(cx - pw / 2f, cy - ph / 2f), Size(pw, ph), CornerRadius(s * 0.08f, s * 0.08f))
                drawRoundRect(primary, Offset(cx - pw / 2f, cy - ph / 2f), Size(pw, ph), CornerRadius(s * 0.08f, s * 0.08f), style = Stroke(sw * 0.82f))
                drawLine(primary, Offset(cx - s * 0.34f, cy - s * 0.16f), Offset(cx - s * 0.34f, cy + s * 0.16f), strokeWidth = sw * 0.82f, cap = cap)
                drawLine(primary, Offset(cx + s * 0.34f, cy - s * 0.16f), Offset(cx + s * 0.34f, cy + s * 0.16f), strokeWidth = sw * 0.82f, cap = cap)
            }

            ChillIconType.SPARKLES -> {
                drawCuteSparkle(Offset(cx - s * 0.08f, cy + s * 0.02f), s * 0.30f, Color(0xFFFFCA28), palette.isRetro)
                drawCuteSparkle(Offset(cx + s * 0.24f, cy - s * 0.22f), s * 0.15f, palette.accentBlue, palette.isRetro)
            }

            ChillIconType.TABLET -> {
                val tw = s * 0.72f
                val th = s * 0.52f
                drawRoundRect(accentCol.copy(alpha = 0.22f), Offset(cx - tw / 2f, cy - th / 2f), Size(tw, th), CornerRadius(s * 0.09f, s * 0.09f))
                drawRoundRect(primary, Offset(cx - tw / 2f, cy - th / 2f), Size(tw, th), CornerRadius(s * 0.09f, s * 0.09f), style = Stroke(sw * 0.82f))
                drawCircle(primary, radius = s * 0.05f, center = Offset(cx + tw * 0.36f, cy))
            }

            ChillIconType.BOLT -> {
                val p = Path().apply {
                    moveTo(cx + s * 0.06f, cy - s * 0.36f)
                    lineTo(cx - s * 0.22f, cy + s * 0.04f)
                    lineTo(cx + s * 0.02f, cy + s * 0.04f)
                    lineTo(cx - s * 0.08f, cy + s * 0.36f)
                    lineTo(cx + s * 0.24f, cy - s * 0.04f)
                    lineTo(cx, cy - s * 0.04f)
                    close()
                }
                drawPath(p, color = Color(0xFFFFCA28))
                drawPath(p, color = primary, style = Stroke(sw * 0.75f, cap = cap, join = join))
            }

            ChillIconType.STYLE_RETRO -> {
                // Crisp 8-bit pixel invader icon
                val u = s * 0.11f
                val col = accentCol
                drawRect(col, Offset(cx - u * 3f, cy - u * 1.5f), Size(u * 6f, u * 3f))
                drawRect(col, Offset(cx - u * 2f, cy - u * 2.6f), Size(u * 1.2f, u * 1.2f))
                drawRect(col, Offset(cx + u * 0.8f, cy - u * 2.6f), Size(u * 1.2f, u * 1.2f))
                drawRect(col, Offset(cx - u * 3.8f, cy - u * 0.2f), Size(u * 1.2f, u * 2.2f))
                drawRect(col, Offset(cx + u * 2.6f, cy - u * 0.2f), Size(u * 1.2f, u * 2.2f))
                drawRect(primary, Offset(cx - u * 1.8f, cy - u * 0.6f), Size(u * 1.1f, u * 1.1f))
                drawRect(primary, Offset(cx + u * 0.7f, cy - u * 0.6f), Size(u * 1.1f, u * 1.1f))
            }

            ChillIconType.STYLE_ARCADE16 -> {
                // Classic 16-bit SNES gamepad silhouette with golden D-pad & colorful 4-button cluster!
                val bw = s * 0.84f
                val bh = s * 0.54f
                val bx = cx - bw / 2f
                val by = cy - bh / 2f
                val cr = CornerRadius(bh * 0.38f, bh * 0.38f)
                drawRoundRect(palette.surfaceAlt, Offset(bx, by), Size(bw, bh), cr)
                drawRoundRect(primary, Offset(bx, by), Size(bw, bh), cr, style = Stroke(sw * 0.9f))
                // D-pad on left
                val dx = cx - bw * 0.24f
                val arm = s * 0.12f
                val th = s * 0.055f
                drawRect(primary, Offset(dx - th / 2f, cy - arm), Size(th, arm * 2f))
                drawRect(primary, Offset(dx - arm, cy - th / 2f), Size(arm * 2f, th))
                // 4 SNES jewel buttons on right
                val rx = cx + bw * 0.22f
                val br = s * 0.062f
                val off = s * 0.095f
                drawCircle(Color(0xFF42C47F), br, Offset(rx, cy - off))
                drawCircle(Color(0xFFFFD84D), br, Offset(rx - off, cy))
                drawCircle(Color(0xFF42A5F5), br, Offset(rx + off, cy))
                drawCircle(Color(0xFFEF5350), br, Offset(rx, cy + off))
            }

            ChillIconType.STYLE_LOWPOLY -> {
                // Crisp faceted isometric Low-Poly 3D cube with 3 distinct sunlit/shaded faces!
                val r = s * 0.40f
                val topY = cy - r
                val midTopY = cy - r * 0.42f
                val midBotY = cy + r * 0.42f
                val botY = cy + r
                val lx = cx - r * 0.84f
                val rx = cx + r * 0.84f
                val topFace = Path().apply {
                    moveTo(cx, topY); lineTo(rx, midTopY); lineTo(cx, cy + r * 0.02f); lineTo(lx, midTopY); close()
                }
                val leftFace = Path().apply {
                    moveTo(lx, midTopY); lineTo(cx, cy + r * 0.02f); lineTo(cx, botY); lineTo(lx, midBotY); close()
                }
                val rightFace = Path().apply {
                    moveTo(rx, midTopY); lineTo(cx, cy + r * 0.02f); lineTo(cx, botY); lineTo(rx, midBotY); close()
                }
                drawPath(topFace, Color(0xFF82E9A8))
                drawPath(leftFace, Color(0xFF42B875))
                drawPath(rightFace, Color(0xFF237A4B))
                drawPath(topFace, primary, style = Stroke(sw * 0.72f, join = StrokeJoin.Miter))
                drawPath(leftFace, primary, style = Stroke(sw * 0.72f, join = StrokeJoin.Miter))
                drawPath(rightFace, primary, style = Stroke(sw * 0.72f, join = StrokeJoin.Miter))
            }

            ChillIconType.STYLE_CARTOON -> {
                // Juicy 3-color paint palette / gem icon
                drawCircle(palette.accentBlue, radius = s * 0.19f, center = Offset(cx - s * 0.14f, cy + s * 0.12f))
                drawCircle(palette.accentRose, radius = s * 0.19f, center = Offset(cx + s * 0.14f, cy + s * 0.12f))
                drawCircle(Color(0xFFFFD54F), radius = s * 0.19f, center = Offset(cx, cy - s * 0.14f))
                drawCircle(primary, radius = s * 0.19f, center = Offset(cx, cy - s * 0.14f), style = Stroke(sw * 0.65f))
            }

            ChillIconType.HELP -> {
                drawCircle(accentCol.copy(alpha = 0.22f), radius = s * 0.36f, center = Offset(cx, cy))
                drawCircle(primary, radius = s * 0.36f, center = Offset(cx, cy), style = Stroke(sw * 0.82f))
                val q = Path().apply {
                    moveTo(cx - s * 0.10f, cy - s * 0.12f)
                    quadraticTo(cx - s * 0.10f, cy - s * 0.22f, cx, cy - s * 0.22f)
                    quadraticTo(cx + s * 0.11f, cy - s * 0.22f, cx + s * 0.11f, cy - s * 0.10f)
                    quadraticTo(cx + s * 0.11f, cy - s * 0.02f, cx, cy + s * 0.04f)
                    lineTo(cx, cy + s * 0.08f)
                }
                drawPath(q, color = primary, style = Stroke(sw * 0.82f, cap = cap, join = join))
                drawCircle(primary, radius = sw * 0.55f, center = Offset(cx, cy + s * 0.20f))
            }

            ChillIconType.INFO -> {
                drawCircle(palette.accentBlue.copy(alpha = 0.22f), radius = s * 0.36f, center = Offset(cx, cy))
                drawCircle(primary, radius = s * 0.36f, center = Offset(cx, cy), style = Stroke(sw * 0.82f))
                drawCircle(primary, radius = sw * 0.55f, center = Offset(cx, cy - s * 0.17f))
                drawLine(primary, Offset(cx, cy - s * 0.02f), Offset(cx, cy + s * 0.20f), strokeWidth = sw * 0.90f, cap = cap)
            }

            ChillIconType.LOCK -> {
                val bw = s * 0.52f
                val bh = s * 0.40f
                drawArc(primary, 180f, 180f, false, Offset(cx - s * 0.16f, cy - s * 0.36f), Size(s * 0.32f, s * 0.34f), style = Stroke(sw * 0.9f, cap = cap))
                drawRoundRect(primary.copy(alpha = 0.22f), Offset(cx - bw / 2f, cy - s * 0.06f), Size(bw, bh), CornerRadius(s * 0.09f, s * 0.09f))
                drawRoundRect(primary, Offset(cx - bw / 2f, cy - s * 0.06f), Size(bw, bh), CornerRadius(s * 0.09f, s * 0.09f), style = Stroke(sw * 0.85f))
            }

            ChillIconType.TARGET -> {
                drawCircle(palette.accentRose, radius = s * 0.36f, center = Offset(cx, cy))
                drawCircle(Color.White, radius = s * 0.24f, center = Offset(cx, cy))
                drawCircle(palette.accentRose, radius = s * 0.13f, center = Offset(cx, cy))
                drawCircle(primary, radius = s * 0.36f, center = Offset(cx, cy), style = Stroke(sw * 0.72f))
            }

            ChillIconType.INFINITY -> {
                val r = s * 0.20f
                drawCircle(palette.accentBlue, radius = r, center = Offset(cx - r * 0.92f, cy), style = Stroke(sw * 1.15f))
                drawCircle(palette.accentBlue, radius = r, center = Offset(cx + r * 0.92f, cy), style = Stroke(sw * 1.15f))
            }

            ChillIconType.MEDAL_GOLD, ChillIconType.MEDAL_SILVER, ChillIconType.MEDAL_BRONZE -> {
                val medalCol = when (type) {
                    ChillIconType.MEDAL_GOLD -> Color(0xFFFFCA28)
                    ChillIconType.MEDAL_SILVER -> Color(0xFFC8D2E0)
                    else -> Color(0xFFDF8D52)
                }
                // Ribbon V at top
                val rib = Path().apply {
                    moveTo(cx - s * 0.22f, cy - s * 0.36f)
                    lineTo(cx, cy - s * 0.04f)
                    lineTo(cx + s * 0.22f, cy - s * 0.36f)
                }
                drawPath(rib, color = palette.accentRose, style = Stroke(sw * 1.15f, cap = cap, join = join))
                // Medal disc
                drawCircle(color = medalCol, radius = s * 0.26f, center = Offset(cx, cy + s * 0.12f))
                drawCircle(color = primary, radius = s * 0.26f, center = Offset(cx, cy + s * 0.12f), style = Stroke(sw * 0.78f))
                drawCircle(color = Color.White.copy(alpha = 0.55f), radius = s * 0.08f, center = Offset(cx - s * 0.08f, cy + s * 0.04f))
            }

            ChillIconType.GEM -> {
                val p = Path().apply {
                    moveTo(cx, cy - s * 0.36f)
                    lineTo(cx + s * 0.34f, cy)
                    lineTo(cx, cy + s * 0.36f)
                    lineTo(cx - s * 0.34f, cy)
                    close()
                }
                drawPath(p, color = palette.accentRose)
                drawPath(p, color = primary, style = Stroke(sw * 0.78f, cap = cap, join = join))
                drawCircle(Color.White.copy(alpha = 0.65f), radius = s * 0.07f, center = Offset(cx - s * 0.08f, cy - s * 0.10f))
            }

            ChillIconType.GRID_BLOCKS -> {
                val u = s * 0.27f
                val gap = s * 0.08f
                val cr = if (palette.isRetro) CornerRadius.Zero else CornerRadius(u * 0.28f, u * 0.28f)
                val ox = cx - u - gap / 2f
                val oy = cy - u - gap / 2f
                drawRoundRect(palette.accentBlue, Offset(ox, oy), Size(u, u), cr)
                drawRoundRect(palette.accentSage, Offset(ox + u + gap, oy), Size(u, u), cr)
                drawRoundRect(palette.accentRose, Offset(ox, oy + u + gap), Size(u, u), cr)
                drawRoundRect(Color(0xFFFFCA28), Offset(ox + u + gap, oy + u + gap), Size(u, u), cr)
                drawRoundRect(primary, Offset(ox, oy), Size(u, u), cr, style = Stroke(sw * 0.55f))
                drawRoundRect(primary, Offset(ox + u + gap, oy), Size(u, u), cr, style = Stroke(sw * 0.55f))
                drawRoundRect(primary, Offset(ox, oy + u + gap), Size(u, u), cr, style = Stroke(sw * 0.55f))
                drawRoundRect(primary, Offset(ox + u + gap, oy + u + gap), Size(u, u), cr, style = Stroke(sw * 0.55f))
            }

            ChillIconType.ORB -> {
                val r = s * 0.32f
                drawCircle(palette.accentBlue, radius = r, center = Offset(cx, cy))
                drawCircle(Color.White.copy(alpha = 0.62f), radius = r * 0.30f, center = Offset(cx - r * 0.30f, cy - r * 0.30f))
                drawCircle(primary, radius = r, center = Offset(cx, cy), style = Stroke(sw * 0.80f))
            }

            ChillIconType.ARROW_TILE -> {
                val boxS = s * 0.68f
                val cr = if (palette.isRetro) CornerRadius.Zero else CornerRadius(s * 0.16f, s * 0.16f)
                drawRoundRect(Color(0xFFFF9F5A), Offset(cx - boxS / 2f, cy - boxS / 2f), Size(boxS, boxS), cr)
                drawRoundRect(primary, Offset(cx - boxS / 2f, cy - boxS / 2f), Size(boxS, boxS), cr, style = Stroke(sw * 0.72f))
                val arr = Path().apply {
                    moveTo(cx - s * 0.16f, cy)
                    lineTo(cx + s * 0.16f, cy)
                    moveTo(cx + s * 0.04f, cy - s * 0.14f)
                    lineTo(cx + s * 0.18f, cy)
                    lineTo(cx + s * 0.04f, cy + s * 0.14f)
                }
                drawPath(arr, color = primary, style = Stroke(sw * 0.82f, cap = cap, join = join))
            }

            ChillIconType.FLAME -> {
                val flame = Path().apply {
                    moveTo(cx, cy - s * 0.36f)
                    quadraticTo(cx + s * 0.34f, cy - s * 0.04f, cx + s * 0.22f, cy + s * 0.24f)
                    quadraticTo(cx, cy + s * 0.40f, cx - s * 0.22f, cy + s * 0.24f)
                    quadraticTo(cx - s * 0.34f, cy - s * 0.04f, cx, cy - s * 0.36f)
                    close()
                }
                drawPath(flame, color = Color(0xFFFF6B35))
                drawCircle(Color(0xFFFFDF40), radius = s * 0.13f, center = Offset(cx, cy + s * 0.12f))
                drawPath(flame, color = primary, style = Stroke(sw * 0.72f, cap = cap, join = join))
            }

            ChillIconType.NUMBERS -> {
                val boxS = s * 0.68f
                val cr = if (palette.isRetro) CornerRadius.Zero else CornerRadius(s * 0.16f, s * 0.16f)
                drawRoundRect(Color(0xFFC084FC), Offset(cx - boxS / 2f, cy - boxS / 2f), Size(boxS, boxS), cr)
                drawRoundRect(primary, Offset(cx - boxS / 2f, cy - boxS / 2f), Size(boxS, boxS), cr, style = Stroke(sw * 0.75f))
                // Crisp "2" glyph strokes
                val g = Path().apply {
                    moveTo(cx - s * 0.12f, cy - s * 0.12f)
                    quadraticTo(cx, cy - s * 0.24f, cx + s * 0.12f, cy - s * 0.10f)
                    lineTo(cx - s * 0.12f, cy + s * 0.16f)
                    lineTo(cx + s * 0.14f, cy + s * 0.16f)
                }
                drawPath(g, color = Color.White, style = Stroke(sw * 0.85f, cap = cap, join = join))
            }

            ChillIconType.TETRIS_BRICK -> {
                val u = s * 0.22f
                val cr = if (palette.isRetro) CornerRadius.Zero else CornerRadius(u * 0.22f, u * 0.22f)
                val col = Color(0xFF4FDAD3)
                val pts = listOf(0 to -1, -1 to 0, 0 to 0, 1 to 0)
                for ((gx, gy) in pts) {
                    val x = cx + gx * u - u / 2f
                    val y = cy + gy * u - u / 2f + u * 0.4f
                    drawRoundRect(col, Offset(x, y), Size(u, u), cr)
                    drawRoundRect(primary, Offset(x, y), Size(u, u), cr, style = Stroke(sw * 0.55f))
                }
            }

            ChillIconType.GIFT -> {
                val bw = s * 0.62f
                val bh = s * 0.48f
                val cr = if (palette.isRetro) CornerRadius.Zero else CornerRadius(s * 0.10f, s * 0.10f)
                drawRoundRect(palette.accentRose, Offset(cx - bw / 2f, cy - s * 0.08f), Size(bw, bh), cr)
                drawRect(Color(0xFFFFD60A), Offset(cx - s * 0.07f, cy - s * 0.08f), Size(s * 0.14f, bh))
                drawRoundRect(primary, Offset(cx - bw / 2f, cy - s * 0.08f), Size(bw, bh), cr, style = Stroke(sw * 0.72f))
                drawCircle(Color(0xFFFFD60A), radius = s * 0.10f, center = Offset(cx - s * 0.10f, cy - s * 0.18f), style = Stroke(sw * 0.75f))
                drawCircle(Color(0xFFFFD60A), radius = s * 0.10f, center = Offset(cx + s * 0.10f, cy - s * 0.18f), style = Stroke(sw * 0.75f))
            }

            ChillIconType.SHUFFLE -> {
                val p = Path().apply {
                    moveTo(cx - s * 0.30f, cy - s * 0.18f)
                    lineTo(cx - s * 0.08f, cy - s * 0.18f)
                    lineTo(cx + s * 0.12f, cy + s * 0.18f)
                    lineTo(cx + s * 0.30f, cy + s * 0.18f)
                    moveTo(cx - s * 0.30f, cy + s * 0.18f)
                    lineTo(cx - s * 0.08f, cy + s * 0.18f)
                    lineTo(cx + s * 0.12f, cy - s * 0.18f)
                    lineTo(cx + s * 0.30f, cy - s * 0.18f)
                }
                drawPath(p, color = primary, style = Stroke(sw * 0.85f, cap = cap, join = join))
            }

            ChillIconType.BOMB -> {
                val bodyCenter = Offset(cx - s * 0.04f, cy + s * 0.09f)
                val br = s * 0.28f
                drawCircle(color = Color(0xFF334155), radius = br, center = bodyCenter)
                drawCircle(color = Color.White.copy(alpha = 0.48f), radius = br * 0.28f, center = Offset(bodyCenter.x - br * 0.32f, bodyCenter.y - br * 0.32f))
                drawCircle(color = primary, radius = br, center = bodyCenter, style = Stroke(sw * 0.80f))
                // Fuse
                val fuse = Path().apply {
                    moveTo(cx + s * 0.08f, cy - s * 0.16f)
                    quadraticTo(cx + s * 0.18f, cy - s * 0.34f, cx + s * 0.30f, cy - s * 0.28f)
                }
                drawPath(fuse, color = primary, style = Stroke(sw * 0.78f, cap = cap))
                drawCuteSparkle(Offset(cx + s * 0.31f, cy - s * 0.28f), s * 0.14f, Color(0xFFFFCA28), palette.isRetro)
            }

            ChillIconType.SNOWFLAKE -> {
                val r = s * 0.34f
                val ice = Color(0xFF38BDF8)
                for (i in 0 until 3) {
                    val a = (i * 60.0) * PI / 180.0
                    val dx = cos(a).toFloat() * r
                    val dy = sin(a).toFloat() * r
                    drawLine(ice, Offset(cx - dx, cy - dy), Offset(cx + dx, cy + dy), strokeWidth = sw * 0.95f, cap = cap)
                }
                drawCircle(Color.White, radius = s * 0.10f, center = Offset(cx, cy))
                drawCircle(primary, radius = s * 0.10f, center = Offset(cx, cy), style = Stroke(sw * 0.55f))
            }

            ChillIconType.DOUBLE_UP -> {
                val col = accentCol
                val p1 = Path().apply {
                    moveTo(cx - s * 0.26f, cy + s * 0.02f)
                    lineTo(cx, cy - s * 0.26f)
                    lineTo(cx + s * 0.26f, cy + s * 0.02f)
                }
                val p2 = Path().apply {
                    moveTo(cx - s * 0.26f, cy + s * 0.28f)
                    lineTo(cx, cy)
                    lineTo(cx + s * 0.26f, cy + s * 0.28f)
                }
                drawPath(p1, color = col, style = Stroke(sw * 1.15f, cap = cap, join = join))
                drawPath(p2, color = primary, style = Stroke(sw * 1.05f, cap = cap, join = join))
            }

            ChillIconType.BROOM -> {
                val handleCol = Color(0xFFD98A4E)
                val bristlesCol = Color(0xFFFFCA28)
                drawLine(handleCol, Offset(cx + s * 0.28f, cy - s * 0.32f), Offset(cx - s * 0.02f, cy + s * 0.02f), strokeWidth = sw * 1.1f, cap = cap)
                val head = Path().apply {
                    moveTo(cx - s * 0.14f, cy - s * 0.04f)
                    lineTo(cx + s * 0.12f, cy + s * 0.10f)
                    lineTo(cx - s * 0.06f, cy + s * 0.36f)
                    lineTo(cx - s * 0.34f, cy + s * 0.20f)
                    close()
                }
                drawPath(head, color = bristlesCol)
                drawPath(head, color = primary, style = Stroke(sw * 0.78f, cap = cap, join = join))
            }

            ChillIconType.LINE_ZAP -> {
                val barCol = Color(0xFFFFCA28)
                drawLine(barCol, Offset(cx - s * 0.36f, cy), Offset(cx + s * 0.36f, cy), strokeWidth = sw * 1.55f, cap = cap)
                drawLine(primary, Offset(cx - s * 0.34f, cy), Offset(cx + s * 0.34f, cy), strokeWidth = sw * 0.50f, cap = cap)
                drawCuteSparkle(Offset(cx, cy), s * 0.22f, Color(0xFFFF6B35), palette.isRetro)
            }

            ChillIconType.STOP_SHIELD -> {
                val shield = Path().apply {
                    moveTo(cx, cy - s * 0.36f)
                    lineTo(cx + s * 0.30f, cy - s * 0.22f)
                    lineTo(cx + s * 0.26f, cy + s * 0.10f)
                    quadraticTo(cx, cy + s * 0.36f, cx, cy + s * 0.36f)
                    quadraticTo(cx, cy + s * 0.36f, cx - s * 0.26f, cy + s * 0.10f)
                    lineTo(cx - s * 0.30f, cy - s * 0.22f)
                    close()
                }
                drawPath(shield, color = palette.accentBlue.copy(alpha = 0.38f))
                drawPath(shield, color = primary, style = Stroke(sw * 0.85f, cap = cap, join = join))
                drawLine(palette.accentRose, Offset(cx - s * 0.14f, cy), Offset(cx + s * 0.14f, cy), strokeWidth = sw * 1.1f, cap = cap)
            }

            ChillIconType.DUEL_VS -> {
                drawLine(accentCol, Offset(cx - s * 0.28f, cy - s * 0.28f), Offset(cx + s * 0.28f, cy + s * 0.28f), strokeWidth = sw * 1.15f, cap = cap)
                drawLine(palette.accentBlue, Offset(cx + s * 0.28f, cy - s * 0.28f), Offset(cx - s * 0.28f, cy + s * 0.28f), strokeWidth = sw * 1.15f, cap = cap)
                drawLine(primary, Offset(cx - s * 0.28f, cy + s * 0.12f), Offset(cx - s * 0.12f, cy + s * 0.28f), strokeWidth = sw * 1.0f, cap = cap)
                drawLine(primary, Offset(cx + s * 0.28f, cy + s * 0.12f), Offset(cx + s * 0.12f, cy + s * 0.28f), strokeWidth = sw * 1.0f, cap = cap)
                drawCircle(Color(0xFFFFCA28), radius = s * 0.10f, center = Offset(cx, cy))
                drawCircle(primary, radius = s * 0.10f, center = Offset(cx, cy), style = Stroke(sw * 0.55f))
            }

            ChillIconType.WIFI -> {
                val baseY = cy + s * 0.26f
                drawCircle(accentCol, radius = sw * 0.72f, center = Offset(cx, baseY))
                drawArc(primary, -135f, 90f, false, Offset(cx - s * 0.20f, baseY - s * 0.20f), Size(s * 0.40f, s * 0.40f), style = Stroke(sw * 0.90f, cap = cap))
                drawArc(accentCol, -135f, 90f, false, Offset(cx - s * 0.34f, baseY - s * 0.34f), Size(s * 0.68f, s * 0.68f), style = Stroke(sw * 0.90f, cap = cap))
                drawArc(primary, -135f, 90f, false, Offset(cx - s * 0.48f, baseY - s * 0.48f), Size(s * 0.96f, s * 0.96f), style = Stroke(sw * 0.85f, cap = cap))
            }

            ChillIconType.BLUETOOTH -> {
                val bt = Path().apply {
                    moveTo(cx - s * 0.18f, cy - s * 0.16f)
                    lineTo(cx + s * 0.18f, cy + s * 0.16f)
                    lineTo(cx, cy + s * 0.34f)
                    lineTo(cx, cy - s * 0.34f)
                    lineTo(cx + s * 0.18f, cy - s * 0.16f)
                    lineTo(cx - s * 0.18f, cy + s * 0.16f)
                }
                drawPath(bt, color = palette.accentBlue, style = Stroke(sw * 0.95f, cap = cap, join = join))
            }

            ChillIconType.LANGUAGE -> {
                val r = s * 0.35f
                drawCircle(palette.accentBlue.copy(alpha = 0.22f), radius = r, center = Offset(cx, cy))
                drawCircle(primary, radius = r, center = Offset(cx, cy), style = Stroke(sw * 0.80f))
                drawOval(primary, Offset(cx - r * 0.46f, cy - r), Size(r * 0.92f, r * 2f), style = Stroke(sw * 0.68f))
                drawLine(primary, Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = sw * 0.68f)
            }

            ChillIconType.USER_EDIT -> {
                drawCircle(accentCol.copy(alpha = 0.32f), radius = s * 0.16f, center = Offset(cx, cy - s * 0.18f))
                drawCircle(primary, radius = s * 0.16f, center = Offset(cx, cy - s * 0.18f), style = Stroke(sw * 0.80f))
                drawArc(primary, 180f, 180f, false, Offset(cx - s * 0.30f, cy + s * 0.04f), Size(s * 0.60f, s * 0.46f), style = Stroke(sw * 0.85f, cap = cap))
            }

            ChillIconType.FOX_ASSISTANT -> {
                // Cute stylized fox-head silhouette with ears & mask accent
                val head = Path().apply {
                    moveTo(cx - s * 0.32f, cy - s * 0.34f)
                    lineTo(cx - s * 0.10f, cy - s * 0.14f)
                    lineTo(cx + s * 0.10f, cy - s * 0.14f)
                    lineTo(cx + s * 0.32f, cy - s * 0.34f)
                    lineTo(cx + s * 0.34f, cy + s * 0.06f)
                    lineTo(cx, cy + s * 0.34f)
                    lineTo(cx - s * 0.34f, cy + s * 0.06f)
                    close()
                }
                drawPath(head, color = Color(0xFFF28482))
                drawPath(head, color = primary, style = Stroke(sw * 0.78f, cap = cap, join = join))
                // Purple superhero eye mask band
                drawLine(Color(0xFF6B3FA0), Offset(cx - s * 0.24f, cy - s * 0.02f), Offset(cx + s * 0.24f, cy - s * 0.02f), strokeWidth = sw * 1.4f, cap = cap)
                // Eyes & nose
                drawCircle(Color.White, radius = s * 0.055f, center = Offset(cx - s * 0.12f, cy - s * 0.02f))
                drawCircle(Color.White, radius = s * 0.055f, center = Offset(cx + s * 0.12f, cy - s * 0.02f))
                drawCircle(primary, radius = s * 0.055f, center = Offset(cx, cy + s * 0.18f))
            }

            ChillIconType.NETWORK_PLAY -> {
                // Crisp Multiplayer Network icon: two colored player silhouettes + glowing signal waves above
                val p1Col = if (palette.isHighContrast) accentCol else Color(0xFF38BDF8)
                val p2Col = if (palette.isHighContrast) Color(0xFFFFEA00) else Color(0xFFFFCA28)
                val waveCol = if (palette.isHighContrast) primary else palette.accentSage

                // Wireless network signal arcs at top center
                val waveCenterY = cy - s * 0.04f
                drawCircle(waveCol, radius = sw * 0.62f, center = Offset(cx, waveCenterY - s * 0.06f))
                drawArc(
                    color = waveCol,
                    startAngle = -138f,
                    sweepAngle = 96f,
                    useCenter = false,
                    topLeft = Offset(cx - s * 0.21f, waveCenterY - s * 0.25f),
                    size = Size(s * 0.42f, s * 0.42f),
                    style = Stroke(sw * 0.82f, cap = cap)
                )
                drawArc(
                    color = primary,
                    startAngle = -138f,
                    sweepAngle = 96f,
                    useCenter = false,
                    topLeft = Offset(cx - s * 0.34f, waveCenterY - s * 0.37f),
                    size = Size(s * 0.68f, s * 0.68f),
                    style = Stroke(sw * 0.78f, cap = cap)
                )

                // Left player (head + shoulders)
                val lx = cx - s * 0.22f
                val headY = cy + s * 0.06f
                val headR = s * 0.115f
                val bodyTop = cy + s * 0.20f
                val bodyW = s * 0.30f
                val bodyH = s * 0.18f
                val leftBody = Path().apply {
                    moveTo(lx - bodyW * 0.5f, bodyTop + bodyH)
                    quadraticTo(lx - bodyW * 0.5f, bodyTop, lx, bodyTop)
                    quadraticTo(lx + bodyW * 0.5f, bodyTop, lx + bodyW * 0.5f, bodyTop + bodyH)
                    close()
                }
                drawPath(leftBody, color = p1Col)
                drawPath(leftBody, color = primary, style = Stroke(sw * 0.68f, cap = cap, join = join))
                drawCircle(p1Col, radius = headR, center = Offset(lx, headY))
                drawCircle(primary, radius = headR, center = Offset(lx, headY), style = Stroke(sw * 0.68f))

                // Right player (head + shoulders)
                val rx = cx + s * 0.22f
                val rightBody = Path().apply {
                    moveTo(rx - bodyW * 0.5f, bodyTop + bodyH)
                    quadraticTo(rx - bodyW * 0.5f, bodyTop, rx, bodyTop)
                    quadraticTo(rx + bodyW * 0.5f, bodyTop, rx + bodyW * 0.5f, bodyTop + bodyH)
                    close()
                }
                drawPath(rightBody, color = p2Col)
                drawPath(rightBody, color = primary, style = Stroke(sw * 0.68f, cap = cap, join = join))
                drawCircle(p2Col, radius = headR, center = Offset(rx, headY))
                drawCircle(primary, radius = headR, center = Offset(rx, headY), style = Stroke(sw * 0.68f))
            }

            ChillIconType.CLOUD -> {
                // Crisp vector cloud for Google Drive backup
                val cloudFill = if (palette.isHighContrast) accentCol.copy(alpha = 0.25f) else palette.accentBlue.copy(alpha = 0.28f)
                val cloud = Path().apply {
                    moveTo(cx - s * 0.26f, cy + s * 0.22f)
                    lineTo(cx + s * 0.28f, cy + s * 0.22f)
                    cubicTo(
                        cx + s * 0.42f, cy + s * 0.22f,
                        cx + s * 0.42f, cy - s * 0.04f,
                        cx + s * 0.24f, cy - s * 0.05f
                    )
                    cubicTo(
                        cx + s * 0.22f, cy - s * 0.28f,
                        cx - s * 0.08f, cy - s * 0.30f,
                        cx - s * 0.14f, cy - s * 0.08f
                    )
                    cubicTo(
                        cx - s * 0.36f, cy - s * 0.08f,
                        cx - s * 0.40f, cy + s * 0.22f,
                        cx - s * 0.26f, cy + s * 0.22f
                    )
                    close()
                }
                drawPath(cloud, color = cloudFill)
                drawPath(cloud, color = primary, style = Stroke(sw * 0.82f, cap = cap, join = join))
            }
        }
    }
}

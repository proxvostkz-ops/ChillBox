package com.chill.box.core

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiPiece(
    val startXFrac: Float,
    val startYFrac: Float,
    val vx: Float,
    val vy: Float,
    val spinDegPerSec: Float,
    val widthDp: Float,
    val heightDp: Float,
    val swayPhase: Float,
    val isStar: Boolean,
    val color: Color
)

/**
 * Celebratory high-FPS confetti & golden star shower for victories and milestones.
 * LTPO-friendly: stops ticking cleanly after 2.6 seconds so idle power draw stays zero!
 */
@Composable
fun VictoryConfettiOverlay(
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    if (!active || !palette.areEffectsEnabled || palette.isHighContrast) return

    val confettiColors = remember {
        listOf(
            Color(0xFFFFD60A),
            Color(0xFF5AC972),
            Color(0xFFFF66A8),
            Color(0xFF3CA3FF),
            Color(0xFFFF8A38),
            Color(0xFFB86BFF),
            Color(0xFF2AE0D8)
        )
    }

    val count = palette.powerProfile.confetti
    val pieces = remember(active, count) {
        val rng = Random(System.nanoTime())
        List(count) { idx ->
            val fromLeft = idx % 2 == 0
            ConfettiPiece(
                startXFrac = if (fromLeft) rng.nextFloat() * 0.45f else 0.55f + rng.nextFloat() * 0.45f,
                startYFrac = -0.05f - rng.nextFloat() * 0.28f,
                vx = (rng.nextFloat() - 0.5f) * 140f,
                vy = 210f + rng.nextFloat() * 240f,
                spinDegPerSec = (rng.nextFloat() - 0.5f) * 420f,
                widthDp = 6f + rng.nextFloat() * 6f,
                heightDp = 9f + rng.nextFloat() * 9f,
                swayPhase = rng.nextFloat() * (2f * PI.toFloat()),
                isStar = idx % 5 == 0,
                color = confettiColors[idx % confettiColors.size]
            )
        }
    }

    var startNs by remember(active) { mutableLongStateOf(System.nanoTime()) }
    var nowNs by remember(active) { mutableLongStateOf(startNs) }

    LaunchedEffect(active) {
        startNs = System.nanoTime()
        val endNs = startNs + 2_600_000_000L
        while (true) {
            val t = withFrameNanos { vsync ->
                nowNs = vsync
                vsync
            }
            if (t >= endNs) break
            kotlinx.coroutines.delay(25L)
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val elapsedSec = ((nowNs - startNs) / 1_000_000_000f).coerceIn(0f, 2.6f)
        val fadeAlpha = if (elapsedSec > 1.9f) {
            (1f - (elapsedSec - 1.9f) / 0.7f).coerceIn(0f, 1f)
        } else {
            1f
        }
        if (fadeAlpha <= 0.01f) return@Canvas

        val w = size.width
        val h = size.height
        for (idx in 0 until count) {
            val p = pieces[idx]
            val sway = sin(elapsedSec * 4.5f + p.swayPhase) * 24f * density
            val x = p.startXFrac * w + p.vx * elapsedSec * 0.55f + sway
            val y = p.startYFrac * h + p.vy * elapsedSec * density * 0.58f + 70f * elapsedSec * elapsedSec * density
            if (y > h + 30f || y < -60f) continue
            val col = p.color.copy(alpha = fadeAlpha * 0.94f)
            if (p.isStar) {
                drawCuteSparkle(
                    center = Offset(x, y),
                    radius = p.widthDp * density * 0.85f,
                    color = col,
                    isRetro = palette.isRetro
                )
            } else {
                val pw = p.widthDp * density
                val ph = p.heightDp * density
                rotate(degrees = p.spinDegPerSec * elapsedSec, pivot = Offset(x, y)) {
                    drawRoundRect(
                        color = col,
                        topLeft = Offset(x - pw / 2f, y - ph / 2f),
                        size = Size(pw, ph),
                        cornerRadius = if (palette.isRetro) CornerRadius.Zero else CornerRadius(pw * 0.3f, pw * 0.3f)
                    )
                }
            }
        }
    }
}

/**
 * Draws an expanding studio shockwave ring + 6 outward-flying colored crystal shards/sparkles.
 * Pure functional Canvas primitive: zero allocations per frame!
 */
fun DrawScope.drawShockwaveBurst(
    center: Offset,
    baseRadius: Float,
    color: Color,
    progress: Float,
    isRetro: Boolean,
    shardCount: Int
) {
    val t = progress.coerceIn(0f, 1f)
    if (t >= 0.99f) return
    val ease = ChillMotion.easeOutCubic(t)
    val alpha = (1f - t) * (1f - t)

    // 1. Expanding luminous shockwave ring
    val ringR = baseRadius * (0.55f + ease * 1.15f)
    val ringW = (baseRadius * 0.16f * (1f - t)).coerceAtLeast(1.2f)
    if (isRetro) {
        drawRect(
            color = Color.White.copy(alpha = alpha * 0.82f),
            topLeft = Offset(center.x - ringR * 0.85f, center.y - ringR * 0.85f),
            size = Size(ringR * 1.70f, ringR * 1.70f),
            style = Stroke(width = ringW)
        )
    } else {
        drawCircle(
            color = Color.White.copy(alpha = alpha * 0.85f),
            radius = ringR,
            center = center,
            style = Stroke(width = ringW)
        )
    }

    // Crystal shards scale with the effective power profile.
    val dist = baseRadius * (0.45f + ease * 1.35f)
    val shardR = (baseRadius * 0.16f * (1f - t * 0.65f)).coerceAtLeast(1.8f)
    for (i in 0 until shardCount) {
        val angle = (i * (360.0 / shardCount) + 22.0) * PI / 180.0
        val sx = center.x + cos(angle).toFloat() * dist
        val sy = center.y + sin(angle).toFloat() * dist
        val shardCol = if (i % 2 == 0) color.copy(alpha = alpha) else Color.White.copy(alpha = alpha * 0.95f)
        if (isRetro) {
            drawRect(shardCol, Offset(sx - shardR, sy - shardR), Size(shardR * 2f, shardR * 2f))
        } else {
            drawCircle(shardCol, radius = shardR, center = Offset(sx, sy))
        }
    }
}

/**
 * Draws a juicy outlined floating score popup (e.g. "+120", "×3!") rising above the board.
 */
fun DrawScope.drawFloatingScorePopup(
    center: Offset,
    text: String,
    fillColor: Color,
    outlineColor: Color,
    progress: Float,
    baseTextSizePx: Float,
    textPaint: Paint
) {
    val t = progress.coerceIn(0f, 1f)
    if (t >= 0.99f) return
    val rise = ChillMotion.easeOutCubic(t) * baseTextSizePx * 1.65f
    val popScale = if (t < 0.24f) {
        0.55f + 0.55f * ChillMotion.easeOutBack((t / 0.24f).coerceIn(0f, 1f), overshoot = 1.4f)
    } else {
        1.0f
    }
    val alpha = if (t > 0.62f) (1f - (t - 0.62f) / 0.38f).coerceIn(0f, 1f) else 1f
    val drawY = center.y - rise
    val textSize = baseTextSizePx * popScale

    textPaint.textSize = textSize
    // Crisp outline stroke for studio readability
    textPaint.style = Paint.Style.STROKE
    textPaint.strokeWidth = (textSize * 0.18f).coerceIn(3f, 8f)
    textPaint.color = outlineColor.copy(alpha = alpha * 0.92f).toArgb()
    drawContext.canvas.nativeCanvas.drawText(text, center.x, drawY, textPaint)

    // Vibrant interior fill
    textPaint.style = Paint.Style.FILL
    textPaint.color = fillColor.copy(alpha = alpha).toArgb()
    drawContext.canvas.nativeCanvas.drawText(text, center.x, drawY, textPaint)
}

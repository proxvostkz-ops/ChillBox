package com.chill.box.core

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

internal data class FoxAnchor(val x: Float, val y: Float) {
    fun dragged(dx: Float, dy: Float, spanX: Int, spanY: Int) = FoxAnchor(
        (x + dx / spanX.coerceAtLeast(1)).coerceIn(0f, 1f),
        (y + dy / spanY.coerceAtLeast(1)).coerceIn(0f, 1f)
    )
}

internal data class FoxBubble(val x: Int, val y: Int)

/** Prefer the inward side of the badge. Use the larger vertical gap on narrow screens. */
internal fun foxBubble(
    width: Int, height: Int, x: Int, y: Int, size: Int, w: Int, h: Int, gap: Int
): FoxBubble {
    val left = x - gap - w
    val right = x + size + gap
    val maxX = (width - w).coerceAtLeast(0)
    val maxY = (height - h).coerceAtLeast(0)
    val midY = (y + (size - h) / 2).coerceIn(0, maxY)
    return when {
        right <= maxX && (left < 0 || x * 2 + size <= width) -> FoxBubble(right, midY)
        left >= 0 -> FoxBubble(left, midY)
        else -> FoxBubble(
            (x + (size - w) / 2).coerceIn(0, maxX),
            (if (y * 2 + size > height) y - gap - h else y + size + gap).coerceIn(0, maxY)
        )
    }
}

@Composable
internal fun GameFoxy(hubVm: HubSettingsViewModel, game: HubGame, modifier: Modifier = Modifier) {
    val palette = LocalAppPalette.current
    val owner = LocalLifecycleOwner.current
    val hint = remember { "Потяни меня за лапу, я подвинусь!" to "Drag me by the paw. I’ll scoot over!" }
    var message by remember(game) { mutableStateOf<Pair<String, String>?>(null) }
    var dragging by remember(game) { mutableStateOf(false) }

    LaunchedEffect(owner, game, hubVm) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            try {
                hubVm.foxPraise.moves.collect { move ->
                    if (!dragging) {
                        val reply = hubVm.foxPraise.reply(game, move, SystemClock.elapsedRealtime())
                        if (reply != null) message = reply
                    }
                }
            } finally {
                message = null
            }
        }
    }
    LaunchedEffect(message) {
        if (message != null) {
            delay(2_700L)
            message = null
        }
    }

    // Only the avatar participates in touch handling. The bubble never intercepts board gestures.
    BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding().padding(4.dp)) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val wide = width > height
        val size = if (minOf(maxWidth, maxHeight) >= 520.dp) 56.dp else 48.dp
        val density = LocalDensity.current
        val px = with(density) { size.roundToPx() }
        if (width < px || height < px) return@BoxWithConstraints
        val spanX = width - px
        val spanY = height - px
        val gap = with(density) { 5.dp.roundToPx() }
        val slot = "game_fox_${game.name}_" + if (wide) "wide" else "tall"
        var anchor by remember(slot, spanX, spanY) {
            val top = with(density) { 105.dp.toPx() }
            val start = FoxAnchor(0f, if (wide) 0f else (top / spanY.coerceAtLeast(1)).coerceIn(0f, 1f))
            mutableStateOf(hubVm.loadGameFox(slot, start))
        }
        val text = message
        val celebrating = text != null && text != hint
        val frame = palette.shape(18.dp)
        val dragLabel = tr("Как переместить Лисёнка", "How to move Foxy")
        val dismiss = tr("Скрыть реплику", "Dismiss message")
        Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                Box(
                    modifier = Modifier
                        .size(size)
                        .let { m -> if (palette.powerProfile == PowerProfile.ECO) m else m.shadow(if (dragging) 6.dp else 2.dp, frame) }
                        .background(if (celebrating) palette.accentGoldSoft else palette.surfaceTop, frame)
                        .border(palette.frameBorderDp(1.5.dp), if (celebrating) palette.accentSage else palette.border, frame)
                        .pointerInput(slot, spanX, spanY) {
                            fun finishDrag() {
                                dragging = false
                                hubVm.saveGameFox(slot, anchor)
                            }
                            detectDragGestures(
                                onDragStart = { dragging = true; message = null },
                                onDragEnd = ::finishDrag,
                                onDragCancel = ::finishDrag
                            ) { change, delta ->
                                change.consume()
                                anchor = anchor.dragged(delta.x, delta.y, spanX, spanY)
                            }
                        }
                        .clickable(onClickLabel = if (text == null) dragLabel else dismiss) {
                            message = if (text == null) hint else null
                        },
                    contentAlignment = Alignment.Center
                ) {
                    ChillMascotImage(
                        pose = if (celebrating) MascotPose.WELL_DONE else MascotPose.GREETING,
                        size = size - 4.dp,
                        animateEntrance = celebrating && palette.areEffectsEnabled &&
                            !palette.isHighContrast && palette.powerProfile != PowerProfile.ECO
                    )
                }
                if (text != null) {
                    val bubble = palette.shape(14.dp)
                    Text(
                        text = tr(text.first, text.second),
                        color = palette.textPrimary,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .widthIn(max = 224.dp)
                            .let { m -> if (palette.powerProfile == PowerProfile.ECO) m else m.shadow(2.dp, bubble) }
                            .background(palette.surface, bubble)
                            .border(palette.frameBorderDp(1.dp), palette.border, bubble)
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }
        ) { children, _ ->
            val avatar = children.first().measure(Constraints.fixed(px, px))
            val bubble = children.getOrNull(1)?.measure(Constraints(maxWidth = width, maxHeight = height))
            layout(width, height) {
                val x = (anchor.x * spanX).roundToInt()
                val y = (anchor.y * spanY).roundToInt()
                if (bubble != null) {
                    val pos = foxBubble(width, height, x, y, px, bubble.width, bubble.height, gap)
                    bubble.place(pos.x, pos.y)
                }
                avatar.place(x, y)
            }
        }
    }
}

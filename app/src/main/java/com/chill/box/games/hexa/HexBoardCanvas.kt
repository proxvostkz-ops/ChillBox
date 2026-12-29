package com.chill.box.games.hexa

import com.chill.box.core.GameAnimation

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.chill.box.core.cachedBoard
import com.chill.box.core.rememberBoardLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.chill.box.core.AppPalette
import androidx.compose.ui.graphics.lerp
import com.chill.box.core.drawShockwaveBurst
import com.chill.box.core.rememberStudioTypeface
import com.chill.box.core.drawFloatingScorePopup
import com.chill.box.core.drawStyledBoardFrame
import com.chill.box.core.LocalAppPalette
import com.chill.box.core.TileColor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

private sealed class DragSource {
    data class FromTray(val slotIndex: Int) : DragSource()
    data class FromBoard(val coord: HexCoord) : DragSource()
}

private data class ReturningStack(
    val source: DragSource,
    val stack: List<TileColor>,
    val fromPos: Offset,
    val toPos: Offset,
    val startTimeNanos: Long,
    val durationNanos: Long = GameAnimation.nanos(210)
)

private fun easeOutCubic(t: Float): Float {
    val inv = 1f - t.coerceIn(0f, 1f)
    return 1f - inv * inv * inv
}

private fun easeInOutCubic(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).let { it * it * it } / 2f
}

private fun easeOutBack(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    val c1 = 1.45f
    val c3 = c1 + 1f
    val xm = x - 1f
    return (1f + c3 * xm * xm * xm + c1 * xm * xm).coerceAtLeast(0f)
}

/**
 * Returns true only if [touch] lands directly on one of the board's hex cells
 * (including the 3D height of any stack standing on that cell).
 */
private fun findTopmostStackAt(
    touch: Offset,
    board: Map<HexCoord, HexCell>,
    layout: BoardLayout,
    tileStepPx: Float
): HexCoord? {
    val hexR = layout.radius
    val maxRise = hexR * 1.32f
    val capRadius = hexR * 0.94f
    val colHalfW = HexMath.rotatedHexHalfWidth(hexR * 0.92f, layout.rotationRad)
    val basePadY = hexR * 0.18f

    // Reverse painter's order (front-to-back: largest base.y first) so foreground tall stacks
    // ALWAYS beat cells sitting behind them at any rotation angle!
    val occupiedFrontToBack = board.values
        .filter { it.stack.isNotEmpty() }
        .map { it to HexMath.axialToScreen(it.coord, layout) }
        .sortedByDescending { it.second.y }

    // Pass 1: exact rendered 2.5D prism hit (top rotated hex cap + vertical extruded column body)
    for ((cell, base) in occupiedFrontToBack) {
        val (effectiveStep, thickness) = HexMath.stackStepAndThickness(cell.stack.size, tileStepPx, maxRise)
        val topCapY = base.y - thickness - cell.stack.lastIndex * effectiveStep
        if (HexMath.isPointInHex(touch.x, touch.y, base.x, topCapY, capRadius, layout.rotationRad)) {
            return cell.coord
        }
        if (abs(touch.x - base.x) <= colHalfW && touch.y in topCapY..(base.y + basePadY)) {
            return cell.coord
        }
    }

    // Pass 2: forgiving fallback strictly over occupied stacks (never steals taps into empty/locked cells)
    var bestCoord: HexCoord? = null
    var bestDist = hexR * 1.12f
    for ((cell, base) in occupiedFrontToBack) {
        val (effectiveStep, thickness) = HexMath.stackStepAndThickness(cell.stack.size, tileStepPx, maxRise)
        val topCapY = base.y - thickness - cell.stack.lastIndex * effectiveStep
        val clampedY = touch.y.coerceIn(topCapY, base.y)
        val dist = hypot(touch.x - base.x, (touch.y - clampedY) / HexMath.ISO_Y)
        if (dist < bestDist) {
            bestDist = dist
            bestCoord = cell.coord
        }
    }
    return bestCoord
}

private fun isTouchOnBoard(
    touch: Offset,
    board: Map<HexCoord, HexCell>,
    layout: BoardLayout,
    tileStepPx: Float
): Boolean {
    val hexR = layout.radius
    val maxRise = hexR * 1.32f
    val hitRadius = hexR * 1.02f
    val pedestalY = hexR * 0.24f

    for (cell in board.values) {
        val base = HexMath.axialToScreen(cell.coord, layout)
        val dx = touch.x - base.x
        if (abs(dx) > hitRadius) continue

        val stackRise = if (cell.stack.isEmpty()) {
            0f
        } else {
            val (effectiveStep, thickness) = HexMath.stackStepAndThickness(cell.stack.size, tileStepPx, maxRise)
            thickness + cell.stack.lastIndex * effectiveStep
        }
        val topY = base.y - stackRise
        if (HexMath.isPointInHex(touch.x, touch.y, base.x, topY, hitRadius, layout.rotationRad)) return true
        val clampedY = touch.y.coerceIn(topY, base.y + pedestalY)
        val dist = hypot(dx, (touch.y - clampedY) / HexMath.ISO_Y)
        if (dist <= hitRadius) return true
    }
    return false
}

private fun computeOneFingerRotationDeltaDeg(
    prevPos: Offset,
    currPos: Offset,
    boardCenter: Offset,
    density: Float
): Float {
    val p1x = prevPos.x - boardCenter.x
    val p1y = (prevPos.y - boardCenter.y) / HexMath.ISO_Y
    val p2x = currPos.x - boardCenter.x
    val p2y = (currPos.y - boardCenter.y) / HexMath.ISO_Y

    val r1 = hypot(p1x, p1y)
    val r2 = hypot(p2x, p2y)
    val minRadiusPx = 38f * density

    return if (r1 > minRadiusPx && r2 > minRadiusPx) {
        var diffRad = atan2(p2y, p2x) - atan2(p1y, p1x)
        while (diffRad > PI) diffRad -= (2.0 * PI).toFloat()
        while (diffRad < -PI) diffRad += (2.0 * PI).toFloat()
        (diffRad * 180.0 / PI).toFloat().coerceIn(-35f, 35f)
    } else {
        val dxDp = (currPos.x - prevPos.x) / density
        (-dxDp * 0.85f).coerceIn(-35f, 35f)
    }
}

private fun computeTwoFingerAngleRad(p1: Offset, p2: Offset): Float =
    atan2(p2.y - p1.y, p2.x - p1.x)

@Composable
fun HexBoardCanvas(
    state: HexUiState,
    rotationState: FloatState,
    onRotateBy: (Float) -> Unit,
    onRotateFling: (Float) -> Unit,
    onPlaceTrayStack: (slotIndex: Int, target: HexCoord) -> Unit,
    onHammerCell: (HexCoord) -> Unit,
    onMoveBoardStack: (from: HexCoord, to: HexCoord) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    val latestState by rememberUpdatedState(state)
    val latestOnRotateBy by rememberUpdatedState(onRotateBy)
    val latestOnRotateFling by rememberUpdatedState(onRotateFling)
    val latestOnPlaceTrayStack by rememberUpdatedState(onPlaceTrayStack)
    val latestOnHammerCell by rememberUpdatedState(onHammerCell)
    val latestOnMoveBoardStack by rememberUpdatedState(onMoveBoardStack)

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val safeInsets = WindowInsets.safeDrawing
    val leftInsetPx = safeInsets.getLeft(density, layoutDirection).toFloat()
    val topInsetPx = safeInsets.getTop(density).toFloat()
    val rightInsetPx = safeInsets.getRight(density, layoutDirection).toFloat()
    val bottomInsetPx = safeInsets.getBottom(density).toFloat()

    val latestLeftInsetPx by rememberUpdatedState(leftInsetPx)
    val latestTopInsetPx by rememberUpdatedState(topInsetPx)
    val latestRightInsetPx by rememberUpdatedState(rightInsetPx)
    val latestBottomInsetPx by rememberUpdatedState(bottomInsetPx)

    var dragSource by remember { mutableStateOf<DragSource?>(null) }
    var dragFingerPos by remember { mutableStateOf(Offset.Zero) }
    var dragStartTimeNanos by remember { mutableLongStateOf(0L) }
    var hoveredCell by remember { mutableStateOf<HexCoord?>(null) }
    var returningStack by remember { mutableStateOf<ReturningStack?>(null) }

    LaunchedEffect(state.mode, state.levelNumber) {
        dragSource = null
        hoveredCell = null
        returningStack = null
    }

    // VSYNC-locked nanosecond clock: runs at the selected cadence only while animations are active
    val boardClock = com.chill.box.core.rememberBoardClock()
    val signalMotion = com.chill.box.core.LocalMotionSignal.current
    var frameTimeNanos by remember { mutableLongStateOf(System.nanoTime()) }
    val hasModelFx = state.flyingTiles.isNotEmpty() ||
        state.clearingTiles.isNotEmpty() ||
        state.stackPulses.isNotEmpty() ||
        state.unlockPulses.isNotEmpty()

    LaunchedEffect(hasModelFx, state.traySpawnTimeNanos, dragSource, hoveredCell, returningStack) {
        val trayAnimEndNanos = state.traySpawnTimeNanos + GameAnimation.nanos(480)
        val liftAnimEndNanos = if (dragSource != null) dragStartTimeNanos + GameAnimation.nanos(130) else 0L
        frameTimeNanos = System.nanoTime()
        while (true) {
            if (hasModelFx || returningStack != null || frameTimeNanos < liftAnimEndNanos || frameTimeNanos < trayAnimEndNanos) signalMotion()
            val now = boardClock.next { frameTimeNanos = it }
            val ret = returningStack
            if (ret != null && now - ret.startTimeNanos >= ret.durationNanos) {
                returningStack = null
            }
            val stillNeedFrames = hasModelFx ||
                hoveredCell != null ||
                (dragSource != null && now < liftAnimEndNanos) ||
                returningStack != null ||
                now < trayAnimEndNanos
            if (!stillNeedFrames) break
            if (hoveredCell != null && !hasModelFx && returningStack == null &&
                now >= liftAnimEndNanos && now >= trayAnimEndNanos) {
                // Once lifted, only a soft hover pulse is time-dependent. Drag positions
                // still arrive directly from pointer events at native touch frequency.
                kotlinx.coroutines.delay(25L)
            }
        }
    }

    // Zero-allocation reusable Path & vertex buffers for 90/120 Hz draw passes
    val backdrop = rememberBoardLayer(palette, leftInsetPx, topInsetPx, rightInsetPx, bottomInsetPx)
    val pedestalLayer = rememberBoardLayer(palette, state.board, leftInsetPx, topInsetPx, rightInsetPx, bottomInsetPx)
    val geo = remember(state.board, leftInsetPx, topInsetPx, rightInsetPx, bottomInsetPx) { HexFrameGeometry() }
    val scratchVertices = remember { FloatArray(12) }
    val baseHexPath = remember { Path() }
    val lockedHexPath = remember { Path() }
    val tileHexPath = remember { Path() }
    val trayHexPath = remember { Path() }
    val trayShadowPath = remember { Path() }
    val fxHexPath = remember { Path() }

    val studioTypeface = rememberStudioTypeface(palette.isRetro)
    val textPaint = remember(studioTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = studioTypeface
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                val rotateSlopPx = 10.dp.toPx()

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val cur = latestState
                    if (cur.isGameOver || cur.isLevelCompleted) {
                        return@awaitEachGesture
                    }

                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val metrics = AdaptiveLayout.computeMetrics(
                        canvasWidthPx = w,
                        canvasHeightPx = h,
                        leftInsetPx = latestLeftInsetPx,
                        topInsetPx = latestTopInsetPx,
                        rightInsetPx = latestRightInsetPx,
                        bottomInsetPx = latestBottomInsetPx,
                        density = this.density
                    )
                    val liftPx = (if (metrics.isTablet) 64f else 76f) * this.density
                    val layout = HexMath.computeBoardLayout(
                        coords = cur.board.keys,
                        boardLeft = metrics.boardLeft,
                        boardRight = metrics.boardRight,
                        boardTop = metrics.boardTop,
                        boardBottom = metrics.boardBottom,
                        density = this.density,
                        maxRadiusPx = metrics.maxHexRadiusPx,
                        rotationDeg = rotationState.floatValue
                    )
                    val hexR = layout.radius
                    val tileStepPx = (hexR * 0.145f).coerceIn(3.5f * this.density, 9.5f * this.density)
                    val touchOnBoard = isTouchOnBoard(down.position, cur.board, layout, tileStepPx)
                    val boardCenter = layout.screenOrigin
                    val trayCenters = metrics.trayCenters

                    // 1. Hammer mode: tap an occupied stack (front-to-back 3D silhouette) to smash it, or drag on the board to rotate it
                    if (cur.activeBooster == BoosterType.HAMMER && !cur.isAnimating) {
                        val hit = findTopmostStackAt(down.position, cur.board, layout, tileStepPx)
                        if (hit == null && !touchOnBoard) return@awaitEachGesture
                        var prevPos = down.position
                        var prevTimeMs = down.uptimeMillis
                        var smoothVel = 0f
                        var movedFar = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (!movedFar && hit != null && cur.board[hit]?.stack?.isNotEmpty() == true) {
                                    latestOnHammerCell(hit)
                                } else if (movedFar && abs(smoothVel) > 25f) {
                                    latestOnRotateFling(smoothVel)
                                }
                                break
                            }
                            if (change.positionChanged()) {
                                val distFromDown = hypot(
                                    change.position.x - down.position.x,
                                    change.position.y - down.position.y
                                )
                                if (distFromDown > rotateSlopPx) {
                                    movedFar = true
                                }
                                if (movedFar) {
                                    change.consume()
                                    val delta = computeOneFingerRotationDeltaDeg(
                                        prevPos = prevPos,
                                        currPos = change.position,
                                        boardCenter = boardCenter,
                                        density = this.density
                                    )
                                    val dtSec = ((change.uptimeMillis - prevTimeMs).coerceAtLeast(1L)) / 1000f
                                    val instVel = (delta / dtSec).coerceIn(-480f, 480f)
                                    smoothVel = smoothVel * 0.65f + instVel * 0.35f
                                    latestOnRotateBy(delta)
                                }
                                prevPos = change.position
                                prevTimeMs = change.uptimeMillis
                            }
                        }
                        return@awaitEachGesture
                    }

                    // 2. Check if starting a stack drag (Move booster from board, or normal from tray)
                    var startedSource: DragSource? = null
                    if (!cur.isAnimating) {
                        if (cur.activeBooster == BoosterType.MOVE) {
                            val hit = findTopmostStackAt(down.position, cur.board, layout, tileStepPx)
                            if (hit != null && cur.board[hit]?.stack?.isNotEmpty() == true) {
                                startedSource = DragSource.FromBoard(hit)
                            }
                        } else {
                            // Pick the nearest tray slot within hit radius
                            var bestSlot = -1
                            var bestDist = metrics.trayHitRadiusPx
                            trayCenters.forEachIndexed { idx, center ->
                                if (cur.tray.getOrNull(idx) != null) {
                                    val d = hypot(down.position.x - center.x, down.position.y - center.y)
                                    if (d < bestDist) {
                                        bestDist = d
                                        bestSlot = idx
                                    }
                                }
                            }
                            if (bestSlot != -1) {
                                startedSource = DragSource.FromTray(bestSlot)
                            }
                        }
                    }

                    // 3. No stack picked up -> rotate ONLY if initial touch landed directly on the hex board
                    if (startedSource == null) {
                        if (touchOnBoard) {
                            var prevSinglePos = down.position
                            var prevTimeMs = down.uptimeMillis
                            var prevTwoFingerAngle: Float? = null
                            var smoothVel = 0f

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    if (abs(smoothVel) > 25f) {
                                        latestOnRotateFling(smoothVel)
                                    }
                                    break
                                }

                                if (pressed.size >= 2) {
                                    val p1 = pressed[0].position
                                    val p2 = pressed[1].position
                                    val angle = computeTwoFingerAngleRad(p1, p2)
                                    val prevAngle = prevTwoFingerAngle
                                    val nowMs = pressed[0].uptimeMillis
                                    if (prevAngle != null) {
                                        var diff = angle - prevAngle
                                        while (diff > PI) diff -= (2.0 * PI).toFloat()
                                        while (diff < -PI) diff += (2.0 * PI).toFloat()
                                        val deltaDeg = (diff * 180.0 / PI).toFloat().coerceIn(-35f, 35f)
                                        if (deltaDeg != 0f) {
                                            val dtSec = ((nowMs - prevTimeMs).coerceAtLeast(1L)) / 1000f
                                            val instVel = (deltaDeg / dtSec).coerceIn(-480f, 480f)
                                            smoothVel = smoothVel * 0.65f + instVel * 0.35f
                                            latestOnRotateBy(deltaDeg)
                                        }
                                    }
                                    prevTwoFingerAngle = angle
                                    prevSinglePos = p1
                                    prevTimeMs = nowMs
                                    pressed.forEach { it.consume() }
                                } else {
                                    prevTwoFingerAngle = null
                                    val single = pressed.first()
                                    if (single.id == down.id) {
                                        if (single.positionChanged()) {
                                            single.consume()
                                            val delta = computeOneFingerRotationDeltaDeg(
                                                prevPos = prevSinglePos,
                                                currPos = single.position,
                                                boardCenter = boardCenter,
                                                density = this.density
                                            )
                                            val dtSec = ((single.uptimeMillis - prevTimeMs).coerceAtLeast(1L)) / 1000f
                                            val instVel = (delta / dtSec).coerceIn(-480f, 480f)
                                            smoothVel = smoothVel * 0.65f + instVel * 0.35f
                                            if (delta != 0f) {
                                                latestOnRotateBy(delta)
                                            }
                                            prevSinglePos = single.position
                                            prevTimeMs = single.uptimeMillis
                                        }
                                    } else {
                                        prevSinglePos = single.position
                                        prevTimeMs = single.uptimeMillis
                                    }
                                }
                            }
                        }
                        return@awaitEachGesture
                    }

                    // 4. Dragging a stack onto an empty open hex with smooth lift & return spring-back
                    val activeSource: DragSource = startedSource ?: return@awaitEachGesture
                    returningStack = null
                    dragSource = activeSource
                    dragFingerPos = down.position
                    val nowNs = System.nanoTime()
                    dragStartTimeNanos = nowNs
                    frameTimeNanos = nowNs

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            val dropTarget = hoveredCell
                            if (dropTarget != null) {
                                when (activeSource) {
                                    is DragSource.FromTray -> latestOnPlaceTrayStack(activeSource.slotIndex, dropTarget)
                                    is DragSource.FromBoard -> latestOnMoveBoardStack(activeSource.coord, dropTarget)
                                }
                            } else {
                                val liveState = latestState
                                val liveMetrics = AdaptiveLayout.computeMetrics(
                                    canvasWidthPx = size.width.toFloat(),
                                    canvasHeightPx = size.height.toFloat(),
                                    leftInsetPx = latestLeftInsetPx,
                                    topInsetPx = latestTopInsetPx,
                                    rightInsetPx = latestRightInsetPx,
                                    bottomInsetPx = latestBottomInsetPx,
                                    density = this.density
                                )
                                val liveLayout = HexMath.computeBoardLayout(
                                    coords = liveState.board.keys,
                                    boardLeft = liveMetrics.boardLeft,
                                    boardRight = liveMetrics.boardRight,
                                    boardTop = liveMetrics.boardTop,
                                    boardBottom = liveMetrics.boardBottom,
                                    density = this.density,
                                    maxRadiusPx = liveMetrics.maxHexRadiusPx,
                                    rotationDeg = rotationState.floatValue
                                )
                                val srcStack: List<TileColor>? = when (activeSource) {
                                    is DragSource.FromTray -> liveState.tray.getOrNull(activeSource.slotIndex)
                                    is DragSource.FromBoard -> liveState.board[activeSource.coord]?.stack
                                }
                                val homePos = when (activeSource) {
                                    is DragSource.FromTray -> liveMetrics.trayCenters[activeSource.slotIndex]
                                    is DragSource.FromBoard -> HexMath.axialToScreen(activeSource.coord, liveLayout)
                                }
                                if (!srcStack.isNullOrEmpty()) {
                                    val liftT = easeOutCubic(((System.nanoTime() - dragStartTimeNanos) / GameAnimation.nanos(110).toFloat()).coerceIn(0f, 1f))
                                    val releasePos = dragFingerPos - Offset(0f, liftPx * liftT)
                                    val returnStart = System.nanoTime()
                                    frameTimeNanos = returnStart
                                    returningStack = ReturningStack(
                                        source = activeSource,
                                        stack = srcStack,
                                        fromPos = releasePos,
                                        toPos = homePos,
                                        startTimeNanos = returnStart
                                    )
                                }
                            }
                            dragSource = null
                            hoveredCell = null
                            break
                        }
                        if (change.positionChanged()) {
                            change.consume()
                            dragFingerPos = change.position
                            val lifted = change.position - Offset(0f, liftPx)
                            val liveState = latestState
                            val liveMetrics = AdaptiveLayout.computeMetrics(
                                canvasWidthPx = size.width.toFloat(),
                                canvasHeightPx = size.height.toFloat(),
                                leftInsetPx = latestLeftInsetPx,
                                topInsetPx = latestTopInsetPx,
                                rightInsetPx = latestRightInsetPx,
                                bottomInsetPx = latestBottomInsetPx,
                                density = this.density
                            )
                            val currentLayout = HexMath.computeBoardLayout(
                                coords = liveState.board.keys,
                                boardLeft = liveMetrics.boardLeft,
                                boardRight = liveMetrics.boardRight,
                                boardTop = liveMetrics.boardTop,
                                boardBottom = liveMetrics.boardBottom,
                                density = this.density,
                                maxRadiusPx = liveMetrics.maxHexRadiusPx,
                                rotationDeg = rotationState.floatValue
                            )
                            // Search ONLY empty open hexes so tall occupied neighbors never steal the drop target!
                            val emptyOpenCoords = liveState.board.values
                                .filter { !it.isLocked && it.stack.isEmpty() }
                                .map { it.coord }
                            val snapFactor = when {
                                emptyOpenCoords.size <= 2 -> 2.35f
                                emptyOpenCoords.size <= 5 -> 1.85f
                                else -> 1.55f
                            }
                            hoveredCell = HexMath.findNearestHex(lifted, emptyOpenCoords, currentLayout, snapFactor)
                                ?: HexMath.findNearestHex(change.position, emptyOpenCoords, currentLayout, snapFactor * 0.9f)
                        }
                    }
                }
            }
    ) {
        val w = size.width
        val h = size.height
        val nowNanos = frameTimeNanos
        val liveRotationDeg = rotationState.floatValue
        val resized = geo.w != w || geo.h != h || geo.dpi != this.density
        if (resized) {
            geo.w = w
            geo.h = h
            geo.dpi = this.density
            geo.metrics = AdaptiveLayout.computeMetrics(
                canvasWidthPx = w,
                canvasHeightPx = h,
                leftInsetPx = leftInsetPx,
                topInsetPx = topInsetPx,
                rightInsetPx = rightInsetPx,
                bottomInsetPx = bottomInsetPx,
                density = this.density
            )
        }
        val metrics = geo.metrics
        val changed = resized || liveRotationDeg != geo.rotation
        if (changed) {
            geo.rotation = liveRotationDeg
            geo.layout = HexMath.computeBoardLayout(
                coords = state.board.keys,
                boardLeft = metrics.boardLeft,
                boardRight = metrics.boardRight,
                boardTop = metrics.boardTop,
                boardBottom = metrics.boardBottom,
                density = this.density,
                maxRadiusPx = metrics.maxHexRadiusPx,
                rotationDeg = liveRotationDeg
            )
            geo.sorted = state.board.values.sortedBy { HexMath.axialToScreen(it.coord, geo.layout).y }
        }
        val layout = geo.layout
        val hexR = layout.radius
        val rotRad = layout.rotationRad
        val tileStepPx = (hexR * 0.145f).coerceIn(3.5f * this.density, 9.5f * this.density)

        val trayR = if (metrics.isLandscapeSplit) {
            metrics.trayRadiusPx
        } else {
            (hexR * 0.95f).coerceIn(30f * this.density, metrics.trayRadiusPx)
        }
        val trayTileStep = (trayR * 0.14f).coerceIn(4f * this.density, 8.5f * this.density)

        if (changed) {
            HexMath.writeCenteredHexPath(baseHexPath, hexR * 0.94f, rotRad, scratchVertices = scratchVertices)
            HexMath.writeCenteredHexPath(lockedHexPath, hexR * 0.865f, rotRad, scratchVertices = scratchVertices)
            HexMath.writeCenteredHexPath(tileHexPath, hexR * 0.88f, rotRad, scratchVertices = scratchVertices)
            HexMath.writeCenteredHexPath(trayHexPath, trayR, 0f, scratchVertices = scratchVertices)
            HexMath.writeCenteredHexPath(trayShadowPath, trayR * 0.95f, 0f, scratchVertices = scratchVertices)
        }
        cachedBoard(backdrop) {
            // Soft tabletop radial glow behind the hex board (TactileBackground draws the static wallpaper strictly underneath)
            if (!palette.isHighContrast) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.bgGlow, Color.Transparent),
                        center = metrics.boardCenter,
                        radius = maxOf(w, h) * 0.56f
                    ),
                    center = metrics.boardCenter,
                    radius = maxOf(w, h) * 0.56f
                )
            }

            // In Landscape Tablet mode, draw a subtle frosted card behind the right control/tray panel
            if (metrics.isLandscapeSplit) {
                val panelW = (metrics.panelRight - metrics.panelLeft).coerceAtLeast(1f)
                val panelH = (metrics.panelBottom - metrics.panelTop).coerceAtLeast(1f)
                drawStyledBoardFrame(
                    left = metrics.panelLeft,
                    top = metrics.panelTop,
                    width = panelW,
                    height = panelH,
                    palette = palette,
                    cartoonCornerDp = 28f
                )

                val trayPadX = 12f * this.density
                val trayZoneH = (metrics.trayBottom - metrics.trayTop).coerceAtLeast(1f)
                drawRoundRect(
                    color = palette.recessedFill.copy(alpha = palette.trayBackdropAlpha),
                    topLeft = Offset(metrics.panelLeft + trayPadX, metrics.trayTop),
                    size = Size((panelW - trayPadX * 2f).coerceAtLeast(1f), trayZoneH),
                    cornerRadius = palette.cornerPx(20f, this.density)
                )
            }
        }
        val sortedCells = geo.sorted

        if (changed) pedestalLayer.invalidate()
        fun DrawScope.pedestals() {
            // 1. Base hexes and pedestals
            for (cell in sortedCells) {
                val center = HexMath.axialToScreen(cell.coord, layout)
                drawBaseHexCached(
                    cell = cell,
                    center = center,
                    radius = hexR * 0.94f,
                    basePath = baseHexPath,
                    lockedPath = lockedHexPath,
                    isHovered = hoveredCell == cell.coord,
                    nowNanos = nowNanos,
                    palette = palette,
                    textPaint = textPaint
                )
            }
        }
        if (hoveredCell!=null || changed) pedestals()
        else cachedBoard(pedestalLayer) { pedestals() }

        // 1b. Expanding pastel glow ring for newly unlocked cells
        for (up in state.unlockPulses) {
            val rawT = GameAnimation.progress(nowNanos, up.startTimeNanos, up.durationNanos)
            val t = easeOutCubic(rawT)
            val center = HexMath.axialToScreen(up.coord, layout)
            val ringScale = 0.85f + t * 0.48f
            val ringAlpha = (1f - t) * 0.85f
            HexMath.writeCenteredHexPath(fxHexPath, hexR * 0.94f * ringScale, rotRad, scratchVertices = scratchVertices)
            translate(center.x, center.y) {
                drawPath(fxHexPath, color = palette.accentSage.copy(alpha = ringAlpha), style = Stroke(width = (5f - t * 3f).coerceAtLeast(1.5f)))
            }
        }

        // 2. Stacks on the board (with damped spring landing/placement pulse)
        for (cell in sortedCells) {
            val hiddenByDrag = (dragSource as? DragSource.FromBoard)?.coord == cell.coord
            val hiddenByReturn = (returningStack?.source as? DragSource.FromBoard)?.coord == cell.coord
            if (hiddenByDrag || hiddenByReturn || cell.stack.isEmpty()) continue

            val center = HexMath.axialToScreen(cell.coord, layout)
            val hammerHighlight = state.activeBooster == BoosterType.HAMMER
            val pulse = state.stackPulses.firstOrNull { it.coord == cell.coord }

            if (pulse != null) {
                val p = GameAnimation.progress(nowNanos, pulse.startTimeNanos, pulse.durationNanos)
                val damped = (sin(p * PI * 1.6) * exp(-p * 4.5)).toFloat()
                val scaleX = 1f + damped * 0.085f
                val scaleY = 1f - damped * 0.06f
                val yBounce = damped * hexR * 0.14f
                HexMath.writeCenteredHexPath(fxHexPath, hexR * 0.88f, rotRad, scaleX = scaleX, scaleY = scaleY, scratchVertices = scratchVertices)
                drawHexStackCached(
                    stack = cell.stack,
                    baseCenter = Offset(center.x, center.y + yBounce),
                    radius = hexR * 0.88f * scaleX,
                    cachedPath = fxHexPath,
                    tileStepPx = tileStepPx * scaleY,
                    maxVisualRise = hexR * 1.32f,
                    topRunCount = cell.topRunCount,
                    highlightBorder = if (hammerHighlight) palette.hammerHighlight else null,
                    palette = palette,
                    textPaint = textPaint,
                    lightAngleRad = rotRad
                )
            } else {
                drawHexStackCached(
                    stack = cell.stack,
                    baseCenter = center,
                    radius = hexR * 0.88f,
                    cachedPath = tileHexPath,
                    tileStepPx = tileStepPx,
                    maxVisualRise = hexR * 1.32f,
                    topRunCount = cell.topRunCount,
                    highlightBorder = if (hammerHighlight) palette.hammerHighlight else null,
                    palette = palette,
                    textPaint = textPaint,
                    lightAngleRad = rotRad
                )
            }
        }

        // 2b. High-visibility drop beacon drawn ABOVE tall stacks so a locked empty well is unmistakable
        val targetHover = hoveredCell
        if (targetHover != null && dragSource != null) {
            val hCenter = HexMath.axialToScreen(targetHover, layout)
            val pulse = 0.5f + 0.5f * sin(GameAnimation.seconds(nowNanos) * 9.0).toFloat()
            HexMath.writeCenteredHexPath(fxHexPath, hexR * (0.90f + 0.04f * pulse), rotRad, scratchVertices = scratchVertices)
            translate(hCenter.x, hCenter.y) {
                drawPath(fxHexPath, color = palette.accentSage.copy(alpha = 0.24f + 0.14f * pulse))
                drawPath(
                    fxHexPath,
                    color = palette.accentSage.copy(alpha = 0.88f + 0.12f * pulse),
                    style = Stroke(width = (3.4f + 1.2f * pulse) * this.density)
                )
            }
            drawCircle(
                color = palette.accentSage,
                radius = (4.2f + 1.4f * pulse) * this.density,
                center = hCenter
            )
        }

        // 3. Clearing tiles animation
        for (fx in state.clearingTiles) {
            val rawT = GameAnimation.progress(nowNanos, fx.startTimeNanos, fx.durationNanos)
            val t = easeOutCubic(rawT)
            val base = HexMath.axialToScreen(fx.coord, layout)
            val seatedThick = (tileStepPx * 1.15f).coerceAtLeast(3f)
            val rise = seatedThick + (fx.stackIndex * tileStepPx).coerceAtMost(hexR * 1.32f)
            val y = base.y - rise - t * hexR * 1.45f
            val scale = (1f + 0.10f * sin(rawT * PI).toFloat()) * (1f - t * 0.46f)
            val alpha = (1f - t * t).coerceIn(0f, 1f)
            val spinRad = rotRad + t * 0.42f

            HexMath.writeCenteredHexPath(fxHexPath, hexR * 0.88f * scale, spinRad, scratchVertices = scratchVertices)
            drawSingleHexTileCached(
                center = Offset(base.x, y),
                cachedPath = fxHexPath,
                thickness = tileStepPx * scale,
                color = fx.color,
                alpha = alpha,
                palette = palette
            )
            if (palette.areEffectsEnabled && fx.stackIndex % 2 == 0) {
                drawShockwaveBurst(
                    center = Offset(base.x, y),
                    baseRadius = hexR * 0.62f,
                    color = palette.tileStyle(fx.color).top,
                    progress = rawT,
                    shardCount = palette.powerProfile.shards,
                    isRetro = palette.isRetro
                )
            }
            if (palette.areEffectsEnabled && fx.scoreLabel != null) {
                drawFloatingScorePopup(
                    center = Offset(base.x, base.y - minOf(fx.stackIndex * tileStepPx, hexR * 1.32f) - hexR * 0.65f),
                    text = fx.scoreLabel,
                    fillColor = Color(0xFFFFEE58),
                    outlineColor = palette.comicInk,
                    progress = rawT,
                    baseTextSizePx = hexR * 0.56f,
                    textPaint = textPaint
                )
            }
        }

        // 4. Flying tiles with smooth 3D flip along a parabolic arc + traveling ground shadow
        for (fx in state.flyingTiles) {
            val rawT = GameAnimation.progress(nowNanos, fx.startTimeNanos, fx.durationNanos)
            val moveT = easeInOutCubic(rawT)
            val startBase = HexMath.axialToScreen(fx.from, layout)
            val endBase = HexMath.axialToScreen(fx.to, layout)

            val seatedThick = (tileStepPx * 1.15f).coerceAtLeast(3f)
            val startRise = seatedThick + (fx.fromIndex * tileStepPx).coerceAtMost(hexR * 1.32f)
            val endRise = seatedThick + (fx.toIndex * tileStepPx).coerceAtMost(hexR * 1.32f)
            val startPos = Offset(startBase.x, startBase.y - startRise)
            val endPos = Offset(endBase.x, endBase.y - endRise)

            val arc = sin(rawT * PI).toFloat()
            val arcLift = arc * hexR * 1.28f
            val pos = Offset(
                x = startPos.x + (endPos.x - startPos.x) * moveT,
                y = startPos.y + (endPos.y - startPos.y) * moveT - arcLift
            )

            val shadowX = startBase.x + (endBase.x - startBase.x) * moveT
            val shadowY = startBase.y + (endBase.y - startBase.y) * moveT + 4f
            val shadowScale = 0.86f - arc * 0.14f
            HexMath.writeCenteredHexPath(fxHexPath, hexR * 0.86f * shadowScale, rotRad, scratchVertices = scratchVertices)
            translate(shadowX, shadowY) {
                if (!palette.isHighContrast) drawPath(fxHexPath, color = palette.shadowColor.copy(alpha = ((if (palette.isDarkSurface) 0.34f else 0.14f) * (1f - 0.55f * arc)).coerceAtLeast(0.03f)))
            }

            val cosFlip = abs(cos(rawT * PI).toFloat())
            val flipScaleY = 0.24f + 0.76f * cosFlip
            val apexScale = 1f + arc * 0.12f
            val flipTiltRad = rotRad + arc * 0.20f
            val flipThickness = tileStepPx * (1.15f + (1f - cosFlip) * 0.85f)

            HexMath.writeCenteredHexPath(
                outPath = fxHexPath,
                radius = hexR * 0.88f * apexScale,
                rotationRad = flipTiltRad,
                scaleX = 1f,
                scaleY = flipScaleY,
                scratchVertices = scratchVertices
            )
            drawSingleHexTileCached(
                center = pos,
                cachedPath = fxHexPath,
                thickness = flipThickness,
                color = fx.color,
                alpha = 1f,
                palette = palette
            )
        }

        // 5. Tray (horizontal on portrait, vertical-3 or triangle 2+1 inside right sidebar on landscape tablet)
        metrics.trayCenters.forEachIndexed { index, center ->
            val stack = state.tray.getOrNull(index) ?: return@forEachIndexed
            val hiddenByDrag = (dragSource as? DragSource.FromTray)?.slotIndex == index
            val hiddenByReturn = (returningStack?.source as? DragSource.FromTray)?.slotIndex == index
            if (hiddenByDrag || hiddenByReturn) return@forEachIndexed

            val staggerDelayNanos = index * GameAnimation.nanos(55)
            val spawnElapsed = nowNanos - state.traySpawnTimeNanos - staggerDelayNanos
            val spawnRawT = (spawnElapsed / GameAnimation.nanos(290).toFloat()).coerceIn(0f, 1f)
            val popScale = if (state.traySpawnTimeNanos == 0L || spawnRawT >= 1f) 1f else easeOutBack(spawnRawT)
            if (popScale <= 0.02f) return@forEachIndexed

            val topColor = stack.last()
            var topCount = 0
            for (i in stack.lastIndex downTo 0) {
                if (stack[i] == topColor) topCount++ else break
            }

            if (popScale == 1f) {
                translate(center.x, center.y + trayTileStep * 0.25f) {
                    if (!palette.isHighContrast) drawPath(trayShadowPath, color = palette.shadowColor.copy(alpha = if (palette.isDarkSurface) 0.30f else 0.13f))
                }
                drawHexStackCached(
                    stack = stack,
                    baseCenter = center,
                    radius = trayR,
                    cachedPath = trayHexPath,
                    tileStepPx = trayTileStep,
                    maxVisualRise = trayR * 1.25f,
                    topRunCount = topCount,
                    highlightBorder = null,
                    palette = palette,
                    textPaint = textPaint
                )
            } else {
                val scaledR = trayR * popScale
                HexMath.writeCenteredHexPath(fxHexPath, scaledR * 0.95f, 0f, scratchVertices = scratchVertices)
                translate(center.x, center.y + trayTileStep * 0.25f * popScale) {
                    if (!palette.isHighContrast) drawPath(fxHexPath, color = palette.shadowColor.copy(alpha = (if (palette.isDarkSurface) 0.36f else 0.15f) * popScale.coerceAtMost(1f)))
                }
                HexMath.writeCenteredHexPath(fxHexPath, scaledR, 0f, scratchVertices = scratchVertices)
                drawHexStackCached(
                    stack = stack,
                    baseCenter = center,
                    radius = scaledR,
                    cachedPath = fxHexPath,
                    tileStepPx = trayTileStep * popScale,
                    maxVisualRise = scaledR * 1.25f,
                    topRunCount = topCount,
                    highlightBorder = null,
                    palette = palette,
                    textPaint = textPaint
                )
            }
        }

        // 5b. Smooth spring-back glide when a dragged stack is released outside a valid cell
        val ret = returningStack
        if (ret != null) {
            val rawT = GameAnimation.progress(nowNanos, ret.startTimeNanos, ret.durationNanos)
            val t = easeOutCubic(rawT)
            val pos = Offset(
                x = ret.fromPos.x + (ret.toPos.x - ret.fromPos.x) * t,
                y = ret.fromPos.y + (ret.toPos.y - ret.fromPos.y) * t
            )
            val isFromTray = ret.source is DragSource.FromTray
            val startR = maxOf(hexR * 0.96f, 28f * this.density)
            val endR = if (isFromTray) trayR else hexR * 0.88f
            val curR = startR + (endR - startR) * t
            val curRot = if (isFromTray) rotRad * (1f - t) else rotRad
            val curStep = tileStepPx + ((if (isFromTray) trayTileStep else tileStepPx) - tileStepPx) * t

            val topColor = ret.stack.last()
            var topCount = 0
            for (i in ret.stack.lastIndex downTo 0) {
                if (ret.stack[i] == topColor) topCount++ else break
            }

            HexMath.writeCenteredHexPath(fxHexPath, curR * 0.94f, curRot, scratchVertices = scratchVertices)
            translate(pos.x, pos.y + 12f * (1f - t) + 10f * t) {
                if (!palette.isHighContrast) drawPath(fxHexPath, color = palette.shadowColor.copy(alpha = if (palette.isDarkSurface) 0.36f else 0.16f))
            }
            HexMath.writeCenteredHexPath(fxHexPath, curR, curRot, scratchVertices = scratchVertices)
            drawHexStackCached(
                stack = ret.stack,
                baseCenter = pos,
                radius = curR,
                cachedPath = fxHexPath,
                tileStepPx = curStep,
                maxVisualRise = curR * 1.30f,
                topRunCount = topCount,
                highlightBorder = palette.dragHighlight.copy(alpha = 0.8f * (1f - t)),
                palette = palette,
                textPaint = textPaint,
                lightAngleRad = curRot
            )
        }

        // 6. Active dragged stack on top with smooth 110ms pickup lift & scale
        val draggedStack: List<TileColor>? = when (val src = dragSource) {
            is DragSource.FromTray -> state.tray.getOrNull(src.slotIndex)
            is DragSource.FromBoard -> state.board[src.coord]?.stack
            null -> null
        }
        if (!draggedStack.isNullOrEmpty()) {
            val liftPx = (if (metrics.isTablet) 64f else 76f) * this.density
            val liftT = easeOutCubic(((nowNanos - dragStartTimeNanos) / GameAnimation.nanos(110).toFloat()).coerceIn(0f, 1f))
            val dragPos = dragFingerPos - Offset(0f, liftPx * liftT)
            val baseR = if (dragSource is DragSource.FromTray) trayR else hexR * 0.88f
            val targetDragR = maxOf(hexR * 0.96f, 30f * this.density)
            val curDragR = baseR + (targetDragR - baseR) * liftT
            val curDragRot = if (dragSource is DragSource.FromTray) rotRad * liftT else rotRad

            HexMath.writeCenteredHexPath(fxHexPath, curDragR * 0.92f, curDragRot, scratchVertices = scratchVertices)
            translate(dragPos.x, dragPos.y + 10f + 10f * liftT) {
                if (!palette.isHighContrast) drawPath(fxHexPath, color = palette.shadowColor.copy(alpha = if (palette.isDarkSurface) 0.40f else 0.18f))
            }

            val topColor = draggedStack.last()
            var topCount = 0
            for (i in draggedStack.lastIndex downTo 0) {
                if (draggedStack[i] == topColor) topCount++ else break
            }
            HexMath.writeCenteredHexPath(fxHexPath, curDragR, curDragRot, scratchVertices = scratchVertices)
            drawHexStackCached(
                stack = draggedStack,
                baseCenter = dragPos,
                radius = curDragR,
                cachedPath = fxHexPath,
                tileStepPx = tileStepPx,
                maxVisualRise = curDragR * 1.32f,
                topRunCount = topCount,
                highlightBorder = palette.dragHighlight.copy(alpha = if (palette.isHighContrast) 1f else 0.82f),
                palette = palette,
                textPaint = textPaint,
                lightAngleRad = curDragRot
            )
        }
    }
}

private fun DrawScope.drawBaseHexCached(
    cell: HexCell,
    center: Offset,
    radius: Float,
    basePath: Path,
    lockedPath: Path,
    isHovered: Boolean,
    nowNanos: Long,
    palette: AppPalette,
    textPaint: Paint
) {
    if (cell.isLocked) {
        val strokeW = if (palette.isHighContrast) 3.5f else 2.5f
        translate(center.x, center.y) {
            drawPath(lockedPath, color = palette.lockedHexFill)
            drawPath(lockedPath, color = palette.lockedHexStroke, style = Stroke(width = strokeW))
        }

        textPaint.color = palette.lockedHexText.toArgb()
        textPaint.textSize = radius * (if (palette.isHighContrast) 0.56f else 0.50f)
        textPaint.setShadowLayer(0f, 0f, 0f, 0)
        drawContext.canvas.nativeCanvas.drawText(
            cell.unlockThreshold.toString(),
            center.x,
            center.y + textPaint.textSize * 0.35f,
            textPaint
        )
    } else {
        val pillarY = radius * 0.24f
        if (!palette.isHighContrast) {
            translate(center.x, center.y + pillarY + radius * 0.09f) {
                drawPath(basePath, color = palette.shadowColor.copy(alpha = if (palette.isDarkSurface) 0.26f else 0.10f))
            }
        }
        translate(center.x, center.y + pillarY) {
            drawPath(basePath, color = palette.openHexPillar)
        }

        val topColor = if (isHovered) palette.openHexHover else palette.openHexTop
        val idleStrokeW = if (palette.isHighContrast) 3.0f else 2.0f
        translate(center.x, center.y) {
            if (palette.isCartoon && !palette.isHighContrast && !isHovered) {
                drawPath(basePath, Brush.verticalGradient(
                    listOf(palette.recessedShadow, palette.recessedFill, topColor),
                    -radius, radius * .65f
                ))
            } else {
                drawPath(basePath, color = topColor)
            }
            if (isHovered) {
                val pulse = 0.5f + 0.5f * sin(GameAnimation.seconds(nowNanos) * 8.0).toFloat()
                val baseHoverW = if (palette.isHighContrast) 5.5f else 4.2f
                drawPath(
                    basePath,
                    color = palette.accentSage.copy(alpha = 0.72f + 0.28f * pulse),
                    style = Stroke(width = baseHoverW + 1.4f * pulse)
                )
            } else {
                drawPath(basePath, color = palette.openHexStroke, style = Stroke(width = idleStrokeW))
            }
        }
    }
}

private fun DrawScope.drawHexStackCached(
    stack: List<TileColor>,
    baseCenter: Offset,
    radius: Float,
    cachedPath: Path,
    tileStepPx: Float,
    maxVisualRise: Float,
    topRunCount: Int,
    highlightBorder: Color?,
    palette: AppPalette,
    textPaint: Paint,
    lightAngleRad: Float = 0f
) {
    val (effectiveStep, thickness) = HexMath.stackStepAndThickness(stack.size, tileStepPx, maxVisualRise)

    // Compact contact shadow directly under the seated stack base (never spills onto front neighbors)
    if (!palette.isHighContrast && !palette.isRetro) {
        val heightBoost = (stack.size / 12f).coerceIn(0.2f, 1f)
        translate(baseCenter.x, baseCenter.y + thickness * 0.14f) {
            drawPath(
                cachedPath,
                color = palette.shadowColor.copy(alpha = (if (palette.isDarkSurface) 0.30f else 0.12f) * (0.7f + 0.4f * heightBoost))
            )
        }
    }

    // Golden readiness halo when a stack hits 8–9 top tiles (about to clear!)
    val effectiveHighlight = highlightBorder ?: if (topRunCount in 8..9 && !palette.isHighContrast) {
        Color(0xFFFFD60A)
    } else {
        null
    }

    // Bottom of tile idx=0 rests strictly ON baseCenter.y (never sunk into the cell pedestal)
    stack.forEachIndexed { idx, color ->
        val tileCenter = Offset(baseCenter.x, baseCenter.y - thickness - idx * effectiveStep)
        drawSingleHexTileCached(
            center = tileCenter,
            cachedPath = cachedPath,
            thickness = thickness,
            color = color,
            alpha = 1f,
            palette = palette,
            highlightBorder = if (idx == stack.lastIndex) effectiveHighlight else null,
            lightAngleRad = lightAngleRad
        )
    }

    val topColor = stack.last()
    val topStyle = palette.tileStyle(topColor)
    val topCenter = Offset(baseCenter.x, baseCenter.y - thickness - stack.lastIndex * effectiveStep)
    textPaint.color = topStyle.textColor.toArgb()
    textPaint.textSize = radius * palette.tileNumberScale
    if (!palette.isHighContrast && topStyle.textColor == Color.White) {
        textPaint.setShadowLayer(2.5f, 0f, 1.5f, 0x66000000)
    } else {
        textPaint.setShadowLayer(0f, 0f, 0f, 0)
    }
    drawContext.canvas.nativeCanvas.drawText(
        topRunCount.toString(),
        topCenter.x,
        topCenter.y + textPaint.textSize * 0.35f,
        textPaint
    )
    textPaint.setShadowLayer(0f, 0f, 0f, 0)
}

private fun DrawScope.drawSingleHexTileCached(
    center: Offset,
    cachedPath: Path,
    thickness: Float,
    color: TileColor,
    alpha: Float,
    palette: AppPalette,
    highlightBorder: Color? = null,
    lightAngleRad: Float = 0f
) {
    val style = palette.tileStyle(color)
    translate(center.x, center.y + thickness) {
        if (palette.isCartoon && !palette.isHighContrast && thickness > 0f) {
            val deep = lerp(style.side, palette.comicInk, .38f)
            drawPath(cachedPath, Brush.horizontalGradient(
                0f to deep, .18f to style.side, .46f to lerp(style.side, style.top, .35f),
                .5f to style.side, .82f to deep, 1f to style.side,
                startX = -thickness * 3.4f, endX = thickness * 3.4f
            ), alpha = alpha)
        } else {
            drawPath(cachedPath, color = style.side.copy(alpha = alpha))
        }
        if (!palette.isHighContrast && thickness > 0f) {
            // The lower rim stays within the existing extrusion and follows the rotated tile path.
            drawPath(cachedPath, lerp(style.side, palette.comicInk, .36f),
                alpha = alpha * .64f, style = Stroke((thickness * .19f).coerceIn(.7f, 1.7f)))
        }
    }
    translate(center.x, center.y) {
        if (palette.isHighContrast) {
            drawPath(cachedPath, color = style.top.copy(alpha = alpha))
            if (thickness > 0f) {
                val u = thickness * .48f
                val light = style.rim.copy(alpha = alpha)
                when {
                    palette.isRetro -> drawRect(light, Offset(-3f * u, -3f * u), Size(u, u))
                    palette.isArcade16 -> {
                        drawRect(light, Offset(-2f * u, -4f * u), Size(4f * u, .5f * u))
                        drawRect(light, Offset(-3f * u, -3.5f * u), Size(u, .5f * u))
                    }
                    palette.isLowPoly -> drawLine(light, Offset(-3.5f * u, -2f * u),
                        Offset(0f, -4f * u), u * .55f)
                    else -> drawOval(light, Offset(-2.8f * u, -3.6f * u), Size(2.4f * u, u))
                }
            }
        } else if (palette.isRetro) {
            drawPath(cachedPath, color = style.top.copy(alpha = alpha))
            drawRect(
                color = Color.White.copy(alpha = alpha * 0.52f),
                topLeft = Offset(-thickness * 1.5f, -thickness * 1.1f),
                size = Size(thickness * 0.95f, thickness * 0.95f)
            )
        } else if (palette.isArcade16) {
            // 16-Bit SNES shaded gem hex with bright top metallic highlight & pixel glint
            val lit = lerp(style.top, Color.White, 0.22f)
            drawPath(
                cachedPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lit.copy(alpha = alpha), style.top.copy(alpha = alpha), style.side.copy(alpha = alpha)),
                    startY = -thickness * 3.0f,
                    endY = thickness * 3.2f
                )
            )
            drawRect(
                color = style.rim.copy(alpha = alpha * 0.72f),
                topLeft = Offset(-thickness * 1.6f, -thickness * 1.2f),
                size = Size(thickness * 1.3f, thickness * 0.6f)
            )
            drawRect(
                color = Color.White.copy(alpha = alpha * 0.65f),
                topLeft = Offset(-thickness * 1.6f, -thickness * 0.6f),
                size = Size(thickness * 0.6f, thickness * 0.6f)
            )
        } else if (palette.isLowPoly) {
            // Low-Poly 3D flat-shaded hex prism: bright sunlit crown + crisp geometric facet plane
            val brightFacet = lerp(style.top, Color.White, 0.26f)
            drawPath(cachedPath, color = style.top.copy(alpha = alpha))
            drawPath(
                cachedPath,
                brush = Brush.linearGradient(
                    colors = listOf(brightFacet.copy(alpha = alpha * 0.85f), Color.Transparent, style.side.copy(alpha = alpha * 0.35f)),
                    start = Offset(-thickness * 3.2f, -thickness * 2.4f),
                    end = Offset(thickness * 3.2f, thickness * 2.4f)
                )
            )
            drawLine(
                color = Color.White.copy(alpha = alpha * 0.55f),
                start = Offset(-thickness * 1.9f, -thickness * 1.2f),
                end = Offset(thickness * 1.6f, -thickness * 1.2f),
                strokeWidth = (thickness * 0.26f).coerceIn(1.2f, 2.6f)
            )
        } else {
            val topLight = lerp(style.top, style.rim, 0.61f)
            val botTone = lerp(style.top, style.side, 0.37f)
            drawPath(
                cachedPath,
                brush = Brush.verticalGradient(
                    colors = listOf(topLight.copy(alpha = alpha), style.top.copy(alpha = alpha), botTone.copy(alpha = alpha)),
                    startY = -thickness * 3.5f,
                    endY = thickness * 3.5f
                )
            )
            val inset = .90f
            scale(inset, inset, Offset.Zero) {
                drawPath(cachedPath, style.rim.copy(alpha = alpha * .49f),
                    style = Stroke((thickness * .22f).coerceAtLeast(1f)))
            }
            val gx = -thickness * (1.05f + 0.45f * cos(lightAngleRad))
            val gy = -thickness * (0.80f + 0.28f * sin(lightAngleRad))
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.32f),
                radius = thickness * .82f,
                center = Offset(gx, gy)
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.42f),
                radius = thickness * 0.42f,
                center = Offset(gx - thickness * 0.35f, gy - thickness * 0.25f)
            )
        }
        val rimColor = when {
            highlightBorder != null -> highlightBorder
            palette.isHighContrast -> Color.White
            else -> palette.comicInk
        }
        val rimAlpha = if (highlightBorder != null || palette.isHighContrast) alpha else alpha * (if (palette.isRetro) 0.92f else 0.80f)
        val rimWidth = if (highlightBorder != null) maxOf(4.2f, palette.tileRimWidth + 1.4f) else palette.tileRimWidth
        drawPath(
            cachedPath,
            color = rimColor.copy(alpha = rimAlpha),
            style = Stroke(width = rimWidth)
        )
    }
}

// Scoped to the current immutable board and safe insets. No stale cells after a move.
private class HexFrameGeometry {
    var rotation = Float.NaN
    var w = Float.NaN
    var h = Float.NaN
    var dpi = Float.NaN
    lateinit var metrics: GameLayoutMetrics
    lateinit var layout: BoardLayout
    lateinit var sorted: List<HexCell>
}

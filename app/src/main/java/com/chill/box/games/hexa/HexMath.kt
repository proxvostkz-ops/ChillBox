package com.chill.box.games.hexa

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

data class BoardLayout(
    val radius: Float,
    val screenOrigin: Offset,
    val planarCenter: Offset,
    val rotationRad: Float
)

object HexMath {
    const val ISO_Y = 0.80f
    private val SQRT3 = sqrt(3f)

    fun axialToPlanar(coord: HexCoord): Offset {
        val x = 1.5f * coord.q
        val y = SQRT3 / 2f * coord.q + SQRT3 * coord.r
        return Offset(x, y)
    }

    fun axialToScreen(coord: HexCoord, layout: BoardLayout): Offset {
        val p = axialToPlanar(coord)
        val dx = p.x - layout.planarCenter.x
        val dy = p.y - layout.planarCenter.y
        val cosA = cos(layout.rotationRad)
        val sinA = sin(layout.rotationRad)
        val rx = dx * cosA - dy * sinA
        val ry = dx * sinA + dy * cosA
        return Offset(
            x = layout.screenOrigin.x + rx * layout.radius,
            y = layout.screenOrigin.y + ry * layout.radius * ISO_Y
        )
    }

    /**
     * Fits any hex grid cleanly inside [boardTop..boardBottom] and horizontal screen margins
     * at any continuous 2.5D rotation angle, reserving headroom for tall stacks on the top row
     * and 3D pedestals on the bottom row.
     */
    fun computeBoardLayout(
        coords: Collection<HexCoord>,
        boardLeft: Float,
        boardRight: Float,
        boardTop: Float,
        boardBottom: Float,
        density: Float,
        maxRadiusPx: Float = 44f * density,
        rotationDeg: Float = 0f
    ): BoardLayout {
        val rotationRad = (rotationDeg * PI / 180.0).toFloat()
        val boardMidX = (boardLeft + boardRight) / 2f
        if (coords.isEmpty()) {
            return BoardLayout(
                radius = 24f * density,
                screenOrigin = Offset(boardMidX, (boardTop + boardBottom) / 2f),
                planarCenter = Offset.Zero,
                rotationRad = rotationRad
            )
        }

        var rawMinX = Float.MAX_VALUE
        var rawMaxX = -Float.MAX_VALUE
        var rawMinY = Float.MAX_VALUE
        var rawMaxY = -Float.MAX_VALUE

        val planarPts = ArrayList<Offset>(coords.size)
        for (c in coords) {
            val p = axialToPlanar(c)
            planarPts.add(p)
            if (p.x < rawMinX) rawMinX = p.x
            if (p.x > rawMaxX) rawMaxX = p.x
            if (p.y < rawMinY) rawMinY = p.y
            if (p.y > rawMaxY) rawMaxY = p.y
        }

        val planarCenter = Offset((rawMinX + rawMaxX) / 2f, (rawMinY + rawMaxY) / 2f)

        // Compute rotation-invariant bounding envelope across 0°..345° (15° steps)
        // so radius, screenOrigin, and stack height NEVER breathe or drift while rotating!
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE

        for (step in 0 until 24) {
            val aRad = (step * 15.0 * PI / 180.0).toFloat()
            var vMinX = Float.MAX_VALUE
            var vMaxX = -Float.MAX_VALUE
            var vMinY = Float.MAX_VALUE
            var vMaxY = -Float.MAX_VALUE
            for (i in 0 until 6) {
                val va = (60.0 * i) * PI / 180.0 + aRad
                val vx = cos(va).toFloat()
                val vy = sin(va).toFloat() * ISO_Y
                if (vx < vMinX) vMinX = vx
                if (vx > vMaxX) vMaxX = vx
                if (vy < vMinY) vMinY = vy
                if (vy > vMaxY) vMaxY = vy
            }
            val ca = cos(aRad)
            val sa = sin(aRad)
            for (p in planarPts) {
                val dx = p.x - planarCenter.x
                val dy = p.y - planarCenter.y
                val rx = dx * ca - dy * sa
                val ry = (dx * sa + dy * ca) * ISO_Y
                minX = minOf(minX, rx + vMinX)
                maxX = maxOf(maxX, rx + vMaxX)
                minY = minOf(minY, ry + vMinY)
                maxY = maxOf(maxY, ry + vMaxY)
            }
        }

        // Reserve exact headroom for seated tall stacks (bottom tile thickness + maxVisualRise) & pedestal
        val topExtent = minY - 1.50f
        val bottomExtent = maxY + 0.28f

        val unitW = (maxX - minX).coerceAtLeast(1f)
        val unitH = (bottomExtent - topExtent).coerceAtLeast(1f)

        val availW = (boardRight - boardLeft).coerceAtLeast(100f * density)
        val availH = (boardBottom - boardTop).coerceAtLeast(120f * density)

        val radius = minOf(availW / unitW, availH / unitH)
            .coerceIn(12f * density, maxRadiusPx.coerceAtLeast(24f * density))

        val centerUnitX = (minX + maxX) / 2f
        val usedH = unitH * radius
        val screenOrigin = Offset(
            x = boardMidX - centerUnitX * radius,
            y = boardTop + (availH - usedH) / 2f - topExtent * radius
        )

        return BoardLayout(
            radius = radius,
            screenOrigin = screenOrigin,
            planarCenter = planarCenter,
            rotationRad = rotationRad
        )
    }

    fun findNearestHex(
        touch: Offset,
        coords: Collection<HexCoord>,
        layout: BoardLayout,
        maxDistanceFactor: Float = 1.05f
    ): HexCoord? {
        var best: HexCoord? = null
        var bestDist = layout.radius * maxDistanceFactor
        for (c in coords) {
            val center = axialToScreen(c, layout)
            val d = hypot(touch.x - center.x, (touch.y - center.y) / ISO_Y)
            if (d < bestDist) {
                bestDist = d
                best = c
            }
        }
        return best
    }

    /**
     * Exact zero-allocation point-in-rotated-hex test matching [writeCenteredHexPath] with ISO_Y scaling.
     */
    fun isPointInHex(
        px: Float,
        py: Float,
        cx: Float,
        cy: Float,
        radius: Float,
        rotationRad: Float
    ): Boolean {
        if (radius <= 0f) return false
        val lx = px - cx
        val ly = (py - cy) / ISO_Y
        val ca = cos(-rotationRad)
        val sa = sin(-rotationRad)
        val ux = abs(lx * ca - ly * sa)
        val uy = abs(lx * sa + ly * ca)
        return ux <= radius && uy <= (SQRT3 * 0.5f * radius) && (ux + uy / SQRT3) <= radius
    }

    /**
     * Exact horizontal half-span of a flat-top hex of [radius] rotated by [rotationRad].
     */
    fun rotatedHexHalfWidth(radius: Float, rotationRad: Float): Float {
        var maxVx = 0f
        for (i in 0 until 6) {
            val a = (60.0 * i) * PI / 180.0 + rotationRad
            val vx = abs(cos(a).toFloat())
            if (vx > maxVx) maxVx = vx
        }
        return maxVx * radius
    }

    /**
     * Computes visual stack extrusion step & tile thickness shared by rendering and hit-testing.
     */
    fun stackStepAndThickness(
        stackSize: Int,
        tileStepPx: Float,
        maxVisualRise: Float
    ): Pair<Float, Float> {
        val lastIdx = (stackSize - 1).coerceAtLeast(0)
        val rawRise = (lastIdx * tileStepPx).coerceAtLeast(0f)
        val effectiveStep = if (rawRise > maxVisualRise && lastIdx > 0) {
            maxVisualRise / lastIdx
        } else {
            tileStepPx
        }
        val thickness = (effectiveStep * 1.15f).coerceAtLeast(3f)
        return effectiveStep to thickness
    }

    /**
     * Writes a rounded hex centered at (0, 0) into [outPath] with zero heap allocations.
     * Used inside the 90/120 Hz Canvas draw loop to avoid per-frame GC pauses.
     */
    fun writeCenteredHexPath(
        outPath: Path,
        radius: Float,
        rotationRad: Float = 0f,
        scaleX: Float = 1f,
        scaleY: Float = 1f,
        cornerFactor: Float = 0.14f,
        scratchVertices: FloatArray
    ) {
        outPath.rewind()
        for (i in 0 until 6) {
            val angle = (60.0 * i) * PI / 180.0 + rotationRad
            scratchVertices[i * 2] = radius * cos(angle).toFloat() * scaleX
            scratchVertices[i * 2 + 1] = radius * sin(angle).toFloat() * ISO_Y * scaleY
        }
        for (i in 0 until 6) {
            val prevIdx = ((i + 5) % 6) * 2
            val currIdx = i * 2
            val nextIdx = ((i + 1) % 6) * 2

            val px = scratchVertices[prevIdx]
            val py = scratchVertices[prevIdx + 1]
            val cx = scratchVertices[currIdx]
            val cy = scratchVertices[currIdx + 1]
            val nx = scratchVertices[nextIdx]
            val ny = scratchVertices[nextIdx + 1]

            val sx = cx + (px - cx) * cornerFactor
            val sy = cy + (py - cy) * cornerFactor
            val ex = cx + (nx - cx) * cornerFactor
            val ey = cy + (ny - cy) * cornerFactor

            if (i == 0) outPath.moveTo(sx, sy) else outPath.lineTo(sx, sy)
            outPath.quadraticTo(cx, cy, ex, ey)
        }
        outPath.close()
    }

    fun buildHexPath(
        center: Offset,
        radius: Float,
        rotationRad: Float = 0f,
        cornerFactor: Float = 0.14f
    ): Path {
        val vertices = Array(6) { i ->
            val angle = (60.0 * i) * PI / 180.0 + rotationRad
            Offset(
                x = center.x + radius * cos(angle).toFloat(),
                y = center.y + radius * sin(angle).toFloat() * ISO_Y
            )
        }

        val path = Path()
        for (i in 0 until 6) {
            val prev = vertices[(i + 5) % 6]
            val curr = vertices[i]
            val next = vertices[(i + 1) % 6]

            val start = Offset(
                curr.x + (prev.x - curr.x) * cornerFactor,
                curr.y + (prev.y - curr.y) * cornerFactor
            )
            val end = Offset(
                curr.x + (next.x - curr.x) * cornerFactor,
                curr.y + (next.y - curr.y) * cornerFactor
            )

            if (i == 0) path.moveTo(start.x, start.y) else path.lineTo(start.x, start.y)
            path.quadraticTo(curr.x, curr.y, end.x, end.y)
        }
        path.close()
        return path
    }
}

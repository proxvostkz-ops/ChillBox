package com.chill.box.games.hexa

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class HexMathTest {

    private fun donutCoords(): List<HexCoord> = buildList {
        for (q in -2..2) {
            for (r in -2..2) {
                if (kotlin.math.abs(q + r) <= 2 && !(q == 0 && r == 0)) {
                    add(HexCoord(q, r))
                }
            }
        }
    }

    @Test
    fun layoutRadiusAndOriginStayConstantAcrossRotation() {
        val coords = donutCoords()
        val base = HexMath.computeBoardLayout(coords, 30f, 1050f, 360f, 1650f, 3f, 132f, 0f)
        for (deg in listOf(39f, 60f, 143f, 180f, 219f, 270f, 345f)) {
            val rotated = HexMath.computeBoardLayout(coords, 30f, 1050f, 360f, 1650f, 3f, 132f, deg)
            assertEquals("radius drift at $deg", base.radius, rotated.radius, 0.001f)
            assertEquals("origin.x drift at $deg", base.screenOrigin.x, rotated.screenOrigin.x, 0.001f)
            assertEquals("origin.y drift at $deg", base.screenOrigin.y, rotated.screenOrigin.y, 0.001f)
        }
    }

    @Test
    fun isPointInHexMatchesRotatedPolygonBoundaries() {
        val r = 100f
        val cx = 200f
        val cy = 300f
        val sqrt3 = sqrt(3f)
        for (deg in listOf(0f, 30f, 143f, 219f)) {
            val rad = (deg * PI / 180.0).toFloat()
            assertTrue(HexMath.isPointInHex(cx, cy, cx, cy, r, rad))
            for (i in 0 until 6) {
                val va = (60.0 * i * PI / 180.0).toFloat() + rad
                assertTrue(HexMath.isPointInHex(cx + r * 0.98f * cos(va), cy + r * 0.98f * sin(va) * HexMath.ISO_Y, cx, cy, r, rad))
                assertFalse(HexMath.isPointInHex(cx + r * 1.02f * cos(va), cy + r * 1.02f * sin(va) * HexMath.ISO_Y, cx, cy, r, rad))
                val ea = ((60.0 * i + 30.0) * PI / 180.0).toFloat() + rad
                val inr = r * sqrt3 * 0.5f
                assertTrue(HexMath.isPointInHex(cx + inr * 0.98f * cos(ea), cy + inr * 0.98f * sin(ea) * HexMath.ISO_Y, cx, cy, r, rad))
                assertFalse(HexMath.isPointInHex(cx + inr * 1.02f * cos(ea), cy + inr * 1.02f * sin(ea) * HexMath.ISO_Y, cx, cy, r, rad))
            }
        }
    }

    @Test
    fun stackStepAndThicknessArePositiveAndBounded() {
        val (step1, thick1) = HexMath.stackStepAndThickness(1, 14.5f, 132f)
        assertEquals(14.5f, step1, 0.001f)
        assertTrue(thick1 >= 14.5f)

        val (step15, thick15) = HexMath.stackStepAndThickness(15, 14.5f, 132f)
        assertEquals(132f, step15 * 14f, 0.01f)
        assertTrue(thick15 >= 3f)
    }
}

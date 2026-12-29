package com.chill.box.hub

import com.chill.box.core.*
import org.junit.Assert.*
import org.junit.Test

class DisplayRegressionTest {
    @Test fun controlsFitAboveSystemBarsWhenMinimumBoardFits() {
        for (width in listOf(296, 336, 388, 540)) for (screen in listOf(568, 640, 760, 915, 1024))
            for (nav in listOf(0, 24, 48, 80)) for (fixed in listOf(214, 270, 310, 380)) {
                val available = screen - nav - 32 - 24
                val board = challengeSidePx(width, available, fixed, 10, 200)
                assertTrue(board in 200..width)
                if (available >= fixed + 230) assertTrue(fixed + 30 + board <= available)
                else assertEquals(200, board)
            }
    }

    @Test fun secondButtonShrinksTheFieldBeforeItNeedsScrolling() {
        assertEquals(360, challengeSidePx(360, 620, 220, 10, 200))
        assertEquals(310, challengeSidePx(360, 620, 280, 10, 200))
    }

    @Test fun contrastKeepsTextAndFaceWhileStylesVary() {
        for (color in TileColor.entries) {
            val tiles = VisualStyle.entries.map {
                val palette = appPaletteFor(GameTheme.HIGH_CONTRAST, it, false)
                assertEquals(it, palette.visualStyle)
                assertTrue(palette.isHighContrast)
                palette.tileStyle(color)
            }
            assertEquals(1, tiles.map { it.textColor }.distinct().size)
            assertEquals(1, tiles.map { it.top }.distinct().size)
            assertEquals(4, tiles.distinct().size)
        }
    }
}

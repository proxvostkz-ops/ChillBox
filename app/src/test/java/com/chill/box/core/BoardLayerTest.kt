package com.chill.box.core

import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import org.junit.Assert.*
import org.junit.Test

class BoardLayerTest {
    @Test fun selfReferencingDrawDensityReproducesOriginalFailure() {
        val scope = CanvasDrawScope()
        scope.drawContext.density = scope
        assertThrows(StackOverflowError::class.java) { scope.density }
    }

    @Test fun recordedDensityIsDetachedFromEveryLaterDraw() {
        val scope = CanvasDrawScope()
        repeat(1000) {
            val dpi = 1f + it % 4
            scope.drawContext.density = Density(dpi, 1.2f)
            val recorded = scope.boardDensity()
            assertNotSame(scope, recorded)
            scope.drawContext.density = recorded
            assertEquals(dpi, scope.density, 0f)
            assertEquals(1.2f, scope.fontScale, 0f)
            scope.drawContext.density = Density(5f, 2f)
            assertEquals(dpi, recorded.density, 0f)
        }
    }
}

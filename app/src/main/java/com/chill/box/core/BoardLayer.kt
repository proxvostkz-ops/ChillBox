package com.chill.box.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil

// DrawScope is itself a Density. Retaining it in the layer can make
// CanvasDrawScope.drawContext.density point back to its own getter.
internal fun DrawScope.boardDensity(): Density = Density(density, fontScale)

// Each board owns its display list. Compose releases it on disposal. A cache miss
// records drawing commands in the current density and size, without a bitmap copy.
internal class BoardLayer(private val layer: GraphicsLayer) {
    private var measured = Size.Zero
    private var dpi = 0f
    private var textScale = 0f
    private var direction: LayoutDirection? = null
    private var variant = false

    fun invalidate() { measured = Size.Zero }

    fun render(scope: DrawScope, alternate: Boolean, content: DrawScope.() -> Unit) = with(scope) {
        if (size.minDimension <= 0f) return@with
        if (measured != size || density != dpi || fontScale != textScale ||
            layoutDirection != direction || variant != alternate) {
            // Use the member overload, not DrawScope.GraphicsLayer.record.
            layer.record(
                boardDensity(), layoutDirection,
                IntSize(ceil(size.width).toInt(), ceil(size.height).toInt()), content
            )
            measured = size
            dpi = density
            textScale = fontScale
            direction = layoutDirection
            variant = alternate
        }
        drawLayer(layer)
    }
}

@Composable
internal fun rememberBoardLayer(vararg inputs: Any?): BoardLayer {
    val layer = rememberGraphicsLayer()
    return remember(layer, *inputs) { BoardLayer(layer) }
}

internal fun DrawScope.cachedBoard(
    cache: BoardLayer, alternate: Boolean = false, content: DrawScope.() -> Unit
) = cache.render(this, alternate, content)

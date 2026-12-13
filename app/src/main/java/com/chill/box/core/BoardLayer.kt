package com.chill.box.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.LayoutDirection

// Each board owns its display list. Compose releases it on disposal. A cache miss
// records drawing commands in the current density and size, without a bitmap copy.
internal class BoardLayer(private val layer: GraphicsLayer) {
    private var measured = Size.Zero
    private var dpi = 0f
    private var direction: LayoutDirection? = null
    private var variant = false

    fun render(scope: DrawScope, alternate: Boolean, content: DrawScope.() -> Unit) = with(scope) {
        if (size.minDimension <= 0f) return@with
        if (measured != size || density != dpi || layoutDirection != direction || variant != alternate) {
            layer.record { content() }
            measured = size
            dpi = density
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

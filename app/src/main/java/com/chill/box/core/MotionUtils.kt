package com.chill.box.core

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Shared physics easing & tactile press micro-interactions for 90/120 Hz smoothness across ChillBox.
 */
object ChillMotion {

    fun easeOutCubic(t: Float): Float {
        val inv = 1f - t.coerceIn(0f, 1f)
        return 1f - inv * inv * inv
    }

    fun easeInOutCubic(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return if (x < 0.5f) 4f * x * x * x else 1f - (-2f * x + 2f).let { it * it * it } / 2f
    }

    fun easeOutBack(t: Float, overshoot: Float = 1.45f): Float {
        val x = t.coerceIn(0f, 1f)
        val c3 = overshoot + 1f
        val xm = x - 1f
        return (1f + c3 * xm * xm * xm + overshoot * xm * xm).coerceAtLeast(0f)
    }

    /**
     * Smooth damped spring impact bounce: peaks quickly then settles cleanly to 0f.
     */
    fun dampedBounce(t: Float, frequency: Double = 1.8, decay: Double = 5.0): Float {
        val x = t.coerceIn(0f, 1f)
        return (sin(x * PI * frequency) * exp(-x * decay)).toFloat()
    }
}

/**
 * Tactile spring-loaded clickable modifier: smoothly squishes down when pressed and rebounds with
 * juicy spring physics — zero wooden snap!
 */
fun Modifier.tactileClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.94f,
    pressedDropPx: Float = 3f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "tactile_scale"
    )
    val dropY by animateFloatAsState(
        targetValue = if (isPressed && enabled) pressedDropPx else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "tactile_drop"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationY = dropY
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

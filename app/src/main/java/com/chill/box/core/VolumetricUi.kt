package com.chill.box.core

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

val LocalUiClickSound = staticCompositionLocalOf<() -> Unit> { {} }

/**
 * 4-Style Volumetric 3D push-button / card surface:
 * - RETRO_8BIT: Double-stepped NES pixel bevels + hard stepped 3D shadow block
 * - ARCADE_16BIT: SNES metallic-stone arcade bezel with golden top ridge & corner rivets
 * - LOW_POLY_3D: Chamfered CutCornerShape with diagonal sunlit/shaded flat-polygon facet split
 * - CARTOON: Glossy domed gradient with specular highlight pill & bold comic ink outline
 */
@Composable
fun Volumetric3DSurface(
    modifier: Modifier = Modifier,
    faceTop: Color,
    faceBottom: Color,
    lipColor: Color,
    borderColor: Color,
    cornerDp: Dp = 18.dp,
    depthDp: Dp = 5.5.dp,
    enabled: Boolean = true,
    isAccentFace: Boolean = false,
    showSpecular: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    contentAlignment: Alignment = Alignment.Center,
    externalPressed: Boolean? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalAppPalette.current
    val shape = palette.shape(cornerDp)
    val alpha = if (enabled) 1f else 0.46f

    val interactionSource = remember { MutableInteractionSource() }
    val internalPressed by interactionSource.collectIsPressedAsState()
    val pressed = enabled && (externalPressed ?: internalPressed)

    val effectiveDepth = if (palette.isHighContrast) {
        (depthDp.value * 0.55f).dp.coerceAtLeast(2.5.dp)
    } else {
        depthDp
    }
    val sideDepth = if (palette.isPixelFamily) {
        (effectiveDepth.value * (if (palette.isRetro) 0.48f else 0.34f)).dp.coerceIn(1.5.dp, 3.5.dp)
    } else {
        0.dp
    }

    val pressRatio by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "vol3d_press"
    )

    val uiClickSound = LocalUiClickSound.current
    val baseClickMod = if (onClick != null && externalPressed == null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = {
                uiClickSound()
                onClick()
            }
        )
    } else {
        Modifier
    }

    val shadowElev = if (!palette.isHighContrast && !palette.isPixelFamily && palette.powerProfile != PowerProfile.ECO && enabled) {
        (7.0f - pressRatio * 4.8f).coerceAtLeast(1.6f).dp
    } else {
        0.dp
    }

    val facetPath = remember { Path() }

    Box(
        modifier = modifier
            .then(baseClickMod),
        propagateMinConstraints = true
    ) {
        // 1. Stationary 3D Pedestal Base
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = (effectiveDepth.value * 0.35f).dp)
                .let {
                    if (shadowElev > 0.dp) {
                        it.shadow(
                            elevation = shadowElev,
                            shape = shape,
                            ambientColor = palette.shadowColor,
                            spotColor = if (isAccentFace) lipColor.copy(alpha = 0.42f) else palette.shadowColor
                        )
                    } else {
                        it
                    }
                }
                .clip(shape)
                .drawWithCache {
                    val side = lipColor.copy(alpha = alpha)
                    val finish = when {
                        palette.isHighContrast || palette.isRetro -> null
                        else -> Brush.horizontalGradient(
                            0f to lerp(side, palette.shadowColor.copy(alpha = alpha), 0.25f),
                            0.08f to lerp(side, Color.White.copy(alpha = alpha), 0.20f),
                            0.24f to side,
                            0.88f to lerp(side, palette.shadowColor.copy(alpha = alpha), 0.18f),
                            1f to side
                        )
                    }
                    onDrawBehind { if (finish != null) drawRect(finish) else drawRect(side) }
                }
                .border(
                    width = palette.frameBorderDp(2.dp),
                    color = borderColor.copy(alpha = alpha),
                    shape = shape
                )
        )

        // 2. Mechanically Depressible Top Face Cap with 4-Style Material Finish
        Box(
            modifier = Modifier
                .padding(bottom = effectiveDepth, end = sideDepth)
                .graphicsLayer {
                    val travelY = effectiveDepth.toPx() * 0.72f
                    val travelX = sideDepth.toPx() * 0.65f
                    translationY = pressRatio * travelY
                    translationX = pressRatio * travelX
                }
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            faceTop.copy(alpha = alpha),
                            faceBottom.copy(alpha = alpha)
                        )
                    )
                )
                .studioSurfaceFinish(palette, cornerDp, showSpecular, isAccentFace, alpha)
                .border(
                    width = palette.frameBorderDp(2.dp),
                    color = borderColor.copy(alpha = alpha),
                    shape = shape
                )
                .padding(contentPadding),
            contentAlignment = contentAlignment,
            content = content
        )
    }
}

fun brightenForCap(base: Color, amount: Float = 0.22f): Color =
    lerp(base, Color.White, amount.coerceIn(0f, 1f))

fun darkenForLip(base: Color, amount: Float = 0.30f): Color =
    lerp(base, Color.Black, amount.coerceIn(0f, 1f))

/** Paints the finish inside the surface without changing its size or input handling. */
internal fun Modifier.studioSurfaceFinish(
    palette: AppPalette,
    cornerDp: Dp,
    showSpecular: Boolean = true,
    accent: Boolean = false,
    alpha: Float = 1f
): Modifier {
    if (!showSpecular) return this
    if (palette.isHighContrast) return drawWithCache {
        val unit = density
        val line = palette.accentBlue.copy(alpha = .83f * alpha)
        val w = size.width
        val h = size.height
        val inset = 4f * unit
        val span = minOf(w * .24f, 32f * unit)
        onDrawBehind {
            if (minOf(w, h) > 16f * unit) when (palette.visualStyle) {
                VisualStyle.RETRO_8BIT -> {
                    drawRect(line, Offset(inset, inset), Size(span, 2f * unit))
                    drawRect(line, Offset(inset, inset), Size(2f * unit, h * .2f))
                }
                VisualStyle.ARCADE_16BIT -> {
                    drawRect(line, Offset(inset, inset), Size(w - inset * 2, unit))
                    drawRect(palette.accentSage.copy(alpha = alpha), Offset(inset * 2, inset + unit), Size(span, unit))
                }
                VisualStyle.LOW_POLY_3D -> {
                    drawLine(line, Offset(inset, h * .45f), Offset(w * .2f, inset), 2f * unit)
                    drawLine(line, Offset(w - inset, h * .55f), Offset(w * .8f, h - inset), 2f * unit)
                }
                VisualStyle.CARTOON -> drawRoundRect(line, Offset(w * .24f, inset),
                    Size(w * .52f, 2f * unit), CornerRadius(unit))
            }
        }
    }
    return drawWithCache {
        val w = size.width
        val h = size.height
        val dark = palette.isDarkSurface
        val radius = cornerDp.toPx()
        val sheen = Brush.linearGradient(
            0f to Color.White.copy(alpha = (if (dark) 0.18f else if (accent) 0.29f else 0.42f) * alpha),
            0.52f to Color.Transparent,
            1f to palette.shadowColor.copy(alpha = (if (dark) 0.20f else 0.10f) * alpha),
            start = Offset.Zero,
            end = Offset(w * 0.55f, h)
        )
        val edge = Brush.verticalGradient(
            0f to Color.White.copy(alpha = (if (dark) 0.28f else 0.53f) * alpha),
            0.55f to Color.Transparent,
            1f to palette.shadowColor.copy(alpha = 0.24f * alpha)
        )
        val facet = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w * 0.66f, h * 0.27f)
            lineTo(0f, h * 0.82f)
            close()
        }
        val lowerFacet = Path().apply {
            moveTo(w, h)
            lineTo(w, h * 0.32f)
            lineTo(w * 0.26f, h)
            close()
        }
        val pixel = density.coerceAtLeast(1f)
        onDrawWithContent {
            if (size.minDimension > 6 * density) {
                when (palette.visualStyle) {
                    VisualStyle.RETRO_8BIT -> {
                        val light = palette.surfaceHighlight.copy(alpha = (if (dark) 0.44f else 0.64f) * alpha)
                        val shade = palette.shadowColor.copy(alpha = 0.32f * alpha)
                        val step = pixel * 2
                        drawRect(light, Offset(step, 0f), Size(w - 2 * step, step))
                        drawRect(light, Offset(0f, step), Size(step, h - 2 * step))
                        drawRect(shade, Offset(step, h - step), Size(w - 2 * step, step))
                        drawRect(shade, Offset(w - step, step), Size(step, h - 2 * step))
                    }
                    VisualStyle.ARCADE_16BIT -> {
                        val gold = lerp(palette.surfaceHighlight, Color(0xFFFFD993), 0.46f)
                        val inset = pixel * 2
                        drawRect(gold.copy(alpha = (if (dark) 0.45f else 0.65f) * alpha),
                            Offset(inset, inset), Size(w - 2 * inset, pixel))
                        drawRect(gold.copy(alpha = 0.20f * alpha), Offset(inset, inset + pixel),
                            Size(w - 2 * inset, pixel))
                        drawRect(palette.shadowColor.copy(alpha = 0.24f * alpha),
                            Offset(inset, h - inset - pixel), Size(w - 2 * inset, pixel))
                    }
                    VisualStyle.LOW_POLY_3D -> {
                        drawPath(facet, Color.White.copy(alpha = (if (dark) 0.11f else 0.24f) * alpha))
                        drawPath(lowerFacet, palette.shadowColor.copy(alpha = (if (dark) 0.22f else 0.13f) * alpha))
                    }
                    VisualStyle.CARTOON -> {
                        drawRect(sheen)
                        val inset = 2f * density
                        drawRoundRect(edge, Offset(inset, inset),
                            Size(w - 2 * inset, h - 2 * inset),
                            CornerRadius((radius - inset).coerceAtLeast(0f)),
                            style = Stroke(1.25f * density))
                    }
                }
            }
            drawContent()
        }
    }
}

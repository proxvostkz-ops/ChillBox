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
import androidx.compose.ui.draw.drawWithContent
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
    val sideDepth = if (palette.isPixelFamily && !palette.isHighContrast) {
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

    val shadowElev = if (!palette.isHighContrast && !palette.isPixelFamily && enabled) {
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
                .drawWithCache {
                    val dark = palette.isDarkSurface
                    val shine = if (palette.isCartoon && showSpecular && !palette.isHighContrast) {
                        val white = Color.White
                        val light = when {
                            isAccentFace -> 0.36f
                            dark -> 0.12f
                            else -> 0.84f
                        } * alpha
                        Brush.linearGradient(
                            0f to white.copy(alpha = light),
                            0.37f to white.copy(alpha = light * 0.14f),
                            0.65f to white.copy(alpha = 0f),
                            1f to palette.shadowColor.copy(alpha = (if (dark) 0.28f else 0.075f) * alpha),
                            start = Offset.Zero, end = Offset(size.width * 0.58f, size.height)
                        )
                    } else null
                    val bevel = if (shine != null) Brush.verticalGradient(
                        0f to Color.White.copy(alpha = (if (dark) 0.40f else 0.86f) * alpha),
                        0.45f to Color.White.copy(alpha = 0f),
                        1f to palette.shadowColor.copy(alpha = (if (dark) 0.54f else 0.19f) * alpha)
                    ) else null
                    onDrawBehind {
                        if (shine != null && bevel != null && size.minDimension > 6f * density) {
                            drawRect(shine)
                            val rim = minOf(3.8f * density, size.minDimension * 0.105f)
                            val rad = (cornerDp.toPx() - rim).coerceAtLeast(0f)
                            drawRoundRect(
                                bevel, Offset(rim, rim), Size(size.width - 2 * rim, size.height - 2 * rim),
                                CornerRadius(rad, rad), style = Stroke(rim)
                            )
                        }
                    }
                }
                .drawWithContent {
                    val w = size.width
                    val h = size.height

                    if (!palette.isHighContrast && showSpecular && w > 12f && h > 12f) {
                        when (palette.visualStyle) {
                            VisualStyle.RETRO_8BIT -> {
                                // Crisp 8-Bit NES 2-step pixel bevel + corner shine pixel
                                val bevel = (2.6f * density).coerceAtLeast(2f).coerceAtMost(minOf(w, h) * 0.16f)
                                val topBright = if (isAccentFace) {
                                    Color.White.copy(alpha = alpha * 0.44f)
                                } else {
                                    palette.surfaceHighlight.copy(alpha = alpha * (if (palette.isDarkSurface) 0.48f else 0.92f))
                                }
                                val botShade = Color.Black.copy(alpha = alpha * (if (palette.isDarkSurface) 0.36f else 0.16f))

                                drawRect(topBright, Offset(0f, 0f), Size(w, bevel))
                                drawRect(topBright.copy(alpha = topBright.alpha * 0.85f), Offset(0f, 0f), Size(bevel, h))
                                drawRect(botShade, Offset(0f, h - bevel), Size(w, bevel))
                                drawRect(botShade, Offset(w - bevel, 0f), Size(bevel, h))
                                val dot = (bevel * 1.15f).coerceIn(2.5f, 5.5f)
                                drawRect(
                                    color = Color.White.copy(alpha = alpha * 0.56f),
                                    topLeft = Offset(bevel * 1.35f, bevel * 1.35f),
                                    size = Size(dot, dot)
                                )
                            }

                            VisualStyle.ARCADE_16BIT -> {
                                // 16-Bit SNES Metallic/Stone Arcade Bevel + Inner Recessed Groove + Corner Rivets!
                                val bevel = (2.4f * density).coerceAtLeast(2f).coerceAtMost(minOf(w, h) * 0.14f)
                                val goldSheen = if (isAccentFace) {
                                    Color(0xFFFFF3B8).copy(alpha = alpha * 0.46f)
                                } else {
                                    palette.surfaceHighlight.copy(alpha = alpha * (if (palette.isDarkSurface) 0.36f else 0.78f))
                                }
                                val darkEdge = Color.Black.copy(alpha = alpha * (if (palette.isDarkSurface) 0.34f else 0.16f))

                                // Top metallic specular strip & left light bevel
                                drawRect(goldSheen, Offset(0f, 0f), Size(w, bevel * 1.15f))
                                drawRect(goldSheen.copy(alpha = goldSheen.alpha * 0.65f), Offset(0f, 0f), Size(bevel, h))
                                // Subtle 1px inner gold/emerald accent line
                                drawRect(
                                    color = (if (isAccentFace) Color.White else palette.accentBlue).copy(alpha = alpha * 0.20f),
                                    topLeft = Offset(bevel, bevel * 1.2f),
                                    size = Size((w - bevel * 2f).coerceAtLeast(1f), 1.4f * density)
                                )
                                // Shaded bottom & right bevel
                                drawRect(darkEdge, Offset(0f, h - bevel * 1.2f), Size(w, bevel * 1.2f))
                                drawRect(darkEdge.copy(alpha = darkEdge.alpha * 0.7f), Offset(w - bevel, 0f), Size(bevel, h))

                                // 4 tiny arcade corner rivets on medium/large buttons & cards
                                if (w > 64f * density && h > 34f * density) {
                                    val rOff = 6.5f * density
                                    val rSz = 2.4f * density
                                    val rivetCol = palette.border.copy(alpha = alpha * 0.55f)
                                    val rivetHi = Color.White.copy(alpha = alpha * 0.55f)
                                    val pts = arrayOf(
                                        Offset(rOff, rOff),
                                        Offset(w - rOff, rOff),
                                        Offset(rOff, h - rOff),
                                        Offset(w - rOff, h - rOff)
                                    )
                                    for (pt in pts) {
                                        drawRect(rivetCol, Offset(pt.x - rSz * 0.5f, pt.y - rSz * 0.5f), Size(rSz, rSz))
                                        drawRect(rivetHi, Offset(pt.x - rSz * 0.5f, pt.y - rSz * 0.5f), Size(rSz * 0.5f, rSz * 0.5f))
                                    }
                                }
                            }

                            VisualStyle.LOW_POLY_3D -> {
                                // Flat-Shaded Low-Poly 3D Facet Split (sunlit upper-left triangle vs cool lower-right triangle!)
                                facetPath.rewind()
                                facetPath.moveTo(0f, 0f)
                                facetPath.lineTo(w, 0f)
                                facetPath.lineTo(0f, h)
                                facetPath.close()
                                drawPath(
                                    path = facetPath,
                                    color = Color.White.copy(alpha = (if (isAccentFace) 0.16f else if (palette.isDarkSurface) 0.08f else 0.42f) * alpha)
                                )

                                // Secondary triangular light facet along top edge
                                facetPath.rewind()
                                facetPath.moveTo(0f, 0f)
                                facetPath.lineTo(w, 0f)
                                facetPath.lineTo(w * 0.62f, h * 0.34f)
                                facetPath.close()
                                drawPath(
                                    path = facetPath,
                                    color = Color.White.copy(alpha = (if (isAccentFace) 0.18f else if (palette.isDarkSurface) 0.07f else 0.32f) * alpha)
                                )

                                // Cool flat shadow facet on lower-right corner
                                facetPath.rewind()
                                facetPath.moveTo(w, h)
                                facetPath.lineTo(w, h * 0.38f)
                                facetPath.lineTo(w * 0.35f, h)
                                facetPath.close()
                                drawPath(
                                    path = facetPath,
                                    color = Color.Black.copy(alpha = (if (isAccentFace) 0.12f else if (palette.isDarkSurface) 0.18f else 0.06f) * alpha)
                                )

                                // Crisp geometric top ridge highlight
                                drawLine(
                                    color = Color.White.copy(alpha = (if (palette.isDarkSurface) 0.28f else 0.85f) * alpha),
                                    start = Offset(0f, 1.5f * density),
                                    end = Offset(w, 1.5f * density),
                                    strokeWidth = 2.2f * density
                                )
                            }

                            VisualStyle.CARTOON -> {
                                // Small, curved studio reflection clear of the label.
                                if (isAccentFace && w > 36f * density && h > 22f * density) {
                                    val r = minOf(cornerDp.toPx(), h * 0.45f, w * 0.35f)
                                    val inset = minOf(4f * density, r * 0.48f)
                                    val diameter = 2f * (r - inset)
                                    if (diameter > 0f) {
                                        drawArc(
                                            Color.White.copy(alpha = 0.68f * alpha), 196f, 66f, false,
                                            Offset(inset, inset), Size(diameter, diameter),
                                            style = Stroke(width = 1.9f * density, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    drawContent()

                    // Fine inner rim: gives the cartoon surfaces a cleaner glass/enamel finish
                    // without changing their bounds, content layout or touch target.
                    if (!palette.isHighContrast && palette.isCartoon && showSpecular && w > 18f * density && h > 18f * density) {
                        val inset = 2.35f * density
                        val rimWidth = 0.9f * density
                        val corner = (cornerDp.toPx() - inset).coerceAtLeast(1f)
                        drawRoundRect(
                            color = palette.surfaceHighlight.copy(
                                alpha = (if (palette.isDarkSurface) 0.24f else 0.68f) * alpha
                            ),
                            topLeft = Offset(inset, inset),
                            size = Size(w - inset * 2f, h - inset * 2f),
                            cornerRadius = CornerRadius(corner, corner),
                            style = Stroke(width = rimWidth)
                        )
                    }
                }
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

package com.chill.box.core

import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.min

data class WindowLayoutInfo(
    val widthDp: Float,
    val heightDp: Float,
    val isTablet: Boolean,
    val isLandscapeSplit: Boolean,
    val isCompactHeight: Boolean,
    val sidebarWidthDp: Dp,
    val maxPortraitContentDp: Dp
)

fun computeWindowLayout(widthDp: Float, heightDp: Float): WindowLayoutInfo {
    val minSide = min(widthDp, heightDp)
    val isTablet = minSide >= 520f
    val isLandscapeSplit = widthDp >= 640f && widthDp > heightDp * 1.05f && heightDp >= 340f
    val isCompactHeight = heightDp < 500f
    val sidebarW = (widthDp * 0.29f).coerceIn(238f, 336f).dp
    val maxPortrait = if (isTablet) 680.dp else 540.dp
    return WindowLayoutInfo(
        widthDp = widthDp,
        heightDp = heightDp,
        isTablet = isTablet,
        isLandscapeSplit = isLandscapeSplit,
        isCompactHeight = isCompactHeight,
        sidebarWidthDp = sidebarW,
        maxPortraitContentDp = maxPortrait
    )
}

@Composable
fun rememberDialogMaxWidth(widePrefer: Boolean = false): Dp {
    val cfg = LocalConfiguration.current
    val w = cfg.screenWidthDp
    val h = cfg.screenHeightDp
    val minSide = min(w, h)
    return when {
        widePrefer && w >= 840 -> 720.dp
        widePrefer && w >= 600 -> 660.dp
        minSide >= 600 -> 520.dp
        w > h && w >= 560 -> 540.dp
        else -> 390.dp
    }
}

/**
 * Captures real Activity WindowInsets.safeDrawing on ALL 4 edges (top, bottom, left, right)
 * BEFORE entering a Dialog window (where Android 15/16 resets insets to 0).
 * Handles portrait 3-button nav bars, tablet bars, AND landscape left/right cutouts & nav bars.
 */
@Composable
fun rememberSafeDialogPadding(): PaddingValues {
    val cfg = LocalConfiguration.current
    val density = LocalDensity.current
    val layoutDir = LocalLayoutDirection.current
    val isLandscape = cfg.screenWidthDp > cfg.screenHeightDp
    val isShortH = cfg.screenHeightDp < 520

    val safe = WindowInsets.safeDrawing.union(LocalHostInsets.current)
    val topPx = safe.getTop(density)
    val botPx = safe.getBottom(density)
    val leftPx = safe.getLeft(density, layoutDir)
    val rightPx = safe.getRight(density, layoutDir)

    val topDp = with(density) { topPx.toDp() }
    val botDp = with(density) { botPx.toDp() }
    val leftDp = with(density) { leftPx.toDp() }
    val rightDp = with(density) { rightPx.toDp() }

    val safeTop = maxOf(topDp, if (isShortH) 10.dp else 28.dp) + if (isShortH) 6.dp else 12.dp
    val safeBottom = maxOf(botDp, if (isShortH) 12.dp else 54.dp) + if (isShortH) 6.dp else 14.dp
    val safeLeft = maxOf(leftDp, if (isLandscape) 20.dp else 14.dp) + if (isLandscape && leftPx > 0) 8.dp else 0.dp
    val safeRight = maxOf(rightDp, if (isLandscape) 20.dp else 14.dp) + if (isLandscape && rightPx > 0) 8.dp else 0.dp

    return PaddingValues(
        start = safeLeft,
        top = safeTop,
        end = safeRight,
        bottom = safeBottom
    )
}

@Composable
fun TabletSidebarPanel(
    width: Dp,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalAppPalette.current
    val shape = palette.shape(if (compact) 20.dp else 26.dp)
    val padH = if (compact) 10.dp else 14.dp
    val padV = if (compact) 10.dp else 14.dp

    Box(
        modifier = modifier
            .width(width)
            .fillMaxHeight()
            .let {
                if (!palette.isHighContrast && !palette.isPixelFamily) {
                    it.shadow(6.dp, shape, ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
                } else {
                    it
                }
            }
            .clip(shape)
            .background(palette.surfaceLip)
            .padding(
                end = if (palette.isPixelFamily && !palette.isHighContrast) 3.5.dp else 0.dp,
                bottom = palette.lipDp(4.dp)
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(palette.surfaceTop, palette.surface)
                    )
                )
                .border(
                    width = palette.frameBorderDp(2.dp),
                    color = palette.border,
                    shape = shape
                )
                .padding(horizontal = padH, vertical = padV),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
            content = content
        )
    }
}

@Composable
fun TabletDualStatCard(
    leftLabel: String,
    leftValue: String,
    rightLabel: String,
    rightValue: String,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    val shape = palette.shape(if (compact) 14.dp else 18.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(palette.surfaceAlt)
            .border(
                width = palette.frameBorderDp(1.8.dp),
                color = palette.border,
                shape = shape
            )
            .padding(horizontal = 10.dp, vertical = if (compact) 7.dp else 11.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = leftLabel,
                color = palette.textSecondary,
                fontSize = if (compact) 10.sp else 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = leftValue,
                color = palette.textPrimary,
                fontSize = if (compact) 17.sp else 21.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier = Modifier
                .width(if (palette.isRetro) 2.dp else 1.5.dp)
                .height(if (compact) 26.dp else 34.dp)
                .background(palette.border.copy(alpha = 0.55f))
        )
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = rightLabel,
                color = palette.textSecondary,
                fontSize = if (compact) 10.sp else 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = rightValue,
                color = palette.textPrimary,
                fontSize = if (compact) 17.sp else 21.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TabletStatusBox(
    text: String,
    accent: Boolean,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    val shape = palette.shape(14.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(if (compact) 46.dp else 66.dp)
            .clip(shape)
            .background(if (accent) palette.accentSageSoft else palette.surfaceAlt)
            .border(
                width = if (accent || palette.isHighContrast || palette.isRetro) 2.dp else 1.5.dp,
                color = if (accent) palette.accentSage else palette.border,
                shape = shape
            )
            .padding(horizontal = 10.dp, vertical = if (compact) 4.dp else 6.dp),
        contentAlignment = Alignment.Center
    ) {
        StudioStatusText(
            text = text,
            accent = accent,
            fontSizeSp = if (compact) 13 else 15,
            maxLines = 2
        )
    }
}

@Composable
fun TabletDialogModifier(widePrefer: Boolean = false, cornerDp: Dp = 28.dp): Modifier {
    val palette = LocalAppPalette.current
    val maxW = rememberDialogMaxWidth(widePrefer = widePrefer)
    val shape = palette.shape(cornerDp)
    return Modifier
        .hostSafePadding()
        .padding(horizontal = 14.dp, vertical = 12.dp)
        .widthIn(max = maxW)
        .fillMaxWidth()
        .border(palette.frameBorderDp(2.2.dp), palette.border, shape)
}

// Dialog windows can report zero insets. Union takes the maximum on each edge
// and windowInsetsPadding consumes it for descendants, including nested screens.
internal val LocalHostInsets = staticCompositionLocalOf { WindowInsets(0, 0, 0, 0) }

@Composable
internal fun Modifier.hostSafePadding(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.union(LocalHostInsets.current))

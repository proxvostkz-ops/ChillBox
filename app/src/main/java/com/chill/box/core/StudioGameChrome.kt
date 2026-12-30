package com.chill.box.core

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal val LocalOpenStarPanel = staticCompositionLocalOf<() -> Unit> { {} }
// Used by timer-driven solo games while a star panel is covering the board.
internal val LocalStarPanelVisible = staticCompositionLocalOf { false }

@Composable
internal fun Modifier.openStarPanelOnClick(): Modifier {
    val open = LocalOpenStarPanel.current
    val playClick = LocalUiClickSound.current
    return clickable(role = Role.Button, onClickLabel = tr("Открыть звёзды", "Open star panel")) {
        playClick()
        open()
    }
}

data class StudioBoosterSpec(
    val icon: BoosterIcon,
    val title: String,
    val count: Int,
    val price: Int,
    val active: Boolean = false,
    val enabled: Boolean = true,
    val badgeOverride: String? = null,
    val onClick: () -> Unit
)

/**
 * Standardized 44dp top bar shared across all ChillBox games in portrait mode:
 * [ ← ]  [ Game Icon + Title Pill ]  [ Extra? ] [ Action (Undo/Pause) ] [ ⚙️ ]
 */
@Composable
fun StudioGameTopBar(
    title: String,
    iconType: ChillIconType,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    actionIconLabel: String? = null,
    actionEnabled: Boolean = true,
    onActionClick: (() -> Unit)? = null,
    secondaryIconLabel: String? = null,
    secondaryEnabled: Boolean = true,
    onSecondaryClick: (() -> Unit)? = null
) {
    val palette = LocalAppPalette.current
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val hasExtraBtns = (secondaryIconLabel != null && onSecondaryClick != null) &&
            (actionIconLabel != null && onActionClick != null)
        val isNarrow = maxWidth < 375.dp || (hasExtraBtns && maxWidth < 400.dp)
        val btnSize = if (isNarrow) 40.dp else 44.dp
        val gap = if (isNarrow) 5.dp else 7.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SharedIconButton(label = "←", buttonSize = btnSize, onClick = onBack)

            Volumetric3DSurface(
                modifier = Modifier
                    .weight(1f)
                    .height(btnSize),
                faceTop = palette.surfaceTop,
                faceBottom = palette.surface,
                lipColor = palette.surfaceLip,
                borderColor = palette.border,
                cornerDp = if (isNarrow) 14.dp else 16.dp,
                depthDp = 4.5.dp,
                showSpecular = false,
                contentPadding = PaddingValues(horizontal = if (isNarrow) 7.dp else 10.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    ChillVectorIcon(type = iconType, size = if (isNarrow) 15.dp else 18.dp, tint = palette.textPrimary)
                    Spacer(modifier = Modifier.width(if (isNarrow) 4.dp else 6.dp))
                    Text(
                        text = title,
                        color = palette.textPrimary,
                        fontSize = when {
                            palette.isRetro -> if (isNarrow) 11.sp else 13.sp
                            isNarrow -> 14.sp
                            else -> 16.sp
                        },
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (secondaryIconLabel != null && onSecondaryClick != null) {
                SharedIconButton(
                    label = secondaryIconLabel,
                    enabled = secondaryEnabled,
                    buttonSize = btnSize,
                    onClick = onSecondaryClick
                )
            }

            if (actionIconLabel != null && onActionClick != null) {
                SharedIconButton(
                    label = actionIconLabel,
                    enabled = actionEnabled,
                    buttonSize = btnSize,
                    onClick = onActionClick
                )
            }

            SharedIconButton(label = "⚙️", buttonSize = btnSize, onClick = onOpenSettings)
        }
    }
}

/**
 * Standardized 3-column commercial studio stat dashboard placed right under the TopBar:
 * eliminates empty top space and renders large, crisp, rolling numbers for Score / Best / Stars (or Level / Stat / Stars).
 */
@Composable
fun StudioStatStrip(
    leftLabel: String,
    leftValue: Int,
    midLabel: String,
    midValue: Int,
    stars: Int,
    modifier: Modifier = Modifier,
    midIcon: ChillIconType? = ChillIconType.TROPHY
) {
    val palette = LocalAppPalette.current
    val animLeft by animateIntAsState(targetValue = leftValue, animationSpec = tween(GameAnimation.millis(240).toInt()), label = "stat_l")
    val animMid by animateIntAsState(targetValue = midValue, animationSpec = tween(GameAnimation.millis(240).toInt()), label = "stat_m")
    val animStars by animateIntAsState(targetValue = stars, animationSpec = tween(GameAnimation.millis(240).toInt()), label = "stat_s")
    val shape = palette.shape(18.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .let {
                if (!palette.isHighContrast && !palette.isPixelFamily) {
                    it.shadow(4.dp, shape, ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
                } else {
                    it
                }
            }
            .clip(shape)
            .background(palette.surfaceLip)
            .padding(
                end = if (palette.isPixelFamily && !palette.isHighContrast) 3.dp else 0.dp,
                bottom = palette.lipDp(4.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(shape)
                .background(Brush.verticalGradient(listOf(palette.surfaceTop, palette.surface)))
                .border(palette.frameBorderDp(1.8.dp), palette.border, shape)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left stat (Score or Level)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = leftLabel,
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Text(
                    text = "$animLeft",
                    color = palette.textPrimary,
                    fontSize = if (palette.isRetro) 16.sp else 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .width(if (palette.isRetro) 2.dp else 1.4.dp)
                    .height(28.dp)
                    .background(palette.border.copy(alpha = 0.38f))
            )

            // Middle stat (Best or Moves/Remaining)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = midLabel,
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (midIcon != null) {
                        ChillVectorIcon(type = midIcon, size = 14.dp, tint = palette.textPrimary)
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = "$animMid",
                        color = palette.textPrimary,
                        fontSize = if (palette.isRetro) 16.sp else 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(if (palette.isRetro) 2.dp else 1.4.dp)
                    .height(28.dp)
                    .background(palette.border.copy(alpha = 0.38f))
            )

            // Right stat (Shared ChillBox Stars for Boosters)
            Column(
                modifier = Modifier.weight(0.92f).openStarPanelOnClick(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = tr("ЗВЁЗДЫ", "STARS"),
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    ChillVectorIcon(type = ChillIconType.STAR, size = 15.dp, tint = palette.textPrimary)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$animStars",
                        color = palette.textPrimary,
                        fontSize = if (palette.isRetro) 15.sp else 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Unified 3-Booster Studio Dock modeled after Hexa Sort's signature volumetric bar.
 * Works identically in Portrait bottom bar and Landscape tablet sidebar!
 */
@Composable
fun StudioBoosterDock(
    boosters: List<StudioBoosterSpec>,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    ultraCompact: Boolean = false
) {
    val palette = LocalAppPalette.current
    val dockShape = palette.shape(if (ultraCompact) 18.dp else if (compact) 20.dp else 24.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .let {
                if (!palette.isHighContrast && !palette.isPixelFamily) {
                    it.shadow(5.dp, dockShape, ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
                } else {
                    it
                }
            }
            .clip(dockShape)
            .background(palette.surfaceLip)
            .padding(
                end = if (palette.isPixelFamily && !palette.isHighContrast) 3.5.dp else 0.dp,
                bottom = palette.lipDp(4.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(dockShape)
                .background(Brush.verticalGradient(listOf(palette.surfaceTop, palette.surface)))
                .border(palette.frameBorderDp(1.8.dp), palette.border, dockShape)
                .padding(
                    horizontal = if (ultraCompact) 5.dp else 8.dp,
                    vertical = if (ultraCompact) 4.dp else if (compact) 6.dp else 8.dp
                ),
            horizontalArrangement = Arrangement.spacedBy(if (ultraCompact) 5.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            boosters.forEach { spec ->
                StudioBoosterChip(
                    spec = spec,
                    compact = compact,
                    ultraCompact = ultraCompact,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StudioBoosterChip(
    spec: StudioBoosterSpec,
    compact: Boolean,
    ultraCompact: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    val alpha = if (spec.enabled) 1f else 0.48f
    val faceTop = if (spec.active) brightenForCap(palette.accentSageSoft, 0.24f) else palette.surfaceTop
    val faceBot = if (spec.active) palette.accentSageSoft else palette.surfaceAlt
    val lip = if (spec.active) palette.accentSageLip else palette.surfaceLip
    val borderCol = if (spec.active) palette.accentSage else palette.border

    Volumetric3DSurface(
        modifier = modifier,
        faceTop = faceTop,
        faceBottom = faceBot,
        lipColor = lip,
        borderColor = borderCol,
        cornerDp = if (ultraCompact) 12.dp else 15.dp,
        depthDp = if (ultraCompact) 3.5.dp else 4.5.dp,
        enabled = spec.enabled,
        isAccentFace = spec.active,
        contentPadding = PaddingValues(
            horizontal = if (ultraCompact) 4.dp else 6.dp,
            vertical = if (ultraCompact) 4.dp else if (compact) 5.dp else 7.dp
        ),
        onClick = spec.onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                BoosterArtwork(spec.icon, if (ultraCompact) 24.dp else if (compact) 28.dp else 32.dp, spec.active, alpha)
                Spacer(modifier = Modifier.width(5.dp))
                val override = spec.badgeOverride
                when {
                    override != null -> {
                        Text(
                            text = override,
                            color = palette.accentSage.copy(alpha = alpha),
                            fontSize = if (ultraCompact) 11.sp else 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    spec.count > 0 -> {
                        Text(
                            text = "×${spec.count}",
                            color = palette.textPrimary.copy(alpha = alpha),
                            fontSize = if (ultraCompact) 12.sp else 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    else -> {
                        ChillVectorIcon(
                            type = ChillIconType.STAR,
                            size = if (ultraCompact) 14.dp else 16.dp,
                            tint = palette.textPrimary.copy(alpha = alpha)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "${spec.price}",
                            color = palette.textPrimary.copy(alpha = alpha),
                            fontSize = if (ultraCompact) 11.sp else 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = spec.title,
                color = if (spec.active) palette.textPrimary else palette.textSecondary,
                fontSize = if (ultraCompact || compact) 10.sp else 11.sp,
                lineHeight = if (ultraCompact || compact) 12.sp else 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = if (ultraCompact) 1 else 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}


@Composable
internal fun CompactBrixBoosters(boosters: List<StudioBoosterSpec>) {
    val p = LocalAppPalette.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        boosters.forEach { spec ->
            val label = spec.badgeOverride ?: if (spec.count > 0) "×${spec.count}" else "★${spec.price}"
            Volumetric3DSurface(
                modifier = Modifier.weight(1f).height(50.dp).semantics { contentDescription = spec.title },
                faceTop = if (spec.active) p.accentSageSoft else p.surfaceTop,
                faceBottom = p.surface, lipColor = p.surfaceLip,
                borderColor = if (spec.active) p.accentSage else p.border,
                enabled = spec.enabled, cornerDp = 10.dp, depthDp = 3.dp,
                contentPadding = PaddingValues(0.dp), onClick = spec.onClick
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BoosterArtwork(spec.icon, 23.dp, spec.active, if (spec.enabled) 1f else .48f)
                    Text(label, fontSize = 11.sp, lineHeight = 13.sp, color = p.textPrimary,
                        fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

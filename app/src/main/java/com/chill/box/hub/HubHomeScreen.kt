package com.chill.box.hub

import androidx.compose.foundation.background
import com.chill.box.city.TownRoot
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chill.box.R
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.chill.box.core.ChillBoxLogo
import com.chill.box.core.FloatingMascotAssistant
import com.chill.box.core.GamePreviewArtwork
import com.chill.box.core.HubGame
import com.chill.box.core.HubSettingsViewModel
import com.chill.box.core.TactileSecondaryButton
import com.chill.box.core.LocalAppPalette
import com.chill.box.core.LocalOpenStarPanel
import com.chill.box.core.SharedAboutDialog
import com.chill.box.core.SharedIconButton
import com.chill.box.core.ChillVectorIcon
import com.chill.box.core.ChillIconType
import com.chill.box.core.SharedSettingsDialog
import com.chill.box.core.TactileBackground
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import com.chill.box.core.Volumetric3DSurface
import com.chill.box.core.tr
import kotlinx.coroutines.delay
import com.chill.box.core.TileColor
import com.chill.box.core.showcaseLighting
import kotlin.math.min

private data class HubTileMeta(
    val game: HubGame,
    val tileColor: TileColor,
    val customAccent: Color? = null,
    val tagline: String,
    val badgeText: String
)

@Composable
fun HubHomeScreen(
    hubVm: HubSettingsViewModel,
    maxSupportedRefreshHz: Int,
    onSelectGame: (HubGame) -> Unit,
    resumeText: String? = null,
    onResumeGame: () -> Unit = {},
    onOpenChallenges: () -> Unit = {},
    onOpenDuelLobby: () -> Unit = {},
    onOpenPremium: () -> Unit = {},
    highlightChillTown: Boolean = false,
    onChillTownOpened: () -> Unit = {},
    onOpenAppTour: () -> Unit = {}
) {
    val settings by hubVm.settings.collectAsState()
    val musicInfo by hubVm.musicInfo.collectAsState()
    val summary by hubVm.summary.collectAsState()
    val stars by hubVm.stars.collectAsState()
    val bonusAvailable by hubVm.dailyBonusAvailable.collectAsState()
    val openStarPanel = LocalOpenStarPanel.current
    val starAction = if (bonusAvailable) tr("Ежедневный подарок", "Daily gift") else tr("Мой прогресс", "My progress")
    val palette = LocalAppPalette.current
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    val isPremium = com.chill.box.core.LocalPremium.current
    var townOpen by rememberSaveable { mutableStateOf(false) }
    if (townOpen && (isPremium || hubVm.hasLocalTown())) {
        TownRoot(hubVm) { townOpen = false }
        return
    }

    LaunchedEffect(Unit) {
        hubVm.refreshSummary()
    }

    val tileItems = HubGame.entries.map { game ->
        when (game) {
            HubGame.HEXA_SORT -> HubTileMeta(
                game = game,
                tileColor = TileColor.SAGE,
                tagline = tr("Сортировка гексов", "Hex stack sorting"),
                badgeText = if (summary.hexaInfinityBest > 0) {
                    tr("Поле ${summary.hexaLevel}/200 • ♾ ${summary.hexaInfinityBest}", "Lvl ${summary.hexaLevel}/200 • ♾ ${summary.hexaInfinityBest}")
                } else {
                    tr("Поле ${summary.hexaLevel} из 200", "Board ${summary.hexaLevel} of 200")
                }
            )
            HubGame.BLOCK_BLAST -> HubTileMeta(
                game = game,
                tileColor = TileColor.POWDER_BLUE,
                tagline = tr("Сетка 8×8 • Комбо", "8×8 grid • Combos"),
                badgeText = if (summary.blockBlastBest > 0) {
                    tr("Рекорд: ${summary.blockBlastBest}", "Best: ${summary.blockBlastBest}")
                } else {
                    tr("Сетка 8×8", "8×8 Grid")
                }
            )
            HubGame.WATER_SORT -> HubTileMeta(
                game = game,
                tileColor = TileColor.DUSTY_ROSE,
                tagline = tr("Сортировка цветов", "Color sorting"),
                badgeText = tr("Уровень ${summary.waterSortLevel}", "Level ${summary.waterSortLevel}")
            )
            HubGame.TETRIS -> HubTileMeta(
                game = game,
                tileColor = TileColor.CLAY,
                tagline = tr("Классика 10×20", "10×20 classic"),
                badgeText = if (summary.tetrisBest > 0) {
                    tr("Рекорд: ${summary.tetrisBest}", "Best: ${summary.tetrisBest}")
                } else {
                    tr("Классика 10×20", "10×20 Classic")
                }
            )
            HubGame.ARROWS -> HubTileMeta(
                game = game,
                tileColor = TileColor.APRICOT,
                tagline = tr("Освободи поле", "Clear the board"),
                badgeText = tr("Уровень ${summary.arrowsLevel}", "Level ${summary.arrowsLevel}")
            )
            HubGame.GAME_2048 -> HubTileMeta(
                game = game,
                tileColor = TileColor.LAVENDER,
                tagline = tr("Слияние чисел 4×4", "4×4 number merge"),
                badgeText = if (summary.game2048Best > 0) {
                    tr("Рекорд: ${summary.game2048Best}", "Best: ${summary.game2048Best}")
                } else {
                    tr("Числа 4×4", "4×4 Numbers")
                }
            )
            HubGame.MATCH_THREE -> HubTileMeta(
                game = game,
                tileColor = TileColor.DUSTY_ROSE,
                customAccent = Color(0xFFEF4444),
                tagline = tr("Самоцветы 8×8", "8×8 gems"),
                badgeText = if (summary.match3Best > 0) {
                    tr("Рекорд: ${summary.match3Best}", "Best: ${summary.match3Best}")
                } else {
                    tr("Самоцветы 8×8", "8×8 Gems")
                }
            )
            HubGame.LINES_98 -> HubTileMeta(
                game = game,
                tileColor = TileColor.BUTTER,
                tagline = tr("5 шаров в ряд • 9×9", "5 orbs in a row • 9×9"),
                badgeText = if (summary.lines98Best > 0) {
                    tr("Рекорд: ${summary.lines98Best}", "Best: ${summary.lines98Best}")
                } else {
                    tr("Классика 9×9", "9×9 Classic")
                }
            )
        }
    }

    TactileBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wDp = maxWidth.value
            val hDp = maxHeight.value
            val isTablet = min(wDp, hDp) >= 520f
            val isLandscapeWide = wDp >= 640f && wDp > hDp * 1.05f && hDp >= 340f
            // 4x2 in tablet landscape, 2x4 on phones & portrait tablets — all 8 tiles fit with ZERO scroll
            val columns = if (isLandscapeWide) 4 else 2
            val maxGridWidth = when {
                isLandscapeWide -> 1180.dp
                isTablet -> 740.dp
                else -> 560.dp
            }
            val isCompactH = hDp < 440f
            val gridGap = when {
                isCompactH -> 6.dp
                isTablet -> 14.dp
                hDp < 740f -> 7.dp
                else -> 9.dp
            }
            val rows = tileItems.chunked(columns)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .padding(
                        horizontal = if (isTablet) 24.dp else 12.dp,
                        vertical = if (isCompactH) 4.dp else if (isTablet) 12.dp else 8.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Clean, Non-Overlapping Top Header (adaptive down to 320-360dp narrow phones)
                val isNarrowW = !isTablet && wDp < 375f
                val headerBtnH = if (isCompactH) 38.dp else if (isNarrowW) 40.dp else 44.dp
                Row(
                    modifier = Modifier
                        .widthIn(max = maxGridWidth)
                        .fillMaxWidth()
                        .padding(bottom = if (isCompactH) 5.dp else if (isTablet) 12.dp else 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (isNarrowW) 5.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChillBoxLogo(size = if (isCompactH || isNarrowW) 34.dp else if (isTablet) 48.dp else 38.dp)
                        Spacer(modifier = Modifier.width(if (isNarrowW) 5.dp else 8.dp))
                        if (!isPremium && !hubVm.hasLocalTown()) {
                            // First visit: non-interactive ChillBox title only
                            Text(
                                text = stringResource(R.string.app_name),
                                color = palette.textPrimary,
                                fontSize = if (isTablet) 24.sp else if (palette.isRetro) 16.sp else 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            // Premium version: interactive ChillTown button (highlighted right after subscribing)
                            val townFaceTop = when {
                                highlightChillTown -> Color(0xFFFFEC99)
                                palette.isHighContrast -> palette.accentSage
                                else -> palette.accentSageSoft
                            }
                            val townFaceBottom = when {
                                highlightChillTown -> Color(0xFFE5A41F)
                                palette.isHighContrast -> palette.accentSage
                                else -> palette.surface
                            }
                            val townLip = if (highlightChillTown) Color(0xFF965D05) else palette.accentSageLip
                            val townBorder = if (highlightChillTown) Color(0xFFFFD54F) else palette.accentSage
                            val townInk = when {
                                highlightChillTown -> Color(0xFF281400)
                                palette.isHighContrast -> palette.onAccent
                                else -> palette.textPrimary
                            }
                            Volumetric3DSurface(
                                modifier = Modifier
                                    .height(headerBtnH)
                                    .widthIn(max = if (isTablet || isLandscapeWide) 210.dp else 156.dp),
                                faceTop = townFaceTop,
                                faceBottom = townFaceBottom,
                                lipColor = townLip,
                                borderColor = townBorder,
                                cornerDp = 15.dp,
                                depthDp = 4.5.dp,
                                isAccentFace = highlightChillTown || palette.isHighContrast,
                                contentPadding = PaddingValues(horizontal = if (isTablet) 12.dp else 9.dp, vertical = 4.dp),
                                onClick = {
                                    onChillTownOpened()
                                    townOpen = true
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    ChillVectorIcon(
                                        type = ChillIconType.HOME,
                                        size = 15.dp,
                                        tint = townInk,
                                        accent = townInk
                                    )
                                    Text(
                                        text = "ChillTown",
                                        color = townInk,
                                        fontSize = if (isTablet) 15.sp else if (palette.isRetro) 11.sp else 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (highlightChillTown) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFD81B60))
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Free -> Premium Crown button; Premium -> Multiplayer Network Play button
                        Volumetric3DSurface(
                            modifier = Modifier.height(headerBtnH),
                            faceTop = palette.accentBlueSoft,
                            faceBottom = palette.surface,
                            lipColor = palette.surfaceLip,
                            borderColor = palette.accentBlue,
                            cornerDp = 15.dp,
                            depthDp = 4.5.dp,
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                            onClick = { if (isPremium) onOpenDuelLobby() else onOpenPremium() }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (!isPremium) {
                                    com.chill.box.core.Crown()
                                } else {
                                    ChillVectorIcon(
                                        type = ChillIconType.NETWORK_PLAY,
                                        size = 25.dp,
                                        tint = palette.textPrimary,
                                        accent = palette.accentBlue
                                    )
                                }
                            }
                        }

                        // Star counter opens the available gift or personal progress
                        Volumetric3DSurface(
                            modifier = Modifier.height(headerBtnH).semantics {
                                role = Role.Button
                                contentDescription = starAction
                            },
                            faceTop = if (bonusAvailable) palette.accentSageSoft else palette.surfaceTop,
                            faceBottom = if (bonusAvailable) palette.accentSageSoft else palette.surface,
                            lipColor = if (bonusAvailable) palette.accentSageLip else palette.surfaceLip,
                            borderColor = if (bonusAvailable) palette.accentSage else palette.border,
                            cornerDp = 15.dp,
                            depthDp = 4.5.dp,
                            isAccentFace = bonusAvailable,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            onClick = openStarPanel
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                ChillVectorIcon(type = ChillIconType.STAR, size = 15.dp)
                                Text(
                                    text = "$stars",
                                    color = palette.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                if (bonusAvailable) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(palette.accentRose)
                                    )
                                }
                            }
                        }

                        // Fixed-size Settings Gear Button (NEVER crushed!)
                        SharedIconButton(
                            label = "⚙️",
                            buttonSize = headerBtnH,
                            onClick = { showSettings = true }
                        )
                    }
                }

                Row(Modifier.widthIn(max = maxGridWidth).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gridGap),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (resumeText != null) {
                        Volumetric3DSurface(
                            modifier = Modifier.weight(2f),
                            faceTop = palette.surfaceTop, faceBottom = palette.surfaceAlt,
                            lipColor = palette.surfaceLip, borderColor = palette.border,
                            cornerDp = 14.dp, depthDp = 4.dp,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            onClick = onResumeGame
                        ) {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(tr("Продолжить", "Continue"), color = palette.textPrimary,
                                    fontSize = 13.sp, lineHeight = 15.sp, fontWeight = FontWeight.ExtraBold)
                                Text(resumeText, color = palette.textSecondary, textAlign = TextAlign.Center,
                                    fontSize = 10.sp, lineHeight = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    TactileSecondaryButton(text = tr("Испытания", "Challenges"),
                        modifier = Modifier.weight(1f), compact = true, fillWidth = true, onClick = onOpenChallenges)
                }

                // Non-scrolling full-viewport weighted grid (2x4 portrait / 4x2 landscape)
                Column(
                    modifier = Modifier
                        .widthIn(max = maxGridWidth)
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(gridGap)
                ) {
                    rows.forEachIndexed { rowIdx, rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(gridGap)
                        ) {
                            rowItems.forEachIndexed { colIdx, item ->
                                HubGameTile(
                                    meta = item,
                                    index = rowIdx * columns + colIdx,
                                    isTablet = isTablet,
                                    onClick = { onSelectGame(item.game) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Floating Draggable Clippy-style Fox Assistant (Main Hub ONLY; closable & restorable in Settings)
            if (settings.isMascotWidgetVisible && !showSettings && !showAbout) {
                FloatingMascotAssistant(
                    xFrac = settings.mascotWidgetX,
                    yFrac = settings.mascotWidgetY,
                    bonusAvailable = bonusAvailable,
                    rewardStars = hubVm.dailyBonusRewardStars(),
                    summary = summary,
                    onPositionCommitted = hubVm::setMascotWidgetPosition,
                    onHideWidget = { hubVm.setMascotWidgetVisible(false) },
                    onOpenDailyBonus = openStarPanel,
                    onOpenDuelLobby = onOpenDuelLobby,
                    onOpenSettings = { showSettings = true },
                    onOpenAppTour = onOpenAppTour,
                    onLaunchGame = onSelectGame,
                    modifier = Modifier.safeDrawingPadding()
                )
            }

            if (showSettings) {
                SharedSettingsDialog(
                    settings = settings,
                    maxSupportedRefreshHz = maxSupportedRefreshHz,
                    showRestartButton = false,
                    onOpenAppTour = {
                        showSettings = false
                        onOpenAppTour()
                    },
                    onSoundChange = hubVm::setSoundEnabled,
                    onMusicChange = hubVm::setMusicEnabled,
                    musicTrackLabel = musicInfo.shortLabel,
                    onNextMusicTrack = if (musicInfo.canSkipTrack) hubVm::nextMusicTrack else null,
                    onHapticChange = hubVm::setHapticEnabled,
                    onPowerProfileChange = hubVm::setPowerProfile,
                onTabletModeChange = hubVm::setTabletModeEnabled,
                    onVisualStyleChange = hubVm::setVisualStyle,
                    onEffectsChange = hubVm::setEffectsEnabled,
                    onThemeChange = hubVm::setTheme,
                    onLanguageChange = hubVm::setLanguage,
                    onPlayerNameChange = hubVm::setPlayerName,
                    onMascotWidgetChange = hubVm::setMascotWidgetVisible,
                    onOpenAbout = {
                        showSettings = false
                        showAbout = true
                    },
                    onDismiss = { showSettings = false }
                )
            }

            if (showAbout) {
                SharedAboutDialog(onDismiss = { showAbout = false })
            }
        }
    }
}

@Composable
private fun HubGameTile(
    meta: HubTileMeta,
    index: Int,
    isTablet: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    val enterProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 28L)
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            )
        )
    }
    val style = palette.tileStyle(meta.tileColor)
    val accentColor = if (palette.isHighContrast) style.top else (meta.customAccent ?: style.top)
    val innerShape = palette.shape(14.dp)
    val badgeShape = palette.shape(10.dp)

    val badgeBg = if (palette.isHighContrast) {
        palette.surfaceAlt
    } else {
        accentColor.copy(alpha = if (palette.isDarkSurface) 0.18f else 0.20f)
    }
    val accentRim = if (palette.isHighContrast) {
        accentColor
    } else {
        lerp(palette.border, accentColor, if (palette.isDarkSurface) 0.50f else 0.30f)
    }
    val accentLip = if (palette.isHighContrast) {
        accentColor
    } else {
        lerp(palette.surfaceLip, style.side, if (palette.isDarkSurface) 0.38f else 0.46f)
    }
    val previewStageTop = if (palette.isHighContrast) {
        palette.surfaceAlt
    } else {
        lerp(palette.surfaceTop, accentColor, if (palette.isDarkSurface) 0.32f else 0.65f)
    }
    val previewStageBottom = if (palette.isHighContrast) {
        palette.surfaceAlt
    } else {
        lerp(palette.surfaceAlt, accentColor, if (palette.isDarkSurface) 0.08f else 0.32f)
    }

    Volumetric3DSurface(
        modifier = modifier
            .graphicsLayer {
                val p = enterProgress.value
                alpha = p.coerceIn(0f, 1f)
                val s = 0.88f + 0.12f * p
                scaleX = s
                scaleY = s
                translationY = (1f - p) * 18f
            },
        faceTop = palette.surfaceTop,
        faceBottom = palette.surface,
        lipColor = accentLip,
        borderColor = accentRim,
        cornerDp = if (isTablet) 22.dp else 19.dp,
        depthDp = 6.dp,
        onClick = onClick
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize()
        ) {
            val tileH = maxHeight.value
            val showTagline = tileH >= 166f
            val ultraCompact = tileH < 138f
            val microCompact = tileH < 118f
            val padV = when {
                microCompact -> 4.dp
                ultraCompact -> 6.dp
                isTablet -> 12.dp
                else -> 8.dp
            }
            val padH = if (isTablet) 12.dp else 9.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = padH, vertical = padV),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Flexible vector mini-game preview stage adapts smoothly to 2x4 or 4x2 height
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(innerShape)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(previewStageTop, previewStageBottom)
                            )
                        )
                        .border(
                            width = if (palette.isRetro || palette.isHighContrast) 1.8.dp else 1.4.dp,
                            color = if (palette.isHighContrast) accentColor else accentRim.copy(alpha = if (palette.isRetro) 0.75f else 0.48f),
                            shape = innerShape
                        )
                        .showcaseLighting(palette, accentColor, index)
                        .padding(if (ultraCompact) 4.dp else 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    GamePreviewArtwork(
                        game = meta.game,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(if (microCompact) 2.dp else if (ultraCompact) 4.dp else 6.dp))

                Text(
                    text = meta.game.title,
                    color = palette.textPrimary,
                    fontSize = when {
                        microCompact -> 12.sp
                        isTablet -> 19.sp
                        ultraCompact -> 14.sp
                        else -> 15.sp
                    },
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (showTagline) {
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = meta.tagline,
                        color = palette.textSecondary,
                        fontSize = if (isTablet) 12.sp else 11.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(if (microCompact) 2.dp else if (ultraCompact) 4.dp else 5.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(badgeShape)
                        .background(badgeBg)
                        .border(
                            width = if (palette.isRetro || palette.isHighContrast) 1.5.dp else 1.dp,
                            color = if (palette.isHighContrast) accentColor else accentRim.copy(alpha = if (palette.isRetro) 0.75f else 0.38f),
                            shape = badgeShape
                        )
                        .padding(horizontal = 6.dp, vertical = if (microCompact) 2.dp else if (ultraCompact) 3.dp else 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = meta.badgeText,
                        color = palette.textPrimary,
                        fontSize = if (ultraCompact) 10.sp else 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

package com.chill.box.games.hexa

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import com.chill.box.core.Volumetric3DSurface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.remember
import com.chill.box.core.ChillIconType
import com.chill.box.core.ChillMascotImage
import com.chill.box.core.MascotPose
import com.chill.box.core.ChillVectorIcon
import com.chill.box.core.splitIconAndLabel
import com.chill.box.core.HubSettingsViewModel
import com.chill.box.core.LocalAppPalette
import com.chill.box.core.LocalOpenStarPanel
import com.chill.box.core.LocalMenuAmbientHook
import com.chill.box.core.SharedAboutDialog
import com.chill.box.core.SharedHudPill
import com.chill.box.core.SharedIconButton
import com.chill.box.core.SharedSettingsDialog
import com.chill.box.core.TactileBackground
import com.chill.box.core.tr

@Composable
fun HexModeMenuScreen(
    vm: HexGameViewModel,
    hubVm: HubSettingsViewModel,
    maxSupportedRefreshHz: Int = 60,
    onOpenDuel: () -> Unit = {},
    onBackToHub: () -> Unit
) {
    val hubSettings by hubVm.settings.collectAsState()
    val musicInfo by hubVm.musicInfo.collectAsState()
    val stars by hubVm.stars.collectAsState()
    val state by vm.uiState.collectAsState()
    val palette = LocalAppPalette.current
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }

    val menuAmbientHook = LocalMenuAmbientHook.current
    DisposableEffect(Unit) {
        menuAmbientHook(true)
        onDispose { menuAmbientHook(false) }
    }

    val classicStatus = if (state.menuClassicTotalScore > 0) {
        tr("Поле ${state.menuClassicLevel}/${LevelRepository.TOTAL_LEVELS} • Серия: ${state.menuClassicTotalScore} очк.", "Board ${state.menuClassicLevel}/${LevelRepository.TOTAL_LEVELS} • Run: ${state.menuClassicTotalScore} pts")
    } else {
        tr("Открыто полей: ${state.maxUnlockedLevel} из ${LevelRepository.TOTAL_LEVELS}", "Unlocked: ${state.maxUnlockedLevel} of ${LevelRepository.TOTAL_LEVELS}")
    }

    val infinityStatus = if (state.menuInfinityCurrentScore > 0) {
        tr("Текущий: ${state.menuInfinityCurrentScore} • Рекорд: ${state.infinityBestScore}", "Now: ${state.menuInfinityCurrentScore} • Best: ${state.infinityBestScore}")
    } else if (state.infinityBestScore > 0) {
        tr("Лучший счёт: ${state.infinityBestScore} очк.", "Best score: ${state.infinityBestScore} pts")
    } else {
        tr("Поле 7×8 • Все 10 цветов", "7×8 board • All 10 colors")
    }

    TactileBackground {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val wDp = maxWidth.value
        val hDp = maxHeight.value
        val isTablet = AdaptiveLayout.isTabletScreen(wDp, hDp)
        val isLandscapeSplit = AdaptiveLayout.isLandscapeSplitScreen(wDp, hDp)

        val compactH = hDp < 680f
        val ultraCompactH = hDp < 480f

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
        ) {
            // Standardized top navigation bar (identical to all other 7 game lobbies)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (isTablet) 24.dp else 14.dp, vertical = if (ultraCompactH) 4.dp else 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SharedHudPill(onClick = onBackToHub) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ChillVectorIcon(type = ChillIconType.BACK, size = if (ultraCompactH) 15.dp else 17.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = tr("Все игры", "All Games"),
                            color = palette.textPrimary,
                            fontSize = if (ultraCompactH) 13.sp else 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SharedHudPill(onClick = LocalOpenStarPanel.current) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ChillVectorIcon(type = ChillIconType.STAR, size = 16.dp)
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "$stars",
                                color = palette.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                        }
                    }
                    SharedIconButton(
                        label = "⚙️",
                        buttonSize = if (ultraCompactH) 40.dp else 44.dp,
                        onClick = { showSettings = true }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                if (isLandscapeSplit) {
                    // Two-column balanced Landscape menu (fits cleanly down to 340dp height with ZERO scroll!)
                    Row(
                        modifier = Modifier
                            .widthIn(max = 1040.dp)
                            .fillMaxSize()
                            .padding(
                                horizontal = if (ultraCompactH) 18.dp else 32.dp,
                                vertical = if (ultraCompactH) 6.dp else 12.dp
                            ),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left column: Brand + Secondary buttons
                        Column(
                            modifier = Modifier
                                .weight(0.42f)
                                .widthIn(max = 360.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                HexaLogoGraphic(size = if (ultraCompactH) 64.dp else if (hDp < 580f) 84.dp else 106.dp)
                                ChillMascotImage(pose = MascotPose.PLAY_INVITE, size = if (ultraCompactH) 72.dp else if (hDp < 580f) 94.dp else 114.dp)
                            }
                            Spacer(modifier = Modifier.height(if (ultraCompactH) 6.dp else 12.dp))
                            Text(
                                text = tr("Гекса-стопки", "Hexa Stacks"),
                                color = palette.textPrimary,
                                fontSize = if (ultraCompactH) 26.sp else 36.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                            if (!ultraCompactH) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = tr("Во что сыграем?", "How shall we play?"),
                                    color = palette.textSecondary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center
                                )
                            }

                        }

                        Spacer(modifier = Modifier.width(if (ultraCompactH) 18.dp else 32.dp))

                        // Right column: Two generous Mode Cards
                        Column(
                            modifier = Modifier
                                .weight(0.58f)
                                .widthIn(max = 560.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(if (ultraCompactH) 8.dp else 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val lsCompact = ultraCompactH || hDp < 580f
                            ModeCard(
                                icon = "🎯",
                                title = tr("Классика", "Classic"),
                                subtitle = tr("${LevelRepository.TOTAL_LEVELS} уникальных полей • 1000 очков на поле", "${LevelRepository.TOTAL_LEVELS} unique boards • 1000 pts per board"),
                                badgeText = classicStatus,
                                accentColor = palette.accentSage,
                                accentSoft = palette.accentSageSoft,
                                compact = lsCompact,
                                onClick = { vm.openMode(HexGameMode.CLASSIC) }
                            )
                            ModeCard(
                                icon = "♾️",
                                title = tr("Бесконечность", "Infinity"),
                                subtitle = tr("Поле 7×8 и все 10 цветов • Бустер каждые 5000", "7×8 board & all 10 colors • Booster every 5000"),
                                badgeText = infinityStatus,
                                accentColor = palette.accentBlue,
                                accentSoft = palette.accentBlueSoft,
                                compact = lsCompact,
                                onClick = { vm.openMode(HexGameMode.INFINITY) }
                            )
                            val hexPremium = com.chill.box.core.LocalPremium.current
                            ModeCard(
                                icon = "⚔️",
                                iconOverride = if (hexPremium) ChillIconType.NETWORK_PLAY else ChillIconType.DUEL_VS,
                                title = tr("Сетевая игра", "Multiplayer"),
                                subtitle = if (hexPremium) tr("Гонка до 1000 очков по Wi-Fi, Bluetooth или Онлайн", "Race to 1000 pts via Wi-Fi, Bluetooth, or Online") else tr("Гонка до 1000 очков по Wi-Fi или Bluetooth", "Race to 1000 pts via Wi-Fi or Bluetooth"),
                                badgeText = if (hexPremium) tr("WI-FI • BT • ОНЛАЙН", "WI-FI • BT • ONLINE") else "WI-FI / BLUETOOTH",
                                accentColor = palette.accentRose,
                                accentSoft = palette.accentRose.copy(alpha = if (palette.isDarkSurface) 0.24f else 0.16f),
                                accentBorder = true,
                                compact = true,
                                onClick = onOpenDuel
                            )
                        }
                    }
                } else {
                    // Portrait menu (ZERO scroll even on compact 360x640 phones!)
                    Column(
                        modifier = Modifier
                            .widthIn(max = if (isTablet) 560.dp else 480.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(
                                horizontal = if (isTablet) 28.dp else 18.dp,
                                vertical = if (compactH) 6.dp else 14.dp
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HexaLogoGraphic(size = if (compactH) 70.dp else if (isTablet) 108.dp else 88.dp)
                            ChillMascotImage(pose = MascotPose.PLAY_INVITE, size = if (compactH) 78.dp else if (isTablet) 116.dp else 96.dp)
                        }
                        Spacer(modifier = Modifier.height(if (compactH) 6.dp else 10.dp))
                        Text(
                            text = tr("Гекса-стопки", "Hexa Stacks"),
                            color = palette.textPrimary,
                            fontSize = if (compactH) 28.sp else if (isTablet) 38.sp else 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tr("Во что сыграем?", "How shall we play?"),
                            color = palette.textSecondary,
                            fontSize = if (compactH) 14.sp else 16.sp,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.height(if (compactH) 14.dp else 22.dp))

                        ModeCard(
                            icon = "🎯",
                            title = tr("Классика", "Classic"),
                            subtitle = tr("${LevelRepository.TOTAL_LEVELS} уникальных полей на прохождение\n1000 очков для перехода дальше", "${LevelRepository.TOTAL_LEVELS} unique boards to beat\n1000 pts to unlock the next"),
                            badgeText = classicStatus,
                            accentColor = palette.accentSage,
                            accentSoft = palette.accentSageSoft,
                            compact = compactH,
                            onClick = { vm.openMode(HexGameMode.CLASSIC) }
                        )

                        Spacer(modifier = Modifier.height(if (compactH) 10.dp else 14.dp))

                        ModeCard(
                            icon = "♾️",
                            title = tr("Бесконечность", "Infinity"),
                            subtitle = tr("Поле 7×8 и все 10 цветов\nБустер за каждые 5000 очков", "7×8 board & all 10 colors\nFree booster every 5000 pts"),
                            badgeText = infinityStatus,
                            accentColor = palette.accentBlue,
                            accentSoft = palette.accentBlueSoft,
                            compact = compactH,
                            onClick = { vm.openMode(HexGameMode.INFINITY) }
                        )
                        Spacer(modifier = Modifier.height(if (compactH) 10.dp else 12.dp))
                        val hexPremiumPortrait = com.chill.box.core.LocalPremium.current
                        ModeCard(
                            icon = "⚔️",
                            iconOverride = if (hexPremiumPortrait) ChillIconType.NETWORK_PLAY else ChillIconType.DUEL_VS,
                            title = tr("Сетевая игра", "Multiplayer"),
                            subtitle = if (hexPremiumPortrait) tr("Гонка до 1000 очков по Wi-Fi, Bluetooth или Онлайн", "Race to 1000 pts via Wi-Fi, Bluetooth, or Online") else tr("Гонка до 1000 очков по Wi-Fi или Bluetooth", "Race to 1000 pts via Wi-Fi or Bluetooth"),
                            badgeText = if (hexPremiumPortrait) tr("WI-FI • BT • ОНЛАЙН", "WI-FI • BT • ONLINE") else "WI-FI / BLUETOOTH",
                            accentColor = palette.accentRose,
                            accentSoft = palette.accentRose.copy(alpha = if (palette.isDarkSurface) 0.24f else 0.16f),
                            accentBorder = true,
                            compact = true,
                            onClick = onOpenDuel
                        )

                    }
                }
            }
        }

        if (showSettings) {
            SharedSettingsDialog(
                settings = hubSettings,
                maxSupportedRefreshHz = maxSupportedRefreshHz,
                showRestartButton = false,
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
private fun ModeCard(
    icon: String,
    title: String,
    subtitle: String,
    badgeText: String,
    accentColor: Color,
    accentSoft: Color,
    iconOverride: ChillIconType? = null,
    accentBorder: Boolean = false,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalAppPalette.current
    Volumetric3DSurface(
        modifier = Modifier.fillMaxWidth(),
        faceTop = palette.surfaceTop,
        faceBottom = palette.surface,
        lipColor = if (palette.isHighContrast) accentColor else palette.surfaceLip,
        borderColor = if (palette.isHighContrast || accentBorder) accentColor else palette.border,
        cornerDp = 24.dp,
        depthDp = 6.dp,
        contentPadding = PaddingValues(
            horizontal = if (compact) 14.dp else 18.dp,
            vertical = if (compact) 11.dp else 15.dp
        ),
        onClick = onClick
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(palette.shape(16.dp))
                        .background(accentSoft)
                        .padding(
                            horizontal = if (compact) 10.dp else 13.dp,
                            vertical = if (compact) 8.dp else 11.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val resolvedIcon = iconOverride ?: remember(icon) { splitIconAndLabel(icon).first }
                    if (resolvedIcon != null) {
                        ChillVectorIcon(
                            type = resolvedIcon,
                            size = if (compact) 26.dp else 30.dp,
                            tint = palette.textPrimary,
                            accent = accentColor
                        )
                    } else {
                        Text(icon, fontSize = if (compact) 23.sp else 28.sp)
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = palette.textPrimary,
                        fontSize = if (compact) 19.sp else 23.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        color = palette.textSecondary,
                        fontSize = if (compact) 12.sp else 14.sp,
                        lineHeight = if (compact) 16.sp else 19.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "›",
                    color = accentColor,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(if (compact) 8.dp else 11.dp))

            Box(
                modifier = Modifier
                    .clip(palette.shape(12.dp))
                    .background(accentSoft.copy(alpha = 0.78f))
                    .padding(horizontal = 12.dp, vertical = if (compact) 4.dp else 6.dp)
            ) {
                Text(
                    text = badgeText,
                    color = palette.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

package com.chill.box.core

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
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

data class StudioModeCardSpec(
    val title: String,
    val badge: String,
    val subtitle: String,
    val statusText: String,
    val icon: ChillIconType,
    val isChallenge: Boolean = false,
    val isNetwork: Boolean = false,
    val onClick: () -> Unit
)

@Composable
fun StudioModeMenuScreen(
    game: HubGame,
    hubVm: HubSettingsViewModel,
    maxSupportedRefreshHz: Int,
    classicMode: StudioModeCardSpec,
    challengeMode: StudioModeCardSpec,
    onOpenDuel: (() -> Unit)? = null,
    onBackToHub: () -> Unit
) {
    val hubSettings by hubVm.settings.collectAsState()
    val musicInfo by hubVm.musicInfo.collectAsState()
    val stars by hubVm.stars.collectAsState()
    val palette = LocalAppPalette.current
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    val isPremium = LocalPremium.current
    val duelSpec = onOpenDuel?.let { openDuel ->
        StudioModeCardSpec(
            title = tr("Сетевая игра", "Multiplayer"),
            badge = if (isPremium) tr("WI-FI • ОНЛАЙН", "WI-FI • ONLINE") else "WI-FI / BT",
            subtitle = if (isPremium) {
                tr(
                    "Игра вдвоём по Wi-Fi, Bluetooth или Онлайн через интернет.",
                    "Play head-to-head via Wi-Fi, Bluetooth, or Online."
                )
            } else {
                tr(
                    "Игра на двоих по Wi-Fi или Bluetooth (Онлайн доступен в Premium).",
                    "Play head-to-head over Wi-Fi or Bluetooth (Online in Premium)."
                )
            },
            statusText = tr("Создать или найти комнату", "Create or join a room"),
            icon = if (isPremium) ChillIconType.NETWORK_PLAY else ChillIconType.DUEL_VS,
            isChallenge = false,
            isNetwork = true,
            onClick = openDuel
        )
    }

    val menuAmbientHook = LocalMenuAmbientHook.current
    DisposableEffect(Unit) {
        menuAmbientHook(true)
        onDispose { menuAmbientHook(false) }
    }

    BackHandler(enabled = true) {
        onBackToHub()
    }

    TactileBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val layoutInfo = computeWindowLayout(maxWidth.value, maxHeight.value)
            val isTablet = layoutInfo.isTablet
            val isLandscapeSplit = layoutInfo.isLandscapeSplit
            val hDp = maxHeight.value
            val compactH = hDp < 680f
            val ultraCompactH = hDp < 480f

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
            ) {
                // Standardized top navigation bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = if (isTablet) 24.dp else 14.dp,
                            vertical = if (ultraCompactH) 4.dp else 8.dp
                        ),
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
                            Column(
                                modifier = Modifier
                                    .weight(0.40f)
                                    .widthIn(max = 340.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ModeMenuLogoBox(
                                        game = game,
                                        boxSizeDp = if (ultraCompactH) 68 else if (hDp < 580f) 86 else 104
                                    )
                                    ChillMascotImage(
                                        pose = MascotPose.PLAY_INVITE,
                                        size = if (ultraCompactH) 74.dp else if (hDp < 580f) 94.dp else 114.dp
                                    )
                                }
                                Spacer(modifier = Modifier.height(if (ultraCompactH) 6.dp else 12.dp))
                                Text(
                                    text = game.title,
                                    color = palette.textPrimary,
                                    fontSize = if (ultraCompactH) 24.sp else 32.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1
                                )
                                if (!ultraCompactH) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = tr("Выберите режим игры", "Choose game mode"),
                                        color = palette.textSecondary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(if (ultraCompactH) 16.dp else 28.dp))

                            Column(
                                modifier = Modifier
                                    .weight(0.60f)
                                    .widthIn(max = 520.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(if (ultraCompactH) 8.dp else 11.dp)
                            ) {
                                val lsCompact = ultraCompactH || hDp < 580f
                                StudioModeCard(spec = classicMode, compact = lsCompact)
                                StudioModeCard(spec = challengeMode, compact = lsCompact)
                                if (duelSpec != null) {
                                    StudioModeCard(spec = duelSpec, compact = lsCompact || compactH)
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .widthIn(max = if (isTablet) 560.dp else 460.dp)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = if (isTablet) 24.dp else 16.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ModeMenuLogoBox(
                                    game = game,
                                    boxSizeDp = if (compactH) 74 else if (isTablet) 104 else 88
                                )
                                ChillMascotImage(
                                    pose = MascotPose.PLAY_INVITE,
                                    size = if (compactH) 82.dp else if (isTablet) 114.dp else 98.dp
                                )
                            }
                            Spacer(modifier = Modifier.height(if (compactH) 8.dp else 12.dp))
                            Text(
                                text = game.title,
                                color = palette.textPrimary,
                                fontSize = if (compactH) 26.sp else if (isTablet) 34.sp else 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = tr("Выберите режим игры", "Choose game mode"),
                                color = palette.textSecondary,
                                fontSize = if (compactH) 14.sp else 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(if (compactH) 16.dp else 22.dp))

                            StudioModeCard(spec = classicMode, compact = compactH)
                            Spacer(modifier = Modifier.height(if (compactH) 10.dp else 12.dp))
                            StudioModeCard(spec = challengeMode, compact = compactH)
                            if (duelSpec != null) {
                                Spacer(modifier = Modifier.height(if (compactH) 10.dp else 12.dp))
                                StudioModeCard(spec = duelSpec, compact = true)
                            }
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
private fun ModeMenuLogoBox(game: HubGame, boxSizeDp: Int) {
    val palette = LocalAppPalette.current
    val shape = palette.shape(24.dp)
    Volumetric3DSurface(
        modifier = Modifier.size(boxSizeDp.dp),
        faceTop = palette.surfaceTop,
        faceBottom = palette.surfaceAlt,
        lipColor = palette.surfaceLip,
        borderColor = palette.border,
        cornerDp = 24.dp,
        depthDp = 6.dp,
        showSpecular = false,
        contentPadding = PaddingValues(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(shape),
            contentAlignment = Alignment.Center
        ) {
            GamePreviewArtwork(game = game, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun StudioModeCard(
    spec: StudioModeCardSpec,
    compact: Boolean
) {
    val palette = LocalAppPalette.current
    val accent = when {
        spec.isNetwork -> palette.accentRose
        spec.isChallenge -> palette.accentBlue
        else -> palette.accentSage
    }
    val accentSoft = when {
        spec.isNetwork -> palette.accentRose.copy(alpha = if (palette.isDarkSurface) 0.24f else 0.16f)
        spec.isChallenge -> palette.accentBlueSoft
        else -> palette.accentSageSoft
    }
    val lipCol = when {
        spec.isNetwork -> palette.accentRoseLip
        spec.isChallenge -> darkenForLip(palette.accentBlue, 0.25f)
        else -> palette.accentSageLip
    }
    val badgeInk = when {
        spec.isNetwork -> palette.onRose
        palette.isHighContrast -> Color.Black
        else -> Color.White
    }
    val badgeShape = palette.shape(9.dp)
    val iconShape = palette.shape(16.dp)

    Volumetric3DSurface(
        modifier = Modifier.fillMaxWidth(),
        faceTop = palette.surfaceTop,
        faceBottom = palette.surface,
        lipColor = if (palette.isHighContrast) accent else palette.surfaceLip,
        borderColor = if (spec.isChallenge || spec.isNetwork) accent else palette.border,
        cornerDp = 22.dp,
        depthDp = 6.dp,
        contentPadding = PaddingValues(
            horizontal = if (compact) 14.dp else 18.dp,
            vertical = if (compact) 11.dp else 15.dp
        ),
        onClick = spec.onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 46.dp else 54.dp)
                    .clip(iconShape)
                    .background(accentSoft)
                    .border(
                        width = if (palette.isRetro || palette.isHighContrast) 2.dp else 1.5.dp,
                        color = accent,
                        shape = iconShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                ChillVectorIcon(
                    type = spec.icon,
                    size = if (compact) 24.dp else 28.dp,
                    tint = palette.textPrimary,
                    accent = accent
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = spec.title,
                        color = palette.textPrimary,
                        fontSize = if (compact) 16.sp else 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .clip(badgeShape)
                            .background(accent)
                            .border(1.dp, lipCol, badgeShape)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = spec.badge,
                            color = badgeInk,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1
                        )
                    }
                }

                Text(
                    text = spec.subtitle,
                    color = palette.textSecondary,
                    fontSize = if (compact) 12.sp else 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    lineHeight = if (compact) 15.sp else 17.sp,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = spec.statusText,
                    color = accent,
                    fontSize = if (compact) 12.sp else 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "›",
                color = accent,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

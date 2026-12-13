package com.chill.box.games.hexa

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.FloatExponentialDecaySpec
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.chill.box.core.CuteAmbientEffectsOverlay
import com.chill.box.core.splitIconAndLabel
import com.chill.box.core.VictoryConfettiOverlay
import com.chill.box.core.ChillVectorIcon
import com.chill.box.core.ChillIconType
import com.chill.box.core.MascotDialogTitle
import com.chill.box.core.MascotPose
import com.chill.box.core.DEADLOCK_TITLE
import com.chill.box.core.DEADLOCK_MESSAGE
import com.chill.box.core.GameTutorialDialog
import com.chill.box.core.HubGame
import com.chill.box.core.HubSettingsViewModel
import com.chill.box.core.LocalAppPalette
import com.chill.box.core.SharedAboutDialog
import com.chill.box.core.SharedHudPill
import com.chill.box.core.StudioStatusText
import com.chill.box.core.StudioBoosterSpec
import com.chill.box.core.StudioBoosterDock
import com.chill.box.core.SharedSettingsDialog
import com.chill.box.core.TactilePrimaryButton
import com.chill.box.core.TactileSecondaryButton
import com.chill.box.core.Volumetric3DSurface
import com.chill.box.core.brightenForCap
import com.chill.box.core.darkenForLip
import com.chill.box.core.DuelOpponentHudBar
import com.chill.box.core.TabletDialogModifier
import com.chill.box.core.tr
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.round
import kotlin.math.roundToInt

@Composable
fun HexGameScreen(
    vm: HexGameViewModel,
    hubVm: HubSettingsViewModel,
    maxSupportedRefreshHz: Int = 60,
    isDuel: Boolean = false,
    onExitDuel: () -> Unit = {}
) {
    val duelState by hubVm.duelState.collectAsState()
    val hubSettings by hubVm.settings.collectAsState()
    val musicInfo by hubVm.musicInfo.collectAsState()
    val state by vm.uiState.collectAsState()
    val palette = LocalAppPalette.current
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showLeaderboard by rememberSaveable { mutableStateOf(false) }
    var showLevelPicker by rememberSaveable { mutableStateOf(false) }
    var showTutorial by rememberSaveable { mutableStateOf(hubVm.shouldShowTutorial(HubGame.HEXA_SORT)) }

    // Persist angle across orientation changes without triggering 120Hz root recompositions
    var savedAngleDeg by rememberSaveable { mutableStateOf(0f) }
    val rotationState = remember { mutableFloatStateOf(savedAngleDeg) }
    val targetRotationRef = remember { FloatArray(1) { savedAngleDeg } }
    var rotateAnimJob by remember { mutableStateOf<Job?>(null) }
    val coroutineScope = rememberCoroutineScope()

    DisposableEffect(Unit) {
        onDispose {
            savedAngleDeg = rotationState.floatValue
        }
    }

    fun animateRotationTo(target: Float, durationMs: Int = 240) {
        targetRotationRef[0] = target
        rotateAnimJob?.cancel()
        rotateAnimJob = coroutineScope.launch {
            animate(
                initialValue = rotationState.floatValue,
                targetValue = target,
                animationSpec = tween(durationMs, easing = FastOutSlowInEasing)
            ) { value, _ ->
                rotationState.floatValue = value
            }
            savedAngleDeg = rotationState.floatValue
        }
    }

    fun rotateByGesture(deltaDeg: Float) {
        rotateAnimJob?.cancel()
        rotateAnimJob = null
        val next = rotationState.floatValue + deltaDeg
        rotationState.floatValue = next
        targetRotationRef[0] = next
    }

    fun rotateFling(velocityDegPerSec: Float) {
        rotateAnimJob?.cancel()
        rotateAnimJob = coroutineScope.launch {
            animateDecay(
                initialValue = rotationState.floatValue,
                initialVelocity = velocityDegPerSec,
                animationSpec = FloatExponentialDecaySpec(frictionMultiplier = 2.6f)
            ) { value, _ ->
                rotationState.floatValue = value
                targetRotationRef[0] = value
            }
            savedAngleDeg = rotationState.floatValue
        }
    }

    // Reset board angle only when mode or level actually changes (not on orientation change)
    var lastBoardKey by rememberSaveable { mutableStateOf("${state.mode.name}_${state.levelNumber}") }
    val currentBoardKey = "${state.mode.name}_${state.levelNumber}"
    LaunchedEffect(currentBoardKey) {
        if (currentBoardKey != lastBoardKey) {
            lastBoardKey = currentBoardKey
            rotateAnimJob?.cancel()
            rotateAnimJob = null
            rotationState.floatValue = 0f
            targetRotationRef[0] = 0f
            savedAngleDeg = 0f
        }
    }

    LaunchedEffect(state.showLeaderboardAfterSave) {
        if (state.showLeaderboardAfterSave) {
            showLeaderboard = true
            vm.consumeShowLeaderboardAfterSave()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val safeInsets = WindowInsets.safeDrawing
        val metrics = AdaptiveLayout.computeMetrics(
            canvasWidthPx = maxWidth.value * density.density,
            canvasHeightPx = maxHeight.value * density.density,
            leftInsetPx = safeInsets.getLeft(density, layoutDirection).toFloat(),
            topInsetPx = safeInsets.getTop(density).toFloat(),
            rightInsetPx = safeInsets.getRight(density, layoutDirection).toFloat(),
            bottomInsetPx = safeInsets.getBottom(density).toFloat(),
            density = density.density
        )
        val isTablet = metrics.isTablet
        val isLandscapeSplit = metrics.isLandscapeSplit
        val panelWidthDp = metrics.panelWidthDp.dp

        // 1. Full-screen adaptive 2.5D Canvas (board + tray)
        HexBoardCanvas(
            state = state,
            rotationState = rotationState,
            onRotateBy = { delta -> rotateByGesture(delta) },
            onRotateFling = { velocity -> rotateFling(velocity) },
            onPlaceTrayStack = vm::placeTrayStack,
            onHammerCell = vm::applyHammer,
            onMoveBoardStack = vm::applyMoveBooster
        )
        CuteAmbientEffectsOverlay(palette = palette)

        val progressTitle = if (state.mode == HexGameMode.CLASSIC) {
            "${state.levelNumber}/${LevelRepository.TOTAL_LEVELS} • ${state.score}/${state.targetScore}"
        } else {
            "♾ ${state.infinityScore}"
        }

        val subtitleText = if (state.mode == HexGameMode.CLASSIC) {
            tr("Поле ${state.levelNumber}: ${state.levelName} • Серия: ${state.classicTotalScore}", "Board ${state.levelNumber}: ${state.levelName} • Run: ${state.classicTotalScore}")
        } else {
            val progressToBooster = state.infinityScore % LevelRepository.INFINITY_BOOSTER_STEP
            tr("Поле 7×8 • До бустера: $progressToBooster/${LevelRepository.INFINITY_BOOSTER_STEP}", "7×8 • Next booster: $progressToBooster/${LevelRepository.INFINITY_BOOSTER_STEP}")
        }

        val onOpenLevelPicker: (() -> Unit)? = if (state.mode == HexGameMode.CLASSIC) {
            { showLevelPicker = true }
        } else {
            null
        }

        if (isLandscapeSplit) {
            val ultraCompactH = maxHeight.value < 460f
            // --- TABLET LANDSCAPE RIGHT SIDEBAR ---
            Column(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .safeDrawingPadding()
                    .padding(top = 12.dp, bottom = 12.dp, end = 16.dp)
                    .width(panelWidthDp)
                    .padding(horizontal = 10.dp, vertical = if (ultraCompactH) 8.dp else 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (ultraCompactH) {
                    // Ultra-compact top HUD: Home | Score | Settings + Rotation row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HudIconButton(label = "🏠", buttonSize = 38.dp, onClick = { if (isDuel) onExitDuel() else vm.returnToMenu() })
                        Text(
                            text = "$progressTitle • ⭐${state.coins}",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp)
                                .let { if (onOpenLevelPicker != null) it.clickable(onClick = onOpenLevelPicker) else it },
                            textAlign = TextAlign.Center
                        )
                        HudIconButton(label = "⚙️", buttonSize = 38.dp, onClick = { showSettings = true })
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    RotationStatusRow(
                        bannerText = state.rewardBannerText,
                        activeBooster = state.activeBooster,
                        subtitleText = tr("Поле ${state.levelNumber}", "Board ${state.levelNumber}"),
                        rotationState = rotationState,
                        compact = true,
                        onRotateLeft = { animateRotationTo(targetRotationRef[0] - 60f) },
                        onRotateRight = { animateRotationTo(targetRotationRef[0] + 60f) },
                        onResetRotation = {
                            val nearestZero = round(rotationState.floatValue / 360f) * 360f
                            animateRotationTo(nearestZero, durationMs = 280)
                        }
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HudIconButton(label = "🏠", onClick = { if (isDuel) onExitDuel() else vm.returnToMenu() })
                        SharedHudPill {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ChillVectorIcon(type = ChillIconType.STAR, size = 17.dp)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "${state.coins}",
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 16.sp
                                )
                            }
                        }
                        HudIconButton(label = "⚙️", onClick = { showSettings = true })
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    SharedHudPill(
                        fillWidth = true,
                        onClick = onOpenLevelPicker
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.mode == HexGameMode.INFINITY) {
                                ChillVectorIcon(type = ChillIconType.INFINITY, size = 18.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = if (state.mode == HexGameMode.INFINITY) "${state.infinityScore}" else progressTitle,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    RotationStatusRow(
                        bannerText = state.rewardBannerText,
                        activeBooster = state.activeBooster,
                        subtitleText = subtitleText,
                        rotationState = rotationState,
                        onRotateLeft = { animateRotationTo(targetRotationRef[0] - 60f) },
                        onRotateRight = { animateRotationTo(targetRotationRef[0] + 60f) },
                        onResetRotation = {
                            val nearestZero = round(rotationState.floatValue / 360f) * 360f
                            animateRotationTo(nearestZero, durationMs = 280)
                        }
                    )
                }

                // Transparent pass-through spacer where HexBoardCanvas renders the 3 draggable stacks
                Spacer(modifier = Modifier.weight(1f))

                BoosterBar(
                    hammerCount = state.hammerCount,
                    moveCount = state.moveCount,
                    refreshCount = state.refreshCount,
                    activeBooster = state.activeBooster,
                    compact = true,
                    ultraCompact = ultraCompactH,
                    onBoosterClick = vm::onBoosterClicked,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            // --- PORTRAIT LAYOUT (PHONE & TABLET PORTRAIT) ---
            val maxBarWidth = if (isTablet) 640.dp else 560.dp

            // Top HUD
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .safeDrawingPadding()
                    .widthIn(max = maxBarWidth)
                    .fillMaxWidth()
                    .padding(horizontal = if (isTablet) 20.dp else 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HudIconButton(
                            label = "🏠",
                            onClick = { if (isDuel) onExitDuel() else vm.returnToMenu() }
                        )
                        SharedHudPill {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ChillVectorIcon(type = ChillIconType.STAR, size = 17.dp)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "${state.coins}",
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = if (isTablet) 17.sp else 16.sp
                                )
                            }
                        }
                    }

                    SharedHudPill(
                        onClick = onOpenLevelPicker
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.mode == HexGameMode.INFINITY) {
                                ChillVectorIcon(type = ChillIconType.INFINITY, size = 18.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            Text(
                                text = if (state.mode == HexGameMode.INFINITY) "${state.infinityScore}" else progressTitle,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = if (isTablet) 17.sp else 16.sp
                            )
                        }
                    }

                    HudIconButton(
                        label = "⚙️",
                        onClick = { showSettings = true }
                    )
                }

                if (isDuel) {
                    Spacer(modifier = Modifier.height(6.dp))
                    DuelOpponentHudBar(duel = duelState, goalHint = tr("Цель: 1000", "Goal: 1000"))
                }
                Spacer(modifier = Modifier.height(6.dp))

                RotationStatusRow(
                    bannerText = state.rewardBannerText,
                    activeBooster = state.activeBooster,
                    subtitleText = subtitleText,
                    rotationState = rotationState,
                    onRotateLeft = { animateRotationTo(targetRotationRef[0] - 60f) },
                    onRotateRight = { animateRotationTo(targetRotationRef[0] + 60f) },
                    onResetRotation = {
                        val nearestZero = round(rotationState.floatValue / 360f) * 360f
                        animateRotationTo(nearestZero, durationMs = 280)
                    }
                )
            }

            // Bottom Booster Bar
            BoosterBar(
                hammerCount = state.hammerCount,
                moveCount = state.moveCount,
                refreshCount = state.refreshCount,
                activeBooster = state.activeBooster,
                compact = false,
                onBoosterClick = vm::onBoosterClicked,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .widthIn(max = maxBarWidth)
                    .padding(horizontal = if (isTablet) 24.dp else 16.dp, vertical = 14.dp)
                    .fillMaxWidth()
            )
        }

        // 4. Settings, About, Leaderboard dialogs
        if (showSettings) {
            SharedSettingsDialog(
                settings = hubSettings,
                maxSupportedRefreshHz = maxSupportedRefreshHz,
                showRestartButton = true,
                extraActionTitle = tr("🏆 Таблица рекордов", "🏆 Leaderboard"),
                extraActionSubtitle = tr("Лучшие результаты в «Гекса-стопки • Классика»", "Top scores in Hexa Stacks Classic"),
                onExtraAction = {
                    showSettings = false
                    showLeaderboard = true
                },
                onSoundChange = hubVm::setSoundEnabled,
                    onMusicChange = hubVm::setMusicEnabled,
                    musicTrackLabel = musicInfo.shortLabel,
                    onNextMusicTrack = if (musicInfo.canSkipTrack) hubVm::nextMusicTrack else null,
                onHapticChange = hubVm::setHapticEnabled,
                onOpenTutorial = {
                    showSettings = false
                    showTutorial = true
                },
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
                onRestart = {
                    showSettings = false
                    vm.restartCurrent()
                },
                onDismiss = { showSettings = false }
            )
        }

        if (showAbout) {
            SharedAboutDialog(onDismiss = { showAbout = false })
        }

        if (showLeaderboard) {
            ClassicLeaderboardDialog(
                records = state.classicRecords,
                highlightedRecordId = state.highlightedRecordId,
                onDismiss = { showLeaderboard = false }
            )
        }

        // 5. 200-Level selector dialog with 4 chapter tabs (1–50, 51–100, 101–150, 151–200)
        if (showLevelPicker) {
            val gridColumns = if (isTablet) 10 else 5
            val gridHeight = (maxHeight * 0.42f).coerceIn(120.dp, if (isTablet) 275.dp else 280.dp)
            var selectedTier by rememberSaveable(state.levelNumber) {
                mutableStateOf(((state.levelNumber - 1) / 50).coerceIn(0, 3))
            }
            val tierStart = selectedTier * 50 + 1
            val tierLabels = listOf("1–50", "51–100", "101–150", "151–200")

            AlertDialog(
                onDismissRequest = { showLevelPicker = false },
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
                modifier = Modifier
                    .let { if (isTablet) it.widthIn(max = 660.dp).padding(horizontal = 24.dp) else it }
                    .let { if (palette.isHighContrast) it.border(2.5.dp, palette.border, palette.shape(28.dp)) else it },
                containerColor = palette.surface,
                titleContentColor = palette.textPrimary,
                textContentColor = palette.textPrimary,
                shape = palette.shape(28.dp),
                title = {
                    Column {
                        Text(tr("Выбор поля", "Select Board"), fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = tr("Открыто ${state.maxUnlockedLevel} из ${LevelRepository.TOTAL_LEVELS} • Цель: ${LevelRepository.LEVEL_TARGET_SCORE} очков", "Unlocked ${state.maxUnlockedLevel}/${LevelRepository.TOTAL_LEVELS} • Goal: ${LevelRepository.LEVEL_TARGET_SCORE} pts"),
                            fontSize = 14.sp,
                            color = palette.textSecondary
                        )
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            tierLabels.forEachIndexed { idx, label ->
                                val active = idx == selectedTier
                                Volumetric3DSurface(
                                    modifier = Modifier.weight(1f),
                                    faceTop = if (active) brightenForCap(palette.accentSage, 0.16f) else palette.surfaceTop,
                                    faceBottom = if (active) darkenForLip(palette.accentSage, 0.06f) else palette.surfaceAlt,
                                    lipColor = if (active) palette.accentSageLip else palette.surfaceLip,
                                    borderColor = if (active) palette.accentSage else palette.border,
                                    cornerDp = 12.dp,
                                    depthDp = 4.dp,
                                    isAccentFace = active,
                                    contentPadding = PaddingValues(vertical = 7.dp),
                                    onClick = { selectedTier = idx }
                                ) {
                                    Text(
                                        text = label,
                                        color = if (active) palette.onAccent else palette.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Text(
                            text = LevelRepository.getTierSubtitle(selectedTier),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textSecondary
                        )

                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridColumns),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(gridHeight),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(50) { index ->
                                val lvl = tierStart + index
                                val unlocked = lvl <= state.maxUnlockedLevel
                                val isCurrent = lvl == state.levelNumber
                                val bg = when {
                                    isCurrent -> palette.accentSage
                                    unlocked -> palette.accentSageSoft
                                    else -> palette.lockedCard
                                }
                                val fg = when {
                                    isCurrent -> palette.onAccent
                                    unlocked -> palette.textPrimary
                                    else -> palette.textSecondary.copy(alpha = 0.65f)
                                }
                                Volumetric3DSurface(
                                    modifier = Modifier.height(48.dp),
                                    faceTop = if (unlocked) brightenForCap(bg, 0.16f) else bg,
                                    faceBottom = bg,
                                    lipColor = if (isCurrent) palette.accentSageLip else palette.surfaceLip,
                                    borderColor = if (isCurrent) palette.accentSage else palette.border,
                                    cornerDp = 13.dp,
                                    depthDp = if (unlocked) 4.dp else 2.dp,
                                    enabled = unlocked,
                                    isAccentFace = isCurrent,
                                    showSpecular = unlocked,
                                    onClick = {
                                        showLevelPicker = false
                                        vm.selectClassicLevel(lvl)
                                    }
                                ) {
                                    if (unlocked) {
                                        Text(
                                            text = "$lvl",
                                            color = fg,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        ChillVectorIcon(type = ChillIconType.LOCK, size = 16.dp, tint = fg)
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TactilePrimaryButton(
                        text = tr("Закрыть", "Close"),
                        onClick = { showLevelPicker = false },
                        modifier = Modifier.widthIn(min = 128.dp)
                    )
                }
            )
        }

        // 6. Celebration confetti + Level complete dialog (Classic mode)
        VictoryConfettiOverlay(active = state.isLevelCompleted)
        if (state.isLevelCompleted && state.pendingRecordPrompt == null && !isDuel) {
            val isFinalLevel = state.levelNumber >= LevelRepository.TOTAL_LEVELS
            AlertDialog(
                onDismissRequest = {},
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
                modifier = TabletDialogModifier(),
                containerColor = palette.surface,
                titleContentColor = palette.textPrimary,
                textContentColor = palette.textPrimary,
                shape = palette.shape(28.dp),
                title = {
                    MascotDialogTitle(
                        pose = if (isFinalLevel) MascotPose.WELL_DONE else MascotPose.NEXT_LEVEL,
                        title = if (isFinalLevel) tr("Все ${LevelRepository.TOTAL_LEVELS} полей позади!", "All ${LevelRepository.TOTAL_LEVELS} boards cleared!") else tr("Поле ${state.levelNumber} позади!", "You cleared board ${state.levelNumber}!"),
                        subtitle = if (isFinalLevel) tr("Вот это да! Хвост сам пляшет!", "My tail’s doing a happy dance!") else tr("Ловко сложено! Идём дальше?", "Neatly stacked! Ready for more?"),
                        mascotSize = 78.dp
                    )
                },
                text = {
                    val rewardLine = if (state.levelNumber % 20 == 0) {
                        tr("Двойной подарок! +2 бустера", "Double treat! +2 boosters")
                    } else {
                        tr("Лови ещё один бустер!", "Catch! One extra booster!")
                    }
                    val bodyText = if (isFinalLevel) {
                        tr("Счёт за серию — ${state.classicTotalScore}! Запишем результат в таблицу рекордов?", "Your run scored ${state.classicTotalScore} points! Shall we put it on the leaderboard?")
                    } else {
                        tr("За поле — ${state.score}. За серию — ${state.classicTotalScore}.\n$rewardLine\nВпереди «${LevelRepository.getLevelName(state.levelNumber + 1)}».", "Board • ${state.score}   Run • ${state.classicTotalScore}\n$rewardLine\nUp next, “${LevelRepository.getLevelName(state.levelNumber + 1)}”.")
                    }
                    Text(
                        text = bodyText,
                        fontSize = 16.sp,
                        lineHeight = 22.sp
                    )
                },
                confirmButton = {
                    TactilePrimaryButton(
                        text = if (isFinalLevel) tr("Записать рекорд", "Save Score") else tr("Поле ${state.levelNumber + 1}", "Board ${state.levelNumber + 1}"),
                        onClick = vm::nextClassicLevel,
                        modifier = Modifier.widthIn(min = 156.dp)
                    )
                }
            )
        }

        // 7. Board full / Game Over dialog
        if (state.isGameOver && state.pendingRecordPrompt == null && !isDuel) {
            val canHammer = state.hammerCount > 0 || state.coins >= LevelRepository.BOOSTER_PRICE
            val qualifiesClassic = state.mode == HexGameMode.CLASSIC &&
                vm.calculateClassicRank(state.classicTotalScore) != null

            AlertDialog(
                onDismissRequest = {},
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
                modifier = TabletDialogModifier(),
                containerColor = palette.surface,
                titleContentColor = palette.textPrimary,
                textContentColor = palette.textPrimary,
                shape = palette.shape(28.dp),
                title = {
                    MascotDialogTitle(
                        pose = MascotPose.TRY_AGAIN,
                        title = if (canHammer) tr("Ни одной свободной клетки!", "Every spot’s taken!") else DEADLOCK_TITLE,
                        subtitle = tr("Подумаем вместе?", "Let’s think this through."),
                        mascotSize = 76.dp
                    )
                },
                text = {
                    val overText = if (!canHammer) {
                        val scoreLine = if (state.mode == HexGameMode.INFINITY) {
                            tr("Твой счёт — ${state.infinityScore}. Рекорд — ${state.infinityBestScore}.", "Score • ${state.infinityScore}   Best • ${state.infinityBestScore}")
                        } else {
                            tr("Счёт серии — ${state.classicTotalScore}. Поле ${state.levelNumber}.", "Run • ${state.classicTotalScore}   Board • ${state.levelNumber}")
                        }
                        "$DEADLOCK_MESSAGE\n\n$scoreLine"
                    } else if (state.mode == HexGameMode.INFINITY) {
                        tr("Счёт — ${state.infinityScore}. Рекорд — ${state.infinityBestScore}.\nРазобьём стопку молотком или начнём заново?", "Score • ${state.infinityScore}   Best • ${state.infinityBestScore}\nSmash a stack with the hammer or start fresh?")
                    } else {
                        tr("За серию — ${state.classicTotalScore}. Поле ${state.levelNumber}.\nМолотком можно освободить клетку. Попробуем или завершим серию?", "Run • ${state.classicTotalScore}   Board • ${state.levelNumber}\nThe hammer can free up a spot. Give it a swing or end this run?")
                    }
                    Text(
                        text = overText,
                        fontSize = 16.sp,
                        lineHeight = 22.sp
                    )
                },
                confirmButton = {
                    if (canHammer) {
                        TactilePrimaryButton(
                            text = tr("🔨 Молоток", "🔨 Hammer"),
                            onClick = vm::activateHammerFromGameOver,
                            modifier = Modifier.widthIn(min = 136.dp)
                        )
                    } else {
                        TactilePrimaryButton(
                            text = if (qualifiesClassic) tr("В рекорды", "Save Score") else tr("Новая игра", "New Game"),
                            onClick = vm::restartCurrent,
                            modifier = Modifier.widthIn(min = 140.dp)
                        )
                    }
                },
                dismissButton = {
                    if (canHammer) {
                        TactileSecondaryButton(
                            text = if (qualifiesClassic) tr("В рекорды", "Save Score") else tr("Заново", "Restart"),
                            compact = true,
                            onClick = vm::restartCurrent
                        )
                    } else {
                        TactileSecondaryButton(
                            text = tr("В меню", "Menu"),
                            compact = true,
                            onClick = { if (isDuel) onExitDuel() else vm.returnToMenu() }
                        )
                    }
                }
            )
        }

        if (showTutorial) {
            GameTutorialDialog(
                game = HubGame.HEXA_SORT,
                initialDontShowAgain = !hubVm.shouldShowTutorial(HubGame.HEXA_SORT),
                onDismiss = { dontShowAgain ->
                    hubVm.setTutorialHidden(HubGame.HEXA_SORT, dontShowAgain)
                    showTutorial = false
                }
            )
        }

        // 8. Classic Leaderboard Name Entry dialog
        val recordPrompt = state.pendingRecordPrompt
        if (recordPrompt != null) {
            EnterRecordNameDialog(
                prompt = recordPrompt,
                initialName = state.lastPlayerName,
                onSave = vm::submitClassicRecordName,
                onSkip = vm::dismissClassicRecordPrompt
            )
        }
    }
}

@Composable
private fun RotationStatusRow(
    bannerText: String?,
    activeBooster: BoosterType?,
    subtitleText: String,
    rotationState: FloatState,
    compact: Boolean = false,
    onRotateLeft: () -> Unit,
    onRotateRight: () -> Unit,
    onResetRotation: () -> Unit
) {
    val palette = LocalAppPalette.current
    val normalizedAngle by remember {
        derivedStateOf {
            (((rotationState.floatValue % 360f) + 360f) % 360f).roundToInt() % 360
        }
    }
    val isBoardRotated by remember {
        derivedStateOf {
            abs(((rotationState.floatValue % 360f) + 540f) % 360f - 180f) > 2f
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        RotateButton(label = "↺", buttonSize = if (compact) 36.dp else 44.dp, onClick = onRotateLeft)

        Box(
            modifier = Modifier
                .weight(1f)
                .height(if (compact) 38.dp else 48.dp)
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            if (bannerText != null) {
                Box(
                    modifier = Modifier
                        .clip(palette.shape(16.dp))
                        .background(palette.accentSageSoft)
                        .border(1.5.dp, palette.accentSage, palette.shape(16.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    StudioStatusText(
                        text = bannerText,
                        accent = true,
                        fontSizeSp = if (compact) 13 else 15,
                        maxLines = 2
                    )
                }
            } else if (activeBooster != null) {
                val hint = when (activeBooster) {
                    BoosterType.HAMMER -> tr("Коснись стопки — разобьём!", "Tap a stack to smash it!")
                    BoosterType.MOVE -> tr("Тащи стопку на свободную клетку", "Drag a stack to an open spot")
                    else -> ""
                }
                Box(
                    modifier = Modifier
                        .clip(palette.shape(16.dp))
                        .background(palette.surface.copy(alpha = 0.96f))
                        .border(1.5.dp, palette.accentSage, palette.shape(16.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = hint,
                        color = palette.textPrimary,
                        fontSize = if (compact) 12.sp else 14.sp,
                        lineHeight = if (compact) 15.sp else 17.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else {
                Text(
                    text = if (isBoardRotated) tr("$normalizedAngle° • Сброс вида", "$normalizedAngle° • Reset view") else subtitleText,
                    color = if (isBoardRotated) palette.accentSage else palette.textSecondary,
                    fontSize = if (compact) 13.sp else if (palette.isRetro) 14.sp else 15.sp,
                    lineHeight = if (compact) 16.sp else 18.sp,
                    fontWeight = if (isBoardRotated) FontWeight.ExtraBold else FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(palette.shape(12.dp))
                        .clickable(enabled = isBoardRotated, onClick = onResetRotation)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        RotateButton(label = "↻", buttonSize = if (compact) 36.dp else 44.dp, onClick = onRotateRight)
    }
}

@Composable
private fun BoosterBar(
    hammerCount: Int,
    moveCount: Int,
    refreshCount: Int,
    activeBooster: BoosterType?,
    compact: Boolean,
    ultraCompact: Boolean = false,
    onBoosterClick: (BoosterType) -> Unit,
    modifier: Modifier = Modifier
) {
    StudioBoosterDock(
        boosters = listOf(
            StudioBoosterSpec(
                icon = ChillIconType.HAMMER,
                title = tr("Сброс", "Clear"),
                count = hammerCount,
                price = LevelRepository.BOOSTER_PRICE,
                active = activeBooster == BoosterType.HAMMER,
                onClick = { onBoosterClick(BoosterType.HAMMER) }
            ),
            StudioBoosterSpec(
                icon = ChillIconType.MOVE_STACK,
                title = tr("Перенос", "Move"),
                count = moveCount,
                price = LevelRepository.BOOSTER_PRICE,
                active = activeBooster == BoosterType.MOVE,
                onClick = { onBoosterClick(BoosterType.MOVE) }
            ),
            StudioBoosterSpec(
                icon = ChillIconType.REFRESH_TRAY,
                title = tr("Новые", "Refresh"),
                count = refreshCount,
                price = LevelRepository.BOOSTER_PRICE,
                active = false,
                onClick = { onBoosterClick(BoosterType.REFRESH) }
            )
        ),
        compact = compact,
        ultraCompact = ultraCompact,
        modifier = modifier
    )
}

@Composable
private fun HudIconButton(label: String, buttonSize: androidx.compose.ui.unit.Dp = 46.dp, onClick: () -> Unit) {
    val palette = LocalAppPalette.current
    val (iconType, _) = remember(label) { splitIconAndLabel(label) }
    Volumetric3DSurface(
        modifier = Modifier.size(buttonSize),
        faceTop = palette.surfaceTop,
        faceBottom = palette.surface,
        lipColor = palette.surfaceLip,
        borderColor = palette.border,
        cornerDp = if (buttonSize < 42.dp) 13.dp else 16.dp,
        depthDp = if (buttonSize < 42.dp) 4.5.dp else 5.5.dp,
        onClick = onClick
    ) {
        if (iconType != null) {
            ChillVectorIcon(
                type = iconType,
                size = if (buttonSize < 42.dp) 19.dp else 22.dp,
                tint = palette.textPrimary
            )
        } else {
            Text(label, fontSize = if (buttonSize < 42.dp) 17.sp else 20.sp)
        }
    }
}

@Composable
private fun RotateButton(label: String, buttonSize: androidx.compose.ui.unit.Dp = 44.dp, onClick: () -> Unit) {
    val palette = LocalAppPalette.current
    val (iconType, _) = remember(label) { splitIconAndLabel(label) }
    Volumetric3DSurface(
        modifier = Modifier.size(buttonSize),
        faceTop = palette.surfaceTop,
        faceBottom = palette.surface,
        lipColor = palette.surfaceLip,
        borderColor = palette.border,
        cornerDp = if (buttonSize < 40.dp) 12.dp else 15.dp,
        depthDp = if (buttonSize < 40.dp) 4.dp else 5.dp,
        onClick = onClick
    ) {
        if (iconType != null) {
            ChillVectorIcon(
                type = iconType,
                size = if (buttonSize < 40.dp) 18.dp else 21.dp,
                tint = palette.textPrimary
            )
        } else {
            Text(
                text = label,
                color = palette.textPrimary,
                fontSize = if (buttonSize < 40.dp) 18.sp else 22.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

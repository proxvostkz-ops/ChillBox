package com.chill.box.games.hexa

import com.chill.box.core.GameAnimation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.FloatExponentialDecaySpec
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.layout.requiredSize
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
import com.chill.box.core.TactileBackground
import com.chill.box.core.splitIconAndLabel
import com.chill.box.core.VictoryConfettiOverlay
import com.chill.box.core.ChillVectorIcon
import com.chill.box.core.ChillIconType
import com.chill.box.core.CampaignDialogHost
import com.chill.box.core.GameDeadlockDialog
import com.chill.box.core.GameBackMenuDialog
import androidx.activity.compose.BackHandler
import com.chill.box.core.CampaignTrack
import com.chill.box.core.MascotDialogTitle
import com.chill.box.core.MascotPose
import com.chill.box.core.GameTutorialDialog
import com.chill.box.core.DuelPhase
import com.chill.box.core.GameFoxy
import com.chill.box.core.HubGame
import com.chill.box.core.HubSettingsViewModel
import com.chill.box.core.LocalAppPalette
import com.chill.box.core.LocalOpenStarPanel
import com.chill.box.core.openStarPanelOnClick
import com.chill.box.core.SharedAboutDialog
import com.chill.box.core.SharedHudPill
import com.chill.box.core.StudioStatusText
import com.chill.box.core.BoosterIcon
import com.chill.box.core.StudioBoosterSpec
import com.chill.box.core.StudioBoosterDock
import com.chill.box.core.SharedSettingsDialog
import com.chill.box.core.TactilePrimaryButton
import com.chill.box.core.Volumetric3DSurface
import com.chill.box.core.brightenForCap
import com.chill.box.core.darkenForLip
import com.chill.box.core.DuelOpponentHudBar
import com.chill.box.core.TabletDialogModifier
import com.chill.box.core.rememberDialogMaxWidth
import com.chill.box.core.rememberSafeDialogPadding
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
    var showLevelPicker by rememberSaveable { mutableStateOf(false) }
    var showTutorial by rememberSaveable { mutableStateOf(hubVm.shouldShowTutorial(HubGame.HEXA_SORT)) }
    var showBackMenu by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = !isDuel) {
        when {
            showSettings -> showSettings = false
            showAbout -> showAbout = false
            showTutorial -> showTutorial = false
            showLevelPicker -> showLevelPicker = false
            showBackMenu -> showBackMenu = false
            !state.isGameOver && !state.isLevelCompleted && state.campaignDialog == null -> {
                showBackMenu = true
            }
            else -> vm.returnToMenu()
        }
    }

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
                animationSpec = tween(GameAnimation.millis(durationMs.toLong()).toInt(), easing = FastOutSlowInEasing)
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

    TactileBackground {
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

        val progressTitle = if (state.mode == HexGameMode.CLASSIC) {
            "${state.levelNumber}/${LevelRepository.TOTAL_LEVELS} • ${state.score}/${state.targetScore}"
        } else {
            "♾ ${state.infinityScore}"
        }

        val lastSlot = !isDuel && state.mode == HexGameMode.CLASSIC && !state.isAnimating &&
            !state.isLevelCompleted && !state.isGameOver && state.activeBooster == null &&
            state.board.values.count { !it.isLocked && it.stack.isEmpty() } == 1
        val hexBanner = state.rewardBannerText ?: if (lastSlot)
            tr("Последняя клетка", "Last open cell") else null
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
                            text = progressTitle,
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
                        Text(
                            text = "⭐${state.coins}",
                            color = palette.textPrimary,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            modifier = Modifier.openStarPanelOnClick().padding(horizontal = 3.dp, vertical = 8.dp)
                        )
                        HudIconButton(label = "⚙️", buttonSize = 38.dp, onClick = { showSettings = true })
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    RotationStatusRow(
                        bannerText = hexBanner,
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HudIconButton(label = "🏠", buttonSize = 42.dp, onClick = { if (isDuel) onExitDuel() else vm.returnToMenu() })
                        SharedHudPill(
                            modifier = Modifier.weight(1f),
                            compact = true,
                            onClick = LocalOpenStarPanel.current
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ChillVectorIcon(type = ChillIconType.STAR, size = 15.dp)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${state.coins}",
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        HudIconButton(label = "⚙️", buttonSize = 42.dp, onClick = { showSettings = true })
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
                        bannerText = hexBanner,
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
            val isNarrowPortrait = !isTablet && maxWidth < 400.dp
            val topBtnSize = if (isNarrowPortrait) 42.dp else 46.dp
            val topGap = if (isNarrowPortrait) 5.dp else 8.dp
            val hudFontSize = when {
                isTablet -> 17.sp
                isNarrowPortrait -> if (palette.isRetro) 11.sp else 13.sp
                else -> if (palette.isRetro) 13.sp else 15.sp
            }

            // Top HUD (adaptive for 320–360dp narrow phones up to tablets — icon buttons NEVER shrink!)
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .safeDrawingPadding()
                    .widthIn(max = maxBarWidth)
                    .fillMaxWidth()
                    .padding(horizontal = if (isTablet) 20.dp else if (isNarrowPortrait) 10.dp else 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(topGap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HudIconButton(
                        label = "🏠",
                        buttonSize = topBtnSize,
                        onClick = { if (isDuel) onExitDuel() else vm.returnToMenu() }
                    )
                    SharedHudPill(compact = isNarrowPortrait, onClick = LocalOpenStarPanel.current) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ChillVectorIcon(type = ChillIconType.STAR, size = if (isNarrowPortrait) 14.dp else 16.dp)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${state.coins}",
                                color = palette.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = hudFontSize,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    SharedHudPill(
                        modifier = Modifier.weight(1f),
                        compact = isNarrowPortrait,
                        onClick = onOpenLevelPicker
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.mode == HexGameMode.INFINITY) {
                                ChillVectorIcon(type = ChillIconType.INFINITY, size = if (isNarrowPortrait) 15.dp else 18.dp)
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = if (state.mode == HexGameMode.INFINITY) "${state.infinityScore}" else progressTitle,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = hudFontSize,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    HudIconButton(
                        label = "⚙️",
                        buttonSize = topBtnSize,
                        onClick = { showSettings = true }
                    )
                }

                if (isDuel) {
                    Spacer(modifier = Modifier.height(6.dp))
                    DuelOpponentHudBar(duel = duelState, goalHint = tr("Цель: 1000", "Goal: 1000"))
                }
                Spacer(modifier = Modifier.height(6.dp))

                RotationStatusRow(
                    bannerText = hexBanner,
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

        if (hubSettings.isMascotWidgetVisible && !showSettings && !showAbout && !showTutorial &&
            (!isDuel || duelState.phase == DuelPhase.PLAYING) &&
            !showLevelPicker &&
            !state.isLevelCompleted && !state.isGameOver
        ) {
            GameFoxy(hubVm, HubGame.HEXA_SORT)
        }

        // 4. Settings, About, Leaderboard dialogs
        if (showSettings) {
            SharedSettingsDialog(
                settings = hubSettings,
                maxSupportedRefreshHz = maxSupportedRefreshHz,
                showRestartButton = true,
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

        // 5. 200-Level selector dialog with 4 chapter tabs (1–50, 51–100, 101–150, 151–200)
        if (showLevelPicker) {
            val gridColumns = if (isTablet || isLandscapeSplit) 10 else 5
            val gridHeight = (maxHeight * 0.42f).coerceIn(120.dp, if (isTablet || isLandscapeSplit) 260.dp else 280.dp)
            val totalLevels = LevelRepository.TOTAL_LEVELS
            val tierCount = ((totalLevels + 49) / 50).coerceAtLeast(1)
            var selectedTier by rememberSaveable(state.levelNumber, tierCount) {
                mutableStateOf(((state.levelNumber - 1) / 50).coerceIn(0, tierCount - 1))
            }
            val tierStart = selectedTier * 50 + 1
            val tierEnd = minOf(tierStart + 49, totalLevels)
            val tierItemCount = (tierEnd - tierStart + 1).coerceAtLeast(0)
            val tierLabels = List(tierCount) { idx ->
                val s = idx * 50 + 1
                val e = minOf((idx + 1) * 50, totalLevels)
                "$s–$e"
            }

            val pickerPad = rememberSafeDialogPadding()
            val pickerMaxW = rememberDialogMaxWidth(widePrefer = true)
            AlertDialog(
                onDismissRequest = { showLevelPicker = false },
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
                modifier = Modifier
                    .padding(pickerPad)
                    .widthIn(max = pickerMaxW)
                    .fillMaxWidth()
                    .border(palette.frameBorderDp(2.2.dp), palette.border, palette.shape(28.dp)),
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
                        val scrollTiers = tierCount > 4
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .let { if (scrollTiers) it.horizontalScroll(rememberScrollState()) else it },
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            tierLabels.forEachIndexed { idx, label ->
                                val active = idx == selectedTier
                                Volumetric3DSurface(
                                    modifier = if (scrollTiers) Modifier.widthIn(min = 74.dp) else Modifier.weight(1f),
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
                            items(tierItemCount) { index ->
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
        if (state.isLevelCompleted && state.campaignDialog == null && !isDuel) {
            val plannedNext = state.nextCampaignLevel
            val hasPendingCampaign = state.pendingCampaignEvent != null
            val isFinalLevel = !hasPendingCampaign && plannedNext == null && state.levelNumber >= LevelRepository.TOTAL_LEVELS
            val nextLabelNum = plannedNext ?: (state.levelNumber + 1).coerceAtMost(LevelRepository.TOTAL_LEVELS)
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
                    val bodyText = when {
                        hasPendingCampaign -> tr(
                            "За поле — ${state.score}. За серию — ${state.classicTotalScore}.\n$rewardLine",
                            "Board • ${state.score}   Run • ${state.classicTotalScore}\n$rewardLine"
                        )
                        isFinalLevel -> tr("Счёт за серию — ${state.classicTotalScore}! Отличная игра!", "Your run scored ${state.classicTotalScore} points! Great job!")
                        else -> tr("За поле — ${state.score}. За серию — ${state.classicTotalScore}.\n$rewardLine\nВпереди «${LevelRepository.getLevelName(nextLabelNum)}».", "Board • ${state.score}   Run • ${state.classicTotalScore}\n$rewardLine\nUp next, “${LevelRepository.getLevelName(nextLabelNum)}”.")
                    }
                    Text(
                        text = bodyText,
                        fontSize = 16.sp,
                        lineHeight = 22.sp
                    )
                },
                confirmButton = {
                    val btnLabel = when {
                        hasPendingCampaign -> tr("Далее →", "Continue →")
                        isFinalLevel -> tr("С 1-го поля", "Replay #1")
                        else -> tr("Поле $nextLabelNum", "Board $nextLabelNum")
                    }
                    TactilePrimaryButton(
                        text = btnLabel,
                        onClick = vm::nextClassicLevel,
                        modifier = Modifier.widthIn(min = 156.dp)
                    )
                }
            )
        }

        if (!isDuel && state.mode == HexGameMode.CLASSIC) {
            val hubStars by hubVm.stars.collectAsState()
            val bonusAvailable by hubVm.dailyBonusAvailable.collectAsState()
            val bonusReward = remember(bonusAvailable) { hubVm.dailyBonusRewardStars() }
            val hasUpdate = remember(state.levelNumber) {
                hubVm.prefsReadOnlyUpdateCheck(LevelRepository.TOTAL_LEVELS)
            }
            CampaignDialogHost(
                event = state.campaignDialog,
                track = CampaignTrack.HEXA_CLASSIC,
                currentStars = hubStars,
                dailyBonusAvailable = bonusAvailable,
                dailyBonusReward = bonusReward,
                hasUpdateAvailable = hasUpdate,
                onClaimDailyBonus = {
                    hubVm.claimDailyBonus()
                    vm.declineCampaignSkip()
                },
                onAcceptSkip = vm::acceptCampaignSkip,
                onDeclineSkip = vm::declineCampaignSkip,
                onStartSkippedCleanup = vm::startSkippedCleanupLevel,
                onSkipSkippedQueue = vm::skipSkippedQueue,
                onAcceptNewLevels = vm::acceptNewLevels,
                onReplayFromStart = vm::replayCampaignFromStart,
                onBackToMenu = vm::returnToMenu
            )
        }

        // 7. Board full / Game Over dialog (3 uniform equal-sized buttons)
        if (state.isGameOver && state.campaignDialog == null && !isDuel) {
            val scoreLine = if (state.mode == HexGameMode.INFINITY) {
                tr("Счёт — ${state.infinityScore}. Рекорд — ${state.infinityBestScore}.", "Score • ${state.infinityScore}   Best • ${state.infinityBestScore}")
            } else {
                tr("За серию — ${state.classicTotalScore}. Поле ${state.levelNumber}.", "Run • ${state.classicTotalScore}   Board • ${state.levelNumber}")
            }
            GameDeadlockDialog(
                title = tr("Ни одной свободной клетки!", "Every spot’s taken!"),
                subtitle = tr("Подумаем вместе?", "Let’s think this through."),
                message = tr(
                    "$scoreLine\nМожно вернуться на поле и выбрать бустер, начать заново или выйти из игры.",
                    "$scoreLine\nReturn to the board to pick a booster, start fresh, or exit the game."
                ),
                onUseBooster = vm::dismissGameOverForBooster,
                onRestart = vm::restartCurrent,
                onExitGame = { vm.returnToMenu() }
            )
        }

        if (showBackMenu && !isDuel) {
            GameBackMenuDialog(
                gameTitle = tr("Гекса-стопки", "Hexa Stacks"),
                onRestart = {
                    showBackMenu = false
                    vm.restartCurrent()
                },
                onExitGame = {
                    showBackMenu = false
                    vm.returnToMenu()
                },
                onDismiss = { showBackMenu = false }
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
                icon = BoosterIcon.HEX_CLEAR,
                title = tr("Убрать стопку", "Clear stack"),
                count = hammerCount,
                price = LevelRepository.BOOSTER_PRICE,
                active = activeBooster == BoosterType.HAMMER,
                onClick = { onBoosterClick(BoosterType.HAMMER) }
            ),
            StudioBoosterSpec(
                icon = BoosterIcon.HEX_MOVE,
                title = tr("Перенос стопки", "Move stack"),
                count = moveCount,
                price = LevelRepository.BOOSTER_PRICE,
                active = activeBooster == BoosterType.MOVE,
                onClick = { onBoosterClick(BoosterType.MOVE) }
            ),
            StudioBoosterSpec(
                icon = BoosterIcon.HEX_NEW,
                title = tr("Новые стопки", "New stacks"),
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
        modifier = Modifier.requiredSize(buttonSize),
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
        modifier = Modifier.requiredSize(buttonSize),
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

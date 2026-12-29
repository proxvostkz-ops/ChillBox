package com.chill.box

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import com.chill.box.core.LocalHostInsets
import com.chill.box.city.TownRoot
import com.chill.box.core.DriveSave

import com.chill.box.core.StarEconomy
import com.chill.box.hub.OfflineChallenges

import android.content.pm.ActivityInfo
import android.graphics.Color
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import com.chill.box.core.PremiumDialogs
import com.chill.box.core.LocalPremium
import com.chill.box.core.LocalCloud
import com.chill.box.core.LocalOpenPremium
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chill.box.core.ChangelogDialog
import com.chill.box.core.DailyBonusDialog
import com.chill.box.core.DuelLobbyOverlay
import com.chill.box.core.DuelPhase
import com.chill.box.core.DuelResult
import com.chill.box.core.DuelResultDialog
import com.chill.box.core.LocalAppLanguage
import com.chill.box.core.FirstLaunchExperienceOverlay
import com.chill.box.core.HubExitConfirmDialog
import com.chill.box.core.WhatsNewDialog
import com.chill.box.core.HubGame
import com.chill.box.core.HubSettingsViewModel
import com.chill.box.core.LocalAppPalette
import com.chill.box.core.LocalMenuAmbientHook
import com.chill.box.core.LocalUiClickSound
import com.chill.box.core.appPaletteFor
import com.chill.box.core.chillBoxTypography
import com.chill.box.games.arrows.ArrowsGameHost
import com.chill.box.games.blockblast.BlockBlastHost
import com.chill.box.games.tetris.TetrisGameHost
import com.chill.box.games.game2048.Game2048Host
import com.chill.box.games.hexa.HexaGameHost
import com.chill.box.games.lines98.Lines98GameHost
import com.chill.box.games.match3.Match3GameHost
import com.chill.box.games.watersort.WaterSortHost
import com.chill.box.hub.HubHomeScreen
import com.chill.box.hub.ProgressDashboard
import com.chill.box.hub.readDashboardProgress
import com.chill.box.hub.HubSplashOverlay
import android.view.MotionEvent
import com.chill.box.core.LocalMotionSignal
import com.chill.box.core.LocalOpenStarPanel
import com.chill.box.core.LocalStarPanelVisible
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.chill.box.core.PowerMonitor
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private val performance by lazy { PowerMonitor(this, window) }
    private var onStopSaveAction: (() -> Unit)? = null
    private var onResumeAction: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DriveSave.recover(this)

        // Default orientation: tablets & foldables (sw >= 500dp) freely rotate; user can also toggle in Settings
        val settingsPrefs = getSharedPreferences("chillbox_settings", MODE_PRIVATE)
        val isLargeScreen = resources.configuration.smallestScreenWidthDp >= 600
        val defaultTablet = resources.configuration.smallestScreenWidthDp >= 500
        val initialTabletMode = settingsPrefs.getBoolean("tablet_mode_enabled", defaultTablet)
        requestedOrientation = if (isLargeScreen || initialTabletMode) {
            ActivityInfo.SCREEN_ORIENTATION_FULL_USER
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        setContent {
            val hubVm: HubSettingsViewModel = viewModel()
            val settings by hubVm.settings.collectAsState()
            val effective = performance.effective
            val warm = performance.warm
            val palette = remember(settings.theme, settings.visualStyle, settings.areEffectsEnabled, effective, warm) {
                appPaletteFor(settings.theme, settings.visualStyle, settings.areEffectsEnabled).copy(powerProfile = effective, warm = warm)
            }
            val typography = remember(settings.visualStyle) {
                chillBoxTypography(settings.visualStyle)
            }
            MaterialTheme(typography = typography) {
                val maxRefreshHz = remember { detectMaxSupportedRefreshHz() }

                var showSplash by rememberSaveable { mutableStateOf(true) }
                var showFirstLaunchFlow by rememberSaveable { mutableStateOf(hubVm.isFirstLaunchOnboardingNeeded()) }
                var firstLaunchNeedsMode by rememberSaveable { mutableStateOf(true) }
                var firstLaunchAllowDismiss by rememberSaveable { mutableStateOf(false) }
                var showWhatsNew by rememberSaveable { mutableStateOf(hubVm.isWhatsNewNeeded()) }
                var showChangelogFromUpdate by rememberSaveable { mutableStateOf(false) }

                val isDailyBonusReady by hubVm.dailyBonusAvailable.collectAsState()
                val resumeGame by hubVm.resumeGame.collectAsState()
                var requestedMode by rememberSaveable { mutableStateOf<String?>(null) }
                var showTownDemo by rememberSaveable { mutableStateOf(false) }
                var showChallenges by rememberSaveable { mutableStateOf(false) }
                var activeGameName by rememberSaveable { mutableStateOf<String?>(null) }
                var showExitDialog by rememberSaveable { mutableStateOf(false) }
                var showProgress by rememberSaveable { mutableStateOf(false) }
                var showGiftFromStars by rememberSaveable { mutableStateOf(false) }
                val premium = hubVm.townStore.access.unlocked
                var premiumOpen by rememberSaveable { mutableStateOf(false) }
                var premiumDirectCheckout by rememberSaveable { mutableStateOf(false) }
                var cloudOpen by rememberSaveable { mutableStateOf(false) }
                val uiFlagsPrefs = remember { getSharedPreferences("premium_ui", MODE_PRIVATE) }
                var highlightChillTown by rememberSaveable {
                    mutableStateOf(premium && !uiFlagsPrefs.getBoolean("chilltown_seen_after_premium", false))
                }
                var showDuelLobby by rememberSaveable { mutableStateOf(false) }
                var duelLobbyGameName by rememberSaveable { mutableStateOf<String?>(null) }
                val duelState by hubVm.duelState.collectAsState()
                var awardedDuelSeed by rememberSaveable { mutableStateOf(0L) }

                LaunchedEffect(duelState.phase, duelState.selectedGame, duelState.seed) {
                    if (duelState.phase == DuelPhase.PLAYING) {
                        showDuelLobby = false
                        requestedMode = null
                        activeGameName = duelState.selectedGame.name
                    } else if (duelState.phase == DuelPhase.FINISHED && duelState.result == DuelResult.WON) {
                        if (awardedDuelSeed != duelState.seed && duelState.seed != 0L) {
                            awardedDuelSeed = duelState.seed
                            hubVm.addStars(StarEconomy.DUEL_WIN)
                            hubVm.playVictoryChime()
                        }
                    }
                }

                val activeGame = activeGameName?.let { name ->
                    runCatching { HubGame.valueOf(name) }.getOrNull()
                }

                SideEffect {
                    onStopSaveAction = hubVm::onAppBackgrounded
                    onResumeAction = hubVm::onAppForegrounded
                }

                LaunchedEffect(hubVm) {
                    hubVm.onAppForegrounded()
                }

                LaunchedEffect(activeGame) {
                    hubVm.setInGameplay(activeGame != null)
                }

                LaunchedEffect(settings.powerProfile) {
                    performance.select(settings.powerProfile)
                }

                LaunchedEffect(settings.isTabletModeEnabled) {
                    val largeScreenNow = resources.configuration.smallestScreenWidthDp >= 600
                    requestedOrientation = if (largeScreenNow || settings.isTabletModeEnabled) {
                        ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                    } else {
                        ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    }
                }

                LaunchedEffect(palette.isDarkSurface, palette.bgTop) {
                    val barStyle = if (palette.isDarkSurface) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                    enableEdgeToEdge(
                        statusBarStyle = barStyle,
                        navigationBarStyle = barStyle
                    )
                    window.decorView.setBackgroundColor(palette.bgTop.toArgb())
                }

                // On Hub Home screen, Back asks for explicit exit confirmation
                BackHandler(enabled = activeGame == null && !showDuelLobby && !showSplash && !showFirstLaunchFlow && !showWhatsNew && !showChangelogFromUpdate) {
                    showExitDialog = true
                }

                val returnToHub: () -> Unit = {
                    if (duelState.phase == DuelPhase.PLAYING || duelState.phase == DuelPhase.FINISHED) {
                        hubVm.duelManager.leaveSession()
                    }
                    activeGameName = null
                    hubVm.refreshSummary()
                }
                val openDuelForGame: (HubGame?) -> Unit = { preferred ->
                    duelLobbyGameName = preferred?.name
                    showDuelLobby = true
                }
                val activeDuelSeed: Long? = if (duelState.phase == DuelPhase.PLAYING || duelState.phase == DuelPhase.FINISHED) {
                    duelState.seed
                } else {
                    null
                }

                CompositionLocalProvider(
                    com.chill.box.core.LocalFoxHub provides hubVm,
                    com.chill.box.core.LocalOutfit provides hubVm.outfit.collectAsState().value,
                    LocalPremium provides premium,
                    LocalOpenStarPanel provides {
                        if (hubVm.refreshDailyBonusAvailability()) showGiftFromStars = true
                        else showProgress = true
                    },
                    LocalStarPanelVisible provides (showProgress || showGiftFromStars),
                    LocalCloud provides { cloudOpen = true },
                    LocalOpenPremium provides { premiumDirectCheckout = false; premiumOpen = true },
                    LocalAppPalette provides palette,
                        LocalHostInsets provides WindowInsets.safeDrawing,
                    LocalMotionSignal provides remember { performance::motion },
                    LocalAppLanguage provides settings.language,
                    LocalUiClickSound provides hubVm::playButtonClick,
                    LocalMenuAmbientHook provides hubVm::setMenuScreenOpen
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = activeGame,
                            transitionSpec = {
                                val enteringGame = targetState != null
                                val specIn = tween<Float>(260, easing = FastOutSlowInEasing)
                                val specOut = tween<Float>(190, easing = FastOutSlowInEasing)
                                if (enteringGame) {
                                    (fadeIn(specIn) + scaleIn(initialScale = 0.94f, animationSpec = specIn))
                                        .togetherWith(fadeOut(specOut) + scaleOut(targetScale = 1.03f, animationSpec = specOut))
                                } else {
                                    (fadeIn(specIn) + scaleIn(initialScale = 1.03f, animationSpec = specIn))
                                        .togetherWith(fadeOut(specOut) + scaleOut(targetScale = 0.94f, animationSpec = specOut))
                                }
                            },
                            label = "hub_game_nav"
                        ) { screenGame ->
                        when (screenGame) {
                            null -> HubHomeScreen(
                                hubVm = hubVm,
                                maxSupportedRefreshHz = maxRefreshHz,
                                onSelectGame = { game -> requestedMode = null; activeGameName = game.name },
                                resumeText = resumeGame?.label(),
                                onResumeGame = { resumeGame?.let { requestedMode = it.mode; activeGameName = it.game.name } },
                                onOpenChallenges = { showChallenges = true },
                                onOpenDuelLobby = { openDuelForGame(null) },
                                onOpenPremium = { premiumDirectCheckout = false; premiumOpen = true },
                                highlightChillTown = highlightChillTown,
                                onChillTownOpened = {
                                    highlightChillTown = false
                                    uiFlagsPrefs.edit().putBoolean("chilltown_seen_after_premium", true).apply()
                                },
                                onOpenAppTour = {
                                    firstLaunchNeedsMode = false
                                    firstLaunchAllowDismiss = true
                                    showFirstLaunchFlow = true
                                }
                            )
                            HubGame.HEXA_SORT -> HexaGameHost(
                                hubVm = hubVm,
                                maxSupportedRefreshHz = maxRefreshHz,
                                duelSeed = if (duelState.selectedGame == HubGame.HEXA_SORT) activeDuelSeed else null,
                                resumeMode = requestedMode,
                                onOpenDuel = { openDuelForGame(HubGame.HEXA_SORT) },
                                onExitToHub = returnToHub
                            )
                            HubGame.BLOCK_BLAST -> BlockBlastHost(
                                hubVm = hubVm,
                                maxSupportedRefreshHz = maxRefreshHz,
                                duelSeed = if (duelState.selectedGame == HubGame.BLOCK_BLAST) activeDuelSeed else null,
                                resumeMode = requestedMode,
                                onOpenDuel = { openDuelForGame(HubGame.BLOCK_BLAST) },
                                onExitToHub = returnToHub
                            )
                            HubGame.WATER_SORT -> WaterSortHost(
                                hubVm = hubVm,
                                maxSupportedRefreshHz = maxRefreshHz,
                                duelSeed = if (duelState.selectedGame == HubGame.WATER_SORT) activeDuelSeed else null,
                                resumeMode = requestedMode,
                                onOpenDuel = { openDuelForGame(HubGame.WATER_SORT) },
                                onExitToHub = returnToHub
                            )
                            HubGame.TETRIS -> TetrisGameHost(
                                hubVm = hubVm,
                                maxSupportedRefreshHz = maxRefreshHz,
                                duelSeed = if (duelState.selectedGame == HubGame.TETRIS) activeDuelSeed else null,
                                resumeMode = requestedMode,
                                onOpenDuel = { openDuelForGame(HubGame.TETRIS) },
                                onExitToHub = returnToHub
                            )
                            HubGame.ARROWS -> ArrowsGameHost(
                                hubVm = hubVm,
                                maxSupportedRefreshHz = maxRefreshHz,
                                duelSeed = if (duelState.selectedGame == HubGame.ARROWS) activeDuelSeed else null,
                                resumeMode = requestedMode,
                                onOpenDuel = { openDuelForGame(HubGame.ARROWS) },
                                onExitToHub = returnToHub
                            )
                            HubGame.GAME_2048 -> Game2048Host(
                                hubVm = hubVm,
                                maxSupportedRefreshHz = maxRefreshHz,
                                duelSeed = if (duelState.selectedGame == HubGame.GAME_2048) activeDuelSeed else null,
                                resumeMode = requestedMode,
                                onOpenDuel = { openDuelForGame(HubGame.GAME_2048) },
                                onExitToHub = returnToHub
                            )
                            HubGame.MATCH_THREE -> Match3GameHost(
                                hubVm = hubVm,
                                maxSupportedRefreshHz = maxRefreshHz,
                                duelSeed = if (duelState.selectedGame == HubGame.MATCH_THREE) activeDuelSeed else null,
                                resumeMode = requestedMode,
                                onOpenDuel = { openDuelForGame(HubGame.MATCH_THREE) },
                                onExitToHub = returnToHub
                            )
                            HubGame.LINES_98 -> Lines98GameHost(
                                hubVm = hubVm,
                                maxSupportedRefreshHz = maxRefreshHz,
                                duelSeed = if (duelState.selectedGame == HubGame.LINES_98) activeDuelSeed else null,
                                resumeMode = requestedMode,
                                onOpenDuel = { openDuelForGame(HubGame.LINES_98) },
                                onExitToHub = returnToHub
                            )
                        }
                        }

                        if (showExitDialog) {
                            HubExitConfirmDialog(
                                onConfirmExit = {
                                    showExitDialog = false
                                    finish()
                                },
                                onDismiss = { showExitDialog = false }
                            )
                        }

                        if (!showSplash && showFirstLaunchFlow) {
                            FirstLaunchExperienceOverlay(
                                hubVm = hubVm,
                                requireModeSelection = firstLaunchNeedsMode,
                                allowDismiss = firstLaunchAllowDismiss,
                                onDismiss = { showFirstLaunchFlow = false },
                                onOpenPremium = {
                                    hubVm.markOnboardingCompleted()
                                    showFirstLaunchFlow = false
                                    premiumDirectCheckout = true
                                    premiumOpen = true
                                },
                                onCompleted = {
                                    hubVm.markOnboardingCompleted()
                                    showFirstLaunchFlow = false
                                }
                            )
                        }

                        if (!showSplash && !showFirstLaunchFlow && showWhatsNew) {
                            WhatsNewDialog(
                                onOpenFullHistory = {
                                    hubVm.markWhatsNewSeen()
                                    showWhatsNew = false
                                    showChangelogFromUpdate = true
                                },
                                onDismiss = {
                                    hubVm.markWhatsNewSeen()
                                    showWhatsNew = false
                                }
                            )
                        }

                        if (showChangelogFromUpdate) {
                            ChangelogDialog(onDismiss = { showChangelogFromUpdate = false })
                        }

                        if (showDuelLobby) {
                            val initGame = duelLobbyGameName?.let { runCatching { HubGame.valueOf(it) }.getOrNull() }
                            DuelLobbyOverlay(
                                hubVm = hubVm,
                                initialGame = initGame,
                                onClose = { showDuelLobby = false }
                            )
                        }
                        PremiumDialogs(
                            hub = hubVm,
                            open = premiumOpen,
                            startOnCheckout = premiumDirectCheckout,
                            cloud = cloudOpen,
                            ready = !showSplash && !showFirstLaunchFlow && !showWhatsNew && activeGame == null,
                            close = {
                                premiumOpen = false
                                premiumDirectCheckout = false
                            },
                            showCloud = { cloudOpen = it },
                            canRestoreCloud = activeGame == null,
                            onOpenTownDemo = { premiumOpen = false; showTownDemo = true },
                            onPremiumJustUnlocked = {
                                highlightChillTown = true
                                uiFlagsPrefs.edit().putBoolean("chilltown_seen_after_premium", false).apply()
                            }
                        )

                        if (duelState.phase == DuelPhase.FINISHED) {
                            DuelResultDialog(
                                duel = duelState,
                                onRematch = hubVm.duelManager::requestRematchAsHost,
                                onExitDuel = {
                                    hubVm.duelManager.leaveSession()
                                    activeGameName = null
                                    showDuelLobby = false
                                    hubVm.refreshSummary()
                                }
                            )
                        }

                        if (showGiftFromStars) {
                            DailyBonusDialog(
                                streakDay = hubVm.currentDailyStreakDay(),
                                rewardStars = hubVm.dailyBonusRewardStars(),
                                bonusAvailable = isDailyBonusReady,
                                onClaim = {
                                    hubVm.claimDailyBonus()
                                    showGiftFromStars = false
                                    showProgress = true
                                },
                                onDismiss = {
                                    showGiftFromStars = false
                                    showProgress = true
                                }
                            )
                        }

                        if (showTownDemo && !premium) {
                            val closeDemo = { showTownDemo = false }
                            Dialog(onDismissRequest = closeDemo, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
                                TownRoot(hubVm, demoOnly = true, exit = closeDemo)
                            }
                        }
                        LaunchedEffect(premium) { if (premium) showTownDemo = false }

                        if (showChallenges) {
                            val close = { showChallenges = false }
                            Dialog(onDismissRequest = close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
                                OfflineChallenges(hubVm, onBack = close)
                            }
                        }

                        if (showProgress) {
                            val progress = remember { readDashboardProgress(applicationContext) }
                            val close = { showProgress = false }
                            Dialog(
                                onDismissRequest = close,
                                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
                            ) {
                                ProgressDashboard(progress, hubVm, onBack = close)
                            }
                        }

                        if (showSplash) {
                            HubSplashOverlay(onFinished = { showSplash = false })
                        }
                    }
                }
            }
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN || ev.actionMasked == MotionEvent.ACTION_MOVE) {
            performance.motion()
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onStart() {
        super.onStart()
        val screen = getActiveDisplay()
        val mode = screen?.mode
        performance.start(screen?.supportedModes.orEmpty().filter {
            it.physicalWidth == mode?.physicalWidth && it.physicalHeight == mode?.physicalHeight
        }.map { it.refreshRate })
    }

    override fun onResume() {
        super.onResume()
        onResumeAction?.invoke()
    }

    override fun onStop() {
        performance.stop()
        super.onStop()
        onStopSaveAction?.invoke()
    }

    private fun getActiveDisplay(): Display? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.let { return it }
        }
        val dm = getSystemService(DisplayManager::class.java)
        dm?.getDisplay(Display.DEFAULT_DISPLAY)?.let { return it }
        @Suppress("DEPRECATION")
        return windowManager.defaultDisplay
    }

    private fun detectMaxSupportedRefreshHz(): Int {
        val activeDisplay = getActiveDisplay() ?: return 60
        val currentMode = activeDisplay.mode
        val matchingModes = activeDisplay.supportedModes.filter {
            it.physicalWidth == currentMode.physicalWidth &&
                it.physicalHeight == currentMode.physicalHeight
        }
        val maxRate = matchingModes.maxOfOrNull { it.refreshRate } ?: currentMode.refreshRate
        return maxRate.roundToInt().coerceAtLeast(60)
    }
}

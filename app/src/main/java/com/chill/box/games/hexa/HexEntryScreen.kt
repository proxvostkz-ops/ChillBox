package com.chill.box.games.hexa

import com.chill.box.core.GameAnimation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chill.box.core.HubSettingsViewModel
import com.chill.box.core.HubGame
import com.chill.box.core.RecordSoloJourney

@Composable
fun HexaGameHost(
    hubVm: HubSettingsViewModel,
    maxSupportedRefreshHz: Int,
    duelSeed: Long? = null,
    resumeMode: String? = null,
    onOpenDuel: () -> Unit = {},
    onExitToHub: () -> Unit
) {
    val vm: HexGameViewModel = viewModel()
    val state by vm.uiState.collectAsState()

    LaunchedEffect(resumeMode, duelSeed) {
        if (duelSeed == null && resumeMode != null) {
            HexGameMode.entries.firstOrNull { it.name == resumeMode }?.let(vm::openMode)
        }
    }
    RecordSoloJourney(hubVm, HubGame.HEXA_SORT, state.mode.name, duelSeed == null &&
        state.screen == HexSubScreen.GAME, state.infinityBestScore.takeIf { state.mode == HexGameMode.INFINITY })
    val sharedStars by hubVm.stars.collectAsState()
    LaunchedEffect(vm, hubVm) {
        vm.attachHubVm(hubVm)
    }
    LaunchedEffect(sharedStars) {
        vm.syncCoinsFromHub()
    }
    LaunchedEffect(duelSeed) {
        if (duelSeed != null) vm.startDuel(duelSeed)
    }
    LaunchedEffect(duelSeed, state.score, state.isLevelCompleted, state.isGameOver) {
        if (duelSeed == null) return@LaunchedEffect
        hubVm.duelManager.reportProgress(
            score = state.score,
            progressLabel = "${state.score}/1000",
            force = state.isLevelCompleted || state.isGameOver
        )
        if (state.isLevelCompleted) hubVm.duelManager.reportLocalWin(state.score)
        else if (state.isGameOver) hubVm.duelManager.reportLocalLoss(state.score)
    }

    DisposableEffect(vm, hubVm) {
        hubVm.registerSaveHook(vm::saveBeforeExit)
        onDispose {
            hubVm.registerSaveHook(null)
            vm.saveBeforeExit()
        }
    }

    BackHandler(enabled = duelSeed != null || state.screen != HexSubScreen.GAME) {
        if (duelSeed != null) {
            onExitToHub()
        } else {
            vm.saveBeforeExit()
            onExitToHub()
        }
    }

    AnimatedContent(
        targetState = state.screen,
        transitionSpec = {
            val specIn = tween<Float>(GameAnimation.millis(250).toInt(), easing = FastOutSlowInEasing)
            val specOut = tween<Float>(GameAnimation.millis(180).toInt(), easing = FastOutSlowInEasing)
            if (targetState == HexSubScreen.GAME) {
                (fadeIn(specIn) + scaleIn(initialScale = 0.95f, animationSpec = specIn))
                    .togetherWith(fadeOut(specOut) + scaleOut(targetScale = 1.03f, animationSpec = specOut))
            } else {
                (fadeIn(specIn) + scaleIn(initialScale = 1.03f, animationSpec = specIn))
                    .togetherWith(fadeOut(specOut) + scaleOut(targetScale = 0.95f, animationSpec = specOut))
            }
        },
        label = "hexa_screen_nav"
    ) { currentScreen ->
        when (currentScreen) {
            HexSubScreen.MENU -> HexModeMenuScreen(
                vm = vm,
                hubVm = hubVm,
                maxSupportedRefreshHz = maxSupportedRefreshHz,
                onOpenDuel = onOpenDuel,
                onBackToHub = {
                    vm.saveBeforeExit()
                    onExitToHub()
                }
            )
            HexSubScreen.GAME -> HexGameScreen(
                vm = vm,
                hubVm = hubVm,
                maxSupportedRefreshHz = maxSupportedRefreshHz,
                isDuel = duelSeed != null,
                onExitDuel = onExitToHub
            )
        }
    }
}

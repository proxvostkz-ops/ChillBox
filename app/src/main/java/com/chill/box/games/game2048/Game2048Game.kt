package com.chill.box.games.game2048

import com.chill.box.core.GameAnimation

import com.chill.box.core.StarEconomy

import android.app.Application
import android.content.Context
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.chill.box.core.cachedBoard
import com.chill.box.core.rememberBoardLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chill.box.core.AppPalette
import com.chill.box.core.ChillMotion
import com.chill.box.core.DEADLOCK_TITLE
import com.chill.box.core.UniformDialogButtonTone
import com.chill.box.core.UniformDialogButton
import com.chill.box.core.GameDeadlockDialog
import com.chill.box.core.GameBackMenuDialog
import com.chill.box.core.GameTutorialDialog
import com.chill.box.core.DuelPhase
import com.chill.box.core.FoxMoves
import com.chill.box.core.GameFoxy
import com.chill.box.core.HubGame
import com.chill.box.core.HubSettingsViewModel
import com.chill.box.core.RecordSoloJourney
import com.chill.box.core.LocalAppPalette
import com.chill.box.core.SharedAboutDialog
import com.chill.box.core.rememberStudioTypeface
import com.chill.box.core.StudioStatusBannerSlot
import com.chill.box.core.StudioStatStrip
import com.chill.box.core.StudioGameTopBar
import com.chill.box.core.StudioModeMenuScreen
import com.chill.box.core.StudioModeCardSpec
import com.chill.box.core.BoosterIcon
import com.chill.box.core.StudioBoosterSpec
import com.chill.box.core.StudioBoosterDock
import com.chill.box.core.ChillIconType
import com.chill.box.core.MascotDialogTitle
import com.chill.box.core.MascotPose
import com.chill.box.core.SharedIconButton
import com.chill.box.core.SharedSettingsDialog
import com.chill.box.core.TabletDialogModifier
import com.chill.box.core.TabletDualStatCard
import com.chill.box.core.TabletSidebarPanel
import com.chill.box.core.TabletStatusBox
import com.chill.box.core.TactileBackground
import com.chill.box.core.TactileSecondaryButton
import com.chill.box.core.DuelOpponentHudBar
import com.chill.box.core.TileVisualStyle
import com.chill.box.core.t
import com.chill.box.core.tr
import com.chill.box.core.computeWindowLayout
import com.chill.box.core.drawShockwaveBurst
import com.chill.box.core.drawFloatingScorePopup
import com.chill.box.core.VictoryConfettiOverlay
import com.chill.box.core.drawGameTile
import com.chill.box.core.drawStyledBoardFrame
import com.chill.box.core.drawStyledWell
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

enum class SwipeDir { UP, DOWN, LEFT, RIGHT }

enum class Game2048Mode(val prefPrefix: String, val titleRu: String, val titleEn: String, val winTarget: Int) {
    CLASSIC("", "Числа 2048", "2048 Numbers", 2048),
    FIBONACCI("fib_", "Фибоначчи", "Fibonacci", 2584);
    val title: String get() = t(titleRu, titleEn)
}

private val FIB_SEQ = intArrayOf(1, 2, 3, 5, 8, 13, 21, 34, 55, 89, 144, 233, 377, 610, 987, 1597, 2584, 4181, 6765, 10946, 17711, 28657)

private fun canMergePair(a: Int, b: Int, mode: Game2048Mode): Boolean {
    if (a <= 0 || b <= 0) return false
    if (mode == Game2048Mode.CLASSIC) return a == b
    if (a == 1 && b == 1) return true
    val ia = FIB_SEQ.indexOf(a)
    val ib = FIB_SEQ.indexOf(b)
    return ia >= 0 && ib >= 0 && abs(ia - ib) == 1
}

internal fun nextStepValue(v: Int, mode: Game2048Mode): Int {
    if (mode == Game2048Mode.CLASSIC) return if (v <= 16384) v * 2 else v
    val idx = FIB_SEQ.indexOf(v)
    return if (idx in 0 until FIB_SEQ.lastIndex) FIB_SEQ[idx + 1] else v
}

enum class Game2048Booster { REMOVE_TILE, DOUBLE_TILE, SWEEP_SMALL }

data class TileMove2048(
    val fromIdx: Int,
    val toIdx: Int,
    val value: Int
)

data class TilePop2048(
    val idx: Int,
    val value: Int,
    val isMerge: Boolean
)

private data class Undo2048(val grid: List<Int>, val score: Int)

data class Game2048UiState(
    val mode: Game2048Mode = Game2048Mode.CLASSIC,
    val classicBestScore: Int = 0,
    val fibBestScore: Int = 0,
    val classicCurrentScore: Int = 0,
    val fibCurrentScore: Int = 0,
    val grid: List<Int> = List(16) { 0 },
    val score: Int = 0,
    val bestScore: Int = 0,
    val canUndo: Boolean = false,
    val reached2048: Boolean = false,
    val showWinDialog: Boolean = false,
    val isGameOver: Boolean = false,
    val isTrueDeadlock: Boolean = false,
    val moveAnims: List<TileMove2048> = emptyList(),
    val popAnims: List<TilePop2048> = emptyList(),
    val animStartNanos: Long = 0L,
    val removeCount: Int = 3,
    val doubleCount: Int = 3,
    val sweepCount: Int = 3,
    val activeBooster: Game2048Booster? = null,
    val statusBanner: String? = null
)

class Game2048ViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("chillbox_2048", Context.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(Game2048UiState())
    val uiState: StateFlow<Game2048UiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<Undo2048>()
    private var duelRng: Random? = null

    init {
        refreshMenuStats()
    }

    fun refreshMenuStats() {
        _uiState.update { st ->
            st.copy(
                classicBestScore = prefs.getInt("best_score", 0),
                fibBestScore = prefs.getInt("fib_best_score", 0),
                classicCurrentScore = prefs.getInt("score", 0),
                fibCurrentScore = prefs.getInt("fib_score", 0)
            )
        }
    }

    fun selectMode(mode: Game2048Mode) {
        duelRng = null
        undoStack.clear()
        if (!restoreSession(mode)) {
            startNewGame(mode)
        }
    }

    fun startDuel(seed: Long) {
        undoStack.clear()
        val rng = Random(seed)
        duelRng = rng
        val grid = MutableList(16) { 0 }
        val spawns = mutableListOf<TilePop2048>()
        spawnRandom(grid, Game2048Mode.CLASSIC, rng)?.let { spawns.add(it) }
        spawnRandom(grid, Game2048Mode.CLASSIC, rng)?.let { spawns.add(it) }
        _uiState.value = Game2048UiState(
            mode = Game2048Mode.CLASSIC,
            grid = grid,
            score = 0,
            bestScore = prefs.getInt("best_score", 0),
            canUndo = false,
            reached2048 = false,
            showWinDialog = false,
            isGameOver = false,
            isTrueDeadlock = false,
            moveAnims = emptyList(),
            popAnims = spawns,
            animStartNanos = System.nanoTime(),
            removeCount = 1,
            doubleCount = 1,
            sweepCount = 1,
            activeBooster = null,
            statusBanner = null
        )
    }

    fun applyDuelAttack(power: Int, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isGameOver) return
        val rng = duelRng ?: Random
        val next = cur.grid.toMutableList()
        val pops = mutableListOf<TilePop2048>()
        repeat(power.coerceIn(1, 2)) {
            val empty = next.indices.filter { next[it] == 0 }
            if (empty.isNotEmpty()) {
                val idx = empty[rng.nextInt(empty.size)]
                next[idx] = 2
                pops.add(TilePop2048(idx, 2, isMerge = false))
            }
        }
        if (pops.isNotEmpty()) {
            hubVm.playBlockedBump()
            _uiState.update {
                it.copy(
                    grid = next,
                    popAnims = pops,
                    animStartNanos = System.nanoTime(),
                    isGameOver = !hasAnyMove(next, it.mode),
                    statusBanner = t("⚡ От соперника — плитки «2» ×${pops.size}", "⚡ Rival sent “2” tiles ×${pops.size}")
                )
            }
        }
    }

    fun startNewGame(modeOverride: Game2048Mode = _uiState.value.mode) {
        duelRng = null
        undoStack.clear()
        val pfx = modeOverride.prefPrefix
        val best = prefs.getInt("${pfx}best_score", 0)
        val grid = MutableList(16) { 0 }
        val spawns = mutableListOf<TilePop2048>()
        spawnRandom(grid, modeOverride)?.let { spawns.add(it) }
        spawnRandom(grid, modeOverride)?.let { spawns.add(it) }
        _uiState.value = Game2048UiState(
            mode = modeOverride,
            classicBestScore = prefs.getInt("best_score", 0),
            fibBestScore = prefs.getInt("fib_best_score", 0),
            classicCurrentScore = if (modeOverride == Game2048Mode.CLASSIC) 0 else prefs.getInt("score", 0),
            fibCurrentScore = if (modeOverride == Game2048Mode.FIBONACCI) 0 else prefs.getInt("fib_score", 0),
            grid = grid,
            score = 0,
            bestScore = best,
            canUndo = false,
            reached2048 = false,
            showWinDialog = false,
            isGameOver = false,
            isTrueDeadlock = false,
            moveAnims = emptyList(),
            popAnims = spawns,
            animStartNanos = System.nanoTime(),
            removeCount = prefs.getInt("b_remove", _uiState.value.removeCount.coerceAtLeast(3)),
            doubleCount = prefs.getInt("b_double", _uiState.value.doubleCount.coerceAtLeast(3)),
            sweepCount = prefs.getInt("b_sweep", _uiState.value.sweepCount.coerceAtLeast(3)),
            activeBooster = null,
            statusBanner = null
        )
        saveSession()
    }

    fun dismissGameOverForBooster() {
        _uiState.update {
            it.copy(
                isGameOver = false,
                isTrueDeadlock = false,
                statusBanner = t("⚡ Выбери бустер снизу!", "⚡ Pick a booster below!")
            )
        }
    }

    fun continueAfter2048() {
        _uiState.update { it.copy(showWinDialog = false) }
    }

    fun onBoosterClicked(type: Game2048Booster, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.showWinDialog) return
        when (type) {
            Game2048Booster.SWEEP_SMALL -> {
                val smallMax = if (cur.mode == Game2048Mode.FIBONACCI) 2 else 4
                val smallIndices = cur.grid.indices.filter { cur.grid[it] in 1..smallMax }
                if (smallIndices.isEmpty()) {
                    hubVm.playBlockedBump()
                    _uiState.update { it.copy(statusBanner = if (cur.mode == Game2048Mode.FIBONACCI) t("Ни единички, ни двойки!", "No 1s or 2s in sight!") else t("Ни двойки, ни четвёрки!", "No 2s or 4s in sight!")) }
                    return
                }
                val nonSmallCount = cur.grid.count { it > smallMax }
                val toRemove = if (nonSmallCount > 0) smallIndices else smallIndices.drop(1)
                if (toRemove.isEmpty()) {
                    hubVm.playBlockedBump()
                    return
                }
                val useFree = cur.sweepCount > 0
                if (!useFree && !hubVm.trySpendStars(StarEconomy.CONTROL, if (duelRng == null) HubGame.GAME_2048 else null)) {
                    hubVm.playBlockedBump()
                    _uiState.update { it.copy(statusBanner = t("Подкопим? Нужно ${StarEconomy.CONTROL} ⭐", "Let’s save up! Need ${StarEconomy.CONTROL} ⭐")) }
                    return
                }
                undoStack.addLast(Undo2048(cur.grid, cur.score))
                if (undoStack.size > 40) undoStack.removeFirst()
                val next = cur.grid.toMutableList()
                for (i in toRemove) next[i] = 0
                hubVm.playClearPop()
                _uiState.update { st ->
                    st.copy(
                        grid = next,
                        canUndo = undoStack.isNotEmpty(),
                        isGameOver = false,
                        isTrueDeadlock = false,
                        activeBooster = null,
                        sweepCount = if (useFree) st.sweepCount - 1 else st.sweepCount,
                        moveAnims = emptyList(),
                        popAnims = emptyList(),
                        animStartNanos = System.nanoTime(),
                        statusBanner = t("🧹 Мелочь — в совок! Убрано ${toRemove.size}", "🧹 Small tiles swept up • ${toRemove.size}")
                    )
                }
                saveSession()
            }
            Game2048Booster.REMOVE_TILE -> {
                if (cur.activeBooster == Game2048Booster.REMOVE_TILE) {
                    _uiState.update { it.copy(activeBooster = null, statusBanner = null) }
                } else if (cur.removeCount > 0 || hubVm.stars.value >= StarEconomy.TACTICAL) {
                    hubVm.playButtonClick()
                    _uiState.update { it.copy(activeBooster = Game2048Booster.REMOVE_TILE, isGameOver = false) }
                } else {
                    hubVm.playBlockedBump()
                    _uiState.update { it.copy(statusBanner = t("Подкопим? Нужно ${StarEconomy.TACTICAL} ⭐", "Let’s save up! Need ${StarEconomy.TACTICAL} ⭐")) }
                }
            }
            Game2048Booster.DOUBLE_TILE -> {
                if (cur.activeBooster == Game2048Booster.DOUBLE_TILE) {
                    _uiState.update { it.copy(activeBooster = null, statusBanner = null) }
                } else if (cur.doubleCount > 0 || hubVm.stars.value >= StarEconomy.POWER) {
                    hubVm.playButtonClick()
                    _uiState.update { it.copy(activeBooster = Game2048Booster.DOUBLE_TILE, isGameOver = false) }
                } else {
                    hubVm.playBlockedBump()
                    _uiState.update { it.copy(statusBanner = t("Подкопим? Нужно ${StarEconomy.POWER} ⭐", "Let’s save up! Need ${StarEconomy.POWER} ⭐")) }
                }
            }
        }
    }

    fun onTileTapped(idx: Int, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        val armed = cur.activeBooster ?: return
        if (idx !in 0 until 16) return
        val v = cur.grid[idx]
        if (v == 0) {
            hubVm.playBlockedBump()
            return
        }
        if (armed == Game2048Booster.REMOVE_TILE) {
            if (cur.grid.count { it != 0 } <= 1) {
                hubVm.playBlockedBump()
                return
            }
            val useFree = cur.removeCount > 0
            if (!useFree && !hubVm.trySpendStars(StarEconomy.TACTICAL, if (duelRng == null) HubGame.GAME_2048 else null)) {
                hubVm.playBlockedBump()
                _uiState.update { it.copy(activeBooster = null, statusBanner = t("Подкопим? Нужно ${StarEconomy.TACTICAL} ⭐", "Let’s save up! Need ${StarEconomy.TACTICAL} ⭐")) }
                return
            }
            undoStack.addLast(Undo2048(cur.grid, cur.score))
            if (undoStack.size > 40) undoStack.removeFirst()
            val next = cur.grid.toMutableList().apply { this[idx] = 0 }
            hubVm.playClearPop()
            _uiState.update { st ->
                st.copy(
                    grid = next,
                    canUndo = undoStack.isNotEmpty(),
                    isGameOver = false,
                    isTrueDeadlock = false,
                    activeBooster = null,
                    removeCount = if (useFree) st.removeCount - 1 else st.removeCount,
                    moveAnims = emptyList(),
                    popAnims = emptyList(),
                    statusBanner = t("🔨 Плитка $v вдребезги!", "🔨 Smashed the $v tile!")
                )
            }
            saveSession()
        } else if (armed == Game2048Booster.DOUBLE_TILE) {
            val doubled = nextStepValue(v, cur.mode)
            if (doubled <= v) {
                hubVm.playBlockedBump()
                _uiState.update { it.copy(statusBanner = t("У этой плитки уже предел повышения", "This tile cannot be upgraded")) }
                return
            }
            val useFree = cur.doubleCount > 0
            if (!useFree && !hubVm.trySpendStars(StarEconomy.POWER, if (duelRng == null) HubGame.GAME_2048 else null)) {
                hubVm.playBlockedBump()
                _uiState.update { it.copy(activeBooster = null, statusBanner = t("Подкопим? Нужно ${StarEconomy.POWER} ⭐", "Let’s save up! Need ${StarEconomy.POWER} ⭐")) }
                return
            }
            undoStack.addLast(Undo2048(cur.grid, cur.score))
            if (undoStack.size > 40) undoStack.removeFirst()
            val next = cur.grid.toMutableList().apply { this[idx] = doubled }
            val newScore = cur.score + doubled
            val newBest = maxOf(cur.bestScore, newScore)
            val justWon = !cur.reached2048 && doubled >= cur.mode.winTarget
            if (justWon) hubVm.playVictoryChime() else hubVm.playClearPop()
            _uiState.update { st ->
                st.copy(
                    grid = next,
                    score = newScore,
                    bestScore = newBest,
                    canUndo = undoStack.isNotEmpty(),
                    reached2048 = st.reached2048 || justWon,
                    showWinDialog = justWon,
                    isGameOver = !hasAnyMove(next, cur.mode),
                    activeBooster = null,
                    doubleCount = if (useFree) st.doubleCount - 1 else st.doubleCount,
                    moveAnims = emptyList(),
                    popAnims = listOf(TilePop2048(idx, doubled, isMerge = true)),
                    animStartNanos = System.nanoTime(),
                    statusBanner = t("⬆️ Плитка доросла до $doubled!", "⬆️ Look at it grow! $doubled!")
                )
            }
            saveSession()
        }
    }

    fun undo(hubVm: HubSettingsViewModel) {
        val snap = undoStack.removeLastOrNull() ?: return
        hubVm.playUndoWhoosh()
        _uiState.update { st ->
            st.copy(
                grid = snap.grid,
                score = snap.score,
                canUndo = undoStack.isNotEmpty(),
                isGameOver = false,
                isTrueDeadlock = false,
                moveAnims = emptyList(),
                popAnims = emptyList(),
                animStartNanos = 0L
            )
        }
        saveSession()
    }

    fun move(dir: SwipeDir, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isGameOver || cur.showWinDialog) return

        val next = cur.grid.toMutableList()
        var gained = 0
        var moved = false
        var mergedCount = 0
        val moves = mutableListOf<TileMove2048>()
        val pops = mutableListOf<TilePop2048>()

        fun processLine(indices: List<Int>) {
            val entries = indices.mapNotNull { idx ->
                val v = next[idx]
                if (v != 0) idx to v else null
            }
            val resultVals = IntArray(4)
            var outPos = 0
            var i = 0
            while (i < entries.size) {
                val (src1, val1) = entries[i]
                val dstIdx = indices[outPos]
                if (i + 1 < entries.size && canMergePair(val1, entries[i + 1].second, cur.mode)) {
                    val (src2, val2) = entries[i + 1]
                    val mergedVal = val1 + val2
                    resultVals[outPos] = mergedVal
                    gained += mergedVal
                    mergedCount++
                    moves.add(TileMove2048(src1, dstIdx, val1))
                    moves.add(TileMove2048(src2, dstIdx, val2))
                    pops.add(TilePop2048(dstIdx, mergedVal, isMerge = true))
                    i += 2
                } else {
                    resultVals[outPos] = val1
                    moves.add(TileMove2048(src1, dstIdx, val1))
                    i += 1
                }
                outPos++
            }
            for (k in 0 until 4) {
                val idx = indices[k]
                if (next[idx] != resultVals[k]) moved = true
                next[idx] = resultVals[k]
            }
        }

        when (dir) {
            SwipeDir.LEFT -> for (r in 0 until 4) processLine(listOf(r * 4, r * 4 + 1, r * 4 + 2, r * 4 + 3))
            SwipeDir.RIGHT -> for (r in 0 until 4) processLine(listOf(r * 4 + 3, r * 4 + 2, r * 4 + 1, r * 4))
            SwipeDir.UP -> for (c in 0 until 4) processLine(listOf(c, 4 + c, 8 + c, 12 + c))
            SwipeDir.DOWN -> for (c in 0 until 4) processLine(listOf(12 + c, 8 + c, 4 + c, c))
        }

        if (!moved) {
            hubVm.playBlockedBump()
            return
        }

        undoStack.addLast(Undo2048(cur.grid, cur.score))
        if (undoStack.size > 40) undoStack.removeFirst()

        spawnRandom(next, cur.mode)?.let { pops.add(it) }

        val newScore = cur.score + gained
        val newBest = maxOf(cur.bestScore, newScore)
        val maxMerge = pops.filter { it.isMerge }.maxOfOrNull { it.value } ?: 0
        if (duelRng == null) hubVm.recordMove(HubGame.GAME_2048, mergedCount, maxMerge)
        if (duelRng != null && maxMerge >= 128) hubVm.duelManager.sendAttack(1)
        if (maxMerge >= 2048) hubVm.addStars(24, if (duelRng == null) HubGame.GAME_2048 else null) else if (maxMerge >= 256) hubVm.addStars(5, if (duelRng == null) HubGame.GAME_2048 else null) else if (maxMerge >= 64) hubVm.addStars(1, if (duelRng == null) HubGame.GAME_2048 else null)
        val justWon = !cur.reached2048 && next.any { it >= cur.mode.winTarget }
        val gameOver = !hasAnyMove(next, cur.mode)
        val trueDeadlock = gameOver && !canOneStepUndoHelp(cur.grid, cur.mode)
        if (!justWon && !gameOver) {
            hubVm.foxPraise.offer(FoxMoves.numbers(mergedCount, maxMerge, cur.mode == Game2048Mode.FIBONACCI))
        }

        when {
            justWon -> hubVm.playVictoryChime()
            gameOver -> hubVm.playDeadlock()
            mergedCount >= 2 -> hubVm.playClearPop()
            mergedCount == 1 -> hubVm.playTileTick(3)
            else -> hubVm.playPlaceThud()
        }

        _uiState.update { st ->
            st.copy(
                grid = next,
                score = newScore,
                bestScore = newBest,
                canUndo = undoStack.isNotEmpty(),
                reached2048 = st.reached2048 || justWon,
                showWinDialog = justWon,
                isGameOver = gameOver,
                isTrueDeadlock = trueDeadlock,
                moveAnims = moves,
                popAnims = pops,
                animStartNanos = System.nanoTime(),
                activeBooster = null,
                statusBanner = null
            )
        }
        saveSession()
    }

    private fun spawnRandom(grid: MutableList<Int>, mode: Game2048Mode, rng: Random = duelRng ?: Random): TilePop2048? {
        val empty = grid.indices.filter { grid[it] == 0 }
        if (empty.isEmpty()) return null
        val idx = empty[rng.nextInt(empty.size)]
        val v = if (mode == Game2048Mode.FIBONACCI) {
            if (rng.nextFloat() < 0.85f) 1 else 2
        } else {
            if (rng.nextFloat() < 0.9f) 2 else 4
        }
        grid[idx] = v
        return TilePop2048(idx, v, isMerge = false)
    }

    private fun hasAnyMove(grid: List<Int>, mode: Game2048Mode): Boolean {
        if (grid.any { it == 0 }) return true
        for (r in 0 until 4) {
            for (c in 0 until 4) {
                val v = grid[r * 4 + c]
                if (c < 3 && canMergePair(v, grid[r * 4 + c + 1], mode)) return true
                if (r < 3 && canMergePair(v, grid[(r + 1) * 4 + c], mode)) return true
            }
        }
        return false
    }

    private fun canOneStepUndoHelp(prevGrid: List<Int>, mode: Game2048Mode): Boolean {
        for (dir in SwipeDir.entries) {
            val sim = prevGrid.toMutableList()
            var changed = false
            fun slide(indices: List<Int>) {
                val vals = indices.map { sim[it] }.filter { it != 0 }
                val out = IntArray(4)
                var pos = 0
                var i = 0
                while (i < vals.size) {
                    if (i + 1 < vals.size && canMergePair(vals[i], vals[i + 1], mode)) {
                        out[pos++] = vals[i] + vals[i + 1]
                        i += 2
                    } else {
                        out[pos++] = vals[i]
                        i += 1
                    }
                }
                for (k in 0 until 4) {
                    if (sim[indices[k]] != out[k]) changed = true
                    sim[indices[k]] = out[k]
                }
            }
            when (dir) {
                SwipeDir.LEFT -> for (r in 0 until 4) slide(listOf(r * 4, r * 4 + 1, r * 4 + 2, r * 4 + 3))
                SwipeDir.RIGHT -> for (r in 0 until 4) slide(listOf(r * 4 + 3, r * 4 + 2, r * 4 + 1, r * 4))
                SwipeDir.UP -> for (c in 0 until 4) slide(listOf(c, 4 + c, 8 + c, 12 + c))
                SwipeDir.DOWN -> for (c in 0 until 4) slide(listOf(12 + c, 8 + c, 4 + c, c))
            }
            if (!changed) continue
            val emptyCells = sim.indices.filter { sim[it] == 0 }
            if (emptyCells.size >= 2) return true
            if (emptyCells.size == 1) {
                val slot = emptyCells[0]
                sim[slot] = if (mode == Game2048Mode.FIBONACCI) 1 else 2
                if (hasAnyMove(sim, mode)) return true
                sim[slot] = if (mode == Game2048Mode.FIBONACCI) 2 else 4
                if (hasAnyMove(sim, mode)) return true
            }
        }
        return false
    }

    fun saveSession() {
        if (duelRng != null) return
        val st = _uiState.value
        if (st.grid.all { it == 0 }) return
        val pfx = st.mode.prefPrefix
        prefs.edit()
            .putString("${pfx}grid", st.grid.joinToString(","))
            .putInt("${pfx}score", st.score)
            .putInt("${pfx}best_score", st.bestScore)
            .putBoolean("${pfx}reached_2048", st.reached2048)
            .putInt("b_remove", st.removeCount)
            .putInt("b_double", st.doubleCount)
            .putInt("b_sweep", st.sweepCount)
            .apply()
        refreshMenuStats()
    }

    private fun restoreSession(mode: Game2048Mode): Boolean {
        val pfx = mode.prefPrefix
        val raw = prefs.getString("${pfx}grid", null) ?: return false
        return runCatching {
            val grid = raw.split(",").mapNotNull { it.toIntOrNull() }
            if (grid.size != 16 || grid.all { it == 0 }) return false
            val score = prefs.getInt("${pfx}score", 0)
            val best = prefs.getInt("${pfx}best_score", score).coerceAtLeast(score)
            val reached = prefs.getBoolean("${pfx}reached_2048", false)
            _uiState.value = Game2048UiState(
                mode = mode,
                classicBestScore = prefs.getInt("best_score", 0),
                fibBestScore = prefs.getInt("fib_best_score", 0),
                classicCurrentScore = prefs.getInt("score", 0),
                fibCurrentScore = prefs.getInt("fib_score", 0),
                grid = grid,
                score = score,
                bestScore = best,
                reached2048 = reached,
                isGameOver = !hasAnyMove(grid, mode),
                isTrueDeadlock = !hasAnyMove(grid, mode),
                removeCount = prefs.getInt("b_remove", 3),
                doubleCount = prefs.getInt("b_double", 3),
                sweepCount = prefs.getInt("b_sweep", 3)
            )
            true
        }.getOrDefault(false)
    }
}

/**
 * Every power of 2 in 2048 has its own unmistakable, perceptually distinct color (Delta-E >= 30 across 2..2048)
 * with guaranteed readable text contrast — zero repeats, so values like 2 and 256 can never be confused!
 */
private fun tileStyleFor2048(rawValue: Int, palette: AppPalette): TileVisualStyle {
    val value = when (rawValue) {
        1 -> 2
        3 -> 4
        5 -> 8
        13 -> 16
        21 -> 32
        34 -> 64
        55 -> 128
        89 -> 256
        144 -> 512
        233 -> 1024
        377 -> 2048
        610 -> 4096
        987 -> 8192
        1597 -> 16384
        2584 -> 2048
        else -> rawValue
    }
    if (palette.isHighContrast) {
        return when (value) {
            2 -> TileVisualStyle(Color(0xFFFFFFFF), Color(0xFFBDBDBD), Color(0xFFFFFFFF), Color(0xFF000000))
            4 -> TileVisualStyle(Color(0xFFFFD180), Color(0xFFC89B4B), Color(0xFFFFFFFF), Color(0xFF000000))
            8 -> TileVisualStyle(Color(0xFFFF8800), Color(0xFFB35800), Color(0xFFFFFFFF), Color(0xFF000000))
            16 -> TileVisualStyle(Color(0xFFFF3B30), Color(0xFFB01C14), Color(0xFFFFFFFF), Color(0xFFFFFFFF))
            32 -> TileVisualStyle(Color(0xFFFF66B2), Color(0xFFB3246C), Color(0xFFFFFFFF), Color(0xFF000000))
            64 -> TileVisualStyle(Color(0xFFCC66FF), Color(0xFF7A24B3), Color(0xFFFFFFFF), Color(0xFF000000))
            128 -> TileVisualStyle(Color(0xFF1A5CFF), Color(0xFF0B35A3), Color(0xFFFFFFFF), Color(0xFFFFFFFF))
            256 -> TileVisualStyle(Color(0xFF00D4FF), Color(0xFF0088A8), Color(0xFFFFFFFF), Color(0xFF000000))
            512 -> TileVisualStyle(Color(0xFF00F5A0), Color(0xFF009E66), Color(0xFFFFFFFF), Color(0xFF000000))
            1024 -> TileVisualStyle(Color(0xFF76FF03), Color(0xFF45A800), Color(0xFFFFFFFF), Color(0xFF000000))
            2048 -> TileVisualStyle(Color(0xFFFFEA00), Color(0xFFB5A000), Color(0xFFFFFFFF), Color(0xFF000000))
            4096 -> TileVisualStyle(Color(0xFF99004D), Color(0xFF59002C), Color(0xFFFFFFFF), Color(0xFFFFFFFF))
            8192 -> TileVisualStyle(Color(0xFF006633), Color(0xFF003B1D), Color(0xFFFFFFFF), Color(0xFFFFFFFF))
            16384 -> TileVisualStyle(Color(0xFF222233), Color(0xFF0A0A14), Color(0xFFFFEA00), Color(0xFFFFEA00))
            else -> TileVisualStyle(Color(0xFFB35900), Color(0xFF6B3500), Color(0xFFFFFFFF), Color(0xFFFFFFFF))
        }
    }

    val darkInk = Color(0xFF1F2633)
    val whiteInk = Color(0xFFFFFFFF)
    return when (value) {
        2 -> TileVisualStyle(
            top = Color(0xFFF4F0E4),
            side = Color(0xFFCFC8B4),
            rim = Color(0xFFFFFFFF),
            textColor = darkInk
        )
        4 -> TileVisualStyle(
            top = Color(0xFFF7CE8A),
            side = Color(0xFFCFA156),
            rim = Color(0xFFFFEBC7),
            textColor = darkInk
        )
        8 -> TileVisualStyle(
            top = Color(0xFFFF8A38),
            side = Color(0xFFCC5E14),
            rim = Color(0xFFFFC194),
            textColor = darkInk
        )
        16 -> TileVisualStyle(
            top = Color(0xFFEE3E38),
            side = Color(0xFFB3201B),
            rim = Color(0xFFFF9692),
            textColor = whiteInk
        )
        32 -> TileVisualStyle(
            top = Color(0xFFFF66B2),
            side = Color(0xFFC73880),
            rim = Color(0xFFFFB5DA),
            textColor = darkInk
        )
        64 -> TileVisualStyle(
            top = Color(0xFF9B4DFF),
            side = Color(0xFF6824C4),
            rim = Color(0xFFD4B0FF),
            textColor = whiteInk
        )
        128 -> TileVisualStyle(
            top = Color(0xFF2563EB),
            side = Color(0xFF143FA8),
            rim = Color(0xFF8CB4FF),
            textColor = whiteInk
        )
        256 -> TileVisualStyle(
            top = Color(0xFF24C6FF),
            side = Color(0xFF0C8EC2),
            rim = Color(0xFF9CE8FF),
            textColor = darkInk
        )
        512 -> TileVisualStyle(
            top = Color(0xFF14C89B),
            side = Color(0xFF0A8F6D),
            rim = Color(0xFF8EF2D8),
            textColor = darkInk
        )
        1024 -> TileVisualStyle(
            top = Color(0xFF5ED642),
            side = Color(0xFF399E22),
            rim = Color(0xFFB2F7A1),
            textColor = darkInk
        )
        2048 -> TileVisualStyle(
            top = Color(0xFFFFD60A),
            side = Color(0xFFC79F00),
            rim = Color(0xFFFFF3A3),
            textColor = darkInk
        )
        4096 -> TileVisualStyle(
            top = Color(0xFF7F1D3A),
            side = Color(0xFF520E23),
            rim = Color(0xFFD67A96),
            textColor = whiteInk
        )
        8192 -> TileVisualStyle(
            top = Color(0xFF146B3A),
            side = Color(0xFF0A4223),
            rim = Color(0xFF6CD198),
            textColor = whiteInk
        )
        16384 -> TileVisualStyle(
            top = Color(0xFF1E293B),
            side = Color(0xFF0C121D),
            rim = Color(0xFF64748B),
            textColor = Color(0xFFFFE066)
        )
        else -> TileVisualStyle(
            top = Color(0xFF9A5B13),
            side = Color(0xFF663906),
            rim = Color(0xFFE3AC6B),
            textColor = whiteInk
        )
    }
}

@Composable
fun Game2048Host(
    hubVm: HubSettingsViewModel,
    maxSupportedRefreshHz: Int,
    duelSeed: Long? = null,
    resumeMode: String? = null,
    onOpenDuel: () -> Unit = {},
    onExitToHub: () -> Unit
) {
    val vm: Game2048ViewModel = viewModel()
    val state by vm.uiState.collectAsState()
    val hubSettings by hubVm.settings.collectAsState()
    val musicInfo by hubVm.musicInfo.collectAsState()
    val stars by hubVm.stars.collectAsState()
    val palette = LocalAppPalette.current

    val isDuel = duelSeed != null
    val duelState by hubVm.duelState.collectAsState()
    var inModeMenu by rememberSaveable(duelSeed) { mutableStateOf(duelSeed == null) }
    LaunchedEffect(resumeMode, duelSeed) {
        if (duelSeed == null && resumeMode != null) {
            Game2048Mode.entries.firstOrNull { it.name == resumeMode }?.let {
                vm.selectMode(it)
                inModeMenu = false
            }
        }
    }
    RecordSoloJourney(hubVm, HubGame.GAME_2048, state.mode.name, duelSeed == null && !inModeMenu, state.bestScore)
    var lastAttackSeq by rememberSaveable(duelSeed) { mutableStateOf(duelState.incomingAttackSeq) }
    LaunchedEffect(duelSeed) {
        if (duelSeed != null) { inModeMenu = false; vm.startDuel(duelSeed) }
    }
    LaunchedEffect(duelState.incomingAttackSeq) {
        if (isDuel && duelState.incomingAttackSeq > lastAttackSeq) {
            lastAttackSeq = duelState.incomingAttackSeq
            vm.applyDuelAttack(duelState.incomingAttackPower, hubVm)
        }
    }
    val maxTile = state.grid.maxOrNull() ?: 0
    LaunchedEffect(isDuel, state.score, maxTile, state.isGameOver) {
        if (!isDuel) return@LaunchedEffect
        hubVm.duelManager.reportProgress(
            score = state.score,
            progressLabel = "${state.score} ($maxTile)",
            force = maxTile >= 512 || state.isGameOver
        )
        if (maxTile >= 512) hubVm.duelManager.reportLocalWin(state.score)
        else if (state.isGameOver) hubVm.duelManager.reportLocalLoss(state.score)
    }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showTutorial by rememberSaveable { mutableStateOf(false) }

    if (inModeMenu) {
        StudioModeMenuScreen(
            game = HubGame.GAME_2048,
            hubVm = hubVm,
            maxSupportedRefreshHz = maxSupportedRefreshHz,
            classicMode = StudioModeCardSpec(
                title = tr("Классика 4×4", "Classic 4×4"),
                badge = tr("КЛАССИКА", "CLASSIC"),
                subtitle = tr("Сложи 2048. Полное поле без соседних пар — тупик.", "Make 2048. A full board with no adjacent pairs ends the run."),
                statusText = if (state.classicBestScore > 0) tr("Рекорд: ${state.classicBestScore} • Текущий: ${state.classicCurrentScore}", "Best: ${state.classicBestScore} • Now: ${state.classicCurrentScore}") else tr("Классическая цель 2048", "Classic 2048 target"),
                icon = ChillIconType.NUMBERS,
                isChallenge = false,
                onClick = {
                    vm.selectMode(Game2048Mode.CLASSIC)
                    inModeMenu = false
                    if (hubVm.shouldShowTutorial(HubGame.GAME_2048)) showTutorial = true
                }
            ),
            challengeMode = StudioModeCardSpec(
                title = tr("Фибоначчи 4×4", "Fibonacci 4×4"),
                badge = tr("ВЫЗОВ", "CHALLENGE"),
                subtitle = tr("Сливаются соседние числа ряда (1+1→2, 1+2→3, 2+3→5…2584)!", "Merge adjacent Fibonacci numbers (1+2→3, 2+3→5…2584)!"),
                statusText = if (state.fibBestScore > 0) tr("Рекорд: ${state.fibBestScore} • Текущий: ${state.fibCurrentScore}", "Best: ${state.fibBestScore} • Now: ${state.fibCurrentScore}") else tr("Совершенно новая тактика", "Fresh tactical twist"),
                icon = ChillIconType.SPARKLES,
                isChallenge = true,
                onClick = {
                    vm.selectMode(Game2048Mode.FIBONACCI)
                    inModeMenu = false
                    if (hubVm.shouldShowTutorial(HubGame.GAME_2048)) showTutorial = true
                }
            ),
            onOpenDuel = onOpenDuel,
            onBackToHub = onExitToHub
        )
        return
    }

    DisposableEffect(vm, hubVm) {
        hubVm.registerSaveHook(vm::saveSession)
        onDispose {
            hubVm.registerSaveHook(null)
            vm.saveSession()
        }
    }

    var showBackMenu by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = true) {
        when {
            isDuel -> onExitToHub()
            showSettings -> showSettings = false
            showAbout -> showAbout = false
            showTutorial -> showTutorial = false
            showBackMenu -> showBackMenu = false
            !state.isGameOver && !state.showWinDialog -> showBackMenu = true
            else -> { vm.saveSession(); inModeMenu = true }
        }
    }

    val latestVm by rememberUpdatedState(vm)
    val latestHubVm by rememberUpdatedState(hubVm)

    TactileBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val layoutInfo = computeWindowLayout(maxWidth.value, maxHeight.value)
            val isTablet = layoutInfo.isTablet
            val foxDock = com.chill.box.core.rememberFoxDock(hubSettings.isMascotWidgetVisible, minOf(maxWidth, maxHeight))
            val isLandscapeSplit = layoutInfo.isLandscapeSplit

            val g2Boosters = listOf(
                StudioBoosterSpec(
                    icon = BoosterIcon.NUMBER_REMOVE,
                    title = tr("Убрать плитку", "Remove tile"),
                    count = state.removeCount,
                    price = StarEconomy.TACTICAL,
                    active = state.activeBooster == Game2048Booster.REMOVE_TILE,
                    onClick = { vm.onBoosterClicked(Game2048Booster.REMOVE_TILE, hubVm) }
                ),
                StudioBoosterSpec(
                    icon = BoosterIcon.NUMBER_UP,
                    title = if (state.mode == Game2048Mode.FIBONACCI) tr("Следующее число", "Next number") else tr("Число ×2", "Double tile"),
                    count = state.doubleCount,
                    price = StarEconomy.POWER,
                    active = state.activeBooster == Game2048Booster.DOUBLE_TILE,
                    onClick = { vm.onBoosterClicked(Game2048Booster.DOUBLE_TILE, hubVm) }
                ),
                StudioBoosterSpec(
                    icon = BoosterIcon.NUMBER_SWEEP,
                    title = if (state.mode == Game2048Mode.FIBONACCI) tr("Убрать 1 и 2", "Clear 1 & 2") else tr("Убрать 2 и 4", "Clear 2 & 4"),
                    count = state.sweepCount,
                    price = StarEconomy.CONTROL,
                    active = false,
                    onClick = { vm.onBoosterClicked(Game2048Booster.SWEEP_SMALL, hubVm) }
                )
            )
            val tightGrid = !isDuel && state.mode == Game2048Mode.CLASSIC && !state.isGameOver &&
                state.grid.count { it == 0 } <= 1
            val g2StatusText = when (state.activeBooster) {
                Game2048Booster.REMOVE_TILE -> tr("🔨 Коснись плитки — уберу её", "🔨 Tap a tile and I’ll clear it")
                Game2048Booster.DOUBLE_TILE -> if (state.mode == Game2048Mode.FIBONACCI) tr("⬆️ Коснись плитки — шаг вперёд", "⬆️ Tap a tile for the next number") else tr("⬆️ Коснись плитки — удвоим!", "⬆️ Tap a tile to double its value")
                else -> state.statusBanner ?: if (state.mode == Game2048Mode.FIBONACCI) tr("Сложи соседей 1+2→3, 2+3→5", "Pair neighbors 1+2→3, 2+3→5") else if (tightGrid) tr("Ищи равные пары", "Look for equal pairs") else tr("Смахни плитки — пары сложатся", "Swipe to merge matching tiles")
            }
            val g2StatusAccent = tightGrid || state.activeBooster != null || state.statusBanner != null

            if (isLandscapeSplit) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(start = maxOf(24.dp, foxDock.side + 8.dp), end = 24.dp, top = 14.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        val boardSide = minOf(maxWidth, maxHeight).coerceAtMost(660.dp)
                        Board2048(
                            state = state,
                            boardSide = boardSide,
                            onSwipe = { dir -> latestVm.move(dir, latestHubVm) },
                            onTileTap = { idx -> latestVm.onTileTapped(idx, latestHubVm) }
                        )
                    }

                    val compactH = layoutInfo.isCompactHeight
                    val btnSz = if (compactH) 38.dp else 46.dp
                    TabletSidebarPanel(width = layoutInfo.sidebarWidthDp, compact = compactH) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (compactH) 8.dp else 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SharedIconButton(label = "←", buttonSize = btnSz) {
                                    if (isDuel) { onExitToHub() } else { vm.saveSession(); inModeMenu = true }
                                }
                                Text(
                                    text = state.mode.title,
                                    color = palette.textPrimary,
                                    fontSize = if (compactH) 16.sp else 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1
                                )
                                SharedIconButton(label = "⚙️", buttonSize = btnSz, onClick = { showSettings = true })
                            }

                            TabletDualStatCard(
                                leftLabel = tr("Счёт", "Score"),
                                leftValue = "${state.score}",
                                rightLabel = tr("Рекорд", "Best"),
                                rightValue = "${state.bestScore}",
                                compact = compactH
                            )

                            if (isDuel) {
                                DuelOpponentHudBar(duel = duelState, goalHint = tr("Цель: 512", "Goal: 512"))
                            }
                            TabletStatusBox(
                                text = g2StatusText,
                                accent = g2StatusAccent,
                                compact = compactH
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (compactH) 6.dp else 8.dp)
                        ) {
                            StudioBoosterDock(
                                boosters = g2Boosters,
                                compact = true,
                                ultraCompact = compactH
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TactileSecondaryButton(
                                    text = tr("🔄 Новая", "🔄 New"),
                                    fillWidth = true,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = { vm.startNewGame() }
                                )
                            }
                        }
                    }
                }
            } else {
                val maxContentW = if (isTablet) 600.dp else 540.dp
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = if (isTablet) 20.dp else 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StudioGameTopBar(
                        title = state.mode.title,
                        iconType = ChillIconType.NUMBERS,
                        onBack = {
                            if (isDuel) { onExitToHub() } else { vm.saveSession(); inModeMenu = true }
                        },
                        onOpenSettings = { showSettings = true },
                        modifier = Modifier.widthIn(max = maxContentW)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    StudioStatStrip(
                        leftLabel = tr("СЧЁТ", "SCORE"),
                        leftValue = state.score,
                        midLabel = tr("РЕКОРД", "BEST"),
                        midValue = state.bestScore,
                        stars = stars,
                        modifier = Modifier.widthIn(max = maxContentW)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    if (isDuel) {
                        DuelOpponentHudBar(duel = duelState, goalHint = tr("Цель: 512", "Goal: 512"), modifier = Modifier.widthIn(max = maxContentW).padding(bottom = 4.dp))
                    }
                    StudioStatusBannerSlot(
                        text = g2StatusText,
                        accent = g2StatusAccent,
                        allowWrap = hubSettings.isMascotWidgetVisible,
                        modifier = foxDock.space(Modifier.widthIn(max = maxContentW).fillMaxWidth())
                    )

                    BoxWithConstraints(
                        modifier = Modifier
                            .widthIn(max = maxContentW)
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val boardSide = minOf(maxWidth, maxHeight)
                        Board2048(
                            state = state,
                            boardSide = boardSide,
                            onSwipe = { dir -> latestVm.move(dir, latestHubVm) },
                            onTileTap = { idx -> latestVm.onTileTapped(idx, latestHubVm) }
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    StudioBoosterDock(
                        boosters = g2Boosters,
                        modifier = Modifier
                            .widthIn(max = maxContentW)
                            .padding(bottom = 4.dp)
                    )
                }
            }

            if (hubSettings.isMascotWidgetVisible && !showSettings && !showAbout && !showTutorial &&
                (!isDuel || duelState.phase == DuelPhase.PLAYING) &&
                !state.showWinDialog && !state.isGameOver
            ) {
                GameFoxy(hubVm, HubGame.GAME_2048, dock = if (layoutInfo.isLandscapeSplit) null else foxDock)
            }

            VictoryConfettiOverlay(active = state.showWinDialog)
            if (state.showWinDialog && !isDuel) {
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
                            pose = MascotPose.WELL_DONE,
                            title = tr("Есть ${state.mode.winTarget}!", "You made ${state.mode.winTarget}!"),
                            subtitle = tr("Сошлось до последней цифры!", "That adds up nicely!"),
                            mascotSize = 82.dp
                        )
                    },
                    text = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                tr("Я уже сбился со счёта! Сыграем дальше? Интересно, какое число получится следующим.", "I’ve lost count! Want to keep going and see how high we can get?"),
                                fontSize = 15.sp,
                                lineHeight = 21.sp
                            )
                            UniformDialogButton(
                                text = tr("▶ Играть дальше", "▶ Keep Playing"),
                                tone = UniformDialogButtonTone.PRIMARY,
                                onClick = vm::continueAfter2048
                            )
                            UniformDialogButton(
                                text = tr("🔄 Заново", "🔄 Restart"),
                                tone = UniformDialogButtonTone.NEUTRAL,
                                onClick = { vm.startNewGame() }
                            )
                        }
                    },
                    confirmButton = {}
                )
            }

            if (state.isGameOver && !isDuel) {
                GameDeadlockDialog(
                    title = tr("Пары закончились!", "No more pairs!"),
                    subtitle = tr("Плитки притихли…", "Even the tiles need a break."),
                    message = tr(
                        "Счёт — ${state.score} • Рекорд — ${state.bestScore}.\nМожно вернуться на поле и выбрать бустер, начать заново или выйти из игры.",
                        "Score • ${state.score}   Best • ${state.bestScore}\nReturn to the board to pick a booster, restart, or exit the game."
                    ),
                    onUseBooster = vm::dismissGameOverForBooster,
                    onRestart = { vm.startNewGame() },
                    onExitGame = { vm.saveSession(); inModeMenu = true }
                )
            }

            if (showBackMenu && !isDuel) {
                GameBackMenuDialog(
                    gameTitle = state.mode.title,
                    onRestart = {
                        showBackMenu = false
                        vm.startNewGame()
                    },
                    onExitGame = {
                        showBackMenu = false
                        vm.saveSession()
                        inModeMenu = true
                    },
                    onDismiss = { showBackMenu = false }
                )
            }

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
                        vm.startNewGame()
                    },
                    onDismiss = { showSettings = false }
                )
            }

            if (showAbout) {
                SharedAboutDialog(onDismiss = { showAbout = false })
            }

            if (showTutorial) {
                GameTutorialDialog(
                    game = HubGame.GAME_2048,
                    initialDontShowAgain = !hubVm.shouldShowTutorial(HubGame.GAME_2048),
                    onDismiss = { dontShowAgain ->
                        hubVm.setTutorialHidden(HubGame.GAME_2048, dontShowAgain)
                        showTutorial = false
                    }
                )
            }
        }
    }
}

@Composable
private fun Board2048(
    state: Game2048UiState,
    boardSide: Dp,
    onSwipe: (SwipeDir) -> Unit,
    onTileTap: (Int) -> Unit
) {
    val palette = LocalAppPalette.current
    val latestOnSwipe by rememberUpdatedState(onSwipe)
    val latestOnTileTap by rememberUpdatedState(onTileTap)
    val latestActiveBooster by rememberUpdatedState(state.activeBooster)
    val studioTypeface = rememberStudioTypeface(palette.isRetro)
    val textPaint = remember(studioTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = studioTypeface
        }
    }

    // Finite VSYNC clock: runs at the selected cadence ONLY during 285ms slide + merge/spawn pop!
    val popsByCell = remember(state.popAnims) { state.popAnims.associateBy { it.idx } }
    val backgroundLayer = rememberBoardLayer(palette)
    val boardClock = com.chill.box.core.rememberBoardClock()
    val signalMotion = com.chill.box.core.LocalMotionSignal.current
    var frameTimeNanos by remember { mutableLongStateOf(System.nanoTime()) }
    LaunchedEffect(state.animStartNanos) {
        if (state.animStartNanos == 0L) return@LaunchedEffect
        val endNanos = state.animStartNanos + GameAnimation.nanos(305)
        while (true) {
            signalMotion()
            val now = boardClock.next { frameTimeNanos = it }
            if (now >= endNanos) break
        }
    }

    Canvas(
        modifier = Modifier
            .size(boardSide)
            .pointerInput(Unit) {
                val thresholdPx = 28.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val boosterActive = latestActiveBooster != null
                    var handledSwipe = false
                    var lastPos = down.position

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (boosterActive) {
                                val pad = 7f * this.density
                                val side = (minOf(size.width, size.height) - pad * 2f).coerceAtLeast(120f)
                                val left = (size.width - side) / 2f
                                val top = (size.height - side) / 2f
                                val cell = side / 4f
                                val col = ((lastPos.x - left) / cell).toInt()
                                val row = ((lastPos.y - top) / cell).toInt()
                                if (col in 0 until 4 && row in 0 until 4) {
                                    latestOnTileTap(row * 4 + col)
                                }
                            }
                            break
                        }
                        if (change.positionChanged()) {
                            lastPos = change.position
                            if (!boosterActive && !handledSwipe) {
                                val dx = change.position.x - down.position.x
                                val dy = change.position.y - down.position.y
                                if (abs(dx) > thresholdPx || abs(dy) > thresholdPx) {
                                    change.consume()
                                    handledSwipe = true
                                    val dir = if (abs(dx) > abs(dy)) {
                                        if (dx > 0f) SwipeDir.RIGHT else SwipeDir.LEFT
                                    } else {
                                        if (dy > 0f) SwipeDir.DOWN else SwipeDir.UP
                                    }
                                    latestOnSwipe(dir)
                                }
                            }
                        }
                    }
                }
            }
    ) {
        val pad = 7f * this.density
        val side = (size.minDimension - pad * 2f).coerceAtLeast(120f)
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        val cell = side / 4f
        val gap = (cell * 0.12f).coerceIn(6f, 14f)

        cachedBoard(backgroundLayer) {
            drawStyledBoardFrame(
                left = left - pad,
                top = top - pad,
                width = side + pad * 2f,
                height = side + pad * 2f,
                palette = palette,
                cartoonCornerDp = 26f
            )

            // 1. Recessed 4x4 wells
            for (r in 0 until 4) {
                for (c in 0 until 4) {
                    drawStyledWell(
                        x = left + c * cell + gap / 2f,
                        y = top + r * cell + gap / 2f,
                        size = cell - gap,
                        palette = palette
                    )
                }
            }
        }

        val elapsedNs = if (state.animStartNanos > 0L) (frameTimeNanos - state.animStartNanos).coerceAtLeast(0L) else 1_000_000_000L
        val slideDurNs = GameAnimation.nanos(140).toFloat()
        val popDurNs = GameAnimation.nanos(165).toFloat()
        val inSlidePhase = state.moveAnims.isNotEmpty() && elapsedNs < slideDurNs.toLong()
        val inPopPhase = state.popAnims.isNotEmpty() && elapsedNs < (slideDurNs + popDurNs).toLong()

        val tileBaseSize = cell - gap

        if (inSlidePhase) {
            val slideT = ChillMotion.easeOutCubic((elapsedNs / slideDurNs).coerceIn(0f, 1f))
            for (mv in state.moveAnims) {
                val fc = mv.fromIdx % 4
                val fr = mv.fromIdx / 4
                val tc = mv.toIdx % 4
                val tr = mv.toIdx / 4
                val curCol = fc + (tc - fc) * slideT
                val curRow = fr + (tr - fr) * slideT
                val x = left + curCol * cell + gap / 2f
                val y = top + curRow * cell + gap / 2f
                draw2048Tile(x, y, tileBaseSize, mv.value, palette, textPaint, alpha = 1f)
            }
        } else {
            val popMap = if (inPopPhase) popsByCell else emptyMap()
            val popStartOffsetNs = if (state.moveAnims.isNotEmpty()) slideDurNs * 0.78f else 0f

            for (idx in 0 until 16) {
                val value = state.grid[idx]
                if (value == 0) continue
                val c = idx % 4
                val r = idx / 4
                val cx = left + (c + 0.5f) * cell
                val cy = top + (r + 0.5f) * cell
                val pop = popMap[idx]
                if (pop != null) {
                    val rawT = ((elapsedNs - popStartOffsetNs) / popDurNs).coerceIn(0f, 1f)
                    val scale = if (pop.isMerge) {
                        1f + 0.18f * sin(rawT * PI).toFloat()
                    } else {
                        (0.18f + 0.82f * ChillMotion.easeOutBack(rawT, overshoot = 1.35f)).coerceAtMost(1.12f)
                    }
                    val drawSize = tileBaseSize * scale
                    val alpha = if (pop.isMerge) 1f else rawT.coerceIn(0f, 1f)
                    draw2048Tile(
                        x = cx - drawSize / 2f,
                        y = cy - drawSize / 2f,
                        size = drawSize,
                        value = value,
                        palette = palette,
                        textPaint = textPaint,
                        alpha = alpha,
                        highlight = pop.isMerge && rawT < 0.55f
                    )
                    if (pop.isMerge && palette.areEffectsEnabled && rawT < 0.95f) {
                        val mergeStyle = tileStyleFor2048(value, palette)
                        drawShockwaveBurst(
                            center = Offset(cx, cy),
                            baseRadius = tileBaseSize * 0.52f,
                            color = mergeStyle.top,
                            progress = rawT,
                            shardCount = palette.powerProfile.shards,
                            isRetro = palette.isRetro
                        )
                        drawFloatingScorePopup(
                            center = Offset(cx, cy - tileBaseSize * 0.18f),
                            text = "+$value",
                            fillColor = Color(0xFFFFEE58),
                            outlineColor = palette.comicInk,
                            progress = rawT,
                            baseTextSizePx = tileBaseSize * 0.30f,
                            textPaint = textPaint
                        )
                    }
                } else {
                    draw2048Tile(
                        x = left + c * cell + gap / 2f,
                        y = top + r * cell + gap / 2f,
                        size = tileBaseSize,
                        value = value,
                        palette = palette,
                        textPaint = textPaint,
                        alpha = 1f
                    )
                }
            }
        }
    }
}

internal fun DrawScope.draw2048Tile(
    x: Float,
    y: Float,
    size: Float,
    value: Int,
    palette: AppPalette,
    textPaint: Paint,
    alpha: Float,
    highlight: Boolean = false
) {
    val style = tileStyleFor2048(value, palette)
    drawGameTile(
        x = x,
        y = y,
        side = size,
        style = style,
        palette = palette,
        alpha = alpha,
        highlight = highlight,
        showGlint = value >= 128
    )
    textPaint.color = style.textColor.copy(alpha = alpha).toArgb()
    val scaleFactor = when {
        value >= 1024 -> 0.30f
        value >= 128 -> 0.37f
        else -> 0.45f
    }
    textPaint.textSize = size * scaleFactor
    drawContext.canvas.nativeCanvas.drawText(
        value.toString(),
        x + size / 2f,
        y + size * (if (palette.isRetro) 0.50f else 0.45f) + textPaint.textSize * 0.35f,
        textPaint
    )
}

package com.chill.box.games.lines98

import com.chill.box.core.GameAnimation

import com.chill.box.core.StarEconomy

import android.app.Application
import android.content.Context
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chill.box.core.AppPalette
import com.chill.box.core.GameTutorialDialog
import com.chill.box.core.DuelPhase
import com.chill.box.core.FoxMoves
import com.chill.box.core.GameFoxy
import com.chill.box.core.HubGame
import com.chill.box.core.HubSettingsViewModel
import com.chill.box.core.RecordSoloJourney
import com.chill.box.core.LocalAppPalette
import com.chill.box.core.SharedAboutDialog
import com.chill.box.core.studioComboBloomShader
import com.chill.box.core.rememberStudioTypeface
import com.chill.box.core.drawFloatingScorePopup
import com.chill.box.core.StudioStatusText
import com.chill.box.core.StudioStatStrip
import com.chill.box.core.StudioGameTopBar
import com.chill.box.core.StudioModeMenuScreen
import com.chill.box.core.StudioModeCardSpec
import com.chill.box.core.BoosterIcon
import com.chill.box.core.StudioBoosterSpec
import com.chill.box.core.StudioBoosterDock
import com.chill.box.core.ChillIconType
import androidx.compose.ui.graphics.Color
import com.chill.box.core.SharedIconButton
import com.chill.box.core.SharedSettingsDialog
import com.chill.box.core.TactileBackground
import com.chill.box.core.TactileSecondaryButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.draw.clip
import com.chill.box.core.TabletDualStatCard
import com.chill.box.core.TabletSidebarPanel
import com.chill.box.core.computeWindowLayout
import com.chill.box.core.drawShockwaveBurst
import com.chill.box.core.drawStyledArcadeMarble
import com.chill.box.core.drawStyledBoardFrame
import com.chill.box.core.drawStyledWell
import com.chill.box.core.ChillMotion
import com.chill.box.core.DEADLOCK_TITLE
import com.chill.box.core.GameDeadlockDialog
import com.chill.box.core.GameBackMenuDialog
import com.chill.box.core.DuelOpponentHudBar
import com.chill.box.core.TileColor
import com.chill.box.core.t
import com.chill.box.core.tr
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val L98_SIZE = 9
private const val L98_TOTAL = L98_SIZE * L98_SIZE

enum class Lines98Mode(val prefPrefix: String, val titleRu: String, val titleEn: String) {
    CLASSIC("", "Линии 98", "Color Lines"),
    BLIND("blind_", "Линии • Вслепую", "Lines • Blind");
    val title: String get() = t(titleRu, titleEn)
}

enum class Lines98Booster { REMOVE_BALL, COLOR_BOMB, STOP_SPAWN }

data class NextBallSpawn(
    val index: Int,
    val color: TileColor
)

data class BallTravelAnim(
    val path: List<Int>,
    val color: TileColor,
    val startTimeNanos: Long,
    val durationNanos: Long
)

data class BallPopFx(
    val index: Int,
    val color: TileColor,
    val startTimeNanos: Long,
    val durationNanos: Long = GameAnimation.nanos(240)
)

data class BallSpawnFx(
    val index: Int,
    val startTimeNanos: Long,
    val durationNanos: Long = GameAnimation.nanos(190)
)

data class BallShakeFx(
    val index: Int,
    val startTimeNanos: Long,
    val durationNanos: Long = GameAnimation.nanos(220)
)

private data class Lines98Undo(
    val board: List<TileColor?>,
    val nextSpawns: List<NextBallSpawn>,
    val score: Int
)

data class Lines98UiState(
    val mode: Lines98Mode = Lines98Mode.CLASSIC,
    val classicBestScore: Int = 0,
    val blindBestScore: Int = 0,
    val classicCurrentScore: Int = 0,
    val blindCurrentScore: Int = 0,
    val board: List<TileColor?> = List(L98_TOTAL) { null },
    val nextSpawns: List<NextBallSpawn> = emptyList(),
    val score: Int = 0,
    val bestScore: Int = 0,
    val selectedIndex: Int? = null,
    val selectedAtNanos: Long = 0L,
    val isAnimating: Boolean = false,
    val travelAnim: BallTravelAnim? = null,
    val popFx: List<BallPopFx> = emptyList(),
    val lastClearGain: Int = 0,
    val lastClearCenterIdx: Int = 40,
    val lastClearPopupNanos: Long = 0L,
    val spawnFx: List<BallSpawnFx> = emptyList(),
    val shakeFx: BallShakeFx? = null,
    val canUndo: Boolean = false,
    val isGameOver: Boolean = false,
    val isTrueDeadlock: Boolean = false,
    val removeCount: Int = 3,
    val colorBombCount: Int = 3,
    val stopSpawnCount: Int = 3,
    val activeBooster: Lines98Booster? = null,
    val skipNextSpawn: Boolean = false,
    val statusBanner: String? = null
)

class Lines98ViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("chillbox_lines98", Context.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(Lines98UiState())
    val uiState: StateFlow<Lines98UiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<Lines98Undo>()
    private var moveJob: Job? = null
    private var duelRng: Random? = null

    init {
        refreshMenuStats()
    }

    fun refreshMenuStats() {
        _uiState.update { st ->
            st.copy(
                classicBestScore = prefs.getInt("best_score", 0),
                blindBestScore = prefs.getInt("blind_best_score", 0),
                classicCurrentScore = prefs.getInt("score", 0),
                blindCurrentScore = prefs.getInt("blind_score", 0)
            )
        }
    }

    fun selectMode(mode: Lines98Mode) {
        duelRng = null
        moveJob?.cancel()
        undoStack.clear()
        if (!restoreSession(mode)) {
            startNewGame(mode)
        }
    }

    fun startDuel(seed: Long) {
        moveJob?.cancel()
        undoStack.clear()
        val rng = Random(seed)
        duelRng = rng
        val board = MutableList<TileColor?>(L98_TOTAL) { null }
        val colors = TileColor.entries.take(7)
        val startCells = (0 until L98_TOTAL).shuffled(rng).take(5)
        for (idx in startCells) board[idx] = colors[rng.nextInt(colors.size)]
        val next = pickNextSpawns(board, 3, rng)
        _uiState.value = Lines98UiState(
            mode = Lines98Mode.CLASSIC,
            board = board,
            nextSpawns = next,
            score = 0,
            bestScore = prefs.getInt("best_score", 0),
            selectedIndex = null,
            isAnimating = false,
            canUndo = false,
            isGameOver = false,
            isTrueDeadlock = false,
            removeCount = 1,
            colorBombCount = 1,
            stopSpawnCount = 1,
            activeBooster = null,
            skipNextSpawn = false,
            statusBanner = null
        )
    }

    fun applyDuelAttack(power: Int, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isGameOver || cur.isAnimating) return
        val nextBoard = cur.board.toMutableList()
        val colors = TileColor.entries.take(7)
        val free = nextBoard.indices.filter { nextBoard[it] == null }.shuffled(Random).take(power.coerceIn(1, 2))
        if (free.isEmpty()) return
        val nowNs = System.nanoTime()
        for (idx in free) nextBoard[idx] = colors[Random.nextInt(colors.size)]
        hubVm.playBlockedBump()
        val emptyLeft = nextBoard.count { it == null }
        _uiState.update { st ->
            st.copy(
                board = nextBoard,
                nextSpawns = ensureValidSpawns(nextBoard, st.nextSpawns),
                spawnFx = free.map { BallSpawnFx(it, nowNs) },
                isGameOver = emptyLeft == 0,
                statusBanner = t("⚡ Шары от соперника! +${free.size}", "⚡ Orbs from your rival! +${free.size}")
            )
        }
    }

    fun startNewGame(modeOverride: Lines98Mode = _uiState.value.mode) {
        duelRng = null
        moveJob?.cancel()
        undoStack.clear()
        val pfx = modeOverride.prefPrefix
        val best = prefs.getInt("${pfx}best_score", 0)
        val board = MutableList<TileColor?>(L98_TOTAL) { null }
        val colors = TileColor.entries.take(7)
        val startCells = (0 until L98_TOTAL).shuffled(Random).take(5)
        for (idx in startCells) {
            board[idx] = colors[Random.nextInt(colors.size)]
        }
        val next = pickNextSpawns(board, 3)
        _uiState.value = Lines98UiState(
            mode = modeOverride,
            classicBestScore = prefs.getInt("best_score", 0),
            blindBestScore = prefs.getInt("blind_best_score", 0),
            classicCurrentScore = if (modeOverride == Lines98Mode.CLASSIC) 0 else prefs.getInt("score", 0),
            blindCurrentScore = if (modeOverride == Lines98Mode.BLIND) 0 else prefs.getInt("blind_score", 0),
            board = board,
            nextSpawns = next,
            score = 0,
            bestScore = best,
            selectedIndex = null,
            isAnimating = false,
            canUndo = false,
            isGameOver = false,
            isTrueDeadlock = false,
            removeCount = prefs.getInt("b_remove", _uiState.value.removeCount.coerceAtLeast(3)),
            colorBombCount = prefs.getInt("b_color", _uiState.value.colorBombCount.coerceAtLeast(3)),
            stopSpawnCount = prefs.getInt("b_stop", _uiState.value.stopSpawnCount.coerceAtLeast(3)),
            activeBooster = null,
            skipNextSpawn = false,
            statusBanner = null
        )
        saveSession()
    }

    fun dismissGameOverForBooster() {
        _uiState.update { it.copy(isGameOver = false, isTrueDeadlock = false) }
        showTempBanner(t("⚡ Выбери бустер снизу!", "⚡ Pick a booster below!"))
    }

    fun undo(hubVm: HubSettingsViewModel) {
        if (_uiState.value.isAnimating) return
        val snap = undoStack.removeLastOrNull() ?: return
        hubVm.playUndoWhoosh()
        _uiState.update { st ->
            st.copy(
                board = snap.board,
                nextSpawns = snap.nextSpawns,
                score = snap.score,
                selectedIndex = null,
                canUndo = undoStack.isNotEmpty(),
                isGameOver = false,
                isTrueDeadlock = false,
                statusBanner = null
            )
        }
        saveSession()
    }

    fun onBoosterClicked(type: Lines98Booster, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isAnimating) return
        when (type) {
            Lines98Booster.STOP_SPAWN -> {
                if (cur.skipNextSpawn || cur.isGameOver) return
                val useFree = cur.stopSpawnCount > 0
                if (!useFree && !hubVm.trySpendStars(StarEconomy.UTILITY, if (duelRng == null) HubGame.LINES_98 else null)) {
                    hubVm.playBlockedBump()
                    showTempBanner(t("Подкопим? Нужно ${StarEconomy.UTILITY} ⭐", "Let’s save up! Need ${StarEconomy.UTILITY} ⭐"))
                    return
                }
                hubVm.playClearPop()
                _uiState.update { st ->
                    st.copy(
                        skipNextSpawn = true,
                        activeBooster = null,
                        stopSpawnCount = if (useFree) st.stopSpawnCount - 1 else st.stopSpawnCount,
                        statusBanner = t("🛡️ Ход без новых шаров. Действуй!", "🛡️ No new orbs next move. Go for it!")
                    )
                }
                saveSession()
            }
            Lines98Booster.REMOVE_BALL -> {
                if (cur.activeBooster == Lines98Booster.REMOVE_BALL) {
                    _uiState.update { it.copy(activeBooster = null) }
                } else if (cur.removeCount > 0 || hubVm.stars.value >= StarEconomy.BASIC) {
                    hubVm.playButtonClick()
                    _uiState.update { it.copy(activeBooster = Lines98Booster.REMOVE_BALL, selectedIndex = null, isGameOver = false) }
                } else {
                    hubVm.playBlockedBump()
                    showTempBanner(t("Подкопим? Нужно ${StarEconomy.BASIC} ⭐", "Let’s save up! Need ${StarEconomy.BASIC} ⭐"))
                }
            }
            Lines98Booster.COLOR_BOMB -> {
                if (cur.activeBooster == Lines98Booster.COLOR_BOMB) {
                    _uiState.update { it.copy(activeBooster = null) }
                } else if (cur.colorBombCount > 0 || hubVm.stars.value >= StarEconomy.MAJOR) {
                    hubVm.playButtonClick()
                    _uiState.update { it.copy(activeBooster = Lines98Booster.COLOR_BOMB, selectedIndex = null, isGameOver = false) }
                } else {
                    hubVm.playBlockedBump()
                    showTempBanner(t("Подкопим? Нужно ${StarEconomy.MAJOR} ⭐", "Let’s save up! Need ${StarEconomy.MAJOR} ⭐"))
                }
            }
        }
    }

    private fun showTempBanner(msg: String) {
        _uiState.update { it.copy(statusBanner = msg) }
        viewModelScope.launch {
            delay(1600L)
            _uiState.update { st -> if (st.statusBanner == msg) st.copy(statusBanner = null) else st }
        }
    }

    fun onCellTapped(col: Int, row: Int, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isAnimating || cur.isGameOver) return
        if (col !in 0 until L98_SIZE || row !in 0 until L98_SIZE) return
        val idx = row * L98_SIZE + col
        val clickedBall = cur.board[idx]

        // Targeted boosters: REMOVE_BALL or COLOR_BOMB
        val armed = cur.activeBooster
        if (armed == Lines98Booster.REMOVE_BALL || armed == Lines98Booster.COLOR_BOMB) {
            if (clickedBall == null) {
                hubVm.playBlockedBump()
                return
            }
            val price = if (armed == Lines98Booster.REMOVE_BALL) StarEconomy.BASIC else StarEconomy.MAJOR
            val useFree = if (armed == Lines98Booster.REMOVE_BALL) cur.removeCount > 0 else cur.colorBombCount > 0
            if (!useFree && !hubVm.trySpendStars(price, if (duelRng == null) HubGame.LINES_98 else null)) {
                hubVm.playBlockedBump()
                _uiState.update { it.copy(activeBooster = null) }
                showTempBanner(t("Подкопим? Нужно $price ⭐", "Let’s save up! Need $price ⭐"))
                return
            }
            undoStack.addLast(Lines98Undo(cur.board, cur.nextSpawns, cur.score))
            if (undoStack.size > 20) undoStack.removeFirst()

            val targetIndices = if (armed == Lines98Booster.REMOVE_BALL) {
                setOf(idx)
            } else {
                cur.board.indices.filter { cur.board[it] == clickedBall }.toSet()
            }
            val nowNs = System.nanoTime()
            val pops = targetIndices.mapNotNull { i -> cur.board[i]?.let { c -> BallPopFx(i, c, nowNs) } }
            val nextBoard = cur.board.toMutableList()
            for (i in targetIndices) nextBoard[i] = null
            val gained = if (armed == Lines98Booster.COLOR_BOMB) targetIndices.size * 3 else 0
            val newScore = cur.score + gained
            val newBest = maxOf(cur.bestScore, newScore)
            val bText = if (armed == Lines98Booster.COLOR_BOMB) t("💣 Весь цвет снят (${targetIndices.size})! +$gained", "💣 One color gone (${targetIndices.size})! +$gained") else t("🔨 Шарик лопнул!", "🔨 Pop! There it goes!")
            if (armed == Lines98Booster.COLOR_BOMB) hubVm.playVictoryChime() else hubVm.playClearPop()
            val fixedNext = ensureValidSpawns(nextBoard, cur.nextSpawns)

            _uiState.update { st ->
                st.copy(
                    board = nextBoard.toList(),
                    nextSpawns = fixedNext,
                    score = newScore,
                    bestScore = newBest,
                    selectedIndex = null,
                    canUndo = undoStack.isNotEmpty(),
                    isGameOver = false,
                    isTrueDeadlock = false,
                    activeBooster = null,
                    removeCount = if (armed == Lines98Booster.REMOVE_BALL && useFree) st.removeCount - 1 else st.removeCount,
                    colorBombCount = if (armed == Lines98Booster.COLOR_BOMB && useFree) st.colorBombCount - 1 else st.colorBombCount,
                    popFx = pops,
                    lastClearGain = gained,
                    lastClearCenterIdx = idx,
                    lastClearPopupNanos = if (gained > 0) nowNs else st.lastClearPopupNanos,
                    statusBanner = bText
                )
            }
            viewModelScope.launch {
                delay(GameAnimation.millis(245))
                _uiState.update { it.copy(popFx = emptyList()) }
                delay(1400L)
                _uiState.update { st -> if (st.statusBanner == bText) st.copy(statusBanner = null) else st }
            }
            saveSession()
            return
        }

        // 1. Tapped an occupied cell -> select / toggle selection
        if (clickedBall != null) {
            if (cur.selectedIndex == idx) {
                _uiState.update { it.copy(selectedIndex = null) }
            } else {
                hubVm.playTileTick(0)
                _uiState.update { it.copy(selectedIndex = idx, selectedAtNanos = System.nanoTime()) }
            }
            return
        }

        // 2. Tapped an empty cell while a ball is selected -> find BFS path
        val sel = cur.selectedIndex ?: return
        val movingColor = cur.board[sel] ?: return
        val path = findShortestPath(cur.board, sel, idx)

        if (path == null) {
            hubVm.playBlockedBump()
            val shake = BallShakeFx(sel, System.nanoTime())
            _uiState.update { it.copy(shakeFx = shake, statusBanner = t("Шары загородили дорогу", "Orbs are blocking the way")) }
            viewModelScope.launch {
                delay(GameAnimation.millis(240))
                _uiState.update { st -> if (st.shakeFx == shake) st.copy(shakeFx = null) else st }
                delay(1100L)
                _uiState.update { st ->
                    if (st.statusBanner == t("Шары загородили дорогу", "Orbs are blocking the way")) st.copy(statusBanner = null) else st
                }
            }
            return
        }

        // Push undo snapshot
        undoStack.addLast(Lines98Undo(cur.board, cur.nextSpawns, cur.score))
        if (undoStack.size > 20) undoStack.removeFirst()

        moveJob?.cancel()
        moveJob = viewModelScope.launch {
            val steps = (path.size - 1).coerceAtLeast(1)
            val travelMs = (steps * 42L).coerceIn(95L, 380L)
            val boardDuringMove = cur.board.toMutableList()
            boardDuringMove[sel] = null

            _uiState.update {
                it.copy(
                    board = boardDuringMove.toList(),
                    selectedIndex = null,
                    isAnimating = true,
                    canUndo = undoStack.isNotEmpty(),
                    statusBanner = null,
                    travelAnim = BallTravelAnim(
                        path = path,
                        color = movingColor,
                        startTimeNanos = System.nanoTime(),
                        durationNanos = GameAnimation.nanos(travelMs)
                    )
                )
            }
            hubVm.playTileTick(2)
            delay(GameAnimation.millis(travelMs + 10L))

            // Land ball at destination
            boardDuringMove[idx] = movingColor
            _uiState.update { it.copy(board = boardDuringMove.toList(), travelAnim = null) }

            // Check if player's move cleared a line of 5+
            val clearedByMove = findLinesToClear(boardDuringMove)
            if (duelRng == null) hubVm.recordMove(HubGame.LINES_98, clearedByMove.size, clearedByMove.size)
            if (clearedByMove.isNotEmpty()) {
                hubVm.foxPraise.offer(FoxMoves.orbs(clearedByMove.size))
                clearBallsAndScore(boardDuringMove, clearedByMove, hubVm)
                // Re-anchor any nextSpawn whose cell is still valid (if board emptied, ensure spawns remain valid)
                val fixedNext = ensureValidSpawns(boardDuringMove, _uiState.value.nextSpawns)
                _uiState.update {
                    it.copy(
                        board = boardDuringMove.toList(),
                        nextSpawns = fixedNext,
                        isAnimating = false
                    )
                }
                saveSession()
                return@launch
            }

            // Honor Stop-Spawn shield if active!
            if (cur.skipNextSpawn) {
                val fixedNext = ensureValidSpawns(boardDuringMove, cur.nextSpawns)
                _uiState.update {
                    it.copy(
                        board = boardDuringMove.toList(),
                        nextSpawns = fixedNext,
                        skipNextSpawn = false,
                        isAnimating = false
                    )
                }
                saveSession()
                return@launch
            }

            // Otherwise spawn the 3 previewed balls
            val spawnedIndices = mutableListOf<Int>()
            val spawnStartNs = System.nanoTime()
            for (planned in cur.nextSpawns) {
                val targetCell = if (boardDuringMove[planned.index] == null) {
                    planned.index
                } else {
                    val free = boardDuringMove.indices.filter { boardDuringMove[it] == null }
                    if (free.isEmpty()) break
                    free[Random.nextInt(free.size)]
                }
                boardDuringMove[targetCell] = planned.color
                spawnedIndices.add(targetCell)
            }

            hubVm.playPlaceThud()
            _uiState.update {
                it.copy(
                    board = boardDuringMove.toList(),
                    spawnFx = spawnedIndices.map { ci -> BallSpawnFx(ci, spawnStartNs) }
                )
            }
            delay(GameAnimation.millis(195))
            _uiState.update { it.copy(spawnFx = emptyList()) }

            // Check if newly spawned balls completed a 5+ line
            val clearedBySpawn = findLinesToClear(boardDuringMove)
            if (clearedBySpawn.isNotEmpty()) {
                clearBallsAndScore(boardDuringMove, clearedBySpawn, hubVm)
            }

            val emptyCount = boardDuringMove.count { it == null }
            val nextSpawns = pickNextSpawns(boardDuringMove, min(3, emptyCount))
            val gameOver = emptyCount == 0
            val trueDeadlock = gameOver && !canOneStepUndoHelp(cur.board)
            if (gameOver) {
                hubVm.playDeadlock()
            }

            _uiState.update {
                it.copy(
                    board = boardDuringMove.toList(),
                    nextSpawns = nextSpawns,
                    isAnimating = false,
                    isGameOver = gameOver,
                    isTrueDeadlock = trueDeadlock
                )
            }
            saveSession()
        }
    }

    private suspend fun clearBallsAndScore(
        board: MutableList<TileColor?>,
        indices: Set<Int>,
        hubVm: HubSettingsViewModel
    ) {
        val nowNs = System.nanoTime()
        val pops = indices.mapNotNull { idx ->
            val col = board[idx] ?: return@mapNotNull null
            BallPopFx(idx, col, nowNs)
        }
        for (idx in indices) {
            board[idx] = null
        }
        val count = indices.size
        val extra = (count - 5).coerceAtLeast(0)
        val gained = 10 + extra * 4 + extra * (extra - 1).coerceAtLeast(0)
        val baseStars = 4 + extra * 2
        hubVm.addStars(if (_uiState.value.mode == Lines98Mode.BLIND) (baseStars * 3) / 2 else baseStars, if (duelRng == null) HubGame.LINES_98 else null)
        val newScore = _uiState.value.score + gained
        val newBest = maxOf(_uiState.value.bestScore, newScore)
        if (duelRng != null && count >= 6) hubVm.duelManager.sendAttack(1)
        val banner = t("✨ В ряд — $count! +$gained", "✨ $count in a row! +$gained")

        hubVm.playClearPop()
        _uiState.update {
            it.copy(
                board = board.toList(),
                score = newScore,
                bestScore = newBest,
                popFx = pops,
                lastClearGain = gained,
                lastClearCenterIdx = indices.firstOrNull() ?: 40,
                lastClearPopupNanos = nowNs,
                statusBanner = banner
            )
        }
        delay(GameAnimation.millis(245))
        _uiState.update { it.copy(popFx = emptyList()) }

        viewModelScope.launch {
            delay(1600L)
            _uiState.update { st -> if (st.statusBanner == banner) st.copy(statusBanner = null) else st }
        }
    }

    private fun pickNextSpawns(board: List<TileColor?>, count: Int, rng: Random = duelRng ?: Random): List<NextBallSpawn> {
        val free = board.indices.filter { board[it] == null }.shuffled(rng).take(count)
        val colors = TileColor.entries.take(7)
        return free.map { idx -> NextBallSpawn(idx, colors[rng.nextInt(colors.size)]) }
    }

    private fun ensureValidSpawns(board: List<TileColor?>, existing: List<NextBallSpawn>): List<NextBallSpawn> {
        val used = HashSet<Int>()
        val result = mutableListOf<NextBallSpawn>()
        for (sp in existing) {
            if (board[sp.index] == null && used.add(sp.index)) {
                result.add(sp)
            } else {
                val alt = board.indices.firstOrNull { board[it] == null && it !in used }
                if (alt != null) {
                    used.add(alt)
                    result.add(sp.copy(index = alt))
                }
            }
        }
        return if (result.isEmpty()) pickNextSpawns(board, min(3, board.count { it == null })) else result
    }

    private fun findShortestPath(board: List<TileColor?>, start: Int, target: Int): List<Int>? {
        if (board[target] != null) return null
        val prev = IntArray(L98_TOTAL) { -1 }
        val visited = BooleanArray(L98_TOTAL)
        val queue = ArrayDeque<Int>()
        queue.addLast(start)
        visited[start] = true

        val dirs = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur == target) {
                val path = ArrayList<Int>()
                var node = target
                while (node != -1) {
                    path.add(node)
                    if (node == start) break
                    node = prev[node]
                }
                path.reverse()
                return path
            }
            val cr = cur / L98_SIZE
            val cc = cur % L98_SIZE
            for ((dc, dr) in dirs) {
                val nc = cc + dc
                val nr = cr + dr
                if (nc in 0 until L98_SIZE && nr in 0 until L98_SIZE) {
                    val ni = nr * L98_SIZE + nc
                    if (!visited[ni] && board[ni] == null) {
                        visited[ni] = true
                        prev[ni] = cur
                        queue.addLast(ni)
                    }
                }
            }
        }
        return null
    }

    private fun findLinesToClear(board: List<TileColor?>): Set<Int> {
        val toClear = HashSet<Int>()
        val axes = arrayOf(1 to 0, 0 to 1, 1 to 1, 1 to -1)
        for (r in 0 until L98_SIZE) {
            for (c in 0 until L98_SIZE) {
                val col = board[r * L98_SIZE + c] ?: continue
                for ((dc, dr) in axes) {
                    val pr = r - dr
                    val pc = c - dc
                    if (pr in 0 until L98_SIZE && pc in 0 until L98_SIZE && board[pr * L98_SIZE + pc] == col) {
                        continue
                    }
                    val run = mutableListOf<Int>()
                    var cr = r
                    var cc = c
                    while (cr in 0 until L98_SIZE && cc in 0 until L98_SIZE && board[cr * L98_SIZE + cc] == col) {
                        run.add(cr * L98_SIZE + cc)
                        cr += dr
                        cc += dc
                    }
                    if (run.size >= 5) {
                        toClear.addAll(run)
                    }
                }
            }
        }
        return toClear
    }

    /**
     * Checks if undoing 1 step back to [prevBoard] has ANY move that can avoid immediately filling the board.
     * If prevBoard has >=4 empty cells, moving won't fill the board after 3 spawns.
     * If prevBoard has 1..3 empty cells, only a move that clears a 5+ line can prevent immediate game over!
     */
    private fun canOneStepUndoHelp(prevBoard: List<TileColor?>): Boolean {
        val emptyCells = prevBoard.indices.filter { prevBoard[it] == null }
        if (emptyCells.size >= 4) return true
        val sim = prevBoard.toMutableList()
        for (src in prevBoard.indices) {
            val col = prevBoard[src] ?: continue
            for (dst in emptyCells) {
                if (findShortestPath(prevBoard, src, dst) == null) continue
                sim[src] = null
                sim[dst] = col
                val clears = findLinesToClear(sim).isNotEmpty()
                sim[src] = col
                sim[dst] = null
                if (clears) return true
            }
        }
        return false
    }

    fun saveSession() {
        if (duelRng != null) return
        val st = _uiState.value
        if (st.board.all { it == null }) return
        val pfx = st.mode.prefPrefix
        val boardStr = st.board.joinToString(",") { it?.ordinal?.toString() ?: "-" }
        val nextStr = st.nextSpawns.joinToString("|") { "${it.index}:${it.color.ordinal}" }
        prefs.edit()
            .putString("${pfx}board", boardStr)
            .putString("${pfx}next_spawns", nextStr)
            .putBoolean("${pfx}skip_next_spawn", st.skipNextSpawn)
            .putInt("${pfx}score", st.score)
            .putInt("${pfx}best_score", st.bestScore)
            .putInt("b_remove", st.removeCount)
            .putInt("b_color", st.colorBombCount)
            .putInt("b_stop", st.stopSpawnCount)
            .apply()
        refreshMenuStats()
    }

    private fun restoreSession(mode: Lines98Mode): Boolean {
        val pfx = mode.prefPrefix
        val boardRaw = prefs.getString("${pfx}board", null) ?: return false
        return runCatching {
            val colors = TileColor.entries
            val parts = boardRaw.split(",")
            if (parts.size != L98_TOTAL) return false
            val board = parts.map { tok ->
                if (tok == "-") null else tok.toIntOrNull()?.let { colors.getOrNull(it) }
            }
            if (board.all { it == null }) return false
            val nextRaw = prefs.getString("${pfx}next_spawns", "") ?: ""
            val parsedNext = if (nextRaw.isBlank()) {
                emptyList()
            } else {
                nextRaw.split("|").mapNotNull { entry ->
                    val p = entry.split(":")
                    val idx = p.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
                    val c = p.getOrNull(1)?.toIntOrNull()?.let { colors.getOrNull(it) } ?: return@mapNotNull null
                    if (idx in 0 until L98_TOTAL) NextBallSpawn(idx, c) else null
                }
            }
            val score = prefs.getInt("${pfx}score", 0)
            val best = prefs.getInt("${pfx}best_score", score).coerceAtLeast(score)
            val emptyCount = board.count { it == null }
            val safeNext = if (emptyCount > 0) ensureValidSpawns(board, parsedNext) else emptyList()

            _uiState.value = Lines98UiState(
                mode = mode,
                classicBestScore = prefs.getInt("best_score", 0),
                blindBestScore = prefs.getInt("blind_best_score", 0),
                classicCurrentScore = prefs.getInt("score", 0),
                blindCurrentScore = prefs.getInt("blind_score", 0),
                board = board,
                nextSpawns = safeNext,
                skipNextSpawn = prefs.getBoolean("${pfx}skip_next_spawn", false),
                score = score,
                bestScore = best,
                isGameOver = emptyCount == 0,
                isTrueDeadlock = emptyCount == 0,
                removeCount = prefs.getInt("b_remove", 3),
                colorBombCount = prefs.getInt("b_color", 3),
                stopSpawnCount = prefs.getInt("b_stop", 3)
            )
            true
        }.getOrDefault(false)
    }
}

@Composable
fun Lines98GameHost(
    hubVm: HubSettingsViewModel,
    maxSupportedRefreshHz: Int,
    duelSeed: Long? = null,
    resumeMode: String? = null,
    onOpenDuel: () -> Unit = {},
    onExitToHub: () -> Unit
) {
    val vm: Lines98ViewModel = viewModel()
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
            Lines98Mode.entries.firstOrNull { it.name == resumeMode }?.let {
                vm.selectMode(it)
                inModeMenu = false
            }
        }
    }
    RecordSoloJourney(hubVm, HubGame.LINES_98, state.mode.name, duelSeed == null && !inModeMenu, state.bestScore)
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
    LaunchedEffect(isDuel, state.score, state.isGameOver) {
        if (!isDuel) return@LaunchedEffect
        hubVm.duelManager.reportProgress(
            score = state.score,
            progressLabel = "${state.score}/200",
            force = state.score >= 200 || state.isGameOver
        )
        if (state.score >= 200) hubVm.duelManager.reportLocalWin(state.score)
        else if (state.isGameOver) hubVm.duelManager.reportLocalLoss(state.score)
    }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showTutorial by rememberSaveable { mutableStateOf(false) }

    if (inModeMenu) {
        StudioModeMenuScreen(
            game = HubGame.LINES_98,
            hubVm = hubVm,
            maxSupportedRefreshHz = maxSupportedRefreshHz,
            classicMode = StudioModeCardSpec(
                title = tr("Классика 9×9", "Classic 9×9"),
                badge = tr("КЛАССИКА", "CLASSIC"),
                subtitle = tr("Собирай по 5 в ряд до заполнения поля. Точки — новые шары.", "Line up 5 before the board fills. Dots show upcoming balls."),
                statusText = if (state.classicBestScore > 0) tr("Рекорд: ${state.classicBestScore} • Текущий: ${state.classicCurrentScore}", "Best: ${state.classicBestScore} • Now: ${state.classicCurrentScore}") else tr("Спокойный классический режим", "Calm classic mode"),
                icon = ChillIconType.ORB,
                isChallenge = false,
                onClick = {
                    vm.selectMode(Lines98Mode.CLASSIC)
                    inModeMenu = false
                    if (hubVm.shouldShowTutorial(HubGame.LINES_98)) showTutorial = true
                }
            ),
            challengeMode = StudioModeCardSpec(
                title = tr("Вслепую 9×9", "Blind 9×9"),
                badge = tr("ХАРД ×1.5 ⭐", "HARD ×1.5 ⭐"),
                subtitle = tr("Цвета следующих 3 шаров видны сверху, но клетки падения скрыты!", "Next 3 colors show above, but landing spots stay hidden!"),
                statusText = if (state.blindBestScore > 0) tr("Рекорд: ${state.blindBestScore} • Текущий: ${state.blindCurrentScore}", "Best: ${state.blindBestScore} • Now: ${state.blindCurrentScore}") else tr("Повышенная награда в звёздах", "Bonus star rewards"),
                icon = ChillIconType.FLAME,
                isChallenge = true,
                onClick = {
                    vm.selectMode(Lines98Mode.BLIND)
                    inModeMenu = false
                    if (hubVm.shouldShowTutorial(HubGame.LINES_98)) showTutorial = true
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
            !state.isGameOver -> showBackMenu = true
            else -> { vm.saveSession(); inModeMenu = true }
        }
    }

    val latestVm by rememberUpdatedState(vm)
    val latestHubVm by rememberUpdatedState(hubVm)

    val spawnMap = remember(state.spawnFx) { state.spawnFx.associateBy { it.index } }
    val restingLayer = rememberBoardLayer(palette, state.board, state.selectedIndex, state.shakeFx?.index, state.spawnFx)
    val backgroundLayer = rememberBoardLayer(palette)
    val boardClock = com.chill.box.core.rememberBoardClock()
    val signalMotion = com.chill.box.core.LocalMotionSignal.current
    var frameTimeNanos by remember { mutableLongStateOf(System.nanoTime()) }
    val studioTypeface = rememberStudioTypeface(palette.isRetro)
    val textPaint = remember(studioTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = studioTypeface
        }
    }

    val hasActiveFx = state.travelAnim != null ||
        state.popFx.isNotEmpty() ||
        state.spawnFx.isNotEmpty() ||
        state.shakeFx != null
    LaunchedEffect(hasActiveFx, state.lastClearPopupNanos, state.selectedIndex, state.selectedAtNanos) {
        val popEnd = if (state.lastClearPopupNanos > 0L) state.lastClearPopupNanos + GameAnimation.nanos(560) else 0L
        val bounceEnd = maxOf(if (state.selectedIndex != null) state.selectedAtNanos + GameAnimation.nanos(1600) else 0L, popEnd)
        if (!hasActiveFx && System.nanoTime() >= bounceEnd) return@LaunchedEffect
        while (true) {
            val moving = hasActiveFx || frameTimeNanos < popEnd
            if (moving) signalMotion()
            val now = boardClock.next { frameTimeNanos = it }
            if (!hasActiveFx && now >= bounceEnd) break
            if (!moving) kotlinx.coroutines.delay(25L)
        }
    }

    val boardCanvas: @Composable (Modifier) -> Unit = { mod ->
        Canvas(
            modifier = mod
                .studioComboBloomShader(palette.useShaders, state.lastClearPopupNanos) { frameTimeNanos }
                .pointerInput(Unit) {
                detectTapGestures { tap ->
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val pad = 6f * this.density
                    val side = minOf(w - pad * 2f, h - pad * 2f).coerceAtLeast(160f * this.density)
                    val left = (w - side) / 2f
                    val top = (h - side) / 2f
                    val cell = side / L98_SIZE
                    val col = ((tap.x - left) / cell).toInt()
                    val row = ((tap.y - top) / cell).toInt()
                    if (col in 0 until L98_SIZE && row in 0 until L98_SIZE) {
                        latestVm.onCellTapped(col, row, latestHubVm)
                    }
                }
            }
        ) {
            val pad = 6f * this.density
            val side = minOf(size.width - pad * 2f, size.height - pad * 2f).coerceAtLeast(160f * this.density)
            val left = (size.width - side) / 2f
            val top = (size.height - side) / 2f
            val cell = side / L98_SIZE
            val gap = (cell * 0.08f).coerceIn(2f, 4.5f)
            val framePad = 5f * this.density
            val wellCorner = if (palette.isRetro) CornerRadius(2f, 2f) else CornerRadius(cell * 0.22f, cell * 0.22f)
            cachedBoard(backgroundLayer) {
                drawStyledBoardFrame(
                    left = left - framePad,
                    top = top - framePad,
                    width = side + framePad * 2f,
                    height = side + framePad * 2f,
                    palette = palette,
                    cartoonCornerDp = 22f
                )

                for (r in 0 until L98_SIZE) {
                    for (c in 0 until L98_SIZE) {
                        drawStyledWell(
                            x = left + c * cell + gap / 2f,
                            y = top + r * cell + gap / 2f,
                            size = cell - gap,
                            palette = palette
                        )
                    }
                }
            }

            if (state.mode == Lines98Mode.CLASSIC) {
            val previewR = cell * 0.17f
            for (sp in state.nextSpawns) {
                if (state.board[sp.index] != null) continue
                val r = sp.index / L98_SIZE
                val c = sp.index % L98_SIZE
                val cx = left + (c + 0.5f) * cell
                val cy = top + (r + 0.5f) * cell
                drawMarbleBall(
                    center = Offset(cx, cy),
                    radius = previewR,
                    color = sp.color,
                    palette = palette,
                    alpha = 0.78f,
                    showGroundShadow = false,
                    textPaint = textPaint,
                    preview = true
                )
            }
            }

            val ballR = cell * 0.37f
            fun DrawScope.pieces(moving:Boolean) {
                for (idx in 0 until L98_TOTAL) {

                    if ((state.selectedIndex==idx || state.shakeFx?.index==idx || idx in spawnMap) != moving) continue
                    val color = state.board[idx] ?: continue
                    val r = idx / L98_SIZE
                    val c = idx % L98_SIZE
                    var cx = left + (c + 0.5f) * cell
                    var cy = top + (r + 0.5f) * cell
                    var scale = 1f

                    val isSelected = state.selectedIndex == idx
                    if (isSelected) {
                        val elapsed = frameTimeNanos - state.selectedAtNanos
                        val bounce = if (elapsed < GameAnimation.nanos(1600)) {
                            abs(sin(GameAnimation.seconds(elapsed) * 7.5)).toFloat() * cell * 0.12f
                        } else {
                            cell * 0.08f
                        }
                        drawRoundRect(
                            color = palette.accentSage.copy(alpha = 0.24f),
                            topLeft = Offset(left + c * cell + gap / 2f, top + r * cell + gap / 2f),
                            size = Size(cell - gap, cell - gap),
                            cornerRadius = wellCorner
                        )
                        drawRoundRect(
                            color = palette.accentSage,
                            topLeft = Offset(left + c * cell + gap / 2f, top + r * cell + gap / 2f),
                            size = Size(cell - gap, cell - gap),
                            cornerRadius = wellCorner,
                            style = Stroke(width = if (palette.isHighContrast) 3.2f else 2.4f)
                        )
                        cy -= bounce
                        scale = 1.06f
                    }

                    val shake = state.shakeFx
                    if (shake != null && shake.index == idx) {
                        val t = GameAnimation.progress(frameTimeNanos, shake.startTimeNanos, shake.durationNanos)
                        cx += sin(t * PI * 4.0).toFloat() * cell * 0.14f * (1f - t)
                    }

                    val spFx = spawnMap[idx]
                    if (spFx != null) {
                        val t = GameAnimation.progress(frameTimeNanos, spFx.startTimeNanos, spFx.durationNanos)
                        scale *= (0.18f + 0.82f * ChillMotion.easeOutBack(t, overshoot = 1.55f)).coerceAtMost(1.16f)
                    }

                    drawMarbleBall(
                        center = Offset(cx, cy),
                        radius = ballR * scale,
                        color = color,
                        palette = palette,
                        alpha = 1f,
                        showGroundShadow = !isSelected,
                        textPaint = textPaint
                    )
                }
            }
            cachedBoard(restingLayer) { pieces(false) }
            if (state.selectedIndex != null || state.shakeFx != null || spawnMap.isNotEmpty()) pieces(true)

            val travel = state.travelAnim
            if (travel != null && travel.path.size >= 2) {
                val rawT = GameAnimation.progress(frameTimeNanos, travel.startTimeNanos, travel.durationNanos)
                val smoothT = ChillMotion.easeInOutCubic(rawT)
                val segCount = travel.path.size - 1
                val exactPos = smoothT * segCount
                val segIdx = exactPos.toInt().coerceIn(0, segCount - 1)
                val localT = exactPos - segIdx
                val fromIdx = travel.path[segIdx]
                val toIdx = travel.path[segIdx + 1]
                val fx = left + (fromIdx % L98_SIZE + 0.5f) * cell
                val fy = top + (fromIdx / L98_SIZE + 0.5f) * cell
                val tx = left + (toIdx % L98_SIZE + 0.5f) * cell
                val ty = top + (toIdx / L98_SIZE + 0.5f) * cell
                val curX = fx + (tx - fx) * localT
                val curY = fy + (ty - fy) * localT - sin(localT * PI).toFloat() * cell * 0.12f

                drawMarbleBall(
                    center = Offset(curX, curY),
                    radius = ballR * 1.05f,
                    color = travel.color,
                    palette = palette,
                    alpha = 1f,
                    showGroundShadow = false,
                    textPaint = textPaint
                )
            }

            for (fx in state.popFx) {
                val rawT = GameAnimation.progress(frameTimeNanos, fx.startTimeNanos, fx.durationNanos)
                val t = 1f - (1f - rawT) * (1f - rawT)
                val r = fx.index / L98_SIZE
                val c = fx.index % L98_SIZE
                val cx = left + (c + 0.5f) * cell
                val cy = top + (r + 0.5f) * cell
                val scale = (1f + 0.22f * sin(rawT * PI).toFloat()) * (1f - t * 0.72f)
                val popAlpha = (1f - t).coerceIn(0f, 1f)
                drawMarbleBall(
                    center = Offset(cx, cy),
                    radius = ballR * scale.coerceAtLeast(0.05f),
                    color = fx.color,
                    palette = palette,
                    alpha = popAlpha,
                    showGroundShadow = false,
                    textPaint = textPaint
                )
                if (palette.areEffectsEnabled) {
                    drawShockwaveBurst(
                        center = Offset(cx, cy),
                        baseRadius = ballR * 1.15f,
                        color = palette.tileStyle(fx.color).top,
                        progress = rawT,
                        shardCount = palette.powerProfile.shards,
                        isRetro = palette.isRetro
                    )
                }
            }

            if (palette.areEffectsEnabled && state.lastClearGain > 0 && state.lastClearPopupNanos > 0L) {
                val pt = ((frameTimeNanos - state.lastClearPopupNanos) / GameAnimation.nanos(550).toFloat()).coerceIn(0f, 1f)
                if (pt < 1f) {
                    val pc = state.lastClearCenterIdx % L98_SIZE
                    val pr = state.lastClearCenterIdx / L98_SIZE
                    val px = (left + (pc + 0.5f) * cell).coerceIn(left + cell * 1.5f, left + side - cell * 1.5f)
                    val py = (top + (pr + 0.5f) * cell).coerceIn(top + cell * 1.5f, top + side - cell)
                    drawFloatingScorePopup(
                        center = Offset(px, py),
                        text = "+${state.lastClearGain}",
                        fillColor = Color(0xFFFFEE58),
                        outlineColor = palette.comicInk,
                        progress = pt,
                        baseTextSizePx = cell * 0.72f,
                        textPaint = textPaint
                    )
                }
            }
        }
    }

    TactileBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val layoutInfo = computeWindowLayout(maxWidth.value, maxHeight.value)
            val isTablet = layoutInfo.isTablet
            val foxDock = com.chill.box.core.rememberFoxDock(hubSettings.isMascotWidgetVisible, minOf(maxWidth, maxHeight))

            val l98Boosters = listOf(
                StudioBoosterSpec(
                    icon = BoosterIcon.ORB_REMOVE,
                    title = tr("Убрать шар", "Remove orb"),
                    count = state.removeCount,
                    price = StarEconomy.BASIC,
                    active = state.activeBooster == Lines98Booster.REMOVE_BALL,
                    enabled = !state.isAnimating,
                    onClick = { vm.onBoosterClicked(Lines98Booster.REMOVE_BALL, hubVm) }
                ),
                StudioBoosterSpec(
                    icon = BoosterIcon.ORB_COLOR,
                    title = tr("Убрать цвет", "Clear color"),
                    count = state.colorBombCount,
                    price = StarEconomy.MAJOR,
                    active = state.activeBooster == Lines98Booster.COLOR_BOMB,
                    enabled = !state.isAnimating,
                    onClick = { vm.onBoosterClicked(Lines98Booster.COLOR_BOMB, hubVm) }
                ),
                StudioBoosterSpec(
                    icon = BoosterIcon.ORB_GUARD,
                    title = tr("Без новых шаров", "No new orbs"),
                    count = state.stopSpawnCount,
                    price = StarEconomy.UTILITY,
                    active = state.skipNextSpawn,
                    enabled = !state.isAnimating && !state.skipNextSpawn,
                    badgeOverride = if (state.skipNextSpawn) tr("ВКЛ", "ON") else null,
                    onClick = { vm.onBoosterClicked(Lines98Booster.STOP_SPAWN, hubVm) }
                )
            )
            val openCells = if (!isDuel && state.mode == Lines98Mode.CLASSIC && !state.isAnimating &&
                !state.skipNextSpawn) state.board.count { it == null } else 0
            val spaceHint = if (openCells in 1..6) tr("Свободно: $openCells", "Free: $openCells") else null
            val l98BannerOverride = when (state.activeBooster) {
                Lines98Booster.REMOVE_BALL -> tr("🔨 Коснись шара — уберу его", "🔨 Tap an orb to pop it")
                Lines98Booster.COLOR_BOMB -> tr("💣 Выбери шар — уберём весь цвет", "💣 Tap an orb to clear that color")
                else -> state.statusBanner
            }

            if (layoutInfo.isLandscapeSplit) {
                // --- TABLET LANDSCAPE SPLIT MODE ---
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(start = maxOf(24.dp, foxDock.side + 8.dp), end = 24.dp, top = 14.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    boardCanvas(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    val compactH = layoutInfo.isCompactHeight
                    val btnSz = if (compactH) 38.dp else 46.dp
                    TabletSidebarPanel(width = layoutInfo.sidebarWidthDp, compact = compactH) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (compactH) 7.dp else 12.dp),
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

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(palette.shape(14.dp))
                                    .background(palette.surfaceAlt)
                                    .border(
                                        width = palette.frameBorderDp(1.6.dp),
                                        color = palette.border,
                                        shape = palette.shape(14.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = if (compactH) 6.dp else 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(if (compactH) 4.dp else 6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (compactH) 20.dp else 24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    StudioStatusText(
                                        text = l98BannerOverride ?: spaceHint ?: tr("Следующие шары", "Next orbs"),
                                        accent = l98BannerOverride != null || spaceHint != null,
                                        fontSizeSp = if (compactH) 12 else 14,
                                        maxLines = 1
                                    )
                                }
                                Canvas(modifier = Modifier.size(width = 104.dp, height = if (compactH) 24.dp else 32.dp)) {
                                    val r = size.height * 0.42f
                                    val totalW = state.nextSpawns.size * r * 2f +
                                        (state.nextSpawns.size - 1).coerceAtLeast(0) * (r * 0.8f)
                                    val startX = (size.width - totalW) / 2f + r
                                    state.nextSpawns.forEachIndexed { idx, sp ->
                                        val cx = startX + idx * (r * 2.8f)
                                        drawMarbleBall(
                                            center = Offset(cx, size.height / 2f),
                                            radius = r,
                                            color = sp.color,
                                            palette = palette,
                                            alpha = 1f,
                                            showGroundShadow = false,
                                            textPaint = textPaint
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (compactH) 6.dp else 8.dp)
                        ) {
                            StudioBoosterDock(
                                boosters = l98Boosters,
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
                // --- PORTRAIT MODE (PHONE & TABLET PORTRAIT) ---
                val maxContentW = if (isTablet) 660.dp else 560.dp
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = if (isTablet) 20.dp else 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StudioGameTopBar(
                        title = state.mode.title,
                        iconType = ChillIconType.ORB,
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
                        DuelOpponentHudBar(duel = duelState, goalHint = tr("Цель: 200", "Goal: 200"), modifier = Modifier.widthIn(max = maxContentW).padding(bottom = 4.dp))
                    }
                    Row(
                        modifier = foxDock.space(Modifier.widthIn(max = maxContentW).fillMaxWidth()).height(34.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (l98BannerOverride != null) {
                            StudioStatusText(
                                text = l98BannerOverride,
                                accent = true,
                                fontSizeSp = 16,
                                maxLines = 2
                            )
                        } else {
                            Text(
                                text = spaceHint?.plus("  ") ?: tr("Следующие:  ", "Next:  "),
                                color = palette.textSecondary,
                                fontSize = if (palette.isRetro) 15.sp else 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            Canvas(modifier = Modifier.size(width = 82.dp, height = 26.dp)) {
                                val r = size.height * 0.40f
                                state.nextSpawns.forEachIndexed { idx, sp ->
                                    val cx = r + 4f + idx * (r * 2.55f)
                                    drawMarbleBall(
                                        center = Offset(cx, size.height / 2f),
                                        radius = r,
                                        color = sp.color,
                                        palette = palette,
                                        alpha = 1f,
                                        showGroundShadow = false,
                                        textPaint = textPaint
                                    )
                                }
                            }
                        }
                    }

                    boardCanvas(
                        Modifier
                            .widthIn(max = maxContentW)
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    StudioBoosterDock(
                        boosters = l98Boosters,
                        modifier = Modifier
                            .widthIn(max = maxContentW)
                            .padding(bottom = 4.dp)
                    )
                }
            }

            if (hubSettings.isMascotWidgetVisible && !showSettings && !showAbout && !showTutorial &&
                (!isDuel || duelState.phase == DuelPhase.PLAYING) &&
                !state.isGameOver
            ) {
                GameFoxy(hubVm, HubGame.LINES_98, dock = if (layoutInfo.isLandscapeSplit) null else foxDock)
            }

            if (state.isGameOver && !isDuel) {
                GameDeadlockDialog(
                    title = tr("Шарам тесно!", "No room for more orbs!"),
                    subtitle = tr("Даже хвост не протиснуть!", "Even my tail won’t fit!"),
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
                    game = HubGame.LINES_98,
                    initialDontShowAgain = !hubVm.shouldShowTutorial(HubGame.LINES_98),
                    onDismiss = { dontShowAgain ->
                        hubVm.setTutorialHidden(HubGame.LINES_98, dontShowAgain)
                        showTutorial = false
                    }
                )
            }
        }
    }
}

private fun DrawScope.drawMarbleBall(
    center: Offset,
    radius: Float,
    color: TileColor,
    palette: AppPalette,
    alpha: Float,
    showGroundShadow: Boolean,
    textPaint: Paint,
    preview: Boolean = false
) {
    if (preview && !palette.isHighContrast && !palette.isPixelFamily) {
        val style = palette.tileStyle(color)
        drawCircle(style.side.copy(alpha = alpha), radius, center)
        drawCircle(style.top.copy(alpha = alpha), radius * .72f, center)
        return
    }
    drawStyledArcadeMarble(
        center = center,
        radius = radius,
        color = color,
        palette = palette,
        alpha = alpha,
        showGroundShadow = showGroundShadow,
        textPaint = textPaint,
        softSpecular = true
    )
}

package com.chill.box.games.tetris

import com.chill.box.core.GameAnimation

import com.chill.box.core.StarEconomy

import android.app.Application
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.drawscope.translate
import com.chill.box.core.CampaignDifficulty
import com.chill.box.core.cachedBoard
import com.chill.box.core.rememberBoardLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.first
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
import com.chill.box.core.StudioStatusBannerSlot
import com.chill.box.core.StudioStatStrip
import com.chill.box.core.StudioGameTopBar
import com.chill.box.core.VictoryConfettiOverlay
import com.chill.box.core.StudioModeMenuScreen
import com.chill.box.core.StudioModeCardSpec
import androidx.compose.ui.graphics.Path
import com.chill.box.core.BoosterIcon
import com.chill.box.core.StudioBoosterSpec
import com.chill.box.core.StudioBoosterDock
import com.chill.box.core.ChillIconType
import com.chill.box.core.ChillMascotImage
import com.chill.box.core.MascotDialogTitle
import com.chill.box.core.MascotPose
import android.graphics.Paint
import com.chill.box.core.SharedIconButton
import com.chill.box.core.SharedSettingsDialog
import com.chill.box.core.TactileBackground
import com.chill.box.core.TactilePrimaryButton
import androidx.compose.ui.window.DialogProperties
import com.chill.box.core.TabletDialogModifier
import com.chill.box.core.TabletDualStatCard
import com.chill.box.core.TabletSidebarPanel
import com.chill.box.core.TabletStatusBox
import com.chill.box.core.computeWindowLayout
import com.chill.box.core.drawShockwaveBurst
import com.chill.box.core.drawGameTile
import com.chill.box.core.drawStyledBoardFrame
import com.chill.box.core.drawStyledWell
import androidx.compose.runtime.mutableFloatStateOf
import com.chill.box.core.ChillMotion
import com.chill.box.core.DEADLOCK_TITLE
import com.chill.box.core.GameDeadlockDialog
import com.chill.box.core.GameBackMenuDialog
import com.chill.box.core.Volumetric3DSurface
import com.chill.box.core.brightenForCap
import com.chill.box.core.darkenForLip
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
import kotlin.math.abs
import kotlin.random.Random

private const val TETRIS_COLS = 10
private const val TETRIS_ROWS = 20
private const val TETRIS_CELLS = TETRIS_COLS * TETRIS_ROWS

enum class TetrisMode(val prefPrefix: String, val titleRu: String, val titleEn: String) {
    CLASSIC("", "Бриксы", "Brix"),
    DIG_GOLD("dig_", "Бриксы • Раскопки", "Brix • Dig");
    val title: String get() = t(titleRu, titleEn)
}

enum class TetrominoType(
    val color: TileColor,
    val rotations: List<List<Pair<Int, Int>>>
) {
    I(
        color = TileColor.CLAY,
        rotations = listOf(
            listOf(0 to 1, 1 to 1, 2 to 1, 3 to 1),
            listOf(2 to 0, 2 to 1, 2 to 2, 2 to 3),
            listOf(0 to 2, 1 to 2, 2 to 2, 3 to 2),
            listOf(1 to 0, 1 to 1, 1 to 2, 1 to 3)
        )
    ),
    O(
        color = TileColor.BUTTER,
        rotations = listOf(
            listOf(1 to 0, 2 to 0, 1 to 1, 2 to 1),
            listOf(1 to 0, 2 to 0, 1 to 1, 2 to 1),
            listOf(1 to 0, 2 to 0, 1 to 1, 2 to 1),
            listOf(1 to 0, 2 to 0, 1 to 1, 2 to 1)
        )
    ),
    T(
        color = TileColor.LAVENDER,
        rotations = listOf(
            listOf(1 to 0, 0 to 1, 1 to 1, 2 to 1),
            listOf(1 to 0, 1 to 1, 2 to 1, 1 to 2),
            listOf(0 to 1, 1 to 1, 2 to 1, 1 to 2),
            listOf(1 to 0, 0 to 1, 1 to 1, 1 to 2)
        )
    ),
    S(
        color = TileColor.SAGE,
        rotations = listOf(
            listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1),
            listOf(1 to 0, 1 to 1, 2 to 1, 2 to 2),
            listOf(1 to 1, 2 to 1, 0 to 2, 1 to 2),
            listOf(0 to 0, 0 to 1, 1 to 1, 1 to 2)
        )
    ),
    Z(
        color = TileColor.DUSTY_ROSE,
        rotations = listOf(
            listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1),
            listOf(2 to 0, 1 to 1, 2 to 1, 1 to 2),
            listOf(0 to 1, 1 to 1, 1 to 2, 2 to 2),
            listOf(1 to 0, 0 to 1, 1 to 1, 0 to 2)
        )
    ),
    J(
        color = TileColor.POWDER_BLUE,
        rotations = listOf(
            listOf(0 to 0, 0 to 1, 1 to 1, 2 to 1),
            listOf(1 to 0, 2 to 0, 1 to 1, 1 to 2),
            listOf(0 to 1, 1 to 1, 2 to 1, 2 to 2),
            listOf(1 to 0, 1 to 1, 0 to 2, 1 to 2)
        )
    ),
    L(
        color = TileColor.APRICOT,
        rotations = listOf(
            listOf(2 to 0, 0 to 1, 1 to 1, 2 to 1),
            listOf(1 to 0, 1 to 1, 1 to 2, 2 to 2),
            listOf(0 to 1, 1 to 1, 2 to 1, 0 to 2),
            listOf(0 to 0, 1 to 0, 1 to 1, 1 to 2)
        )
    )
}

data class ActiveTetromino(
    val type: TetrominoType,
    val rotation: Int = 0,
    val x: Int = 3,
    val y: Int = 0
) {
    fun cells(): List<Pair<Int, Int>> =
        type.rotations[((rotation % 4) + 4) % 4].map { (cx, cy) -> (x + cx) to (y + cy) }
}

data class TetrisDropTrail(
    val cells: List<Pair<Int, Int>>,
    val fromY: Int,
    val toY: Int,
    val color: TileColor,
    val startTimeNanos: Long
)

data class TetrisUiState(
    val mode: TetrisMode = TetrisMode.CLASSIC,
    val classicBestScore: Int = 0,
    val classicCurrentScore: Int = 0,
    val digLevel: Int = 1,
    val menuDigLevel: Int = 1,
    val goldCells: Set<Int> = emptySet(),
    val isLevelCompleted: Boolean = false,
    val board: List<TileColor?> = List(TETRIS_CELLS) { null },
    val active: ActiveTetromino = ActiveTetromino(TetrominoType.T),
    val nextType: TetrominoType = TetrominoType.I,
    val holdType: TetrominoType? = null,
    val holdUsedThisTurn: Boolean = false,
    val score: Int = 0,
    val bestScore: Int = 0,
    val lines: Int = 0,
    val level: Int = 1,
    val isPaused: Boolean = false,
    val isGameOver: Boolean = false,
    val boosterRescueMode: Boolean = false,
    val clearingRows: Set<Int> = emptySet(),
    val clearStartNanos: Long = 0L,
    val lastClearBonusText: String? = null,
    val lastClearPopupRow: Int = 10,
    val lastClearPopupNanos: Long = 0L,
    val dropTrail: TetrisDropTrail? = null,
    val lockedCells: Set<Pair<Int, Int>> = emptySet(),
    val lockFlashNanos: Long = 0L,
    val pieceSpawnId: Int = 0,
    val burnRowsCount: Int = 3,
    val slowMoCount: Int = 3,
    val iBarCount: Int = 3,
    val slowMoSecondsLeft: Int = 0,
    val statusBanner: String? = null
) {
    val isClearing: Boolean get() = clearingRows.isNotEmpty()
}

class TetrisViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("chillbox_tetris", Context.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(TetrisUiState())
    val uiState: StateFlow<TetrisUiState> = _uiState.asStateFlow()

    private val bag = ArrayDeque<TetrominoType>()
    private var clearJob: Job? = null
    private var slowMoJob: Job? = null
    private var duelRng: Random? = null

    init {
        refreshMenuStats()
    }

    fun refreshMenuStats() {
        _uiState.update { st ->
            st.copy(
                classicBestScore = prefs.getInt("best_score", 0),
                classicCurrentScore = prefs.getInt("score", 0),
                menuDigLevel = prefs.getInt("dig_level", 1).coerceAtLeast(1)
            )
        }
    }

    fun selectMode(mode: TetrisMode) {
        duelRng = null
        clearJob?.cancel()
        slowMoJob?.cancel()
        if (!restoreSession(mode)) {
            if (mode == TetrisMode.DIG_GOLD) {
                startDigLevel(prefs.getInt("dig_level", 1).coerceAtLeast(1))
            } else {
                startNewGame(TetrisMode.CLASSIC)
            }
        }
    }

    private fun nextFromBag(): TetrominoType {
        if (bag.isEmpty()) {
            bag.addAll(TetrominoType.entries.shuffled(duelRng ?: Random))
        }
        return bag.removeFirst()
    }

    fun startDuel(seed: Long) {
        clearJob?.cancel()
        slowMoJob?.cancel()
        bag.clear()
        duelRng = Random(seed)
        val first = nextFromBag()
        val next = nextFromBag()
        _uiState.value = TetrisUiState(
            mode = TetrisMode.CLASSIC,
            goldCells = emptySet(),
            isLevelCompleted = false,
            board = List(TETRIS_CELLS) { null },
            active = spawnPiece(first),
            nextType = next,
            holdType = null,
            holdUsedThisTurn = false,
            score = 0,
            bestScore = prefs.getInt("best_score", 0),
            lines = 0,
            level = 2,
            isPaused = false,
            isGameOver = false,
            clearingRows = emptySet(),
            burnRowsCount = 1,
            slowMoCount = 1,
            iBarCount = 1,
            slowMoSecondsLeft = 0,
            statusBanner = null
        )
    }

    fun applyGarbageRows(rowCount: Int, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isGameOver || cur.isClearing || rowCount <= 0) return
        val addRows = rowCount.coerceIn(1, 4)
        val nextBoard = MutableList<TileColor?>(TETRIS_CELLS) { null }
        var toppedOut = false
        for (r in 0 until addRows) {
            for (c in 0 until TETRIS_COLS) {
                if (cur.board[r * TETRIS_COLS + c] != null) toppedOut = true
            }
        }
        for (r in addRows until TETRIS_ROWS) {
            for (c in 0 until TETRIS_COLS) {
                nextBoard[(r - addRows) * TETRIS_COLS + c] = cur.board[r * TETRIS_COLS + c]
            }
        }
        val holeCol = Random.nextInt(TETRIS_COLS)
        for (r in (TETRIS_ROWS - addRows) until TETRIS_ROWS) {
            for (c in 0 until TETRIS_COLS) {
                if (c != holeCol) nextBoard[r * TETRIS_COLS + c] = TileColor.COCOA
            }
        }
        var adjustedActive = cur.active
        while (!canFit(adjustedActive, nextBoard) && adjustedActive.y > -2) {
            adjustedActive = adjustedActive.copy(y = adjustedActive.y - 1)
        }
        val over = toppedOut || !canFit(adjustedActive, nextBoard)
        hubVm.playBlockedBump()
        val msg = t("⚡ Ряды от соперника! +$addRows", "⚡ Rows from your rival! +$addRows")
        _uiState.update {
            it.copy(board = nextBoard, active = adjustedActive, isGameOver = over, statusBanner = msg)
        }
        viewModelScope.launch {
            delay(1600L)
            _uiState.update { st -> if (st.statusBanner == msg) st.copy(statusBanner = null) else st }
        }
    }

    fun startDigLevel(level: Int) {
        clearJob?.cancel()
        slowMoJob?.cancel()
        bag.clear()
        val lvl = level.coerceAtLeast(1)
        val (board, gold) = generateCheeseBoard(lvl)
        val first = nextFromBag()
        val next = nextFromBag()
        _uiState.value = TetrisUiState(
            mode = TetrisMode.DIG_GOLD,
            classicBestScore = prefs.getInt("best_score", 0),
            classicCurrentScore = prefs.getInt("score", 0),
            digLevel = lvl,
            menuDigLevel = lvl,
            goldCells = gold,
            isLevelCompleted = false,
            board = board,
            active = spawnPiece(first),
            nextType = next,
            holdType = null,
            holdUsedThisTurn = false,
            score = 0,
            bestScore = prefs.getInt("dig_best_score", 0),
            lines = 0,
            level = CampaignDifficulty.brixDigSpeed(lvl),
            isPaused = false,
            isGameOver = false,
            clearingRows = emptySet(),
            burnRowsCount = prefs.getInt("b_burn", _uiState.value.burnRowsCount.coerceAtLeast(3)),
            slowMoCount = prefs.getInt("b_slow", _uiState.value.slowMoCount.coerceAtLeast(3)),
            iBarCount = prefs.getInt("b_ibar", _uiState.value.iBarCount.coerceAtLeast(3)),
            slowMoSecondsLeft = 0,
            statusBanner = null
        )
        saveSession()
    }

    fun nextDigLevel() {
        startDigLevel(_uiState.value.digLevel + 1)
    }

    fun startNewGame(modeOverride: TetrisMode = _uiState.value.mode) {
        duelRng = null
        if (modeOverride == TetrisMode.DIG_GOLD) {
            startDigLevel(_uiState.value.digLevel)
            return
        }
        clearJob?.cancel()
        slowMoJob?.cancel()
        bag.clear()
        val best = prefs.getInt("best_score", 0)
        val first = nextFromBag()
        val next = nextFromBag()
        _uiState.value = TetrisUiState(
            mode = TetrisMode.CLASSIC,
            classicBestScore = best,
            classicCurrentScore = 0,
            menuDigLevel = prefs.getInt("dig_level", 1).coerceAtLeast(1),
            goldCells = emptySet(),
            isLevelCompleted = false,
            board = List(TETRIS_CELLS) { null },
            active = spawnPiece(first),
            nextType = next,
            holdType = null,
            holdUsedThisTurn = false,
            score = 0,
            bestScore = best,
            lines = 0,
            level = 1,
            isPaused = false,
            isGameOver = false,
            clearingRows = emptySet(),
            burnRowsCount = prefs.getInt("b_burn", _uiState.value.burnRowsCount.coerceAtLeast(3)),
            slowMoCount = prefs.getInt("b_slow", _uiState.value.slowMoCount.coerceAtLeast(3)),
            iBarCount = prefs.getInt("b_ibar", _uiState.value.iBarCount.coerceAtLeast(3)),
            slowMoSecondsLeft = 0,
            statusBanner = null
        )
        saveSession()
    }

    private fun generateCheeseBoard(level: Int): Pair<List<TileColor?>, Set<Int>> {
        val board = MutableList<TileColor?>(TETRIS_CELLS) { null }
        val gold = HashSet<Int>()
        val cheeseRows = CampaignDifficulty.brixDigRows(level)
        val channelWidth = CampaignDifficulty.brixDigChannel(level)
        val channelStart = Random.nextInt(TETRIS_COLS - channelWidth + 1)
        val startRow = TETRIS_ROWS - cheeseRows
        val stonePalette = listOf(TileColor.COCOA, TileColor.INDIGO, TileColor.CLAY, TileColor.POWDER_BLUE)
        var lastHole = -1
        for (r in startRow until TETRIS_ROWS) {
            val holeStart = if (channelWidth > 1) {
                val shift = if (level <= 8) 0 else (r - startRow) / 2
                (channelStart + shift).coerceAtMost(TETRIS_COLS - channelWidth)
            } else {
                val col = Random.nextInt(TETRIS_COLS)
                if (col == lastHole) (col + 2) % TETRIS_COLS else col
            }
            lastHole = holeStart
            val extraHole = if (channelWidth == 1 && Random.nextFloat() < .45f) {
                (holeStart + Random.nextInt(2, TETRIS_COLS - 1)) % TETRIS_COLS
            } else -1
            for (c in 0 until TETRIS_COLS) {
                if (c in holeStart until holeStart + channelWidth || c == extraHole) continue
                board[r * TETRIS_COLS + c] = stonePalette[(r + c) % stonePalette.size]
            }
            // Place sparkling gold nuggets in the bottom 3 rows!
            if (r >= TETRIS_ROWS - 3) {
                val filledCols = (0 until TETRIS_COLS).filter { c -> board[r * TETRIS_COLS + c] != null }.shuffled(Random)
                val goldHere = filledCols.take(if (r == TETRIS_ROWS - 1) 2 else 1)
                for (gc in goldHere) {
                    val idx = r * TETRIS_COLS + gc
                    board[idx] = TileColor.BUTTER
                    gold.add(idx)
                }
            }
        }
        return board to gold
    }

    fun dismissGameOverForBooster() {
        _uiState.update {
            it.copy(
                isGameOver = false,
                isPaused = false,
                boosterRescueMode = true,
                statusBanner = t("⚡ Выбери бустер, чтобы продолжить!", "⚡ Pick a booster to keep playing!")
            )
        }
    }

    fun togglePause() {
        val cur = _uiState.value
        if (cur.isGameOver) return
        _uiState.update { it.copy(isPaused = !it.isPaused) }
    }

    fun setPaused(paused: Boolean) {
        val cur = _uiState.value
        if (cur.isGameOver || cur.isPaused == paused) return
        _uiState.update { it.copy(isPaused = paused) }
    }

    fun pauseAndSave() {
        val cur = _uiState.value
        if (!cur.isGameOver && !cur.isPaused) {
            _uiState.update { it.copy(isPaused = true) }
        }
        saveSession()
    }

    fun dropIntervalMs(level: Int, slowMoActive: Boolean = false): Long {
        val clamped = level.coerceIn(1, 15)
        val base = (720L - (clamped - 1) * 44L).coerceAtLeast(115L)
        return if (slowMoActive) (base * 2.2f).toLong().coerceAtMost(1450L) else base
    }

    fun burnBottomRowsBooster(hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isPaused || cur.isGameOver || cur.isClearing) return
        val nonEmptyRows = (TETRIS_ROWS - 1 downTo 0).filter { r ->
            (0 until TETRIS_COLS).any { c -> cur.board[r * TETRIS_COLS + c] != null }
        }.take(2).toSet()
        if (nonEmptyRows.isEmpty()) {
            hubVm.playBlockedBump()
            return
        }
        val useFree = cur.burnRowsCount > 0
        if (!useFree && !hubVm.trySpendStars(StarEconomy.CONTROL, if (duelRng == null) HubGame.TETRIS else null)) {
            hubVm.playBlockedBump()
            showTempBanner(t("Подкопим? Нужно ${StarEconomy.CONTROL} ⭐", "Let’s save up! Need ${StarEconomy.CONTROL} ⭐"))
            return
        }
        hubVm.playVictoryChime()
        val bonus = nonEmptyRows.size * 100
        val banner = t("⚡ Нижние ряды сгорели! +$bonus", "⚡ Bottom rows up in smoke! +$bonus")
        _uiState.update { st ->
            val nextScore = st.score + bonus
            st.copy(
                score = nextScore,
                bestScore = maxOf(st.bestScore, nextScore),
                burnRowsCount = if (useFree) st.burnRowsCount - 1 else st.burnRowsCount,
                clearingRows = nonEmptyRows,
                boosterRescueMode = false,
                clearStartNanos = System.nanoTime(),
                lastClearBonusText = "+$bonus",
                lastClearPopupRow = nonEmptyRows.minOrNull() ?: (TETRIS_ROWS - 2),
                lastClearPopupNanos = System.nanoTime(),
                statusBanner = banner
            )
        }
        clearJob?.cancel()
        clearJob = viewModelScope.launch {
            delay(GameAnimation.millis(225))
            val stNow = _uiState.value
            val boardNow = stNow.board
            val collapsed = MutableList<TileColor?>(TETRIS_CELLS) { null }
            val nextGold = HashSet<Int>()
            var writeRow = TETRIS_ROWS - 1
            for (r in TETRIS_ROWS - 1 downTo 0) {
                if (r in nonEmptyRows) continue
                for (c in 0 until TETRIS_COLS) {
                    val oldIdx = r * TETRIS_COLS + c
                    val newIdx = writeRow * TETRIS_COLS + c
                    collapsed[newIdx] = boardNow[oldIdx]
                    if (oldIdx in stNow.goldCells) nextGold.add(newIdx)
                }
                writeRow--
            }
            val digWon = stNow.mode == TetrisMode.DIG_GOLD && nextGold.isEmpty()
            if (digWon) { hubVm.playVictoryChime(); hubVm.awardOnce("campaign_brix_" + cur.digLevel, StarEconomy.campaign(StarEconomy.TETRIS_DIG, cur.digLevel), HubGame.TETRIS) }
            _uiState.update { it.copy(board = collapsed, goldCells = nextGold, isLevelCompleted = digWon, clearingRows = emptySet()) }
            saveSession()
            delay(1400L)
            _uiState.update { st -> if (st.statusBanner == banner) st.copy(statusBanner = null) else st }
        }
    }

    fun activateSlowMoBooster(hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isPaused || cur.isGameOver || cur.slowMoSecondsLeft > 0) return
        val useFree = cur.slowMoCount > 0
        if (!useFree && !hubVm.trySpendStars(StarEconomy.UTILITY, if (duelRng == null) HubGame.TETRIS else null)) {
            hubVm.playBlockedBump()
            showTempBanner(t("Подкопим? Нужно ${StarEconomy.UTILITY} ⭐", "Let’s save up! Need ${StarEconomy.UTILITY} ⭐"))
            return
        }
        hubVm.playClearPop()
        _uiState.update { st ->
            st.copy(
                slowMoCount = if (useFree) st.slowMoCount - 1 else st.slowMoCount,
                slowMoSecondsLeft = 15,
                statusBanner = t("❄️ На 15 секунд замедляемся!", "❄️ Slowing down for 15 seconds!")
            )
        }
        saveSession()
        slowMoJob?.cancel()
        slowMoJob = viewModelScope.launch {
            for (sec in 14 downTo 0) {
                delay(1000L)
                _uiState.first { !it.isPaused }
                if (_uiState.value.isGameOver) break
                _uiState.update { it.copy(slowMoSecondsLeft = sec) }
            }
            _uiState.update { st ->
                if (st.statusBanner == t("❄️ На 15 секунд замедляемся!", "❄️ Slowing down for 15 seconds!")) st.copy(statusBanner = null) else st
            }
        }
    }

    fun swapToIBarBooster(hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isPaused || cur.isGameOver || cur.isClearing || cur.active.type == TetrominoType.I) return
        val candidate = spawnPiece(TetrominoType.I)
        if (!canFit(candidate, cur.board)) {
            hubVm.playBlockedBump()
            return
        }
        val useFree = cur.iBarCount > 0
        if (!useFree && !hubVm.trySpendStars(StarEconomy.TACTICAL, if (duelRng == null) HubGame.TETRIS else null)) {
            hubVm.playBlockedBump()
            showTempBanner(t("Подкопим? Нужно ${StarEconomy.TACTICAL} ⭐", "Let’s save up! Need ${StarEconomy.TACTICAL} ⭐"))
            return
        }
        hubVm.playClearPop()
        _uiState.update { st ->
            st.copy(
                active = candidate,
                iBarCount = if (useFree) st.iBarCount - 1 else st.iBarCount,
                boosterRescueMode = false,
                pieceSpawnId = st.pieceSpawnId + 1,
                statusBanner = t("🧱 Лови фигуру I!", "🧱 Catch! An I-piece!")
            )
        }
        saveSession()
        viewModelScope.launch {
            delay(1500L)
            _uiState.update { st -> if (st.statusBanner == t("🧱 Лови фигуру I!", "🧱 Catch! An I-piece!")) st.copy(statusBanner = null) else st }
        }
    }

    private fun showTempBanner(msg: String) {
        _uiState.update { it.copy(statusBanner = msg) }
        viewModelScope.launch {
            delay(1500L)
            _uiState.update { st -> if (st.statusBanner == msg) st.copy(statusBanner = null) else st }
        }
    }

    fun moveHorizontal(dx: Int, hubVm: HubSettingsViewModel): Boolean {
        val cur = _uiState.value
        if (cur.isPaused || cur.isGameOver || cur.isClearing) return false
        val moved = cur.active.copy(x = cur.active.x + dx)
        if (!canFit(moved, cur.board)) return false
        hubVm.playTileTick(0)
        _uiState.update { it.copy(active = moved) }
        return true
    }

    fun rotateClockwise(hubVm: HubSettingsViewModel): Boolean {
        val cur = _uiState.value
        if (cur.isPaused || cur.isGameOver || cur.isClearing) return false
        if (cur.active.type == TetrominoType.O) return false

        val nextRot = (cur.active.rotation + 1) % 4
        val kicks = listOf(0 to 0, -1 to 0, 1 to 0, -2 to 0, 2 to 0, 0 to -1, -1 to -1, 1 to -1)
        for ((kx, ky) in kicks) {
            val cand = cur.active.copy(rotation = nextRot, x = cur.active.x + kx, y = cur.active.y + ky)
            if (canFit(cand, cur.board)) {
                hubVm.playRotateTick()
                _uiState.update { it.copy(active = cand) }
                return true
            }
        }
        hubVm.playBlockedBump()
        return false
    }

    fun softDrop(hubVm: HubSettingsViewModel, userInitiated: Boolean): Boolean {
        val cur = _uiState.value
        if (cur.isPaused || cur.isGameOver || cur.isClearing) return false
        val down = cur.active.copy(y = cur.active.y + 1)
        if (canFit(down, cur.board)) {
            _uiState.update { st ->
                val bonus = if (userInitiated) 1 else 0
                val nextScore = st.score + bonus
                st.copy(
                    active = down,
                    score = nextScore,
                    bestScore = maxOf(st.bestScore, nextScore)
                )
            }
            if (userInitiated) hubVm.playTileTick(1)
            return true
        }
        lockActivePiece(hubVm)
        return false
    }

    fun hardDrop(hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isPaused || cur.isGameOver || cur.isClearing) return
        val ghostY = computeGhostY(cur.active, cur.board)
        val distance = (ghostY - cur.active.y).coerceAtLeast(0)
        val landed = cur.active.copy(y = ghostY)
        val bonus = distance * 2
        val trail = if (distance >= 2) {
            TetrisDropTrail(
                cells = cur.active.cells(),
                fromY = cur.active.y,
                toY = ghostY,
                color = cur.active.type.color,
                startTimeNanos = System.nanoTime()
            )
        } else {
            null
        }
        _uiState.update { st ->
            val nextScore = st.score + bonus
            st.copy(
                active = landed,
                score = nextScore,
                bestScore = maxOf(st.bestScore, nextScore),
                dropTrail = trail
            )
        }
        lockActivePiece(hubVm)
    }

    fun holdActivePiece(hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isPaused || cur.isGameOver || cur.isClearing || cur.holdUsedThisTurn) return
        val currentType = cur.active.type
        val prevHold = cur.holdType
        val newActive: ActiveTetromino
        val newNext: TetrominoType
        if (prevHold != null) {
            newActive = spawnPiece(prevHold)
            newNext = cur.nextType
        } else {
            newActive = spawnPiece(cur.nextType)
            newNext = nextFromBag()
        }
        if (!canFit(newActive, cur.board)) {
            hubVm.playBlockedBump()
            return
        }
        hubVm.playTileTick(4)
        _uiState.update {
            it.copy(
                active = newActive,
                nextType = newNext,
                holdType = currentType,
                holdUsedThisTurn = true
            )
        }
    }

    fun computeGhostY(piece: ActiveTetromino, board: List<TileColor?>): Int {
        var y = piece.y
        while (canFit(piece.copy(y = y + 1), board)) {
            y++
        }
        return y
    }

    private fun lockActivePiece(hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        val nextBoard = cur.board.toMutableList()
        val justLocked = HashSet<Pair<Int, Int>>()
        for ((cx, cy) in cur.active.cells()) {
            if (cy in 0 until TETRIS_ROWS && cx in 0 until TETRIS_COLS) {
                nextBoard[cy * TETRIS_COLS + cx] = cur.active.type.color
                justLocked.add(cx to cy)
            }
        }
        _uiState.update { it.copy(lockedCells = justLocked, lockFlashNanos = System.nanoTime()) }

        val fullRows = (0 until TETRIS_ROWS).filter { r ->
            (0 until TETRIS_COLS).all { c -> nextBoard[r * TETRIS_COLS + c] != null }
        }.toSet()

        if (duelRng == null) hubVm.recordMove(HubGame.TETRIS, fullRows.size, fullRows.size, specials = if (fullRows.size >= 4) 1 else 0)
        if (fullRows.isEmpty()) {
            hubVm.playPlaceThud()
            spawnNextOrGameOver(nextBoard, clearedCount = 0, hubVm = hubVm)
            return
        }

        // Play crisp 220ms line-clear flash before collapsing rows
        if (fullRows.size >= 4) hubVm.playVictoryChime() else hubVm.playClearPop()
        val count = fullRows.size
        hubVm.foxPraise.offer(FoxMoves.rows(count))
        hubVm.addStars(if (count >= 4) 12 else count * 2, if (duelRng == null) HubGame.TETRIS else null)
        if (duelRng != null && count >= 2) hubVm.duelManager.sendAttack(if (count >= 4) 4 else count - 1)
        val lineBonus = when (count) {
            1 -> 100
            2 -> 300
            3 -> 500
            else -> 800
        } * cur.level
        val banner = when (count) {
            4 -> t("🔥 Четыре ряда разом! +$lineBonus", "🔥 Four rows at once! +$lineBonus")
            3 -> t("✨ Сразу три ряда! +$lineBonus", "✨ Three rows in one go! +$lineBonus")
            2 -> t("✨ Два ряда за ход! +$lineBonus", "✨ Two rows in one go! +$lineBonus")
            else -> "+$lineBonus"
        }

        _uiState.update { st ->
            val nextScore = st.score + lineBonus
            st.copy(
                board = nextBoard.toList(),
                score = nextScore,
                bestScore = maxOf(st.bestScore, nextScore),
                clearingRows = fullRows,
                clearStartNanos = System.nanoTime(),
                lastClearBonusText = if (count >= 4) t("Четыре! +$lineBonus", "Four in one! +$lineBonus") else "+$lineBonus",
                lastClearPopupRow = fullRows.minOrNull() ?: 10,
                lastClearPopupNanos = System.nanoTime(),
                statusBanner = banner
            )
        }

        clearJob?.cancel()
        clearJob = viewModelScope.launch {
            delay(GameAnimation.millis(225))
            val stBefore = _uiState.value
            val collapsed = MutableList<TileColor?>(TETRIS_CELLS) { null }
            val nextGold = HashSet<Int>()
            var writeRow = TETRIS_ROWS - 1
            for (r in TETRIS_ROWS - 1 downTo 0) {
                if (r in fullRows) continue
                for (c in 0 until TETRIS_COLS) {
                    val oldIdx = r * TETRIS_COLS + c
                    val newIdx = writeRow * TETRIS_COLS + c
                    collapsed[newIdx] = nextBoard[oldIdx]
                    if (oldIdx in stBefore.goldCells) nextGold.add(newIdx)
                }
                writeRow--
            }
            val digWon = stBefore.mode == TetrisMode.DIG_GOLD && nextGold.isEmpty()
            if (digWon) {
                hubVm.playVictoryChime()
                hubVm.awardOnce("campaign_brix_" + stBefore.digLevel, StarEconomy.campaign(StarEconomy.TETRIS_DIG, stBefore.digLevel), HubGame.TETRIS)
                _uiState.update { st ->
                    st.copy(
                        board = collapsed,
                        goldCells = emptySet(),
                        lines = st.lines + count,
                        clearingRows = emptySet(),
                        isLevelCompleted = true
                    )
                }
                saveSession()
            } else {
                _uiState.update { it.copy(goldCells = nextGold) }
                spawnNextOrGameOver(collapsed, clearedCount = count, hubVm = hubVm)
            }

            viewModelScope.launch {
                delay(1500L)
                _uiState.update { st -> if (st.statusBanner == banner) st.copy(statusBanner = null) else st }
            }
        }
    }

    private fun spawnNextOrGameOver(board: List<TileColor?>, clearedCount: Int, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        val spawned = spawnPiece(cur.nextType)
        val upcoming = nextFromBag()
        val totalLines = cur.lines + clearedCount
        val lineLevel = totalLines / 10 + 1
        val nextLevel = if (cur.mode == TetrisMode.DIG_GOLD) maxOf(lineLevel, cur.level) else lineLevel
        val gameOver = !canFit(spawned, board)
        if (gameOver) hubVm.playDeadlock()

        _uiState.update { st ->
            st.copy(
                board = board,
                active = spawned,
                nextType = upcoming,
                holdUsedThisTurn = false,
                lines = totalLines,
                level = nextLevel,
                clearingRows = emptySet(),
                pieceSpawnId = st.pieceSpawnId + 1,
                isGameOver = gameOver
            )
        }
        saveSession()
    }

    private fun spawnPiece(type: TetrominoType): ActiveTetromino =
        ActiveTetromino(type = type, rotation = 0, x = 3, y = 0)

    private fun canFit(piece: ActiveTetromino, board: List<TileColor?>): Boolean {
        for ((cx, cy) in piece.cells()) {
            if (cx !in 0 until TETRIS_COLS || cy >= TETRIS_ROWS) return false
            if (cy >= 0 && board[cy * TETRIS_COLS + cx] != null) return false
        }
        return true
    }

    fun saveSession() {
        if (duelRng != null) return
        val st = _uiState.value
        val pfx = st.mode.prefPrefix
        val boardStr = st.board.joinToString(",") { it?.ordinal?.toString() ?: "-" }
        val editor = prefs.edit()
            .putString("${pfx}board", boardStr)
            .putInt("${pfx}active_type", st.active.type.ordinal)
            .putInt("${pfx}active_rot", st.active.rotation)
            .putInt("${pfx}active_x", st.active.x)
            .putInt("${pfx}active_y", st.active.y)
            .putInt("${pfx}next_type", st.nextType.ordinal)
            .putInt("${pfx}hold_type", st.holdType?.ordinal ?: -1)
            .putBoolean("${pfx}hold_used", st.holdUsedThisTurn)
            .putInt("${pfx}score", st.score)
            .putInt("${pfx}best_score", st.bestScore)
            .putInt("${pfx}lines", st.lines)
            .putBoolean("${pfx}game_over", st.isGameOver)
            .putInt("b_burn", st.burnRowsCount)
            .putInt("b_slow", st.slowMoCount)
            .putInt("b_ibar", st.iBarCount)
        if (st.mode == TetrisMode.DIG_GOLD) {
            editor.putInt("dig_speed_level", st.level)
            editor.putInt("dig_level", if (st.isLevelCompleted) st.digLevel + 1 else st.digLevel)
            editor.putString("dig_gold", if (st.isLevelCompleted) "" else st.goldCells.joinToString(","))
        } else {
            editor.putInt("${pfx}level", st.level)
        }
        editor.apply()
        refreshMenuStats()
    }

    private fun restoreSession(mode: TetrisMode): Boolean {
        val pfx = mode.prefPrefix
        val raw = prefs.getString("${pfx}board", null) ?: return false
        return runCatching {
            val colors = TileColor.entries
            val types = TetrominoType.entries
            val parts = raw.split(",")
            if (parts.size != TETRIS_CELLS) return false
            val board = parts.map { tok ->
                if (tok == "-") null else tok.toIntOrNull()?.let { colors.getOrNull(it) }
            }
            val digLvl = prefs.getInt("dig_level", 1).coerceAtLeast(1)
            val gold = if (mode == TetrisMode.DIG_GOLD) {
                val gRaw = prefs.getString("dig_gold", null)
                if (gRaw.isNullOrBlank()) return false
                val parsed = gRaw.split(",").mapNotNull { it.toIntOrNull() }.filter { it in 0 until TETRIS_CELLS && board[it] != null }.toSet()
                if (parsed.isEmpty()) return false
                parsed
            } else {
                emptySet()
            }
            val activeType = types.getOrNull(prefs.getInt("${pfx}active_type", 0)) ?: TetrominoType.T
            val activeRot = prefs.getInt("${pfx}active_rot", 0)
            val activeX = prefs.getInt("${pfx}active_x", 3)
            val activeY = prefs.getInt("${pfx}active_y", 0)
            val nextType = types.getOrNull(prefs.getInt("${pfx}next_type", 0)) ?: nextFromBag()
            val holdOrd = prefs.getInt("${pfx}hold_type", -1)
            val holdType = if (holdOrd in types.indices) types[holdOrd] else null
            val score = prefs.getInt("${pfx}score", 0)
            val best = prefs.getInt("${pfx}best_score", score).coerceAtLeast(score)
            val lines = prefs.getInt("${pfx}lines", 0)
            val level = if (mode == TetrisMode.DIG_GOLD) {
                val legacySpeed = maxOf(CampaignDifficulty.brixDigSpeed(digLvl), lines / 10 + 1)
                prefs.getInt("dig_speed_level", legacySpeed).coerceAtLeast(1)
            } else {
                prefs.getInt("${pfx}level", 1).coerceAtLeast(1)
            }
            val gameOver = prefs.getBoolean("${pfx}game_over", false)

            val restoredActive = ActiveTetromino(activeType, activeRot, activeX, activeY)
            val validActive = if (canFit(restoredActive, board)) restoredActive else spawnPiece(activeType)
            val isActuallyOver = gameOver || !canFit(validActive, board)

            _uiState.value = TetrisUiState(
                mode = mode,
                classicBestScore = prefs.getInt("best_score", 0),
                classicCurrentScore = prefs.getInt("score", 0),
                digLevel = digLvl,
                menuDigLevel = digLvl,
                goldCells = gold,
                isLevelCompleted = false,
                board = board,
                active = validActive,
                nextType = nextType,
                holdType = holdType,
                holdUsedThisTurn = prefs.getBoolean("${pfx}hold_used", false),
                score = score,
                bestScore = best,
                lines = lines,
                level = level,
                isPaused = false,
                isGameOver = isActuallyOver,
                burnRowsCount = prefs.getInt("b_burn", 3),
                slowMoCount = prefs.getInt("b_slow", 3),
                iBarCount = prefs.getInt("b_ibar", 3)
            )
            true
        }.getOrDefault(false)
    }
}

@Composable
fun TetrisGameHost(
    hubVm: HubSettingsViewModel,
    maxSupportedRefreshHz: Int,
    duelSeed: Long? = null,
    resumeMode: String? = null,
    onOpenDuel: () -> Unit = {},
    onExitToHub: () -> Unit
) {
    val vm: TetrisViewModel = viewModel()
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
            TetrisMode.entries.firstOrNull { it.name == resumeMode }?.let {
                vm.selectMode(it)
                inModeMenu = false
            }
        }
    }
    RecordSoloJourney(hubVm, HubGame.TETRIS, state.mode.name, duelSeed == null && !inModeMenu, state.bestScore.takeIf { state.mode == TetrisMode.CLASSIC })
    var lastAttackSeq by rememberSaveable(duelSeed) { mutableStateOf(duelState.incomingAttackSeq) }
    LaunchedEffect(duelSeed) {
        if (duelSeed != null) { inModeMenu = false; vm.startDuel(duelSeed) }
    }
    LaunchedEffect(duelState.incomingAttackSeq) {
        if (isDuel && duelState.incomingAttackSeq > lastAttackSeq) {
            lastAttackSeq = duelState.incomingAttackSeq
            vm.applyGarbageRows(duelState.incomingAttackPower, hubVm)
        }
    }
    LaunchedEffect(isDuel, state.score, state.lines, state.isGameOver) {
        if (!isDuel) return@LaunchedEffect
        hubVm.duelManager.reportProgress(
            score = state.score,
            progressLabel = t("${state.score} (${state.lines} л.)", "${state.score} (${state.lines} L)"),
            force = state.isGameOver
        )
        if (state.isGameOver) hubVm.duelManager.reportLocalLoss(state.score)
    }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showTutorial by rememberSaveable { mutableStateOf(false) }

    if (inModeMenu) {
        StudioModeMenuScreen(
            game = HubGame.TETRIS,
            hubVm = hubVm,
            maxSupportedRefreshHz = maxSupportedRefreshHz,
            classicMode = StudioModeCardSpec(
                title = tr("Классика 10×20", "Classic 10×20"),
                badge = tr("КЛАССИКА", "CLASSIC"),
                subtitle = tr("Сжигай ряды, оставляя место для новой фигуры наверху.", "Clear rows and keep the top open for the next piece."),
                statusText = if (state.classicBestScore > 0) tr("Рекорд: ${state.classicBestScore} • Текущий: ${state.classicCurrentScore}", "Best: ${state.classicBestScore} • Now: ${state.classicCurrentScore}") else tr("Классическая аркада", "Classic arcade"),
                icon = ChillIconType.TETRIS_BRICK,
                isChallenge = false,
                onClick = {
                    vm.selectMode(TetrisMode.CLASSIC)
                    inModeMenu = false
                    if (hubVm.shouldShowTutorial(HubGame.TETRIS)) showTutorial = true
                }
            ),
            challengeMode = StudioModeCardSpec(
                title = tr("Раскопки", "Gold Dig"),
                badge = tr("УРОВНИ от ${StarEconomy.TETRIS_DIG} ⭐", "LEVELS ${StarEconomy.TETRIS_DIG}+ ⭐"),
                subtitle = tr("Пробейся через «сыр» внизу стакана и сожги все золотые блоки на дне!", "Dig through the cheese rows and clear all golden blocks at the bottom!"),
                statusText = tr("Уровень ${state.menuDigLevel}", "Level ${state.menuDigLevel}"),
                icon = ChillIconType.GEM,
                isChallenge = true,
                onClick = {
                    vm.selectMode(TetrisMode.DIG_GOLD)
                    inModeMenu = false
                    if (hubVm.shouldShowTutorial(HubGame.TETRIS)) showTutorial = true
                }
            ),
            onOpenDuel = onOpenDuel,
            onBackToHub = onExitToHub
        )
        return
    }

    DisposableEffect(vm, hubVm) {
        hubVm.registerSaveHook(vm::pauseAndSave)
        onDispose {
            hubVm.registerSaveHook(null)
            vm.pauseAndSave()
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
            !state.isGameOver && !state.isLevelCompleted -> showBackMenu = true
            else -> { vm.pauseAndSave(); inModeMenu = true }
        }
    }

    val latestVm by rememberUpdatedState(vm)
    val latestHubVm by rememberUpdatedState(hubVm)
    val latestState by rememberUpdatedState(state)

    // Energy-friendly gravity timer: runs ONLY while actively playing
    val coveredByStarPanel = !isDuel && com.chill.box.core.LocalStarPanelVisible.current
    val canTick = !coveredByStarPanel && !state.isPaused && !state.isGameOver && !state.boosterRescueMode && !state.isLevelCompleted && !state.isClearing &&
        !showSettings && !showAbout && !showTutorial && !showBackMenu
    val isSlowMo = state.slowMoSecondsLeft > 0
    LaunchedEffect(canTick, state.level, isSlowMo) {
        if (!canTick) return@LaunchedEffect
        val interval = vm.dropIntervalMs(state.level, isSlowMo)
        while (true) {
            delay(interval)
            latestVm.softDrop(latestHubVm, userInitiated = false)
        }
    }

    // Time-based exponential piece glide + drop trail & impact recoil (LTPO-safe: stops when settled!)
    val boardClock = com.chill.box.core.rememberBoardClock()
    val signalMotion = com.chill.box.core.LocalMotionSignal.current
    var frameTimeNanos by remember { mutableLongStateOf(System.nanoTime()) }
    val goldPath = remember { Path() }
    val studioTypeface = rememberStudioTypeface(palette.isRetro)
    val popupPaint = remember(studioTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = studioTypeface
        }
    }
    var visualX by remember { mutableFloatStateOf(state.active.x.toFloat()) }
    var visualY by remember { mutableFloatStateOf(state.active.y.toFloat()) }

    LaunchedEffect(state.pieceSpawnId) {
        visualX = state.active.x.toFloat()
        visualY = (state.active.y.toFloat() - 0.55f).coerceAtLeast(-0.6f)
    }

    LaunchedEffect(state.active.x, state.active.y, state.pieceSpawnId, state.isClearing, state.lockFlashNanos, state.dropTrail, state.lastClearPopupNanos) {
        var lastNs = System.nanoTime()
        val fxEndNs = maxOf(
            if (state.lastClearPopupNanos > 0L) state.lastClearPopupNanos + GameAnimation.nanos(620) else 0L,
            state.lockFlashNanos + GameAnimation.nanos(220),
            (state.dropTrail?.startTimeNanos ?: 0L) + GameAnimation.nanos(240)
        )
        while (true) {
            signalMotion()
            val now = boardClock.next { frameTimeNanos = it }
            val elapsed = now - lastNs
            lastNs = now
            val smoothX = GameAnimation.blend(elapsed, 32.0)
            val smoothY = GameAnimation.blend(elapsed, 26.0)

            val targetX = latestState.active.x.toFloat()
            val targetY = latestState.active.y.toFloat()
            val dx = targetX - visualX
            val dy = targetY - visualY
            var moving = false
            if (abs(dx) > 0.005f) {
                visualX += dx * smoothX
                moving = true
            } else {
                visualX = targetX
            }
            if (abs(dy) > 0.005f) {
                visualY += dy * smoothY
                moving = true
            } else {
                visualY = targetY
            }
            if (!moving && !latestState.isClearing && now >= fxEndNs) break
        }
    }

    val gridLayer = rememberBoardLayer(palette, state.board, state.goldCells,
        state.mode, state.clearingRows, state.lockedCells)
    val ghostY = remember(state.active, state.board) { vm.computeGhostY(state.active, state.board) }
    val ghostCells = remember(state.active, ghostY) { state.active.copy(y = ghostY).cells() }
    val activeCells = remember(state.active) { state.active.cells() }

    // Reusable 10x20 Interactive Board + Pause Overlay
    val tetrisBoardBox: @Composable (Modifier) -> Unit = { mod ->
        Box(
            modifier = mod,
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .studioComboBloomShader(palette.useShaders, state.lastClearPopupNanos) { frameTimeNanos }
                    .pointerInput(Unit) {
                        val tapSlopPx = 14.dp.toPx()
                        val hardDropMinPx = 68.dp.toPx()

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val st = latestState
                            if (st.isPaused || st.isGameOver || st.isClearing) return@awaitEachGesture

                            val boardPad = 8f * this.density
                            val availW = (size.width - boardPad * 2f).coerceAtLeast(80f)
                            val availH = (size.height - boardPad * 2f).coerceAtLeast(160f)
                            val cellPx = minOf(availW / TETRIS_COLS, availH / TETRIS_ROWS).coerceAtLeast(12f)

                            var accumX = 0f
                            var accumY = 0f
                            var lastPos = down.position
                            var totalMoved = 0f
                            var shiftedHoriz = false
                            var softDropped = false
                            val downTimeMs = down.uptimeMillis

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    val totalDy = change.position.y - down.position.y
                                    val totalDx = change.position.x - down.position.x
                                    val dtMs = (change.uptimeMillis - downTimeMs).coerceAtLeast(1L)
                                    if (totalMoved < tapSlopPx) {
                                        latestVm.rotateClockwise(latestHubVm)
                                    } else if (!shiftedHoriz && totalDy > hardDropMinPx &&
                                        abs(totalDy) > abs(totalDx) * 1.6f && dtMs < 240L
                                    ) {
                                        latestVm.hardDrop(latestHubVm)
                                    }
                                    break
                                }
                                if (change.positionChanged()) {
                                    change.consume()
                                    val dx = change.position.x - lastPos.x
                                    val dy = change.position.y - lastPos.y
                                    lastPos = change.position
                                    totalMoved += abs(dx) + abs(dy)
                                    accumX += dx
                                    accumY += dy

                                    val stepX = cellPx * 0.95f
                                    while (accumX >= stepX) {
                                        latestVm.moveHorizontal(1, latestHubVm)
                                        accumX -= stepX
                                        shiftedHoriz = true
                                    }
                                    while (accumX <= -stepX) {
                                        latestVm.moveHorizontal(-1, latestHubVm)
                                        accumX += stepX
                                        shiftedHoriz = true
                                    }

                                    val stepY = cellPx * 1.15f
                                    if (accumY >= stepY && abs(dy) > abs(dx)) {
                                        while (accumY >= stepY) {
                                            val movedDown = latestVm.softDrop(latestHubVm, userInitiated = true)
                                            accumY -= stepY
                                            softDropped = true
                                            if (!movedDown) break
                                        }
                                    }
                                    if (softDropped && accumY < 0f) accumY = 0f
                                }
                            }
                        }
                    }
            ) {
                val framePad = 7f * this.density
                val availW = (size.width - framePad * 2f).coerceAtLeast(80f)
                val availH = (size.height - framePad * 2f).coerceAtLeast(160f)
                val cell = minOf(availW / TETRIS_COLS, availH / TETRIS_ROWS)
                val boardW = cell * TETRIS_COLS
                val boardH = cell * TETRIS_ROWS
                val left = (size.width - boardW) / 2f
                val recoilY = state.dropTrail?.let { tr ->
                    val p = ((frameTimeNanos - tr.startTimeNanos) / GameAnimation.nanos(210).toFloat()).coerceIn(0f, 1f)
                    if (p < 1f) ChillMotion.dampedBounce(p, frequency = 1.6, decay = 5.5) * 4.5f * this.density else 0f
                } ?: 0f
                val top = (size.height - boardH) / 2f + recoilY
                val gap = (cell * 0.08f).coerceIn(1.5f, 3.8f)
                val wellCorner = if (palette.isRetro) CornerRadius(2f, 2f) else CornerRadius(cell * 0.22f, cell * 0.22f)
                val clearProgress = if (state.isClearing) {
                    ((frameTimeNanos - state.clearStartNanos) / GameAnimation.nanos(220).toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }

                val flashing = state.lockedCells.isNotEmpty() &&
                    frameTimeNanos - state.lockFlashNanos < GameAnimation.nanos(135)
                // Translate the recorded grid as a unit during impact recoil.
                translate(0f, recoilY) {
                    cachedBoard(gridLayer, alternate = flashing) {
                        val gridTop = (size.height - boardH) / 2f
                        drawStyledBoardFrame(
                            left = left - framePad,
                            top = gridTop - framePad,
                            width = boardW + framePad * 2f,
                            height = boardH + framePad * 2f,
                            palette = palette,
                            cartoonCornerDp = 22f
                        )

                        for (r in 0 until TETRIS_ROWS) {
                            val rowClearing = r in state.clearingRows
                            for (c in 0 until TETRIS_COLS) {
                                val x = left + c * cell + gap / 2f
                                val y = gridTop + r * cell + gap / 2f
                                val s = cell - gap
                                val lockedColor = state.board[r * TETRIS_COLS + c]

                                if (lockedColor == null) {
                                    drawStyledWell(x, y, s, palette)
                                } else if (!rowClearing) {
                                    val lockFlash = flashing && (c to r) in state.lockedCells
                                    drawTetrisCell(
                                        x = x,
                                        y = y,
                                        size = s,
                                        color = lockedColor,
                                        palette = palette,
                                        alpha = 1f,
                                        highlight = lockFlash
                                    )
                                    if (state.mode == TetrisMode.DIG_GOLD && (r * TETRIS_COLS + c) in state.goldCells) {
                                        val gcx = x + s / 2f
                                        val gcy = y + s / 2f
                                        val gr = s * 0.28f
                                        goldPath.rewind()
                                        goldPath.moveTo(gcx, gcy - gr)
                                        goldPath.lineTo(gcx + gr, gcy)
                                        goldPath.lineTo(gcx, gcy + gr)
                                        goldPath.lineTo(gcx - gr, gcy)
                                        goldPath.close()
                                        drawPath(goldPath, color = Color(0xFFFFEA00))
                                        drawPath(goldPath, color = Color.White, style = Stroke(width = 1.8f))
                                    }
                                }
                            }
                        }
                    }
                }

                if (state.isClearing) {
                    for (r in state.clearingRows) {
                        if (r !in 0 until TETRIS_ROWS) continue
                        for (c in 0 until TETRIS_COLS) {
                            val lockedColor = state.board[r * TETRIS_COLS + c] ?: continue
                            val x = left + c * cell + gap / 2f
                            val y = top + r * cell + gap / 2f
                            val s = cell - gap
                            val alpha = (1f - clearProgress).coerceIn(0f, 1f)
                            val scale = 1f - clearProgress * 0.35f
                            val ds = s * scale
                            drawTetrisCell(
                                x = x + (s - ds) / 2f,
                                y = y + (s - ds) / 2f,
                                size = ds,
                                color = lockedColor,
                                palette = palette,
                                alpha = alpha,
                                highlight = true
                            )
                            if (palette.areEffectsEnabled && (c + r) % 2 == 0) {
                                drawShockwaveBurst(
                                    center = Offset(x + s / 2f, y + s / 2f),
                                    baseRadius = s * 0.62f,
                                    color = palette.tileStyle(lockedColor).top,
                                    progress = clearProgress,
                                    shardCount = palette.powerProfile.shards,
                                    isRetro = palette.isRetro
                                )
                            }
                        }
                    }
                }

                if (!state.isClearing && !state.isGameOver) {
                    val ghostStyle = palette.tileStyle(state.active.type.color)

                    if (ghostY > state.active.y) {
                        for ((gx, gy) in ghostCells) {
                            if (gy !in 0 until TETRIS_ROWS || gx !in 0 until TETRIS_COLS) continue
                            val x = left + gx * cell + gap / 2f
                            val y = top + gy * cell + gap / 2f
                            val s = cell - gap
                            drawRoundRect(
                                color = ghostStyle.top.copy(alpha = if (palette.isHighContrast) 0.25f else 0.20f),
                                topLeft = Offset(x, y),
                                size = Size(s, s),
                                cornerRadius = wellCorner
                            )
                            drawRoundRect(
                                color = ghostStyle.top.copy(alpha = if (palette.isHighContrast) 0.95f else 0.70f),
                                topLeft = Offset(x, y),
                                size = Size(s, s),
                                cornerRadius = wellCorner,
                                style = Stroke(width = if (palette.isHighContrast) 2.2f else 1.8f)
                            )
                        }
                    }

                    // Hard-drop speed streak trail
                    val trail = state.dropTrail
                    if (trail != null && palette.areEffectsEnabled) {
                        val tp = ((frameTimeNanos - trail.startTimeNanos) / GameAnimation.nanos(220).toFloat()).coerceIn(0f, 1f)
                        if (tp < 1f) {
                            val tAlpha = (1f - tp) * (1f - tp) * 0.32f
                            val stCol = palette.tileStyle(trail.color).top
                            val dyCells = (trail.toY - trail.fromY).coerceAtLeast(1)
                            for ((tx, ty) in trail.cells) {
                                if (tx !in 0 until TETRIS_COLS) continue
                                val streakTop = top + ty.coerceAtLeast(0) * cell
                                val streakH = dyCells * cell
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, stCol.copy(alpha = tAlpha)),
                                        startY = streakTop,
                                        endY = streakTop + streakH
                                    ),
                                    topLeft = Offset(left + tx * cell + gap / 2f, streakTop),
                                    size = Size(cell - gap, streakH)
                                )
                            }
                        }
                    }

                    // Active piece rendered at silky interpolated (visualX, visualY)!
                    val offsetX = visualX - state.active.x
                    val offsetY = visualY - state.active.y
                    for ((ax, ay) in activeCells) {
                        val drawY = ay + offsetY
                        val drawX = ax + offsetX
                        if (drawY < -0.7f || drawY >= TETRIS_ROWS || drawX < -0.5f || drawX >= TETRIS_COLS) continue
                        val x = left + drawX * cell + gap / 2f
                        val y = top + drawY * cell + gap / 2f
                        val s = cell - gap
                        drawTetrisCell(
                            x = x,
                            y = y,
                            size = s,
                            color = state.active.type.color,
                            palette = palette,
                            alpha = 1f,
                            highlight = false
                        )
                    }
                }

                val popText = state.lastClearBonusText
                if (palette.areEffectsEnabled && popText != null && state.lastClearPopupNanos > 0L) {
                    val pt = ((frameTimeNanos - state.lastClearPopupNanos) / GameAnimation.nanos(600).toFloat()).coerceIn(0f, 1f)
                    if (pt < 1f) {
                        val py = (top + state.lastClearPopupRow * cell).coerceIn(top + cell * 2f, top + boardH - cell * 2f)
                        drawFloatingScorePopup(
                            center = Offset(left + boardW * 0.5f, py),
                            text = popText,
                            fillColor = Color(0xFFFFEE58),
                            outlineColor = palette.comicInk,
                            progress = pt,
                            baseTextSizePx = cell * 1.05f,
                            textPaint = popupPaint
                        )
                    }
                }
            }

            if (state.isPaused && !state.isGameOver) {
                val pauseShape = palette.shape(22.dp)
                Column(
                    modifier = Modifier
                        .clip(pauseShape)
                        .background(palette.surface.copy(alpha = 0.96f))
                        .border(
                            width = if (palette.isHighContrast) 2.5.dp else 1.5.dp,
                            color = palette.border,
                            shape = pauseShape
                        )
                        .padding(horizontal = 22.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ChillMascotImage(pose = MascotPose.PAUSE, size = 122.dp)
                    Text(
                        text = tr("Разомнём лапы?", "Time to stretch our paws?"),
                        color = palette.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    TactilePrimaryButton(
                        text = tr("▶ Продолжить", "▶ Resume"),
                        onClick = vm::togglePause,
                        modifier = Modifier.widthIn(min = 148.dp)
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

            val nearTop = !isDuel && state.mode == TetrisMode.CLASSIC && !state.isPaused &&
                !state.isClearing && !state.isGameOver && state.slowMoSecondsLeft <= 0 &&
                remember(state.board) { (0 until TETRIS_COLS * 4).any { state.board[it] != null } }
            val heightHint = if (nearTop) tr("Мало места сверху", "Low headroom") else null
            val ttBoosters = listOf(
                StudioBoosterSpec(
                    icon = BoosterIcon.BRIX_ROWS,
                    title = tr("Нижние ряды", "Clear bottom rows"),
                    count = state.burnRowsCount,
                    price = StarEconomy.CONTROL,
                    enabled = !state.isPaused && !state.isGameOver && !state.isClearing,
                    onClick = { vm.burnBottomRowsBooster(hubVm) }
                ),
                StudioBoosterSpec(
                    icon = BoosterIcon.BRIX_SLOW,
                    title = tr("Медленное падение", "Slow fall"),
                    count = state.slowMoCount,
                    price = StarEconomy.UTILITY,
                    active = state.slowMoSecondsLeft > 0,
                    enabled = !state.isPaused && !state.isGameOver && state.slowMoSecondsLeft == 0,
                    badgeOverride = if (state.slowMoSecondsLeft > 0) "${state.slowMoSecondsLeft}s" else null,
                    onClick = { vm.activateSlowMoBooster(hubVm) }
                ),
                StudioBoosterSpec(
                    icon = BoosterIcon.BRIX_I,
                    title = tr("Фигура I", "I-piece"),
                    count = state.iBarCount,
                    price = StarEconomy.TACTICAL,
                    enabled = !state.isPaused && !state.isGameOver && !state.isClearing && state.active.type != TetrominoType.I,
                    onClick = { vm.swapToIBarBooster(hubVm) }
                )
            )

            if (layoutInfo.isLandscapeSplit) {
                // --- 3-ZONE ERGONOMIC TABLET LANDSCAPE ARCADE COCKPIT (ZERO SCROLL DOWN TO 340dp) ---
                val sidePanelW = (maxWidth.value * 0.25f).coerceIn(196f, 272f).dp
                val compactHeight = maxHeight.value < 620f
                val ultraCompactH = maxHeight.value < 460f
                val keycapH = if (maxHeight < 340.dp) 36.dp else if (ultraCompactH) 42.dp else 52.dp
                val previewBox = if (ultraCompactH) 42.dp else if (compactHeight) 54.dp else 64.dp
                val btnSz = if (ultraCompactH) 38.dp else 46.dp

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(
                            horizontal = if (ultraCompactH) 12.dp else 22.dp,
                            vertical = if (ultraCompactH) 8.dp else 14.dp
                        ),
                    horizontalArrangement = Arrangement.spacedBy(if (ultraCompactH) 10.dp else 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // LEFT PANEL: Navigation, Score/Best, and Left-Thumb D-Pad
                    TabletSidebarPanel(width = sidePanelW, compact = ultraCompactH) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (ultraCompactH) 6.dp else 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SharedIconButton(label = "←", buttonSize = btnSz) {
                                    if (isDuel) { onExitToHub() } else { vm.pauseAndSave(); inModeMenu = true }
                                }
                                SharedIconButton(
                                    label = if (state.isPaused) "▶" else "⏸",
                                    enabled = !state.isGameOver,
                                    buttonSize = btnSz,
                                    onClick = vm::togglePause
                                )
                                SharedIconButton(label = "⚙️", buttonSize = btnSz, onClick = { showSettings = true })
                            }

                            TabletDualStatCard(
                                leftLabel = tr("Счёт", "Score"),
                                leftValue = "${state.score}",
                                rightLabel = tr("Рекорд", "Best"),
                                rightValue = "${state.bestScore}",
                                compact = ultraCompactH
                            )

                            if (!compactHeight) {
                                if (state.statusBanner != null || nearTop) {
                                    TabletStatusBox(
                                        text = state.statusBanner ?: heightHint.orEmpty(),
                                        accent = true,
                                        modifier = Modifier.height(66.dp)
                                    )
                                } else {
                                    TabletDualStatCard(
                                        leftLabel = tr("Уровень", "Level"),
                                        leftValue = "${state.level}",
                                        rightLabel = tr("Линии", "Lines"),
                                        rightValue = "${state.lines}",
                                        modifier = Modifier.height(66.dp)
                                    )
                                }
                            }
                        }

                        if (foxDock.side > 0.dp) {
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Spacer(foxDock.space(Modifier.size(foxDock.side)))
                            }
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (ultraCompactH) 6.dp else 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RepeatableKeycapButton(
                                    label = "◀",
                                    enabled = !state.isPaused && !state.isGameOver,
                                    buttonHeight = keycapH,
                                    modifier = Modifier.weight(1f),
                                    onTrigger = { latestVm.moveHorizontal(-1, latestHubVm) }
                                )
                                RepeatableKeycapButton(
                                    label = "▶",
                                    enabled = !state.isPaused && !state.isGameOver,
                                    buttonHeight = keycapH,
                                    modifier = Modifier.weight(1f),
                                    onTrigger = { latestVm.moveHorizontal(1, latestHubVm) }
                                )
                            }
                            RepeatableKeycapButton(
                                label = if (ultraCompactH) tr("▼ Вниз", "▼ Down") else tr("▼  Ускорить", "▼  Soft Drop"),
                                enabled = !state.isPaused && !state.isGameOver,
                                repeatMs = 62L,
                                buttonHeight = keycapH,
                                modifier = Modifier.fillMaxWidth(),
                                onTrigger = { latestVm.softDrop(latestHubVm, userInitiated = true) }
                            )
                        }
                    }

                    // CENTER: Tall crisp 10x20 tactile Tetris well
                    tetrisBoardBox(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    // RIGHT PANEL: Next & Hold Previews + Right-Thumb Rotate & Hard Drop
                    TabletSidebarPanel(width = sidePanelW, compact = ultraCompactH) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (ultraCompactH) 6.dp else 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TetrominoPreviewCard(
                                    title = tr("Далее", "Next"),
                                    pieceType = state.nextType,
                                    dimmed = false,
                                    previewBoxDp = previewBox,
                                    onClick = null,
                                    modifier = Modifier.weight(1f)
                                )
                                TetrominoPreviewCard(
                                    title = tr("Запас", "Hold"),
                                    pieceType = state.holdType,
                                    dimmed = state.holdUsedThisTurn,
                                    previewBoxDp = previewBox,
                                    onClick = { vm.holdActivePiece(hubVm) },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (compactHeight) {
                                Text(
                                    text = tr("Ур.${state.level} • Линии: ${state.lines}", "Lv.${state.level} • Lines: ${state.lines}"),
                                    color = palette.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                com.chill.box.core.CompactBrixBoosters(ttBoosters)
                            } else {
                                StudioBoosterDock(
                                    boosters = ttBoosters,
                                    compact = true,
                                    ultraCompact = false
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (ultraCompactH) 6.dp else 8.dp)
                        ) {
                            TapKeycapButton(
                                label = tr("↻  Поворот", "↻  Rotate"),
                                accent = true,
                                enabled = !state.isPaused && !state.isGameOver,
                                buttonHeight = keycapH,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { vm.rotateClockwise(hubVm) }
                            )
                            TapKeycapButton(
                                label = tr("⤓  Сброс", "⤓  Drop"),
                                accent = false,
                                enabled = !state.isPaused && !state.isGameOver,
                                buttonHeight = keycapH,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { vm.hardDrop(hubVm) }
                            )
                        }
                    }
                }
            } else {
                // --- PORTRAIT MODE (PHONE & TABLET PORTRAIT) ---
                val maxContentW = if (isTablet) 640.dp else 560.dp
                val sideColW = if (isTablet) 122.dp else 88.dp
                val compactPort = maxHeight.value < 680f
                val portPreviewBox = if (compactPort) 48.dp else 60.dp

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = if (isTablet) 20.dp else 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StudioGameTopBar(
                        title = state.mode.title,
                        iconType = if (state.mode == TetrisMode.DIG_GOLD) ChillIconType.GEM else ChillIconType.TETRIS_BRICK,
                        onBack = {
                            if (isDuel) { onExitToHub() } else { vm.pauseAndSave(); inModeMenu = true }
                        },
                        onOpenSettings = { showSettings = true },
                        actionIconLabel = if (state.isPaused) "▶" else "⏸",
                        actionEnabled = !state.isGameOver,
                        onActionClick = vm::togglePause,
                        modifier = Modifier.widthIn(max = maxContentW)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    StudioStatStrip(
                        leftLabel = if (state.mode == TetrisMode.DIG_GOLD) tr("УРОВЕНЬ", "LEVEL") else tr("СЧЁТ", "SCORE"),
                        leftValue = if (state.mode == TetrisMode.DIG_GOLD) state.digLevel else state.score,
                        midLabel = if (state.mode == TetrisMode.DIG_GOLD) tr("ЗОЛОТО", "GOLD") else tr("РЕКОРД", "BEST"),
                        midValue = if (state.mode == TetrisMode.DIG_GOLD) state.goldCells.size else state.bestScore,
                        midIcon = if (state.mode == TetrisMode.DIG_GOLD) ChillIconType.GEM else ChillIconType.TROPHY,
                        stars = stars,
                        modifier = Modifier.widthIn(max = maxContentW)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    if (isDuel) {
                        DuelOpponentHudBar(duel = duelState, goalHint = tr("2+ л. = атака!", "2+ L = attack!"), modifier = Modifier.widthIn(max = maxContentW).padding(bottom = 3.dp))
                    }
                    StudioStatusBannerSlot(
                        text = state.statusBanner ?: heightHint ?: if (state.isPaused) {
                            tr("Пауза • Жми «Продолжить»", "Paused • Tap Resume to play")
                        } else if (state.slowMoSecondsLeft > 0) {
                            tr("❄️ Замедление: ${state.slowMoSecondsLeft}с", "❄️ Slow-Mo: ${state.slowMoSecondsLeft}s")
                        } else {
                            tr("Уровень ${state.level} • Линии: ${state.lines}", "Level ${state.level} • Lines: ${state.lines}")
                        },
                        accent = nearTop || state.statusBanner != null || state.isPaused || state.slowMoSecondsLeft > 0,
                        allowWrap = hubSettings.isMascotWidgetVisible,
                        modifier = foxDock.space(Modifier.widthIn(max = maxContentW).fillMaxWidth())
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier
                            .widthIn(max = maxContentW)
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(if (isTablet) 14.dp else 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        tetrisBoardBox(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )

                        Column(
                            modifier = Modifier
                                .width(sideColW)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            TetrominoPreviewCard(
                                title = tr("Далее", "Next"),
                                pieceType = state.nextType,
                                dimmed = false,
                                previewBoxDp = portPreviewBox,
                                onClick = null
                            )

                            TetrominoPreviewCard(
                                title = tr("Запас", "Hold"),
                                pieceType = state.holdType,
                                dimmed = state.holdUsedThisTurn,
                                previewBoxDp = portPreviewBox,
                                onClick = { vm.holdActivePiece(hubVm) }
                            )

                            TetrisStatCard(
                                level = state.level,
                                lines = state.lines
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    StudioBoosterDock(
                        boosters = ttBoosters,
                        compact = true,
                        ultraCompact = compactPort,
                        modifier = Modifier.widthIn(max = maxContentW)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier
                            .widthIn(max = maxContentW)
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RepeatableKeycapButton(
                            label = "◀",
                            enabled = !state.isPaused && !state.isGameOver,
                            modifier = Modifier.weight(1f),
                            onTrigger = { latestVm.moveHorizontal(-1, latestHubVm) }
                        )
                        RepeatableKeycapButton(
                            label = "▼",
                            enabled = !state.isPaused && !state.isGameOver,
                            repeatMs = 62L,
                            modifier = Modifier.weight(1f),
                            onTrigger = { latestVm.softDrop(latestHubVm, userInitiated = true) }
                        )
                        RepeatableKeycapButton(
                            label = "▶",
                            enabled = !state.isPaused && !state.isGameOver,
                            modifier = Modifier.weight(1f),
                            onTrigger = { latestVm.moveHorizontal(1, latestHubVm) }
                        )
                        TapKeycapButton(
                            label = "↻",
                            accent = true,
                            enabled = !state.isPaused && !state.isGameOver,
                            modifier = Modifier.weight(1.1f),
                            onClick = { vm.rotateClockwise(hubVm) }
                        )
                        TapKeycapButton(
                            label = "⤓",
                            accent = false,
                            enabled = !state.isPaused && !state.isGameOver,
                            modifier = Modifier.weight(1f),
                            onClick = { vm.hardDrop(hubVm) }
                        )
                    }
                }
            }

            if (hubSettings.isMascotWidgetVisible && !showSettings && !showAbout && !showTutorial &&
                (!isDuel || duelState.phase == DuelPhase.PLAYING) &&
                !state.isLevelCompleted && !state.isGameOver && !state.isPaused
            ) {
                GameFoxy(hubVm, HubGame.TETRIS, dock = foxDock)
            }

            VictoryConfettiOverlay(active = state.isLevelCompleted)
            if (state.isLevelCompleted && !isDuel) {
                AlertDialog(
                    onDismissRequest = {},
                    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
                    modifier = TabletDialogModifier(),
                    containerColor = palette.surface,
                    titleContentColor = palette.textPrimary,
                    textContentColor = palette.textPrimary,
                    shape = palette.shape(28.dp),
                    title = { MascotDialogTitle(pose = MascotPose.NEXT_LEVEL, title = tr("Уровень ${state.digLevel} позади!", "Level ${state.digLevel} cleared!"), subtitle = tr("Золото наше!", "We struck gold!"), mascotSize = 78.dp) },
                    text = { Text(tr("Все золотые блоки у нас! Я пересчитал дважды. За первое прохождение +${StarEconomy.campaign(StarEconomy.TETRIS_DIG, state.digLevel)} ⭐.", "That’s every gold block! I counted twice. +${StarEconomy.campaign(StarEconomy.TETRIS_DIG, state.digLevel)} ⭐ on the first clear."), fontSize = 16.sp) },
                    confirmButton = {
                        TactilePrimaryButton(
                            text = tr("Уровень ${state.digLevel + 1}", "Level ${state.digLevel + 1}"),
                            onClick = vm::nextDigLevel,
                            modifier = Modifier.widthIn(min = 148.dp)
                        )
                    }
                )
            }

            if (state.isGameOver && !isDuel) {
                GameDeadlockDialog(
                    title = DEADLOCK_TITLE,
                    subtitle = tr("Классно поиграли!", "That was a good run!"),
                    message = tr(
                        "Счёт: ${state.score} • Рекорд: ${state.bestScore} • Линии: ${state.lines}.\nМожно вернуться и выбрать бустер, начать заново или выйти из игры.",
                        "Score: ${state.score} • Best: ${state.bestScore} • Lines: ${state.lines}.\nReturn to pick a booster, restart, or exit the game."
                    ),
                    onUseBooster = vm::dismissGameOverForBooster,
                    onRestart = { vm.startNewGame() },
                    onExitGame = { vm.pauseAndSave(); inModeMenu = true }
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
                        vm.pauseAndSave()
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
                    game = HubGame.TETRIS,
                    initialDontShowAgain = !hubVm.shouldShowTutorial(HubGame.TETRIS),
                    onDismiss = { dontShowAgain ->
                        hubVm.setTutorialHidden(HubGame.TETRIS, dontShowAgain)
                        showTutorial = false
                    }
                )
            }
        }
    }
}

@Composable
private fun TetrominoPreviewCard(
    title: String,
    pieceType: TetrominoType?,
    dimmed: Boolean,
    previewBoxDp: Dp = 64.dp,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = LocalAppPalette.current
    val alpha = if (dimmed) 0.50f else 1f
    val borderCol = if (onClick != null && !dimmed) palette.accentSage else palette.border

    Volumetric3DSurface(
        modifier = modifier.fillMaxWidth(),
        faceTop = palette.surfaceTop,
        faceBottom = palette.surface,
        lipColor = if (onClick != null && !dimmed) palette.accentSageLip else palette.surfaceLip,
        borderColor = borderCol,
        cornerDp = 18.dp,
        depthDp = if (onClick != null) 5.dp else 4.dp,
        showSpecular = onClick != null,
        contentPadding = PaddingValues(
            horizontal = if (previewBoxDp < 50.dp) 4.dp else 7.dp,
            vertical = if (previewBoxDp < 50.dp) 5.dp else 7.dp
        ),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                color = palette.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .size(previewBoxDp)
                    .clip(palette.shape(12.dp))
                    .background(palette.recessedFill),
                contentAlignment = Alignment.Center
            ) {
                if (pieceType != null) {
                    Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                        val cells = pieceType.rotations.first()
                        val minX = cells.minOf { it.first }
                        val maxX = cells.maxOf { it.first }
                        val minY = cells.minOf { it.second }
                        val maxY = cells.maxOf { it.second }
                        val cols = (maxX - minX + 1).coerceAtLeast(1)
                        val rows = (maxY - minY + 1).coerceAtLeast(1)
                        val cs = minOf(size.width / maxOf(cols, 3), size.height / maxOf(rows, 3))
                        val pw = cols * cs
                        val ph = rows * cs
                        val ox = (size.width - pw) / 2f
                        val oy = (size.height - ph) / 2f
                        val gap = (cs * 0.12f).coerceAtLeast(1.5f)
                        for ((cx, cy) in cells) {
                            drawTetrisCell(
                                x = ox + (cx - minX) * cs + gap / 2f,
                                y = oy + (cy - minY) * cs + gap / 2f,
                                size = cs - gap,
                                color = pieceType.color,
                                palette = palette,
                                alpha = alpha,
                                highlight = false
                            )
                        }
                    }
                } else {
                    Text(
                        text = tr("Тап", "Tap"),
                        color = palette.textSecondary.copy(alpha = 0.70f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun TetrisStatCard(level: Int, lines: Int) {
    val palette = LocalAppPalette.current
    Volumetric3DSurface(
        modifier = Modifier.fillMaxWidth(),
        faceTop = palette.surfaceTop,
        faceBottom = palette.surface,
        lipColor = palette.surfaceLip,
        borderColor = palette.border,
        cornerDp = 18.dp,
        depthDp = 4.5.dp,
        showSpecular = false,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 9.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(tr("Уровень", "Level"), color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("$level", color = palette.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(modifier = Modifier.height(2.dp))
            Text(tr("Линии", "Lines"), color = palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Text("$lines", color = palette.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun RepeatableKeycapButton(
    label: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    repeatMs: Long = 90L,
    buttonHeight: Dp = 52.dp,
    onTrigger: () -> Unit
) {
    val palette = LocalAppPalette.current
    val alpha = if (enabled) 1f else 0.45f
    val scope = rememberCoroutineScope()
    val latestTrigger by rememberUpdatedState(onTrigger)
    val latestEnabled by rememberUpdatedState(enabled)
    var isHeld by remember { mutableStateOf(false) }

    Volumetric3DSurface(
        modifier = modifier
            .height(buttonHeight)
            .pointerInput(repeatMs) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!latestEnabled) return@awaitEachGesture
                    isHeld = true
                    latestTrigger()
                    val repeatJob = scope.launch {
                        delay(190L)
                        while (true) {
                            latestTrigger()
                            delay(repeatMs)
                        }
                    }
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!ch.pressed) break
                        }
                    } finally {
                        isHeld = false
                        repeatJob.cancel()
                    }
                }
            },
        faceTop = palette.surfaceTop,
        faceBottom = palette.surface,
        lipColor = palette.surfaceLip,
        borderColor = palette.border,
        cornerDp = 16.dp,
        depthDp = 6.dp,
        enabled = enabled,
        externalPressed = isHeld
    ) {
        Text(
            text = label,
            color = palette.textPrimary.copy(alpha = alpha),
            fontSize = if (label.length > 2) 15.sp else 21.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

@Composable
private fun TapKeycapButton(
    label: String,
    accent: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    buttonHeight: Dp = 52.dp,
    onClick: () -> Unit
) {
    val palette = LocalAppPalette.current
    val alpha = if (enabled) 1f else 0.45f
    val topBg = if (accent) {
        if (palette.isHighContrast) palette.accentSage else brightenForCap(palette.accentSage, 0.16f)
    } else {
        palette.surfaceTop
    }
    val botBg = if (accent) {
        if (palette.isHighContrast) palette.accentSage else darkenForLip(palette.accentSage, 0.08f)
    } else {
        palette.surface
    }
    val lipBg = if (accent) palette.accentSageLip else palette.surfaceLip
    val fg = if (accent) palette.onAccent else palette.textPrimary
    val borderCol = if (accent && !palette.isHighContrast && !palette.isRetro) palette.comicInk else palette.border

    Volumetric3DSurface(
        modifier = modifier.height(buttonHeight),
        faceTop = topBg,
        faceBottom = botBg,
        lipColor = lipBg,
        borderColor = borderCol,
        cornerDp = 16.dp,
        depthDp = 6.dp,
        enabled = enabled,
        isAccentFace = accent,
        onClick = onClick
    ) {
        Text(
            text = label,
            color = fg.copy(alpha = alpha),
            fontSize = if (label.length > 2) 16.sp else 22.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
    }
}

private fun DrawScope.drawTetrisCell(
    x: Float,
    y: Float,
    size: Float,
    color: TileColor,
    palette: AppPalette,
    alpha: Float,
    highlight: Boolean
) {
    drawGameTile(
        x = x,
        y = y,
        side = size,
        style = palette.tileStyle(color),
        palette = palette,
        alpha = alpha,
        highlight = highlight
    )
}

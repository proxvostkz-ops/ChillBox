package com.chill.box.games.blockblast

import com.chill.box.core.GameAnimation

import com.chill.box.core.StarEconomy

import android.app.Application
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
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
import com.chill.box.core.CampaignDifficulty
import com.chill.box.core.cachedBoard
import com.chill.box.core.rememberBoardLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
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
import com.chill.box.core.StudioStatusBannerSlot
import com.chill.box.core.StudioStatStrip
import com.chill.box.core.StudioGameTopBar
import com.chill.box.core.VictoryConfettiOverlay
import com.chill.box.core.StudioModeMenuScreen
import com.chill.box.core.StudioModeCardSpec
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import com.chill.box.core.BoosterIcon
import com.chill.box.core.StudioBoosterSpec
import com.chill.box.core.StudioBoosterDock
import com.chill.box.core.ChillIconType
import com.chill.box.core.CampaignDialogEvent
import com.chill.box.core.CampaignDialogHost
import com.chill.box.core.GameDeadlockDialog
import com.chill.box.core.GameBackMenuDialog
import com.chill.box.core.CampaignProgressStore
import com.chill.box.core.CampaignTrack
import com.chill.box.core.MascotDialogTitle
import com.chill.box.core.MascotPose
import androidx.compose.ui.graphics.Color
import android.graphics.Paint
import com.chill.box.core.SharedIconButton
import com.chill.box.core.SharedSettingsDialog
import com.chill.box.core.TactileBackground
import com.chill.box.core.TactilePrimaryButton
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.window.DialogProperties
import com.chill.box.core.TabletDialogModifier
import com.chill.box.core.TabletDualStatCard
import com.chill.box.core.TabletStatusBox
import com.chill.box.core.computeWindowLayout
import com.chill.box.core.drawShockwaveBurst
import com.chill.box.core.drawStyledBoardFrame
import com.chill.box.core.ChillMotion
import com.chill.box.core.DEADLOCK_TITLE
import com.chill.box.core.DuelOpponentHudBar
import com.chill.box.core.TileColor
import com.chill.box.core.t
import com.chill.box.core.tr
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

private const val GRID_SIZE = 8

enum class BlockBlastMode(val prefPrefix: String, val titleRu: String, val titleEn: String) {
    CLASSIC("", "Блоки 8×8", "Blocks 8×8"),
    DIG_GEMS("dig_", "Блоки • Раскопки", "Blocks • Dig");
    val title: String get() = t(titleRu, titleEn)
}

enum class BlockBooster { HAMMER_3X3, REFRESH_TRAY, ZAP_ROW }

data class BlockPiece(
    val shapeId: Int,
    val cells: List<Pair<Int, Int>>, // (col, row) normalized to min 0,0
    val color: TileColor
) {
    val cols: Int get() = (cells.maxOfOrNull { it.first } ?: 0) + 1
    val rows: Int get() = (cells.maxOfOrNull { it.second } ?: 0) + 1
}

data class ClearingBlockFx(
    val id: Long,
    val col: Int,
    val row: Int,
    val color: TileColor,
    val startTimeNanos: Long,
    val durationNanos: Long = GameAnimation.nanos(280)
)

private data class BlockUndoSnapshot(
    val board: List<TileColor?>,
    val gemCells: Set<Int>,
    val tray: List<BlockPiece?>,
    val score: Int,
    val comboStreak: Int
)

private data class ReturningBlockPiece(
    val slotIndex: Int,
    val piece: BlockPiece,
    val fromPos: Offset,
    val toPos: Offset,
    val startTimeNanos: Long,
    val durationNanos: Long = GameAnimation.nanos(200)
)

data class BlockBlastUiState(
    val mode: BlockBlastMode = BlockBlastMode.CLASSIC,
    val classicBestScore: Int = 0,
    val classicCurrentScore: Int = 0,
    val digLevel: Int = 1,
    val menuDigLevel: Int = 1,
    val gemCells: Set<Int> = emptySet(),
    val isLevelCompleted: Boolean = false,
    val board: List<TileColor?> = List(GRID_SIZE * GRID_SIZE) { null },
    val tray: List<BlockPiece?> = listOf(null, null, null),
    val score: Int = 0,
    val bestScore: Int = 0,
    val comboStreak: Int = 0,
    val canUndo: Boolean = false,
    val isGameOver: Boolean = false,
    val isTrueDeadlock: Boolean = false,
    val clearingFx: List<ClearingBlockFx> = emptyList(),
    val lastClearGain: Int = 0,
    val lastClearStartNanos: Long = 0L,
    val traySpawnNanos: Long = 0L,
    val lastPlacedCells: Set<Pair<Int, Int>> = emptySet(),
    val lastPlaceNanos: Long = 0L,
    val hammerCount: Int = 3,
    val refreshCount: Int = 3,
    val zapRowCount: Int = 3,
    val activeBooster: BlockBooster? = null,
    val statusBanner: String? = null,
    val campaignDialog: CampaignDialogEvent? = null,
    val nextCampaignLevel: Int? = null,
    val pendingCampaignEvent: CampaignDialogEvent? = null,
    val inSkippedCleanup: Boolean = false
)

private object BlockShapes {
    val all: List<List<Pair<Int, Int>>> = listOf(
        listOf(0 to 0),                                           // 0: 1x1
        listOf(0 to 0, 1 to 0),                                   // 1: 2x1
        listOf(0 to 0, 0 to 1),                                   // 2: 1x2
        listOf(0 to 0, 1 to 0, 2 to 0),                           // 3: 3x1
        listOf(0 to 0, 0 to 1, 0 to 2),                           // 4: 1x3
        listOf(0 to 0, 1 to 0, 2 to 0, 3 to 0),                   // 5: 4x1
        listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3),                   // 6: 1x4
        listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1),                   // 7: 2x2
        listOf(0 to 0, 1 to 0, 0 to 1),                           // 8: small L1
        listOf(0 to 0, 1 to 0, 1 to 1),                           // 9: small L2
        listOf(0 to 0, 0 to 1, 1 to 1),                           // 10: small L3
        listOf(1 to 0, 0 to 1, 1 to 1),                           // 11: small L4
        listOf(0 to 0, 0 to 1, 0 to 2, 1 to 2),                   // 12: L1
        listOf(1 to 0, 1 to 1, 1 to 2, 0 to 2),                   // 13: L2
        listOf(0 to 0, 1 to 0, 2 to 0, 0 to 1),                   // 14: L3
        listOf(0 to 0, 1 to 0, 2 to 0, 2 to 1),                   // 15: L4
        listOf(0 to 0, 1 to 0, 2 to 0, 1 to 1),                   // 16: T down
        listOf(1 to 0, 0 to 1, 1 to 1, 2 to 1),                   // 17: T up
        listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1),                   // 18: Z1
        listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1),                   // 19: Z2
        listOf(0 to 0, 1 to 0, 2 to 0, 0 to 1, 1 to 1, 2 to 1),   // 20: 3x2
        listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1, 0 to 2, 1 to 2),   // 21: 2x3
        listOf(                                                   // 22: 3x3
            0 to 0, 1 to 0, 2 to 0,
            0 to 1, 1 to 1, 2 to 1,
            0 to 2, 1 to 2, 2 to 2
        )
    )

    fun create(shapeId: Int, color: TileColor): BlockPiece {
        val safeId = shapeId.coerceIn(0, all.lastIndex)
        return BlockPiece(safeId, all[safeId], color)
    }

    fun randomPiece(preferCompact: Boolean, colorOverride: TileColor? = null, rng: Random = Random): BlockPiece {
        val poolSize = if (preferCompact) 18 else all.size
        val id = rng.nextInt(poolSize)
        val color = colorOverride ?: TileColor.entries[rng.nextInt(TileColor.entries.size)]
        return create(id, color)
    }
}

class BlockBlastViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("chillbox_blockblast", Context.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(BlockBlastUiState())
    val uiState: StateFlow<BlockBlastUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<BlockUndoSnapshot>()
    private var nextFxId = 1L
    private var duelRng: Random? = null
    private val digCampaign = CampaignProgressStore(prefs, CampaignTrack.BLOCK_BLAST_DIG)
    private var attemptFailRecorded = false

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

    fun selectMode(mode: BlockBlastMode) {
        duelRng = null
        undoStack.clear()
        if (!restoreSession(mode)) {
            if (mode == BlockBlastMode.DIG_GEMS) {
                startDigLevel(prefs.getInt("dig_level", 1).coerceIn(1, digCampaign.totalLevels()))
            } else {
                startNewGame(BlockBlastMode.CLASSIC)
            }
        }
        if (mode == BlockBlastMode.DIG_GEMS) {
            val openEv = digCampaign.onModeOpened(_uiState.value.digLevel)
            val snap = digCampaign.read()
            _uiState.update {
                it.copy(
                    campaignDialog = openEv,
                    inSkippedCleanup = snap.inSkippedCleanup
                )
            }
        }
    }

    fun startDigLevel(level: Int) {
        undoStack.clear()
        attemptFailRecorded = false
        val lvl = level.coerceIn(1, digCampaign.totalLevels())
        val rng = Random(63113 + lvl * 31)
        val (board, gems) = generateDigBoard(lvl, rng)
        _uiState.value = BlockBlastUiState(
            mode = BlockBlastMode.DIG_GEMS,
            classicBestScore = prefs.getInt("best_score", 0),
            classicCurrentScore = prefs.getInt("score", 0),
            digLevel = lvl,
            menuDigLevel = lvl,
            gemCells = gems,
            isLevelCompleted = false,
            board = board,
            tray = generateFairTray(board, rng, guide = lvl <= 25),
            score = 0,
            bestScore = prefs.getInt("dig_best_score", 0),
            comboStreak = 0,
            canUndo = false,
            isGameOver = false,
            isTrueDeadlock = false,
            clearingFx = emptyList(),
            traySpawnNanos = System.nanoTime(),
            lastPlacedCells = emptySet(),
            lastPlaceNanos = 0L,
            hammerCount = prefs.getInt("b_hammer", _uiState.value.hammerCount.coerceAtLeast(3)),
            refreshCount = prefs.getInt("b_refresh", _uiState.value.refreshCount.coerceAtLeast(3)),
            zapRowCount = prefs.getInt("b_zap", _uiState.value.zapRowCount.coerceAtLeast(3)),
            activeBooster = null,
            statusBanner = null,
            campaignDialog = null,
            nextCampaignLevel = null,
            pendingCampaignEvent = null,
            inSkippedCleanup = digCampaign.read().inSkippedCleanup
        )
        saveSession()
    }

    fun nextDigLevel() {
        val st = _uiState.value
        val pendingEv = st.pendingCampaignEvent
        if (pendingEv != null) {
            _uiState.update {
                it.copy(
                    isLevelCompleted = false,
                    pendingCampaignEvent = null,
                    campaignDialog = pendingEv
                )
            }
            return
        }
        val target = st.nextCampaignLevel ?: (st.digLevel + 1).coerceAtMost(digCampaign.totalLevels())
        startDigLevel(target)
    }

    fun acceptDigSkip() {
        val curLvl = _uiState.value.digLevel
        val (nextLvl, revealEv) = digCampaign.acceptSkipLevel(curLvl)
        if (revealEv != null) {
            _uiState.update {
                it.copy(
                    isGameOver = false,
                    campaignDialog = revealEv,
                    inSkippedCleanup = true
                )
            }
            prefs.edit().putInt("dig_level", nextLvl).putString("dig_gems", "").apply()
            refreshMenuStats()
        } else {
            startDigLevel(nextLvl)
        }
    }

    fun declineDigSkip() {
        val curLvl = _uiState.value.digLevel
        digCampaign.declineSkipOffer(curLvl)
        _uiState.update { it.copy(campaignDialog = null) }
        startDigLevel(curLvl)
    }

    fun startSkippedDigLevel(level: Int) {
        _uiState.update { it.copy(campaignDialog = null) }
        startDigLevel(level)
    }

    fun acceptNewDigLevels(resumeLevel: Int) {
        val target = resumeLevel.coerceIn(1, digCampaign.totalLevels())
        _uiState.update { it.copy(campaignDialog = null) }
        if (target != _uiState.value.digLevel || _uiState.value.isLevelCompleted) {
            startDigLevel(target)
        }
    }

    fun dismissGameOverForBooster() {
        _uiState.update { it.copy(isGameOver = false, isTrueDeadlock = false) }
        showTempBanner(t("⚡ Выбери бустер снизу!", "⚡ Pick a booster below!"))
    }

    fun replayDigFromStart() {
        digCampaign.resetForReplayFromLevel1()
        _uiState.update { it.copy(campaignDialog = null, pendingCampaignEvent = null, nextCampaignLevel = null) }
        startDigLevel(1)
    }

    fun startDuel(seed: Long) {
        undoStack.clear()
        val rng = Random(seed)
        duelRng = rng
        val emptyBoard = List<TileColor?>(GRID_SIZE * GRID_SIZE) { null }
        _uiState.value = BlockBlastUiState(
            mode = BlockBlastMode.CLASSIC,
            gemCells = emptySet(),
            isLevelCompleted = false,
            board = emptyBoard,
            tray = generateFairTray(emptyBoard, rng),
            score = 0,
            bestScore = prefs.getInt("best_score", 0),
            comboStreak = 0,
            canUndo = false,
            isGameOver = false,
            isTrueDeadlock = false,
            clearingFx = emptyList(),
            traySpawnNanos = System.nanoTime(),
            lastPlacedCells = emptySet(),
            lastPlaceNanos = 0L,
            hammerCount = 1,
            refreshCount = 1,
            zapRowCount = 1,
            activeBooster = null,
            statusBanner = null
        )
    }

    fun startNewGame(modeOverride: BlockBlastMode = _uiState.value.mode) {
        val wasDuel = duelRng != null
        duelRng = null
        if (modeOverride == BlockBlastMode.DIG_GEMS) {
            val st = _uiState.value
            if (!wasDuel && !st.isLevelCompleted && !attemptFailRecorded) {
                attemptFailRecorded = true
                val offer = digCampaign.recordFailedAttempt(st.digLevel)
                if (offer != null) {
                    _uiState.update { it.copy(campaignDialog = offer) }
                    return
                }
            }
            startDigLevel(st.digLevel)
            return
        }
        undoStack.clear()
        val best = prefs.getInt("best_score", 0)
        val emptyBoard = List<TileColor?>(GRID_SIZE * GRID_SIZE) { null }
        _uiState.value = BlockBlastUiState(
            mode = BlockBlastMode.CLASSIC,
            classicBestScore = best,
            classicCurrentScore = 0,
            menuDigLevel = prefs.getInt("dig_level", 1).coerceAtLeast(1),
            gemCells = emptySet(),
            isLevelCompleted = false,
            board = emptyBoard,
            tray = generateFairTray(emptyBoard, guide = duelRng == null),
            score = 0,
            bestScore = best,
            comboStreak = 0,
            canUndo = false,
            isGameOver = false,
            isTrueDeadlock = false,
            clearingFx = emptyList(),
            traySpawnNanos = System.nanoTime(),
            lastPlacedCells = emptySet(),
            lastPlaceNanos = 0L,
            hammerCount = prefs.getInt("b_hammer", _uiState.value.hammerCount.coerceAtLeast(3)),
            refreshCount = prefs.getInt("b_refresh", _uiState.value.refreshCount.coerceAtLeast(3)),
            zapRowCount = prefs.getInt("b_zap", _uiState.value.zapRowCount.coerceAtLeast(3)),
            activeBooster = null,
            statusBanner = null
        )
        saveSession()
    }

    private fun generateDigBoard(level: Int, rng: Random): Pair<List<TileColor?>, Set<Int>> {
        val board = MutableList<TileColor?>(GRID_SIZE * GRID_SIZE) { null }
        val difficulty = CampaignDifficulty.blockDig(level)
        val palette = listOf(TileColor.COCOA, TileColor.CLAY, TileColor.INDIGO, TileColor.POWDER_BLUE, TileColor.LAVENDER)
        val slots = (GRID_SIZE until board.size).shuffled(rng)
        val gemSlots = if (level <= 16) slots.filter { it / GRID_SIZE in 5..7 } else slots
        val gems = linkedSetOf<Int>()
        val rowFill = IntArray(GRID_SIZE)
        val columnFill = IntArray(GRID_SIZE)
        fun place(i: Int, color: TileColor): Boolean {
            val row = i / GRID_SIZE
            val col = i % GRID_SIZE
            if (board[i] != null || rowFill[row] >= GRID_SIZE - 1 || columnFill[col] >= GRID_SIZE - 1) return false
            board[i] = color
            rowFill[row]++
            columnFill[col]++
            return true
        }
        for (i in gemSlots) {
            if (gems.size == difficulty.gems) break
            if (place(i, TileColor.POWDER_BLUE)) gems.add(i)
        }
        var rubble = 0
        for (i in slots) {
            if (rubble == difficulty.rubble) break
            if (place(i, palette[rubble % palette.size])) rubble++
        }
        return board to gems
    }

    fun undo(hubVm: HubSettingsViewModel) {
        val snap = undoStack.removeLastOrNull() ?: return
        hubVm.playUndoWhoosh()
        _uiState.update { cur ->
            cur.copy(
                board = snap.board,
                gemCells = snap.gemCells,
                isLevelCompleted = false,
                tray = snap.tray,
                score = snap.score,
                comboStreak = snap.comboStreak,
                canUndo = undoStack.isNotEmpty(),
                isGameOver = false,
                isTrueDeadlock = false,
                statusBanner = null
            )
        }
        saveSession()
    }

    fun onBoosterClicked(type: BlockBooster, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        when (type) {
            BlockBooster.REFRESH_TRAY -> {
                val useFree = cur.refreshCount > 0
                if (!useFree && !hubVm.trySpendStars(StarEconomy.BASIC, if (duelRng == null) HubGame.BLOCK_BLAST else null)) {
                    hubVm.playBlockedBump()
                    showTempBanner(t("Подкопим? Нужно ${StarEconomy.BASIC} ⭐", "Let’s save up! Need ${StarEconomy.BASIC} ⭐"))
                    return
                }
                val freshTray = generateFairTray(cur.board)
                val over = !hasAnyValidMove(freshTray, cur.board)
                val skipOffer = if (over && duelRng == null && cur.mode == BlockBlastMode.DIG_GEMS && !attemptFailRecorded) {
                    attemptFailRecorded = true
                    digCampaign.recordFailedAttempt(cur.digLevel)
                } else null
                hubVm.playClearPop()
                _uiState.update { st ->
                    st.copy(
                        tray = freshTray,
                        traySpawnNanos = System.nanoTime(),
                        activeBooster = null,
                        isGameOver = over,
                        isTrueDeadlock = over,
                        campaignDialog = skipOffer ?: st.campaignDialog,
                        refreshCount = if (useFree) st.refreshCount - 1 else st.refreshCount,
                        statusBanner = t("🌀 Лови новые фигуры!", "🌀 Catch! New pieces!")
                    )
                }
                saveSession()
                clearBannerLater(t("🌀 Лови новые фигуры!", "🌀 Catch! New pieces!"))
            }
            BlockBooster.HAMMER_3X3 -> {
                if (cur.activeBooster == BlockBooster.HAMMER_3X3) {
                    _uiState.update { it.copy(activeBooster = null) }
                } else if (cur.hammerCount > 0 || hubVm.stars.value >= StarEconomy.AREA) {
                    hubVm.playButtonClick()
                    _uiState.update { it.copy(activeBooster = BlockBooster.HAMMER_3X3, isGameOver = false) }
                } else {
                    hubVm.playBlockedBump()
                    showTempBanner(t("Подкопим? Нужно ${StarEconomy.AREA} ⭐", "Let’s save up! Need ${StarEconomy.AREA} ⭐"))
                }
            }
            BlockBooster.ZAP_ROW -> {
                if (cur.activeBooster == BlockBooster.ZAP_ROW) {
                    _uiState.update { it.copy(activeBooster = null) }
                } else if (cur.zapRowCount > 0 || hubVm.stars.value >= StarEconomy.LINE) {
                    hubVm.playButtonClick()
                    _uiState.update { it.copy(activeBooster = BlockBooster.ZAP_ROW, isGameOver = false) }
                } else {
                    hubVm.playBlockedBump()
                    showTempBanner(t("Подкопим? Нужно ${StarEconomy.LINE} ⭐", "Let’s save up! Need ${StarEconomy.LINE} ⭐"))
                }
            }
        }
    }

    private fun showTempBanner(msg: String) {
        _uiState.update { it.copy(statusBanner = msg) }
        clearBannerLater(msg)
    }

    private fun clearBannerLater(msg: String) {
        viewModelScope.launch {
            delay(1700L)
            _uiState.update { st -> if (st.statusBanner == msg) st.copy(statusBanner = null) else st }
        }
    }

    fun applyTargetedBooster(col: Int, row: Int, hubVm: HubSettingsViewModel): Boolean {
        val cur = _uiState.value
        val armed = cur.activeBooster ?: return false
        if (col !in 0 until GRID_SIZE || row !in 0 until GRID_SIZE) return false

        val coords = if (armed == BlockBooster.HAMMER_3X3) {
            buildList {
                for (dr in -1..1) for (dc in -1..1) {
                    val c = col + dc
                    val r = row + dr
                    if (c in 0 until GRID_SIZE && r in 0 until GRID_SIZE) add(c to r)
                }
            }
        } else {
            (0 until GRID_SIZE).map { c -> c to row }
        }
        val filled = coords.filter { (c, r) -> cur.board[r * GRID_SIZE + c] != null }
        if (filled.isEmpty()) {
            hubVm.playBlockedBump()
            return false
        }
        val price = if (armed == BlockBooster.HAMMER_3X3) StarEconomy.AREA else StarEconomy.LINE
        val useFree = if (armed == BlockBooster.HAMMER_3X3) cur.hammerCount > 0 else cur.zapRowCount > 0
        if (!useFree && !hubVm.trySpendStars(price, if (duelRng == null) HubGame.BLOCK_BLAST else null)) {
            hubVm.playBlockedBump()
            _uiState.update { it.copy(activeBooster = null) }
            showTempBanner(t("Подкопим? Нужно $price ⭐", "Let’s save up! Need $price ⭐"))
            return false
        }

        undoStack.addLast(BlockUndoSnapshot(cur.board, cur.gemCells, cur.tray, cur.score, cur.comboStreak))
        if (undoStack.size > 20) undoStack.removeFirst()

        val nextBoard = cur.board.toMutableList()
        val nextGems = cur.gemCells.toMutableSet()
        val nowNs = System.nanoTime()
        val fx = mutableListOf<ClearingBlockFx>()
        for ((c, r) in filled) {
            val idx = r * GRID_SIZE + c
            val colTile = nextBoard[idx]
            if (colTile != null) fx.add(ClearingBlockFx(nextFxId++, c, r, colTile, nowNs))
            nextBoard[idx] = null
            nextGems.remove(idx)
        }
        val digWon = cur.mode == BlockBlastMode.DIG_GEMS && nextGems.isEmpty()
        if (digWon) hubVm.awardOnce("campaign_blocks_" + cur.digLevel, StarEconomy.campaign(StarEconomy.BLOCK_DIG, cur.digLevel), HubGame.BLOCK_BLAST)
        val digPlan = if (digWon && duelRng == null) {
            attemptFailRecorded = false
            digCampaign.onLevelCompleted(cur.digLevel)
        } else null
        val overAfterBooster = !digWon && !hasAnyValidMove(cur.tray, nextBoard)
        val skipOffer = if (overAfterBooster && duelRng == null && cur.mode == BlockBlastMode.DIG_GEMS && !attemptFailRecorded) {
            attemptFailRecorded = true
            digCampaign.recordFailedAttempt(cur.digLevel)
        } else null
        val gained = filled.size * 5
        val newScore = cur.score + gained
        val newBest = maxOf(cur.bestScore, newScore)
        val banner = if (armed == BlockBooster.HAMMER_3X3) t("🔨 Бах! Квадрат 3×3 чист! +$gained", "🔨 Wham! 3×3 cleared! +$gained") else t("⚡ Ряд сгорел! +$gained", "⚡ One row up in smoke! +$gained")
        hubVm.playVictoryChime()

        _uiState.update { st ->
            st.copy(
                board = nextBoard,
                gemCells = nextGems,
                isLevelCompleted = digWon,
                nextCampaignLevel = digPlan?.nextLevel,
                pendingCampaignEvent = digPlan?.event,
                inSkippedCleanup = if (cur.mode == BlockBlastMode.DIG_GEMS) digCampaign.read().inSkippedCleanup else st.inSkippedCleanup,
                campaignDialog = skipOffer ?: st.campaignDialog,
                score = newScore,
                bestScore = newBest,
                canUndo = undoStack.isNotEmpty(),
                isGameOver = overAfterBooster,
                isTrueDeadlock = false,
                activeBooster = null,
                hammerCount = if (armed == BlockBooster.HAMMER_3X3 && useFree) st.hammerCount - 1 else st.hammerCount,
                zapRowCount = if (armed == BlockBooster.ZAP_ROW && useFree) st.zapRowCount - 1 else st.zapRowCount,
                clearingFx = st.clearingFx + fx,
                lastClearGain = gained,
                lastClearStartNanos = nowNs,
                statusBanner = banner
            )
        }
        val ids = fx.map { it.id }.toSet()
        viewModelScope.launch {
            delay(GameAnimation.millis(310))
            _uiState.update { st -> st.copy(clearingFx = st.clearingFx.filterNot { it.id in ids }) }
        }
        clearBannerLater(banner)
        saveSession()
        return true
    }

    fun canPlace(piece: BlockPiece, anchorCol: Int, anchorRow: Int, board: List<TileColor?> = _uiState.value.board): Boolean {
        for ((dc, dr) in piece.cells) {
            val c = anchorCol + dc
            val r = anchorRow + dr
            if (c !in 0 until GRID_SIZE || r !in 0 until GRID_SIZE) return false
            if (board[r * GRID_SIZE + c] != null) return false
        }
        return true
    }

    fun previewClearingLines(piece: BlockPiece, anchorCol: Int, anchorRow: Int): Pair<Set<Int>, Set<Int>> {
        val board = _uiState.value.board
        if (!canPlace(piece, anchorCol, anchorRow, board)) return emptySet<Int>() to emptySet()
        val sim = board.toMutableList()
        for ((dc, dr) in piece.cells) {
            sim[(anchorRow + dr) * GRID_SIZE + (anchorCol + dc)] = piece.color
        }
        val fullRows = (0 until GRID_SIZE).filter { r ->
            (0 until GRID_SIZE).all { c -> sim[r * GRID_SIZE + c] != null }
        }.toSet()
        val fullCols = (0 until GRID_SIZE).filter { c ->
            (0 until GRID_SIZE).all { r -> sim[r * GRID_SIZE + c] != null }
        }.toSet()
        return fullRows to fullCols
    }

    fun placePiece(slotIndex: Int, anchorCol: Int, anchorRow: Int, hubVm: HubSettingsViewModel): Boolean {
        val cur = _uiState.value
        if (cur.isGameOver) return false
        val piece = cur.tray.getOrNull(slotIndex) ?: return false
        if (!canPlace(piece, anchorCol, anchorRow, cur.board)) return false

        // Push undo snapshot (keep up to 20 moves)
        undoStack.addLast(BlockUndoSnapshot(cur.board, cur.gemCells, cur.tray, cur.score, cur.comboStreak))
        if (undoStack.size > 20) undoStack.removeFirst()

        val nextBoard = cur.board.toMutableList()
        for ((dc, dr) in piece.cells) {
            nextBoard[(anchorRow + dr) * GRID_SIZE + (anchorCol + dc)] = piece.color
        }

        val fullRows = (0 until GRID_SIZE).filter { r ->
            (0 until GRID_SIZE).all { c -> nextBoard[r * GRID_SIZE + c] != null }
        }
        val fullCols = (0 until GRID_SIZE).filter { c ->
            (0 until GRID_SIZE).all { r -> nextBoard[r * GRID_SIZE + c] != null }
        }
        val linesCleared = fullRows.size + fullCols.size

        val nextGems = cur.gemCells.toMutableSet()
        val fxToAdd = mutableListOf<ClearingBlockFx>()
        val nowNs = System.nanoTime()
        if (linesCleared > 0) {
            val toClear = HashSet<Pair<Int, Int>>()
            for (r in fullRows) for (c in 0 until GRID_SIZE) toClear.add(c to r)
            for (c in fullCols) for (r in 0 until GRID_SIZE) toClear.add(c to r)
            for ((c, r) in toClear) {
                val idx = r * GRID_SIZE + c
                val cellColor = nextBoard[idx]
                if (cellColor != null) {
                    fxToAdd.add(ClearingBlockFx(nextFxId++, c, r, cellColor, nowNs))
                }
                nextBoard[idx] = null
                nextGems.remove(idx)
            }
        }
        val digWon = cur.mode == BlockBlastMode.DIG_GEMS && nextGems.isEmpty()

        val newCombo = if (linesCleared > 0) cur.comboStreak + 1 else 0
        if (duelRng == null) hubVm.recordMove(HubGame.BLOCK_BLAST, linesCleared, newCombo)
        val linePoints = if (linesCleared > 0) {
            linesCleared * 10 * linesCleared + newCombo * 15
        } else {
            0
        }
        val gained = piece.cells.size + linePoints
        if (linesCleared > 0) hubVm.addStars(linesCleared * 2 + (newCombo - 1).coerceIn(0, 3), if (duelRng == null) HubGame.BLOCK_BLAST else null)
        val newScore = cur.score + gained
        val newBest = maxOf(cur.bestScore, newScore)

        val placedCoords = piece.cells.mapTo(HashSet()) { (dc, dr) -> (anchorCol + dc) to (anchorRow + dr) }
        val nextTray = cur.tray.toMutableList().apply { this[slotIndex] = null }
        val refilledTray = nextTray.all { it == null }
        val finalTray = if (refilledTray) {
            generateFairTray(nextBoard, guide = when (cur.mode) {
                BlockBlastMode.DIG_GEMS -> cur.digLevel <= 25
                BlockBlastMode.CLASSIC -> duelRng == null && newScore < 100
            })
        } else nextTray
        val gameOver = !digWon && !hasAnyValidMove(finalTray, nextBoard)
        val trueDeadlock = gameOver && !canOneStepUndoHelp(cur.board, cur.tray)

        val banner = when {
            linesCleared >= 3 -> t("🔥 Вот это комбо! +$gained", "🔥 What a combo! +$gained")
            linesCleared == 2 -> t("✨ Две линии разом! +$gained", "✨ Two lines at once! +$gained")
            linesCleared == 1 && newCombo >= 2 -> t("✨ Серия ×$newCombo! Ловко! +$gained", "✨ Streak ×$newCombo! Nice! +$gained")
            else -> null
        }

        when {
            digWon -> { hubVm.playVictoryChime(); hubVm.awardOnce("campaign_blocks_" + cur.digLevel, StarEconomy.campaign(StarEconomy.BLOCK_DIG, cur.digLevel), HubGame.BLOCK_BLAST) }
            gameOver -> hubVm.playDeadlock()
            linesCleared >= 3 -> hubVm.playVictoryChime()
            linesCleared > 0 -> hubVm.playClearPop()
            else -> hubVm.playPlaceThud()
        }
        val digPlan = if (digWon && duelRng == null) {
            attemptFailRecorded = false
            digCampaign.onLevelCompleted(cur.digLevel)
        } else null
        val skipOffer = if (gameOver && duelRng == null && cur.mode == BlockBlastMode.DIG_GEMS && !attemptFailRecorded) {
            attemptFailRecorded = true
            digCampaign.recordFailedAttempt(cur.digLevel)
        } else null

        _uiState.update { st ->
            st.copy(
                board = nextBoard,
                gemCells = nextGems,
                isLevelCompleted = digWon,
                nextCampaignLevel = digPlan?.nextLevel,
                pendingCampaignEvent = digPlan?.event,
                inSkippedCleanup = if (cur.mode == BlockBlastMode.DIG_GEMS) digCampaign.read().inSkippedCleanup else st.inSkippedCleanup,
                campaignDialog = skipOffer ?: st.campaignDialog,
                tray = finalTray,
                score = newScore,
                bestScore = newBest,
                comboStreak = newCombo,
                canUndo = undoStack.isNotEmpty(),
                isGameOver = gameOver,
                isTrueDeadlock = trueDeadlock,
                clearingFx = st.clearingFx + fxToAdd,
                lastClearGain = if (linesCleared > 0) gained else st.lastClearGain,
                lastClearStartNanos = if (linesCleared > 0) nowNs else st.lastClearStartNanos,
                traySpawnNanos = if (refilledTray) nowNs else st.traySpawnNanos,
                lastPlacedCells = placedCoords,
                lastPlaceNanos = nowNs,
                statusBanner = banner
            )
        }

        if (!digWon && !gameOver) hubVm.foxPraise.offer(FoxMoves.blocks(linesCleared, newCombo))

        if (fxToAdd.isNotEmpty()) {
            val ids = fxToAdd.map { it.id }.toSet()
            viewModelScope.launch {
                delay(GameAnimation.millis(310))
                _uiState.update { st -> st.copy(clearingFx = st.clearingFx.filterNot { it.id in ids }) }
            }
        }
        if (banner != null) {
            viewModelScope.launch {
                delay(1800L)
                _uiState.update { st -> if (st.statusBanner == banner) st.copy(statusBanner = null) else st }
            }
        }

        saveSession()
        return true
    }

    private fun generateFairTray(board: List<TileColor?>, rng: Random = duelRng ?: Random, guide: Boolean = false): List<BlockPiece?> {
        val occupiedRatio = board.count { it != null } / (GRID_SIZE * GRID_SIZE).toFloat()
        val preferCompact = occupiedRatio > 0.55f
        // Generate 3 pieces with 3 distinct colors and ensure at least one fits on the board
        val distinctColors = TileColor.entries.shuffled(rng).take(3)
        val result = MutableList<BlockPiece?>(3) { idx -> BlockShapes.randomPiece(preferCompact, distinctColors[idx], rng) }
        if (guide) {
            // Reserve a non-overlapping placement for each suggested piece.
            val reserved = board.toMutableList()
            for (i in result.indices) {
                for (piece in listOfNotNull(result[i], BlockShapes.create(0, distinctColors[i]))) {
                    val anchor = reserved.indices.firstOrNull { canPlace(piece, it % GRID_SIZE, it / GRID_SIZE, reserved) } ?: continue
                    result[i] = piece
                    for ((col, row) in piece.cells) reserved[anchor + row * GRID_SIZE + col] = piece.color
                    break
                }
            }
        }
        if (!hasAnyValidMove(result, board)) {
            for (shapeId in listOf(0, 1, 2, 7, 8, 3, 4)) {
                val cand = BlockShapes.create(shapeId, distinctColors[0])
                if (canFitAnywhere(cand, board)) {
                    result[0] = cand
                    break
                }
            }
        }
        return result
    }

    private fun canFitAnywhere(piece: BlockPiece, board: List<TileColor?>): Boolean {
        for (r in 0..(GRID_SIZE - piece.rows)) {
            for (c in 0..(GRID_SIZE - piece.cols)) {
                if (canPlace(piece, c, r, board)) return true
            }
        }
        return false
    }

    fun onlyOnePieceFits(tray: List<BlockPiece?>, board: List<TileColor?>): Boolean =
        tray.count { it != null } > 1 && tray.count { it != null && canFitAnywhere(it, board) } == 1

    private fun hasAnyValidMove(tray: List<BlockPiece?>, board: List<TileColor?>): Boolean {
        return tray.any { p -> p != null && canFitAnywhere(p, board) }
    }

    /**
     * Checks if undoing 1 move back to [prevBoard]/[prevTray] has ANY legal placement
     * that leaves the next turn playable (or refills the tray).
     */
    private fun canOneStepUndoHelp(prevBoard: List<TileColor?>, prevTray: List<BlockPiece?>): Boolean {
        prevTray.forEachIndexed { slotIdx, piece ->
            if (piece == null) return@forEachIndexed
            val remainingCount = prevTray.count { it != null } - 1
            for (r in 0..(GRID_SIZE - piece.rows)) {
                for (c in 0..(GRID_SIZE - piece.cols)) {
                    if (!canPlace(piece, c, r, prevBoard)) continue
                    if (remainingCount == 0) {
                        // Placing the last piece triggers a fresh fair tray if any empty space exists
                        return true
                    }
                    val sim = prevBoard.toMutableList()
                    for ((dc, dr) in piece.cells) {
                        sim[(r + dr) * GRID_SIZE + (c + dc)] = piece.color
                    }
                    val fullRows = (0 until GRID_SIZE).filter { rr -> (0 until GRID_SIZE).all { cc -> sim[rr * GRID_SIZE + cc] != null } }
                    val fullCols = (0 until GRID_SIZE).filter { cc -> (0 until GRID_SIZE).all { rr -> sim[rr * GRID_SIZE + cc] != null } }
                    for (rr in fullRows) for (cc in 0 until GRID_SIZE) sim[rr * GRID_SIZE + cc] = null
                    for (cc in fullCols) for (rr in 0 until GRID_SIZE) sim[rr * GRID_SIZE + cc] = null
                    val nextTray = prevTray.mapIndexed { i, p -> if (i == slotIdx) null else p }
                    if (hasAnyValidMove(nextTray, sim)) return true
                }
            }
        }
        return false
    }

    fun saveSession() {
        if (duelRng != null) return
        val st = _uiState.value
        val pfx = st.mode.prefPrefix
        val boardStr = st.board.joinToString(",") { it?.ordinal?.toString() ?: "-" }
        val trayStr = st.tray.joinToString("|") { p ->
            if (p == null) "-" else "${p.shapeId}:${p.color.ordinal}"
        }
        val editor = prefs.edit()
            .putString("${pfx}board", boardStr)
            .putString("${pfx}tray", trayStr)
            .putInt("${pfx}score", st.score)
            .putInt("${pfx}best_score", st.bestScore)
            .putInt("${pfx}combo", st.comboStreak)
            .putInt("b_hammer", st.hammerCount)
            .putInt("b_refresh", st.refreshCount)
            .putInt("b_zap", st.zapRowCount)
        if (st.mode == BlockBlastMode.DIG_GEMS) {
            val savedLvl = if (st.isLevelCompleted) {
                st.nextCampaignLevel ?: st.digLevel
            } else {
                st.digLevel
            }
            editor.putInt("dig_level", savedLvl.coerceIn(1, digCampaign.totalLevels()))
            editor.putString("dig_gems", if (st.isLevelCompleted) "" else st.gemCells.joinToString(","))
        }
        editor.apply()
        refreshMenuStats()
    }

    private fun restoreSession(mode: BlockBlastMode): Boolean {
        val pfx = mode.prefPrefix
        val boardStr = prefs.getString("${pfx}board", null) ?: return false
        val trayStr = prefs.getString("${pfx}tray", null) ?: return false
        return runCatching {
            val palette = TileColor.entries
            val boardParts = boardStr.split(",")
            if (boardParts.size != GRID_SIZE * GRID_SIZE) return false
            val board = boardParts.map { tok ->
                if (tok == "-") null else tok.toIntOrNull()?.let { palette.getOrNull(it) }
            }
            val digLvl = prefs.getInt("dig_level", 1).coerceAtLeast(1)
            val gems = if (mode == BlockBlastMode.DIG_GEMS) {
                val gRaw = prefs.getString("dig_gems", null)
                if (gRaw.isNullOrBlank()) return false
                val parsed = gRaw.split(",").mapNotNull { it.toIntOrNull() }.filter { it in 0 until GRID_SIZE * GRID_SIZE && board[it] != null }.toSet()
                if (parsed.isEmpty()) return false
                parsed
            } else {
                emptySet()
            }
            val trayParts = trayStr.split("|")
            val tray = List(3) { i ->
                val raw = trayParts.getOrNull(i)
                if (raw.isNullOrBlank() || raw == "-") {
                    null
                } else {
                    val p = raw.split(":")
                    val sid = p.getOrNull(0)?.toIntOrNull() ?: return@List null
                    val cid = p.getOrNull(1)?.toIntOrNull() ?: return@List null
                    palette.getOrNull(cid)?.let { BlockShapes.create(sid, it) }
                }
            }.let { list -> if (list.all { it == null }) generateFairTray(board) else list }

            val score = prefs.getInt("${pfx}score", 0)
            val best = prefs.getInt("${pfx}best_score", score).coerceAtLeast(score)
            val combo = prefs.getInt("${pfx}combo", 0)
            _uiState.value = BlockBlastUiState(
                mode = mode,
                classicBestScore = prefs.getInt("best_score", 0),
                classicCurrentScore = prefs.getInt("score", 0),
                digLevel = digLvl,
                menuDigLevel = digLvl,
                gemCells = gems,
                isLevelCompleted = false,
                board = board,
                tray = tray,
                score = score,
                bestScore = best,
                comboStreak = combo,
                canUndo = false,
                isGameOver = !hasAnyValidMove(tray, board),
                isTrueDeadlock = !hasAnyValidMove(tray, board),
                hammerCount = prefs.getInt("b_hammer", 3),
                refreshCount = prefs.getInt("b_refresh", 3),
                zapRowCount = prefs.getInt("b_zap", 3)
            )
            true
        }.getOrDefault(false)
    }
}

@Composable
fun BlockBlastHost(
    hubVm: HubSettingsViewModel,
    maxSupportedRefreshHz: Int,
    duelSeed: Long? = null,
    resumeMode: String? = null,
    onOpenDuel: () -> Unit = {},
    onExitToHub: () -> Unit
) {
    val vm: BlockBlastViewModel = viewModel()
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
            BlockBlastMode.entries.firstOrNull { it.name == resumeMode }?.let {
                vm.selectMode(it)
                inModeMenu = false
            }
        }
    }
    RecordSoloJourney(hubVm, HubGame.BLOCK_BLAST, state.mode.name, duelSeed == null && !inModeMenu, state.bestScore.takeIf { state.mode == BlockBlastMode.CLASSIC })
    LaunchedEffect(duelSeed) {
        if (duelSeed != null) { inModeMenu = false; vm.startDuel(duelSeed) }
    }
    LaunchedEffect(isDuel, state.score, state.isGameOver) {
        if (!isDuel) return@LaunchedEffect
        hubVm.duelManager.reportProgress(
            score = state.score,
            progressLabel = "${state.score}/1500",
            force = state.score >= 1500 || state.isGameOver
        )
        if (state.score >= 1500) hubVm.duelManager.reportLocalWin(state.score)
        else if (state.isGameOver) hubVm.duelManager.reportLocalLoss(state.score)
    }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showTutorial by rememberSaveable { mutableStateOf(false) }

    if (inModeMenu) {
        StudioModeMenuScreen(
            game = HubGame.BLOCK_BLAST,
            hubVm = hubVm,
            maxSupportedRefreshHz = maxSupportedRefreshHz,
            classicMode = StudioModeCardSpec(
                title = tr("Классика 8×8", "Classic 8×8"),
                badge = tr("КЛАССИКА", "CLASSIC"),
                subtitle = tr("Очищай линии. Если ни одна фигура не помещается — тупик.", "Clear lines. If no remaining piece fits, you’re stuck."),
                statusText = if (state.classicBestScore > 0) tr("Рекорд: ${state.classicBestScore} • Текущий: ${state.classicCurrentScore}", "Best: ${state.classicBestScore} • Now: ${state.classicCurrentScore}") else tr("Спокойная классика 8×8", "Relaxed 8×8 classic"),
                icon = ChillIconType.GRID_BLOCKS,
                isChallenge = false,
                onClick = {
                    vm.selectMode(BlockBlastMode.CLASSIC)
                    inModeMenu = false
                    if (hubVm.shouldShowTutorial(HubGame.BLOCK_BLAST)) showTutorial = true
                }
            ),
            challengeMode = StudioModeCardSpec(
                title = tr("Раскопки 8×8", "Gem Dig 8×8"),
                badge = tr("УРОВНИ от ${StarEconomy.BLOCK_DIG} ⭐", "LEVELS ${StarEconomy.BLOCK_DIG}+ ⭐"),
                subtitle = tr("На поле зарыты кристаллы! Сжигай линии с кристаллами, чтобы пройти уровень.", "Gems are buried on the grid! Clear lines containing gems to win."),
                statusText = tr("Уровень ${state.menuDigLevel}", "Level ${state.menuDigLevel}"),
                icon = ChillIconType.GEM,
                isChallenge = true,
                onClick = {
                    vm.selectMode(BlockBlastMode.DIG_GEMS)
                    inModeMenu = false
                    if (hubVm.shouldShowTutorial(HubGame.BLOCK_BLAST)) showTutorial = true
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
            !state.isGameOver && !state.isLevelCompleted && state.campaignDialog == null -> showBackMenu = true
            else -> { vm.saveSession(); inModeMenu = true }
        }
    }

    var draggingSlot by remember { mutableStateOf<Int?>(null) }
    var dragFinger by remember { mutableStateOf(Offset.Zero) }
    var dragStartNanos by remember { mutableLongStateOf(0L) }
    var hoverAnchor by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var returningPiece by remember { mutableStateOf<ReturningBlockPiece?>(null) }

    val latestState by rememberUpdatedState(state)
    val latestVm by rememberUpdatedState(vm)
    val latestHubVm by rememberUpdatedState(hubVm)

    val boardClock = com.chill.box.core.rememberBoardClock()
    val signalMotion = com.chill.box.core.LocalMotionSignal.current
    var frameTimeNanos by remember { mutableLongStateOf(System.nanoTime()) }
    val gemPath = remember { Path() }
    val studioTypeface = rememberStudioTypeface(palette.isRetro)
    val popupPaint = remember(studioTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = studioTypeface
        }
    }
    val hasClearing = state.clearingFx.isNotEmpty()
    LaunchedEffect(hasClearing, state.lastClearStartNanos, state.traySpawnNanos, state.lastPlaceNanos, draggingSlot, returningPiece) {
        val clearPopEnd = if (state.lastClearStartNanos > 0L) state.lastClearStartNanos + GameAnimation.nanos(580) else 0L
        val trayEnd = maxOf(state.traySpawnNanos + GameAnimation.nanos(440), clearPopEnd)
        val placeEnd = state.lastPlaceNanos + GameAnimation.nanos(240)
        val liftEnd = if (draggingSlot != null) dragStartNanos + GameAnimation.nanos(130) else 0L
        val retEnd = returningPiece?.let { it.startTimeNanos + it.durationNanos } ?: 0L
        val maxEnd = maxOf(trayEnd, placeEnd, liftEnd, retEnd)
        if (!hasClearing && System.nanoTime() >= maxEnd) return@LaunchedEffect
        while (true) {
            signalMotion()
            val now = boardClock.next { frameTimeNanos = it }
            val ret = returningPiece
            if (ret != null && now - ret.startTimeNanos >= ret.durationNanos) {
                returningPiece = null
            }
            if (!hasClearing && returningPiece == null && now >= maxEnd) break
        }
    }

    val densityObj = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val safeInsets = WindowInsets.safeDrawing
    val leftInsetPx = safeInsets.getLeft(densityObj, layoutDirection).toFloat()
    val topInsetPx = safeInsets.getTop(densityObj).toFloat()
    val rightInsetPx = safeInsets.getRight(densityObj, layoutDirection).toFloat()
    val bottomInsetPx = safeInsets.getBottom(densityObj).toFloat()

    val latestLeftInset by rememberUpdatedState(leftInsetPx)
    val latestTopInset by rememberUpdatedState(topInsetPx)
    val latestRightInset by rememberUpdatedState(rightInsetPx)
    val latestBottomInset by rememberUpdatedState(bottomInsetPx)

    TactileBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val layoutInfo = computeWindowLayout(maxWidth.value, maxHeight.value)
            val isTablet = layoutInfo.isTablet
            val foxDock = com.chill.box.core.rememberFoxDock(hubSettings.isMascotWidgetVisible, minOf(maxWidth, maxHeight))
            val isLandscapeSplit = layoutInfo.isLandscapeSplit
            val latestIsSplit by rememberUpdatedState(isLandscapeSplit)

            val interactiveCanvas: @Composable (Modifier, Boolean) -> Unit = { mod, fullScreenSplit ->
                val activePiece = draggingSlot?.let { state.tray.getOrNull(it) }
                val activeAnchor = hoverAnchor
                val (previewRows,previewCols) = remember(state.board,activePiece,activeAnchor) {
                    if (activePiece!=null && activeAnchor!=null)
                        vm.previewClearingLines(activePiece,activeAnchor.first,activeAnchor.second)
                    else emptySet<Int>() to emptySet<Int>()
                }
                val cellsLayer = rememberBoardLayer(palette,fullScreenSplit,leftInsetPx,topInsetPx,
                    rightInsetPx,bottomInsetPx,state.board,state.gemCells,state.mode,previewRows,previewCols)
                val backgroundLayer = rememberBoardLayer(palette, fullScreenSplit, leftInsetPx, topInsetPx, rightInsetPx, bottomInsetPx)
                Canvas(
                    modifier = mod
                        .studioComboBloomShader(palette.useShaders, state.lastClearStartNanos) { frameTimeNanos }
                        .pointerInput(fullScreenSplit) {
                        val liftPx = (if (fullScreenSplit) 56f else 74f) * this.density

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val cur = latestState
                            if (cur.isGameOver) return@awaitEachGesture

                            val w = size.width.toFloat()
                            val h = size.height.toFloat()
                            val layout = computeBlockCanvasLayout(
                                w = w,
                                h = h,
                                density = this.density,
                                isLandscapeSplit = latestIsSplit && fullScreenSplit,
                                leftInsetPx = if (fullScreenSplit) latestLeftInset else 0f,
                                topInsetPx = if (fullScreenSplit) latestTopInset else 0f,
                                rightInsetPx = if (fullScreenSplit) latestRightInset else 0f,
                                bottomInsetPx = if (fullScreenSplit) latestBottomInset else 0f
                            )

                            // If a board-targeted booster is armed, tap directly on the 8x8 grid!
                            if (cur.activeBooster != null) {
                                val col = ((down.position.x - layout.boardLeft) / layout.cellSize).toInt()
                                val row = ((down.position.y - layout.boardTop) / layout.cellSize).toInt()
                                if (col in 0 until GRID_SIZE && row in 0 until GRID_SIZE) {
                                    latestVm.applyTargetedBooster(col, row, latestHubVm)
                                }
                                return@awaitEachGesture
                            }

                            val hitSlot = layout.trayCenters.indexOfFirst { center ->
                                val dx = down.position.x - center.x
                                val dy = down.position.y - center.y
                                kotlin.math.abs(dx) <= layout.traySlotW * 0.54f &&
                                    kotlin.math.abs(dy) <= layout.traySlotH * 0.54f
                            }
                            if (hitSlot == -1 || cur.tray.getOrNull(hitSlot) == null) return@awaitEachGesture

                            returningPiece = null
                            draggingSlot = hitSlot
                            dragFinger = down.position
                            val pickNs = System.nanoTime()
                            dragStartNanos = pickNs
                            frameTimeNanos = pickNs

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    val anchor = hoverAnchor
                                    if (anchor != null) {
                                        latestVm.placePiece(hitSlot, anchor.first, anchor.second, latestHubVm)
                                    } else {
                                        val piece = latestState.tray.getOrNull(hitSlot)
                                        if (piece != null) {
                                            val liftT = ChillMotion.easeOutCubic(((System.nanoTime() - dragStartNanos) / GameAnimation.nanos(110).toFloat()).coerceIn(0f, 1f))
                                            val releasePos = dragFinger - Offset(0f, liftPx * liftT)
                                            val retNs = System.nanoTime()
                                            frameTimeNanos = retNs
                                            returningPiece = ReturningBlockPiece(
                                                slotIndex = hitSlot,
                                                piece = piece,
                                                fromPos = releasePos,
                                                toPos = layout.trayCenters[hitSlot],
                                                startTimeNanos = retNs
                                            )
                                        }
                                    }
                                    draggingSlot = null
                                    hoverAnchor = null
                                    break
                                }
                                if (change.positionChanged()) {
                                    change.consume()
                                    dragFinger = change.position
                                    val piece = latestState.tray.getOrNull(hitSlot)
                                    if (piece != null) {
                                        val lifted = change.position - Offset(0f, liftPx)
                                        val pieceW = piece.cols * layout.cellSize
                                        val pieceH = piece.rows * layout.cellSize
                                        val topLeftX = lifted.x - pieceW / 2f
                                        val topLeftY = lifted.y - pieceH / 2f
                                        val col = ((topLeftX - layout.boardLeft) / layout.cellSize).roundToInt()
                                        val row = ((topLeftY - layout.boardTop) / layout.cellSize).roundToInt()
                                        hoverAnchor = if (latestVm.canPlace(piece, col, row)) col to row else null
                                    }
                                }
                            }
                        }
                    }
                ) {
                    val layout = computeBlockCanvasLayout(
                        w = size.width,
                        h = size.height,
                        density = this.density,
                        isLandscapeSplit = fullScreenSplit,
                        leftInsetPx = if (fullScreenSplit) leftInsetPx else 0f,
                        topInsetPx = if (fullScreenSplit) topInsetPx else 0f,
                        rightInsetPx = if (fullScreenSplit) rightInsetPx else 0f,
                        bottomInsetPx = if (fullScreenSplit) bottomInsetPx else 0f
                    )
                    val cell = layout.cellSize
                    val gap = (cell * 0.08f).coerceIn(2f, 6f)

                    cachedBoard(backgroundLayer) {
                        if (fullScreenSplit) {
                            val pWidth = (layout.panelRight - layout.panelLeft).coerceAtLeast(1f)
                            val pHeight = (layout.panelBottom - layout.panelTop).coerceAtLeast(1f)
                            drawStyledBoardFrame(
                                left = layout.panelLeft,
                                top = layout.panelTop,
                                width = pWidth,
                                height = pHeight,
                                palette = palette,
                                cartoonCornerDp = 26f
                            )
                            val trayPadX = 14f * this.density
                            drawRoundRect(
                                color = palette.recessedFill.copy(alpha = if (palette.isHighContrast) 1f else 0.82f),
                                topLeft = Offset(layout.panelLeft + trayPadX, layout.trayTop),
                                size = Size(
                                    width = (pWidth - trayPadX * 2f).coerceAtLeast(1f),
                                    height = (layout.trayBottom - layout.trayTop).coerceAtLeast(1f)
                                ),
                                cornerRadius = palette.cornerPx(20f, this.density)
                            )
                        }

                        val pad = 8f * this.density
                        drawStyledBoardFrame(
                            left = layout.boardLeft - pad,
                            top = layout.boardTop - pad,
                            width = layout.boardSide + pad * 2f,
                            height = layout.boardSide + pad * 2f,
                            palette = palette,
                            cartoonCornerDp = 22f
                        )
                        if (!palette.isHighContrast) {
                            val wellCorner = palette.cornerPx(10f, density)
                            val slotWidth = layout.traySlotW * .87f
                            val slotHeight = layout.traySlotH * .86f
                            for (center in layout.trayCenters) {
                                val origin = Offset(center.x - slotWidth / 2, center.y - slotHeight / 2)
                                val slotSize = Size(slotWidth, slotHeight)
                                drawRoundRect(palette.recessedFill.copy(alpha = .77f), origin, slotSize, wellCorner)
                                drawRoundRect(palette.border.copy(alpha = .38f), origin, slotSize, wellCorner,
                                    style = Stroke(density.coerceAtLeast(1f)))
                            }
                        }
                    }

                    fun DrawScope.paintCells(bouncing:Boolean) {
                        // 1. Draw 8x8 grid slots + filled blocks
                        for (r in 0 until GRID_SIZE) {
                            for (c in 0 until GRID_SIZE) {
                                val x = layout.boardLeft + c * cell + gap / 2f
                                val y = layout.boardTop + r * cell + gap / 2f
                                val s = cell - gap
                                val tileColor = state.board[r * GRID_SIZE + c]
                                val inPreviewClear = r in previewRows || c in previewCols

                                if (tileColor == null) {
                                    drawBlockBlastWell(x, y, s, palette)
                                } else {
                                    val placeBounce = if (bouncing && (c to r) in state.lastPlacedCells) {
                                        val pt = ((frameTimeNanos - state.lastPlaceNanos) / GameAnimation.nanos(210).toFloat()).coerceIn(0f, 1f)
                                        if (pt < 1f) 1f + ChillMotion.dampedBounce(pt, frequency = 1.6, decay = 5.0) * 0.14f else 1f
                                    } else {
                                        1f
                                    }
                                    val ds = s * placeBounce
                                    drawStyledBlockCell(
                                        x = x + (s - ds) / 2f,
                                        y = y + (s - ds) / 2f,
                                        size = ds,
                                        color = tileColor,
                                        palette = palette,
                                        alpha = 1f,
                                        highlight = inPreviewClear
                                    )
                                    if (state.mode == BlockBlastMode.DIG_GEMS && (r * GRID_SIZE + c) in state.gemCells) {
                                        val gcx = x + s / 2f
                                        val gcy = y + s * (if (palette.isRetro) 0.50f else 0.45f)
                                        val gr = ds * 0.29f
                                        gemPath.rewind()
                                        gemPath.moveTo(gcx, gcy - gr * 1.08f)
                                        gemPath.lineTo(gcx + gr, gcy)
                                        gemPath.lineTo(gcx, gcy + gr * 1.08f)
                                        gemPath.lineTo(gcx - gr, gcy)
                                        gemPath.close()
                                        drawPath(gemPath, color = Color(0xFFFFEA00))
                                        drawPath(gemPath, color = Color.White, style = Stroke(width = 2.0f))
                                    }
                                }
                            }
                        }
                    }
                    if (state.lastPlaceNanos>0L && frameTimeNanos-state.lastPlaceNanos<GameAnimation.nanos(210))
                        paintCells(true)
                    else cachedBoard(cellsLayer) { paintCells(false) }

                    // 2. Ghost preview of dragged piece on board
                    if (activePiece != null && activeAnchor != null) {
                        for ((dc, dr) in activePiece.cells) {
                            val c = activeAnchor.first + dc
                            val r = activeAnchor.second + dr
                            val x = layout.boardLeft + c * cell + gap / 2f
                            val y = layout.boardTop + r * cell + gap / 2f
                            val s = cell - gap
                            drawStyledBlockCell(
                                x = x,
                                y = y,
                                size = s,
                                color = activePiece.color,
                                palette = palette,
                                alpha = 0.48f,
                                highlight = (r in previewRows || c in previewCols)
                            )
                        }
                    }

                    // 3. Clearing line animations
                    for (fx in state.clearingFx) {
                        val t = GameAnimation.progress(frameTimeNanos, fx.startTimeNanos, fx.durationNanos)
                        val ease = 1f - (1f - t) * (1f - t)
                        val scale = 1f - ease * 0.65f
                        val s = (cell - gap) * scale
                        val cx = layout.boardLeft + fx.col * cell + cell / 2f
                        val cy = layout.boardTop + fx.row * cell + cell / 2f
                        val fxAlpha = (1f - ease).coerceIn(0f, 1f)
                        drawStyledBlockCell(
                            x = cx - s / 2f,
                            y = cy - s / 2f,
                            size = s,
                            color = fx.color,
                            palette = palette,
                            alpha = fxAlpha,
                            highlight = true
                        )
                        if (palette.areEffectsEnabled) {
                            drawShockwaveBurst(
                                center = Offset(cx, cy),
                                baseRadius = cell * 0.50f,
                                color = palette.tileStyle(fx.color).top,
                                progress = t,
                                shardCount = palette.powerProfile.shards,
                                isRetro = palette.isRetro
                            )
                        }
                    }

                    // 3b. Floating outlined "+N" score popup above cleared lines!
                    if (palette.areEffectsEnabled && state.lastClearGain > 0 && state.lastClearStartNanos > 0L) {
                        val popT = ((frameTimeNanos - state.lastClearStartNanos) / GameAnimation.nanos(560).toFloat()).coerceIn(0f, 1f)
                        if (popT < 1f) {
                            val label = if (state.comboStreak >= 2) "+${state.lastClearGain} ×${state.comboStreak}!" else "+${state.lastClearGain}"
                            drawFloatingScorePopup(
                                center = Offset(layout.boardLeft + layout.boardSide * 0.5f, layout.boardTop + layout.boardSide * 0.48f),
                                text = label,
                                fillColor = Color(0xFFFFEE58),
                                outlineColor = palette.comicInk,
                                progress = popT,
                                baseTextSizePx = cell * 0.72f,
                                textPaint = popupPaint
                            )
                        }
                    }

                    // 4. Tray (3 draggable pieces with staggered spring pop-in)
                    layout.trayCenters.forEachIndexed { idx, center ->
                        val piece = state.tray.getOrNull(idx) ?: return@forEachIndexed
                        if (draggingSlot == idx || returningPiece?.slotIndex == idx) return@forEachIndexed
                        val staggerNs = idx * GameAnimation.nanos(55)
                        val spawnRaw = ((frameTimeNanos - state.traySpawnNanos - staggerNs) / GameAnimation.nanos(260).toFloat()).coerceIn(0f, 1f)
                        val popScale = if (state.traySpawnNanos == 0L || spawnRaw >= 1f) 1f else ChillMotion.easeOutBack(spawnRaw)
                        if (popScale <= 0.03f) return@forEachIndexed

                        val maxDim = maxOf(piece.cols, piece.rows).coerceAtLeast(1)
                        val miniCell = minOf(
                            (layout.traySlotW * 0.78f) / maxDim,
                            (layout.traySlotH * 0.74f) / maxDim,
                            cell * 0.60f
                        ) * popScale
                        val pw = piece.cols * miniCell
                        val ph = piece.rows * miniCell
                        val ox = center.x - pw / 2f
                        val oy = center.y - ph / 2f
                        val miniGap = (miniCell * 0.10f).coerceAtLeast(1.5f)
                        for ((dc, dr) in piece.cells) {
                            drawStyledBlockCell(
                                x = ox + dc * miniCell + miniGap / 2f,
                                y = oy + dr * miniCell + miniGap / 2f,
                                size = miniCell - miniGap,
                                color = piece.color,
                                palette = palette,
                                alpha = spawnRaw.coerceIn(0f, 1f),
                                highlight = false
                            )
                        }
                    }

                    // 4b. Smooth spring-back return glide if released on invalid position
                    val ret = returningPiece
                    if (ret != null) {
                        val rt = ChillMotion.easeOutCubic(GameAnimation.progress(frameTimeNanos, ret.startTimeNanos, ret.durationNanos))
                        val pos = Offset(
                            x = ret.fromPos.x + (ret.toPos.x - ret.fromPos.x) * rt,
                            y = ret.fromPos.y + (ret.toPos.y - ret.fromPos.y) * rt
                        )
                        val maxDim = maxOf(ret.piece.cols, ret.piece.rows).coerceAtLeast(1)
                        val trayCell = minOf(
                            (layout.traySlotW * 0.78f) / maxDim,
                            (layout.traySlotH * 0.74f) / maxDim,
                            cell * 0.60f
                        )
                        val curCell = cell + (trayCell - cell) * rt
                        val pw = ret.piece.cols * curCell
                        val ph = ret.piece.rows * curCell
                        val ox = pos.x - pw / 2f
                        val oy = pos.y - ph / 2f
                        val g = (curCell * 0.09f).coerceAtLeast(1.5f)
                        for ((dc, dr) in ret.piece.cells) {
                            drawStyledBlockCell(
                                x = ox + dc * curCell + g / 2f,
                                y = oy + dr * curCell + g / 2f,
                                size = curCell - g,
                                color = ret.piece.color,
                                palette = palette,
                                alpha = 0.96f,
                                highlight = false
                            )
                        }
                    }

                    // 5. Dragged piece floating smoothly above finger with 110ms pickup lift & scale
                    if (activePiece != null) {
                        val liftPx = (if (fullScreenSplit) 56f else 74f) * this.density
                        val liftT = ChillMotion.easeOutCubic(((frameTimeNanos - dragStartNanos) / GameAnimation.nanos(110).toFloat()).coerceIn(0f, 1f))
                        val lifted = dragFinger - Offset(0f, liftPx * liftT)
                        val maxDim = maxOf(activePiece.cols, activePiece.rows).coerceAtLeast(1)
                        val startCell = minOf(
                            (layout.traySlotW * 0.78f) / maxDim,
                            (layout.traySlotH * 0.74f) / maxDim,
                            cell * 0.60f
                        )
                        val curCell = startCell + (cell - startCell) * liftT
                        val pw = activePiece.cols * curCell
                        val ph = activePiece.rows * curCell
                        val ox = lifted.x - pw / 2f
                        val oy = lifted.y - ph / 2f
                        val g = (curCell * 0.08f).coerceIn(1.5f, 6f)
                        for ((dc, dr) in activePiece.cells) {
                            drawStyledBlockCell(
                                x = ox + dc * curCell + g / 2f,
                                y = oy + dr * curCell + g / 2f,
                                size = curCell - g,
                                color = activePiece.color,
                                palette = palette,
                                alpha = 0.94f,
                                highlight = false
                            )
                        }
                    }
                }
            }

            val bbBoosters = listOf(
                StudioBoosterSpec(
                    icon = BoosterIcon.BLOCK_AREA,
                    title = tr("Очистить 3×3", "Clear 3×3"),
                    count = state.hammerCount,
                    price = StarEconomy.AREA,
                    active = state.activeBooster == BlockBooster.HAMMER_3X3,
                    onClick = { vm.onBoosterClicked(BlockBooster.HAMMER_3X3, hubVm) }
                ),
                StudioBoosterSpec(
                    icon = BoosterIcon.BLOCK_NEW,
                    title = tr("Новые фигуры", "New pieces"),
                    count = state.refreshCount,
                    price = StarEconomy.BASIC,
                    active = false,
                    onClick = { vm.onBoosterClicked(BlockBooster.REFRESH_TRAY, hubVm) }
                ),
                StudioBoosterSpec(
                    icon = BoosterIcon.BLOCK_ROW,
                    title = tr("Очистить ряд", "Clear row"),
                    count = state.zapRowCount,
                    price = StarEconomy.LINE,
                    active = state.activeBooster == BlockBooster.ZAP_ROW,
                    onClick = { vm.onBoosterClicked(BlockBooster.ZAP_ROW, hubVm) }
                )
            )
            val oneFits = !isDuel && state.mode == BlockBlastMode.CLASSIC &&
                state.clearingFx.isEmpty() && remember(state.board, state.tray) {
                    vm.onlyOnePieceFits(state.tray, state.board)
                }
            val bbStatusText = when (state.activeBooster) {
                BlockBooster.HAMMER_3X3 -> tr("🔨 Выбери центр квадрата 3×3", "🔨 Tap to clear a 3×3 square")
                BlockBooster.ZAP_ROW -> tr("⚡ Коснись ряда — сожжём его", "⚡ Tap a row and I’ll zap it")
                else -> state.statusBanner ?: if (state.mode == BlockBlastMode.DIG_GEMS) tr("Откопаем все золотые кристаллы!", "Dig up every golden gem!") else if (oneFits) tr("Влезает одна фигура", "Only one piece fits") else tr("Перетащи фигуру на поле 8×8", "Drag a piece onto the 8×8 board")
            }
            val bbStatusAccent = oneFits || state.activeBooster != null || state.statusBanner != null

            val maxHeightDp = maxHeight.value
            if (isLandscapeSplit) {
                val ultraCompactH = maxHeightDp < 460f
                val panelWidthDp = (maxWidth.value * 0.31f).coerceIn(250f, 356f).dp

                interactiveCanvas(Modifier.fillMaxSize().padding(start = foxDock.side), true)

                Column(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .safeDrawingPadding()
                        .padding(
                            top = if (ultraCompactH) 8.dp else 14.dp,
                            bottom = if (ultraCompactH) 8.dp else 14.dp,
                            end = 16.dp
                        )
                        .width(panelWidthDp)
                        .padding(horizontal = if (ultraCompactH) 10.dp else 14.dp, vertical = if (ultraCompactH) 8.dp else 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val btnSz = if (ultraCompactH) 38.dp else 46.dp
                        SharedIconButton(label = "←", buttonSize = btnSz) {
                            if (isDuel) { onExitToHub() } else { vm.saveSession(); inModeMenu = true }
                        }
                        if (ultraCompactH) {
                            SharedIconButton(
                                label = "🔄",
                                buttonSize = btnSz,
                                onClick = { vm.startNewGame() }
                            )
                        }
                        SharedIconButton(label = "⚙️", buttonSize = btnSz, onClick = { showSettings = true })
                    }

                    Spacer(modifier = Modifier.height(if (ultraCompactH) 6.dp else 10.dp))

                    TabletDualStatCard(
                        leftLabel = if (state.mode == BlockBlastMode.DIG_GEMS) tr("Уровень", "Level") else tr("Счёт", "Score"),
                        leftValue = if (state.mode == BlockBlastMode.DIG_GEMS) "${state.digLevel}" else "${state.score}",
                        rightLabel = if (state.mode == BlockBlastMode.DIG_GEMS) tr("Кристаллы", "Gems") else tr("Рекорд", "Best"),
                        rightValue = if (state.mode == BlockBlastMode.DIG_GEMS) "${state.gemCells.size}" else "${state.bestScore}",
                        compact = ultraCompactH
                    )

                    if (!ultraCompactH && maxHeightDp >= 520f) {
                        Spacer(modifier = Modifier.height(8.dp))
                        TabletStatusBox(
                            text = bbStatusText,
                            accent = bbStatusAccent
                        )
                    }

                    // Transparent pass-through middle where Canvas draws & drags the 3 pieces
                    Spacer(modifier = Modifier.weight(1f))

                    StudioBoosterDock(
                        boosters = bbBoosters,
                        compact = true,
                        ultraCompact = ultraCompactH
                    )
                }
            } else {
                // --- PORTRAIT MODE (PHONE & TABLET PORTRAIT) ---
                val maxContentW = if (isTablet) 680.dp else 560.dp
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = if (isTablet) 20.dp else 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StudioGameTopBar(
                        title = state.mode.title,
                        iconType = if (state.mode == BlockBlastMode.DIG_GEMS) ChillIconType.GEM else ChillIconType.GRID_BLOCKS,
                        onBack = {
                            if (isDuel) { onExitToHub() } else { vm.saveSession(); inModeMenu = true }
                        },
                        onOpenSettings = { showSettings = true },
                        modifier = Modifier.widthIn(max = maxContentW)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    StudioStatStrip(
                        leftLabel = if (state.mode == BlockBlastMode.DIG_GEMS) tr("УРОВЕНЬ", "LEVEL") else tr("СЧЁТ", "SCORE"),
                        leftValue = if (state.mode == BlockBlastMode.DIG_GEMS) state.digLevel else state.score,
                        midLabel = if (state.mode == BlockBlastMode.DIG_GEMS) tr("КРИСТАЛЛЫ", "GEMS") else tr("РЕКОРД", "BEST"),
                        midValue = if (state.mode == BlockBlastMode.DIG_GEMS) state.gemCells.size else state.bestScore,
                        midIcon = if (state.mode == BlockBlastMode.DIG_GEMS) ChillIconType.GEM else ChillIconType.TROPHY,
                        stars = stars,
                        modifier = Modifier.widthIn(max = maxContentW)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    if (isDuel) {
                        DuelOpponentHudBar(duel = duelState, goalHint = tr("Цель: 1500", "Goal: 1500"), modifier = Modifier.widthIn(max = maxContentW).padding(bottom = 4.dp))
                    }
                    StudioStatusBannerSlot(
                        text = bbStatusText,
                        accent = bbStatusAccent,
                        allowWrap = hubSettings.isMascotWidgetVisible,
                        modifier = foxDock.space(Modifier.widthIn(max = maxContentW).fillMaxWidth())
                    )

                    interactiveCanvas(
                        Modifier
                            .widthIn(max = maxContentW)
                            .fillMaxWidth()
                            .weight(1f),
                        false
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    StudioBoosterDock(
                        boosters = bbBoosters,
                        compact = true,
                        modifier = Modifier
                            .widthIn(max = maxContentW)
                            .padding(bottom = 4.dp)
                    )
                }
            }

            if (hubSettings.isMascotWidgetVisible && !showSettings && !showAbout && !showTutorial &&
                (!isDuel || duelState.phase == DuelPhase.PLAYING) &&
                !state.isLevelCompleted && !state.isGameOver
            ) {
                GameFoxy(hubVm, HubGame.BLOCK_BLAST, dock = if (layoutInfo.isLandscapeSplit) null else foxDock)
            }

            VictoryConfettiOverlay(active = state.isLevelCompleted)
            if (state.isLevelCompleted && state.campaignDialog == null && !isDuel) {
                val hasPending = state.pendingCampaignEvent != null
                val nextNum = state.nextCampaignLevel ?: (state.digLevel + 1)
                AlertDialog(
                    onDismissRequest = {},
                    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
                    modifier = TabletDialogModifier(),
                    containerColor = palette.surface,
                    titleContentColor = palette.textPrimary,
                    textContentColor = palette.textPrimary,
                    shape = palette.shape(28.dp),
                    title = { MascotDialogTitle(pose = MascotPose.NEXT_LEVEL, title = tr("Уровень ${state.digLevel} позади!", "Level ${state.digLevel} cleared!"), subtitle = tr("Вот это у тебя чутьё!", "You’ve got a nose for treasure!"), mascotSize = 78.dp) },
                    text = { Text(tr("Все кристаллы нашлись! Я даже лапы не успел испачкать. За первое прохождение +${StarEconomy.campaign(StarEconomy.BLOCK_DIG, state.digLevel)} ⭐.", "Every gem’s accounted for! I didn’t even get my paws dirty. +${StarEconomy.campaign(StarEconomy.BLOCK_DIG, state.digLevel)} ⭐ on the first clear."), fontSize = 16.sp) },
                    confirmButton = {
                        TactilePrimaryButton(
                            text = if (hasPending) tr("Далее →", "Continue →") else tr("Уровень $nextNum", "Level $nextNum"),
                            onClick = vm::nextDigLevel,
                            modifier = Modifier.widthIn(min = 148.dp)
                        )
                    }
                )
            }

            if (!isDuel && state.mode == BlockBlastMode.DIG_GEMS) {
                CampaignDialogHost(
                    event = state.campaignDialog,
                    track = CampaignTrack.BLOCK_BLAST_DIG,
                    onAcceptSkip = vm::acceptDigSkip,
                    onDeclineSkip = vm::declineDigSkip,
                    onStartSkippedCleanup = vm::startSkippedDigLevel,
                    onAcceptNewLevels = vm::acceptNewDigLevels,
                    onReplayFromStart = vm::replayDigFromStart,
                    onBackToMenu = { vm.saveSession(); inModeMenu = true }
                )
            }

            if (state.isGameOver && state.campaignDialog == null && !isDuel) {
                GameDeadlockDialog(
                    title = tr("Фигуры не помещаются", "Nothing fits!"),
                    subtitle = tr("Я рядом!", "I’m right here!"),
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
                    game = HubGame.BLOCK_BLAST,
                    initialDontShowAgain = !hubVm.shouldShowTutorial(HubGame.BLOCK_BLAST),
                    onDismiss = { dontShowAgain ->
                        hubVm.setTutorialHidden(HubGame.BLOCK_BLAST, dontShowAgain)
                        showTutorial = false
                    }
                )
            }
        }
    }
}

private data class BlockCanvasLayout(
    val boardLeft: Float,
    val boardTop: Float,
    val boardSide: Float,
    val cellSize: Float,
    val panelLeft: Float,
    val panelRight: Float,
    val panelTop: Float,
    val panelBottom: Float,
    val trayTop: Float,
    val trayBottom: Float,
    val traySlotW: Float,
    val traySlotH: Float,
    val trayCenters: List<Offset>
)

private fun computeBlockCanvasLayout(
    w: Float,
    h: Float,
    density: Float,
    isLandscapeSplit: Boolean,
    leftInsetPx: Float,
    topInsetPx: Float,
    rightInsetPx: Float,
    bottomInsetPx: Float
): BlockCanvasLayout {
    if (isLandscapeSplit) {
        val ultraCompactH = (h / density) < 460f
        val outerX = 16f * density
        val outerY = (if (ultraCompactH) 8f else 14f) * density
        val panelW = ((w / density) * 0.31f).coerceIn(250f, 356f) * density
        val panelRight = w - rightInsetPx - outerX
        val panelLeft = (panelRight - panelW).coerceAtLeast(w * 0.56f)
        val actualPanelW = (panelRight - panelLeft).coerceAtLeast(220f * density)
        val panelTop = topInsetPx + outerY
        val panelBottom = h - bottomInsetPx - outerY

        val boardAvailLeft = leftInsetPx + outerX + 10f * density
        val boardAvailRight = (panelLeft - 22f * density).coerceAtLeast(boardAvailLeft + 160f * density)
        val boardAvailTop = topInsetPx + outerY + 10f * density
        val boardAvailBottom = (h - bottomInsetPx - outerY - 10f * density).coerceAtLeast(boardAvailTop + 160f * density)
        val side = minOf(boardAvailRight - boardAvailLeft, boardAvailBottom - boardAvailTop)
        val boardLeft = boardAvailLeft + (boardAvailRight - boardAvailLeft - side) / 2f
        val boardTop = boardAvailTop + (boardAvailBottom - boardAvailTop - side) / 2f

        val panelHdp = (panelBottom - panelTop) / density
        val topReserve = (when {
            ultraCompactH -> 106f
            panelHdp < 500f -> 140f
            else -> 202f
        }) * density
        val botReserve = (when {
            ultraCompactH -> 68f
            panelHdp < 500f -> 82f
            else -> 88f
        }) * density
        val trayTop = panelTop + topReserve
        val trayBottom = (panelBottom - botReserve).coerceAtLeast(trayTop + 90f * density)
        val trayH = trayBottom - trayTop
        val trayCx = (panelLeft + panelRight) / 2f

        val trayCenters: List<Offset>
        val slotW: Float
        val slotH: Float
        if (trayH >= 360f * density) {
            // Spacious 3 vertical slots
            slotW = actualPanelW - 36f * density
            slotH = trayH / 3f
            trayCenters = listOf(
                Offset(trayCx, trayTop + slotH * 0.5f),
                Offset(trayCx, trayTop + slotH * 1.5f),
                Offset(trayCx, trayTop + slotH * 2.5f)
            )
        } else {
            // Compact landscape tablet -> balanced 2 + 1 triangle
            slotW = (actualPanelW - 36f * density) / 2f
            slotH = trayH / 2f
            trayCenters = listOf(
                Offset(trayCx - slotW * 0.5f, trayTop + slotH * 0.5f),
                Offset(trayCx + slotW * 0.5f, trayTop + slotH * 0.5f),
                Offset(trayCx, trayTop + slotH * 1.5f)
            )
        }

        return BlockCanvasLayout(
            boardLeft = boardLeft,
            boardTop = boardTop,
            boardSide = side,
            cellSize = side / GRID_SIZE,
            panelLeft = panelLeft,
            panelRight = panelRight,
            panelTop = panelTop,
            panelBottom = panelBottom,
            trayTop = trayTop,
            trayBottom = trayBottom,
            traySlotW = slotW,
            traySlotH = slotH,
            trayCenters = trayCenters
        )
    }

    val trayH = (h * 0.21f).coerceIn(96f * density, 162f * density)
    val gapBetween = 12f * density
    val maxBoardH = (h - trayH - gapBetween - 16f * density).coerceAtLeast(160f * density)
    val maxBoardW = (w - 12f * density).coerceAtLeast(160f * density)
    val side = minOf(maxBoardW, maxBoardH)
    val boardLeft = (w - side) / 2f
    val boardTop = ((h - trayH - gapBetween - side) / 2f).coerceAtLeast(8f * density)
    val trayTop = boardTop + side + gapBetween
    val slotW = (w / 3f).coerceAtMost(180f * density)
    val trayStartX = (w - slotW * 3f) / 2f
    val trayY = trayTop + trayH * 0.50f
    return BlockCanvasLayout(
        boardLeft = boardLeft,
        boardTop = boardTop,
        boardSide = side,
        cellSize = side / GRID_SIZE,
        panelLeft = 0f,
        panelRight = 0f,
        panelTop = 0f,
        panelBottom = 0f,
        trayTop = trayTop,
        trayBottom = trayTop + trayH,
        traySlotW = slotW,
        traySlotH = trayH,
        trayCenters = listOf(
            Offset(trayStartX + slotW * 0.5f, trayY),
            Offset(trayStartX + slotW * 1.5f, trayY),
            Offset(trayStartX + slotW * 2.5f, trayY)
        )
    )
}

private fun DrawScope.drawStyledBlockCell(
    x: Float,
    y: Float,
    size: Float,
    color: TileColor,
    palette: AppPalette,
    alpha: Float,
    highlight: Boolean
) {
    drawBlockBlastPiece(
        x = x,
        y = y,
        side = size,
        color = color,
        palette = palette,
        alpha = alpha,
        highlight = highlight
    )
}

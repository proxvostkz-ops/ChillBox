package com.chill.box.games.match3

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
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
import com.chill.box.core.CampaignDifficulty
import com.chill.box.core.cachedBoard
import com.chill.box.core.rememberBoardLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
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
import com.chill.box.core.StudioStatusBannerSlot
import com.chill.box.core.StudioStatStrip
import com.chill.box.core.StudioGameTopBar
import com.chill.box.core.VictoryConfettiOverlay
import com.chill.box.core.TactilePrimaryButton
import com.chill.box.core.TabletDialogModifier
import com.chill.box.core.StudioModeMenuScreen
import com.chill.box.core.StudioModeCardSpec
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.AlertDialog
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
import com.chill.box.core.SharedIconButton
import com.chill.box.core.SharedSettingsDialog
import com.chill.box.core.TactileBackground
import com.chill.box.core.TactileSecondaryButton
import androidx.compose.foundation.layout.fillMaxHeight
import com.chill.box.core.TabletDualStatCard
import com.chill.box.core.TabletSidebarPanel
import com.chill.box.core.TabletStatusBox
import com.chill.box.core.computeWindowLayout
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import com.chill.box.core.drawShockwaveBurst
import com.chill.box.core.drawStyledArcadeBlock
import com.chill.box.core.drawStyledArcadeMarble
import com.chill.box.core.drawStyledBoardFrame
import com.chill.box.core.drawStyledWell
import com.chill.box.core.ChillMotion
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
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private const val M3_SIZE = 8
private val M3_COLORS = listOf(
    TileColor.INDIGO,
    TileColor.POWDER_BLUE,
    TileColor.SAGE,
    TileColor.BUTTER,
    TileColor.LAVENDER,
    TileColor.APRICOT,
    TileColor.CLAY,
    TileColor.CRIMSON
)

private const val BASE_GEM_COUNT = 6

// Only new gems change. A cascade never repaints a gem the player was planning to use.
internal fun gemVariety(mode: Match3Mode, duel: Boolean, score: Int): Int = when {
    duel || mode != Match3Mode.CLASSIC -> BASE_GEM_COUNT
    score >= 4500 -> 8
    score >= 1500 -> 7
    else -> BASE_GEM_COUNT
}

enum class GemSpecial { NONE, STRIPE_H, STRIPE_V, BOMB }

enum class Match3Mode(val prefPrefix: String, val titleRu: String, val titleEn: String) {
    CLASSIC("", "Три в ряд", "Match 3"),
    ICE_CAMPAIGN("ice_", "Три в ряд • Лёд", "Match 3 • Ice");
    val title: String get() = t(titleRu, titleEn)
}

enum class Match3Booster { HAMMER, BOMB_3X3, SHUFFLE }

data class GemCell(
    val colorIndex: Int,
    val special: GemSpecial = GemSpecial.NONE
)

data class SwapAnim(
    val a: Int,
    val b: Int,
    val gemA: GemCell,
    val gemB: GemCell,
    val isRevert: Boolean,
    val startTimeNanos: Long,
    val durationNanos: Long = GameAnimation.nanos(165)
)

data class GemBlastFx(val index: Int, val radius: Int, val startTimeNanos: Long)

data class PopGemFx(
    val index: Int,
    val gem: GemCell,
    val startTimeNanos: Long,
    val durationNanos: Long = GameAnimation.nanos(220)
)

data class FallGemFx(
    val col: Int,
    val fromRow: Float,
    val toRow: Int,
    val gem: GemCell,
    val startTimeNanos: Long,
    val durationNanos: Long = GameAnimation.nanos(210)
)

private data class Match3Undo(
    val board: List<GemCell?>,
    val iceGrid: List<Int>,
    val score: Int
)

data class Match3UiState(
    val mode: Match3Mode = Match3Mode.CLASSIC,
    val classicBestScore: Int = 0,
    val classicCurrentScore: Int = 0,
    val iceLevel: Int = 1,
    val menuIceLevel: Int = 1,
    val iceGrid: List<Int> = List(M3_SIZE * M3_SIZE) { 0 }, // 0 = clean, 1 = thin ice, 2 = thick ice
    val isLevelCompleted: Boolean = false,
    val noMoves: Boolean = false,
    val board: List<GemCell?> = List(M3_SIZE * M3_SIZE) { null },
    val score: Int = 0,
    val bestScore: Int = 0,
    val selectedIndex: Int? = null,
    val selectedAtNanos: Long = 0L,
    val boardSpawnNanos: Long = System.nanoTime(),
    val hintPair: Pair<Int, Int>? = null,
    val hintStartTimeNanos: Long = 0L,
    val isAnimating: Boolean = false,
    val swapAnim: SwapAnim? = null,
    val poppingFx: List<PopGemFx> = emptyList(),
    val blastFx: List<GemBlastFx> = emptyList(),
    val lastMatchGain: Int = 0,
    val lastMatchCombo: Int = 1,
    val lastMatchCenterIdx: Int = 27,
    val lastMatchStartNanos: Long = 0L,
    val fallingFx: List<FallGemFx> = emptyList(),
    val canUndo: Boolean = false,
    val hammerCount: Int = 3,
    val bombCount: Int = 3,
    val shuffleCount: Int = 3,
    val activeBooster: Match3Booster? = null,
    val statusBanner: String? = null,
    val campaignDialog: CampaignDialogEvent? = null,
    val nextCampaignLevel: Int? = null,
    val pendingCampaignEvent: CampaignDialogEvent? = null,
    val inSkippedCleanup: Boolean = false
)

private data class MatchRun(
    val indices: List<Int>,
    val horizontal: Boolean,
    val colorIndex: Int
)

class Match3ViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("chillbox_match3", Context.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(Match3UiState())
    val uiState: StateFlow<Match3UiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<Match3Undo>()
    private var animJob: Job? = null
    private var duelRng: Random? = null
    private val iceCampaign = CampaignProgressStore(prefs, CampaignTrack.MATCH3_ICE)
    private var attemptFailRecorded = false

    init {
        refreshMenuStats()
    }

    fun refreshMenuStats() {
        _uiState.update { st ->
            st.copy(
                classicBestScore = prefs.getInt("best_score", 0),
                classicCurrentScore = prefs.getInt("score", 0),
                menuIceLevel = prefs.getInt("ice_level", 1).coerceAtLeast(1)
            )
        }
    }

    fun selectMode(mode: Match3Mode) {
        duelRng = null
        animJob?.cancel()
        undoStack.clear()
        if (!restoreSession(mode)) {
            if (mode == Match3Mode.ICE_CAMPAIGN) {
                startIceLevel(prefs.getInt("ice_level", 1).coerceIn(1, iceCampaign.totalLevels()))
            } else {
                startNewGame(Match3Mode.CLASSIC)
            }
        }
        if (mode == Match3Mode.ICE_CAMPAIGN) {
            val openEv = iceCampaign.onModeOpened(_uiState.value.iceLevel)
            val snap = iceCampaign.read()
            _uiState.update {
                it.copy(
                    campaignDialog = openEv,
                    inSkippedCleanup = snap.inSkippedCleanup
                )
            }
        }
    }

    fun startDuel(seed: Long) {
        animJob?.cancel()
        undoStack.clear()
        val rng = Random(seed)
        duelRng = rng
        val board = generatePlayableBoard(rng)
        val ice = generateIcePattern(3)
        _uiState.value = Match3UiState(
            mode = Match3Mode.ICE_CAMPAIGN,
            iceLevel = 1,
            iceGrid = ice,
            isLevelCompleted = false,
            board = board,
            score = 0,
            bestScore = prefs.getInt("best_score", 0),
            selectedIndex = null,
            hintPair = null,
            isAnimating = false,
            canUndo = false,
            hammerCount = 1,
            bombCount = 1,
            shuffleCount = 1,
            activeBooster = null,
            boardSpawnNanos = System.nanoTime(),
            statusBanner = null
        )
    }

    fun applyDuelAttack(power: Int, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isLevelCompleted || cur.mode != Match3Mode.ICE_CAMPAIGN) return
        val nextIce = cur.iceGrid.toMutableList()
        val candidates = nextIce.indices.filter { nextIce[it] == 0 }.shuffled(Random).take(power.coerceIn(1, 2))
        if (candidates.isEmpty()) return
        for (i in candidates) nextIce[i] = 1
        hubVm.playBlockedBump()
        _uiState.update {
            it.copy(
                iceGrid = nextIce,
                statusBanner = t("❄️ Лёд от соперника! Клеток +${candidates.size}", "❄️ Your rival froze tiles ×${candidates.size}")
            )
        }
    }

    fun startIceLevel(level: Int) {
        duelRng = null
        animJob?.cancel()
        undoStack.clear()
        attemptFailRecorded = false
        val lvl = level.coerceIn(1, iceCampaign.totalLevels())
        val board = generatePlayableBoard()
        val ice = generateCampaignIce(lvl)
        val cur = _uiState.value
        _uiState.value = Match3UiState(
            mode = Match3Mode.ICE_CAMPAIGN,
            classicBestScore = prefs.getInt("best_score", 0),
            classicCurrentScore = prefs.getInt("score", 0),
            iceLevel = lvl,
            menuIceLevel = lvl,
            iceGrid = ice,
            isLevelCompleted = false,
            board = board,
            score = 0,
            bestScore = prefs.getInt("ice_best_score", 0),
            selectedIndex = null,
            hintPair = null,
            isAnimating = false,
            canUndo = false,
            hammerCount = prefs.getInt("b_hammer", cur.hammerCount.coerceAtLeast(3)),
            bombCount = prefs.getInt("b_bomb", cur.bombCount.coerceAtLeast(3)),
            shuffleCount = prefs.getInt("b_shuffle", cur.shuffleCount.coerceAtLeast(3)),
            activeBooster = null,
            boardSpawnNanos = System.nanoTime(),
            statusBanner = null,
            campaignDialog = null,
            nextCampaignLevel = null,
            pendingCampaignEvent = null,
            inSkippedCleanup = iceCampaign.read().inSkippedCleanup
        )
        saveSession()
    }

    fun nextIceLevel() {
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
        val target = st.nextCampaignLevel ?: (st.iceLevel + 1).coerceAtMost(iceCampaign.totalLevels())
        startIceLevel(target)
    }

    fun acceptIceSkip() {
        val curLvl = _uiState.value.iceLevel
        val (nextLvl, revealEv) = iceCampaign.acceptSkipLevel(curLvl)
        if (revealEv != null) {
            _uiState.update {
                it.copy(
                    noMoves = false,
                    campaignDialog = revealEv,
                    inSkippedCleanup = true
                )
            }
            prefs.edit().putInt("ice_level", nextLvl).putString("ice_grid", "").apply()
            refreshMenuStats()
        } else {
            startIceLevel(nextLvl)
        }
    }

    fun declineIceSkip() {
        val curLvl = _uiState.value.iceLevel
        iceCampaign.declineSkipOffer(curLvl)
        _uiState.update { it.copy(campaignDialog = null) }
        startIceLevel(curLvl)
    }

    fun startSkippedIceLevel(level: Int) {
        _uiState.update { it.copy(campaignDialog = null) }
        startIceLevel(level)
    }

    fun acceptNewIceLevels(resumeLevel: Int) {
        val target = resumeLevel.coerceIn(1, iceCampaign.totalLevels())
        _uiState.update { it.copy(campaignDialog = null) }
        if (target != _uiState.value.iceLevel || _uiState.value.isLevelCompleted) {
            startIceLevel(target)
        }
    }

    fun dismissNoMovesForBooster() {
        _uiState.update { it.copy(noMoves = false) }
        showTempBanner(t("⚡ Выбери бустер снизу!", "⚡ Pick a booster below!"))
    }

    fun replayIceFromStart() {
        iceCampaign.resetForReplayFromLevel1()
        _uiState.update { it.copy(campaignDialog = null, pendingCampaignEvent = null, nextCampaignLevel = null) }
        startIceLevel(1)
    }

    fun startNewGame(modeOverride: Match3Mode = _uiState.value.mode) {
        if (modeOverride == Match3Mode.ICE_CAMPAIGN) {
            val st = _uiState.value
            if (duelRng == null && !st.isLevelCompleted && !attemptFailRecorded) {
                attemptFailRecorded = true
                val offer = iceCampaign.recordFailedAttempt(st.iceLevel)
                if (offer != null) {
                    _uiState.update { it.copy(campaignDialog = offer) }
                    return
                }
            }
            startIceLevel(st.iceLevel)
            return
        }
        animJob?.cancel()
        undoStack.clear()
        val best = prefs.getInt("best_score", 0)
        val board = generatePlayableBoard()
        val cur = _uiState.value
        _uiState.value = Match3UiState(
            mode = Match3Mode.CLASSIC,
            classicBestScore = best,
            classicCurrentScore = 0,
            menuIceLevel = prefs.getInt("ice_level", 1).coerceAtLeast(1),
            iceGrid = List(M3_SIZE * M3_SIZE) { 0 },
            isLevelCompleted = false,
            board = board,
            score = 0,
            bestScore = best,
            selectedIndex = null,
            hintPair = null,
            isAnimating = false,
            canUndo = false,
            hammerCount = prefs.getInt("b_hammer", cur.hammerCount.coerceAtLeast(3)),
            bombCount = prefs.getInt("b_bomb", cur.bombCount.coerceAtLeast(3)),
            shuffleCount = prefs.getInt("b_shuffle", cur.shuffleCount.coerceAtLeast(3)),
            activeBooster = null,
            boardSpawnNanos = System.nanoTime(),
            statusBanner = null
        )
        saveSession()
    }

    private fun generateCampaignIce(level: Int): List<Int> {
        val layout = generateIcePattern(level)
        val cells = (0 until M3_SIZE * M3_SIZE).sortedWith(
            compareBy<Int> { if (level <= 20) 0 else if (layout[it] > 0) 0 else 1 }
                .thenBy { abs(it / M3_SIZE - 3.5f) + abs(it % M3_SIZE - 3.5f) }
        ).take(CampaignDifficulty.iceCells(level))
        val thickIce = cells.sortedBy { if (layout[it] == 2) 0 else 1 }
            .take(CampaignDifficulty.iceDoubleCells(level)).toSet()
        return MutableList(M3_SIZE * M3_SIZE) { 0 }.apply {
            for (i in cells) this[i] = if (i in thickIce) 2 else 1
        }
    }

    private fun generateIcePattern(level: Int): List<Int> {
        val ice = MutableList(M3_SIZE * M3_SIZE) { 0 }
        val pattern = (level - 1) % 6
        val doubleThreshold = (level >= 3)
        for (r in 0 until M3_SIZE) {
            for (c in 0 until M3_SIZE) {
                val hit = when (pattern) {
                    0 -> r in 2..5 && c in 2..5
                    1 -> (r == 1 || r == 6 || c == 1 || c == 6) && r in 1..6 && c in 1..6
                    2 -> abs(r - 3.5f) + abs(c - 3.5f) <= 3.6f
                    3 -> (r + c) % 2 == 0 && r in 1..6 && c in 1..6
                    4 -> r in 1..6 && (c in 1..2 || c in 5..6)
                    else -> r in 1..6 && c in 1..6 && !((r == 3 || r == 4) && (c == 3 || c == 4))
                }
                if (hit) {
                    val isCore = r in 3..4 && c in 3..4
                    ice[r * M3_SIZE + c] = if (doubleThreshold && (isCore || (level >= 7 && (r + c) % 3 == 0))) 2 else 1
                }
            }
        }
        return ice
    }

    fun undo(hubVm: HubSettingsViewModel) {
        if (_uiState.value.isAnimating) return
        val snap = undoStack.removeLastOrNull() ?: return
        hubVm.playUndoWhoosh()
        _uiState.update { st ->
            st.copy(
                board = snap.board,
                iceGrid = snap.iceGrid,
                score = snap.score,
                isLevelCompleted = false,
                selectedIndex = null,
                hintPair = null,
                canUndo = undoStack.isNotEmpty(),
                statusBanner = null
            )
        }
        saveSession()
    }

    fun showHint(hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isAnimating || cur.noMoves) return
        val move = findPlayableGemMove(cur.board, cur.mode) ?: return
        hubVm.playTileTick(3)
        _uiState.update { it.copy(hintPair = move, hintStartTimeNanos = System.nanoTime()) }
    }

    fun onBoosterClicked(type: Match3Booster, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isAnimating || cur.noMoves) return
        when (type) {
            Match3Booster.SHUFFLE -> {
                val price = StarEconomy.BASIC
                val useFree = cur.shuffleCount > 0
                if (!useFree && !hubVm.trySpendStars(price, if (duelRng == null) HubGame.MATCH_THREE else null)) {
                    hubVm.playBlockedBump()
                    showTempBanner(t("Подкопим? Нужно $price ⭐", "Let’s save up! Need $price ⭐"))
                    return
                }
                val fresh = generatePlayableBoard(colors = gemVariety(cur.mode, duelRng != null, cur.score))
                hubVm.playClearPop()
                _uiState.update { st ->
                    st.copy(
                        board = fresh,
                        selectedIndex = null,
                        hintPair = null,
                        activeBooster = null,
                        shuffleCount = if (useFree) st.shuffleCount - 1 else st.shuffleCount,
                        boardSpawnNanos = System.nanoTime(),
                        statusBanner = t("🔀 Самоцветы вперемешку!", "🔀 I’ve shuffled the gems!")
                    )
                }
                saveSession()
                clearBannerLater(t("🔀 Самоцветы вперемешку!", "🔀 I’ve shuffled the gems!"))
            }
            Match3Booster.HAMMER -> {
                if (cur.activeBooster == Match3Booster.HAMMER) {
                    _uiState.update { it.copy(activeBooster = null) }
                } else if (cur.hammerCount > 0 || hubVm.stars.value >= StarEconomy.UTILITY) {
                    hubVm.playButtonClick()
                    _uiState.update { it.copy(activeBooster = Match3Booster.HAMMER, selectedIndex = null) }
                } else {
                    hubVm.playBlockedBump()
                    showTempBanner(t("Подкопим? Нужно ${StarEconomy.UTILITY} ⭐", "Let’s save up! Need ${StarEconomy.UTILITY} ⭐"))
                }
            }
            Match3Booster.BOMB_3X3 -> {
                if (cur.activeBooster == Match3Booster.BOMB_3X3) {
                    _uiState.update { it.copy(activeBooster = null) }
                } else if (cur.bombCount > 0 || hubVm.stars.value >= StarEconomy.MAJOR) {
                    hubVm.playButtonClick()
                    _uiState.update { it.copy(activeBooster = Match3Booster.BOMB_3X3, selectedIndex = null) }
                } else {
                    hubVm.playBlockedBump()
                    showTempBanner(t("Подкопим? Нужно ${StarEconomy.MAJOR} ⭐", "Let’s save up! Need ${StarEconomy.MAJOR} ⭐"))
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

    private fun triggerTargetedBooster(booster: Match3Booster, centerIdx: Int, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        val price = if (booster == Match3Booster.HAMMER) StarEconomy.UTILITY else StarEconomy.MAJOR
        val useFree = if (booster == Match3Booster.HAMMER) cur.hammerCount > 0 else cur.bombCount > 0
        if (!useFree && !hubVm.trySpendStars(price, if (duelRng == null) HubGame.MATCH_THREE else null)) {
            hubVm.playBlockedBump()
            _uiState.update { it.copy(activeBooster = null) }
            showTempBanner(t("Подкопим? Нужно $price ⭐", "Let’s save up! Need $price ⭐"))
            return
        }

        undoStack.addLast(Match3Undo(cur.board, cur.iceGrid, cur.score))
        if (undoStack.size > 25) undoStack.removeFirst()

        val cr = centerIdx / M3_SIZE
        val cc = centerIdx % M3_SIZE
        val targetSet = HashSet<Int>()
        if (booster == Match3Booster.HAMMER) {
            targetSet.add(centerIdx)
        } else {
            for (dr in -1..1) {
                for (dc in -1..1) {
                    val nr = cr + dr
                    val nc = cc + dc
                    if (nr in 0 until M3_SIZE && nc in 0 until M3_SIZE) {
                        targetSet.add(nr * M3_SIZE + nc)
                    }
                }
            }
        }

        _uiState.update { st ->
            st.copy(
                activeBooster = null,
                selectedIndex = null,
                hintPair = null,
                isAnimating = true,
                canUndo = undoStack.isNotEmpty(),
                hammerCount = if (booster == Match3Booster.HAMMER && useFree) st.hammerCount - 1 else st.hammerCount,
                bombCount = if (booster == Match3Booster.BOMB_3X3 && useFree) st.bombCount - 1 else st.bombCount
            )
        }

        animJob?.cancel()
        animJob = viewModelScope.launch {
            val working = cur.board.toMutableList()
            val nowNs = System.nanoTime()
            val pops = targetSet.mapNotNull { i -> working[i]?.let { g -> PopGemFx(i, g, nowNs) } }
            val nextIce = _uiState.value.iceGrid.toMutableList()
            for (i in targetSet) {
                working[i] = null
                if (nextIce[i] > 0) nextIce[i] = nextIce[i] - 1
            }
            val gained = pops.size * 15
            val nextScore = _uiState.value.score + gained
            val nextBest = maxOf(_uiState.value.bestScore, nextScore)
            val refillColors = gemVariety(cur.mode, duelRng != null, nextScore)
            if (booster == Match3Booster.BOMB_3X3) hubVm.playVictoryChime() else hubVm.playClearPop()
            val bText = if (booster == Match3Booster.BOMB_3X3) t("💣 Ба-бах! Взрыв 3×3! +$gained", "💣 Boom! 3×3 blast! +$gained") else t("🔨 Хрусть! +$gained", "🔨 Crunch! +$gained")

            val wonIce = cur.mode == Match3Mode.ICE_CAMPAIGN && nextIce.all { it == 0 }
            if (wonIce) { hubVm.playVictoryChime(); if (duelRng == null) hubVm.awardOnce("campaign_match_" + cur.iceLevel, StarEconomy.campaign(StarEconomy.MATCH_ICE, cur.iceLevel), HubGame.MATCH_THREE) }
            val icePlan = if (wonIce && duelRng == null) {
                attemptFailRecorded = false
                iceCampaign.onLevelCompleted(cur.iceLevel)
            } else null
            _uiState.update { st ->
                st.copy(
                    board = working.toList(),
                    iceGrid = nextIce,
                    isLevelCompleted = wonIce,
                    nextCampaignLevel = icePlan?.nextLevel ?: st.nextCampaignLevel,
                    pendingCampaignEvent = icePlan?.event ?: st.pendingCampaignEvent,
                    inSkippedCleanup = if (cur.mode == Match3Mode.ICE_CAMPAIGN) iceCampaign.read().inSkippedCleanup else st.inSkippedCleanup,
                    score = nextScore,
                    bestScore = nextBest,
                    poppingFx = pops,
                    lastMatchGain = gained,
                    lastMatchCombo = 2,
                    lastMatchCenterIdx = centerIdx,
                    lastMatchStartNanos = nowNs,
                    statusBanner = bText
                )
            }
            delay(GameAnimation.millis(225))

            // Gravity & refill
            val fallStartNs = System.nanoTime()
            val falls = mutableListOf<FallGemFx>()
            val nextBoard = MutableList<GemCell?>(M3_SIZE * M3_SIZE) { null }
            for (c in 0 until M3_SIZE) {
                var writeRow = M3_SIZE - 1
                for (r in M3_SIZE - 1 downTo 0) {
                    val g = working[r * M3_SIZE + c]
                    if (g != null) {
                        nextBoard[writeRow * M3_SIZE + c] = g
                        if (writeRow != r) falls.add(FallGemFx(c, r.toFloat(), writeRow, g, fallStartNs))
                        writeRow--
                    }
                }
                var spawnOffset = 1
                while (writeRow >= 0) {
                    val fresh = GemCell((duelRng ?: Random).nextInt(refillColors), GemSpecial.NONE)
                    nextBoard[writeRow * M3_SIZE + c] = fresh
                    falls.add(FallGemFx(c, -spawnOffset.toFloat(), writeRow, fresh, fallStartNs))
                    spawnOffset++
                    writeRow--
                }
            }
            _uiState.update { it.copy(board = nextBoard.toList(), poppingFx = emptyList(), fallingFx = falls) }
            delay(GameAnimation.millis(220))
            val stuck = !wonIce && findPlayableGemMove(nextBoard, cur.mode) == null
            _uiState.update { it.copy(board = nextBoard, noMoves = stuck, fallingFx = emptyList(), isAnimating = false) }
            saveSession()
            clearBannerLater(bText)
        }
    }

    fun onCellTapped(col: Int, row: Int, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isAnimating || cur.noMoves) return
        if (col !in 0 until M3_SIZE || row !in 0 until M3_SIZE) return
        val idx = row * M3_SIZE + col
        if (cur.board[idx] == null) return

        val armed = cur.activeBooster
        if (armed == Match3Booster.HAMMER || armed == Match3Booster.BOMB_3X3) {
            triggerTargetedBooster(armed, idx, hubVm)
            return
        }

        if (cur.mode.tapActivatesBonus && cur.board[idx]?.special != GemSpecial.NONE) {
            attemptSwap(idx, idx, hubVm)
            return
        }

        val sel = cur.selectedIndex
        if (sel == null) {
            hubVm.playTileTick(0)
            _uiState.update { it.copy(selectedIndex = idx, selectedAtNanos = System.nanoTime()) }
            return
        }
        if (sel == idx) {
            _uiState.update { it.copy(selectedIndex = null) }
            return
        }

        val sc = sel % M3_SIZE
        val sr = sel / M3_SIZE
        if (abs(sc - col) + abs(sr - row) == 1) {
            attemptSwap(sel, idx, hubVm)
        } else {
            hubVm.playTileTick(0)
            _uiState.update { it.copy(selectedIndex = idx, selectedAtNanos = System.nanoTime()) }
        }
    }

    fun onSwipeFrom(col: Int, row: Int, dCol: Int, dRow: Int, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isAnimating || cur.noMoves) return
        if (cur.activeBooster != null) { onCellTapped(col, row, hubVm); return }
        val nc = col + dCol
        val nr = row + dRow
        if (col !in 0 until M3_SIZE || row !in 0 until M3_SIZE) return
        if (nc !in 0 until M3_SIZE || nr !in 0 until M3_SIZE) return
        attemptSwap(row * M3_SIZE + col, nr * M3_SIZE + nc, hubVm)
    }

    private fun attemptSwap(a: Int, b: Int, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isAnimating || cur.noMoves) return
        val gemA = cur.board[a] ?: return
        val gemB = cur.board[b] ?: return

        val swappedBoard = cur.board.toMutableList()
        swappedBoard[a] = gemB
        swappedBoard[b] = gemA

        val singleSpecial = a == b && cur.mode.tapActivatesBonus && gemA.special != GemSpecial.NONE
        if (!singleSpecial && abs(a % M3_SIZE - b % M3_SIZE) + abs(a / M3_SIZE - b / M3_SIZE) != 1) return
        val bothSpecial = a != b && gemA.special != GemSpecial.NONE && gemB.special != GemSpecial.NONE
        val runs = if (singleSpecial) emptyList() else findMatchRuns(swappedBoard)
        val valid = if (cur.mode.tapActivatesBonus) singleSpecial || bothSpecial || runs.isNotEmpty()
            else bothSpecial || (gemA.colorIndex != gemB.colorIndex && runs.any { a in it.indices || b in it.indices })

        animJob?.cancel()
        animJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    selectedIndex = null,
                    hintPair = null,
                    isAnimating = true,
                    swapAnim = if (singleSpecial) null else SwapAnim(a, b, gemA, gemB, isRevert = false, startTimeNanos = System.nanoTime())
                )
            }
            if (!singleSpecial) {
                hubVm.playTileTick(1)
                delay(GameAnimation.millis(170))
            }

            if (!valid) {
                hubVm.playBlockedBump()
                _uiState.update {
                    it.copy(
                        swapAnim = SwapAnim(a, b, gemB, gemA, isRevert = true, startTimeNanos = System.nanoTime())
                    )
                }
                delay(GameAnimation.millis(170))
                _uiState.update { it.copy(isAnimating = false, swapAnim = null) }
                return@launch
            }

            // Save undo snapshot before mutating board
            undoStack.addLast(Match3Undo(cur.board, cur.iceGrid, cur.score))
            if (undoStack.size > 25) undoStack.removeFirst()

            var workingBoard: MutableList<GemCell?> = swappedBoard
            _uiState.update {
                it.copy(
                    board = workingBoard.toList(),
                    swapAnim = null,
                    canUndo = undoStack.isNotEmpty()
                )
            }

            var combo = 0
            var initialSpecialCombo = bothSpecial
            var preferredSpawns = setOf(a, b)

            while (true) {
                val clearSet = HashSet<Int>()
                val spawnSpecials = HashMap<Int, GemCell>()
                val mergedSpecials = HashSet<Int>(2)
                val blastRadii = linkedMapOf<Int, Int>()

                if (singleSpecial && combo == 0) {
                    clearSet.add(a)
                } else if (initialSpecialCombo) {
                    initialSpecialCombo = false
                    clearSet.add(a)
                    clearSet.add(b)
                    clearSet.addAll(combinedGemArea(b, gemA.special, gemB.special))
                    if (gemA.special == gemB.special ||
                        (gemA.special != GemSpecial.BOMB && gemB.special != GemSpecial.BOMB)
                    ) {
                        // The merged effect consumes both gems at the destination.
                        mergedSpecials.add(a)
                        mergedSpecials.add(b)
                        if (gemA.special == GemSpecial.BOMB) blastRadii[b] = 2
                    }
                } else {
                    val foundRuns = findMatchRuns(workingBoard)
                    if (foundRuns.isEmpty()) break

                    // Detect L / T intersections for Bomb creation
                    val cellToRuns = HashMap<Int, MutableList<MatchRun>>()
                    for (run in foundRuns) {
                        for (idx in run.indices) {
                            clearSet.add(idx)
                            cellToRuns.getOrPut(idx) { mutableListOf() }.add(run)
                        }
                    }

                    val handledRuns = HashSet<MatchRun>()
                    for ((idx, list) in cellToRuns) {
                        if (list.size >= 2) {
                            val colIdx = list.first().colorIndex
                            spawnSpecials[idx] = GemCell(colIdx, GemSpecial.BOMB)
                            handledRuns.addAll(list)
                        }
                    }

                    for (run in foundRuns) {
                        if (run in handledRuns) continue
                        val special = specialForGemLine(run.indices.size, run.horizontal)
                        if (special == GemSpecial.NONE) continue
                        val fallback = if (special == GemSpecial.BOMB) run.indices.size / 2 else 1
                        val target = run.indices.firstOrNull { it in preferredSpawns } ?: run.indices[fallback]
                        spawnSpecials[target] = GemCell(run.colorIndex, special)
                    }
                }

                if (cur.mode.tapActivatesBonus) {
                    expandGemChain(workingBoard, clearSet, mergedSpecials, blastRadii)
                } else if (bothSpecial && combo == 0) {
                    // The pair's combined area is already present. Other hits do not detonate.
                    if (gemA.special == GemSpecial.BOMB || gemB.special == GemSpecial.BOMB)
                        blastRadii[b] = if (gemA.special == gemB.special) 2 else 1
                } else {
                    expandMatchedBonuses(workingBoard, clearSet, blastRadii)
                }

                combo++
                val nowNs = System.nanoTime()
                val pops = clearSet.mapNotNull { idx ->
                    val g = workingBoard[idx] ?: return@mapNotNull null
                    PopGemFx(idx, g, nowNs)
                }

                val nextIce = _uiState.value.iceGrid.toMutableList()
                val iceBroken = clearSet.count { nextIce[it] > 0 }
                for (idx in clearSet) {
                    workingBoard[idx] = null
                    if (nextIce[idx] > 0) nextIce[idx] = nextIce[idx] - 1
                }
                for ((idx, spGem) in spawnSpecials) {
                    workingBoard[idx] = spGem
                }

                val gained = clearSet.size * 10 * combo + spawnSpecials.size * 25
                if (duelRng == null) hubVm.recordMove(HubGame.MATCH_THREE, clearSet.size, combo, specials = spawnSpecials.size, ice = iceBroken, first = combo == 1)
                if (combo == 2 || (combo == 1 && spawnSpecials.isNotEmpty())) hubVm.addStars(2, if (duelRng == null) HubGame.MATCH_THREE else null)
                val nextScore = _uiState.value.score + gained
                val nextBest = maxOf(_uiState.value.bestScore, nextScore)
                val refillColors = gemVariety(cur.mode, duelRng != null, nextScore)
                val banner = when {
                    combo >= 3 -> { if (duelRng != null) hubVm.duelManager.sendAttack(1); t("🔥 Каскад ×$combo! Ещё! +$gained", "🔥 Cascade ×$combo! Keep going! +$gained") }
                    combo == 2 -> t("✨ Комбо ×2! Ловко! +$gained", "✨ Combo ×2! Nice! +$gained")
                    spawnSpecials.isNotEmpty() -> t("💎 Лови супер-фишку! +$gained", "💎 Catch a Super Gem! +$gained")
                    else -> null
                }

                when {
                    combo >= 3 -> hubVm.playVictoryChime()
                    combo == 2 || spawnSpecials.isNotEmpty() || clearSet.size >= 5 -> hubVm.playClearPop()
                    else -> hubVm.playTileTick(min(9, combo + 2))
                }

                _uiState.update { st ->
                    st.copy(
                        board = workingBoard.toList(),
                        iceGrid = nextIce,
                        score = nextScore,
                        bestScore = nextBest,
                        poppingFx = pops,
                        blastFx = blastRadii.map { (index, radius) -> GemBlastFx(index, radius, nowNs) },
                        lastMatchGain = gained,
                        lastMatchCombo = combo,
                        lastMatchCenterIdx = clearSet.firstOrNull() ?: 27,
                        lastMatchStartNanos = nowNs,
                        statusBanner = banner ?: st.statusBanner
                    )
                }
                delay(GameAnimation.millis(225))

                // Gravity collapse & top refills
                val fallStartNs = System.nanoTime()
                val falls = mutableListOf<FallGemFx>()
                val nextBoard = MutableList<GemCell?>(M3_SIZE * M3_SIZE) { null }

                for (c in 0 until M3_SIZE) {
                    var writeRow = M3_SIZE - 1
                    for (r in M3_SIZE - 1 downTo 0) {
                        val g = workingBoard[r * M3_SIZE + c]
                        if (g != null) {
                            nextBoard[writeRow * M3_SIZE + c] = g
                            if (writeRow != r) {
                                falls.add(FallGemFx(c, r.toFloat(), writeRow, g, fallStartNs))
                            }
                            writeRow--
                        }
                    }
                    var spawnOffset = 1
                    while (writeRow >= 0) {
                        val fresh = GemCell((duelRng ?: Random).nextInt(refillColors), GemSpecial.NONE)
                        nextBoard[writeRow * M3_SIZE + c] = fresh
                        falls.add(FallGemFx(c, -spawnOffset.toFloat(), writeRow, fresh, fallStartNs))
                        spawnOffset++
                        writeRow--
                    }
                }

                workingBoard = nextBoard
                preferredSpawns = emptySet()

                _uiState.update { st ->
                    st.copy(
                        board = workingBoard.toList(),
                        poppingFx = emptyList(),
                        blastFx = emptyList(),
                        fallingFx = falls
                    )
                }
                delay(GameAnimation.millis(220))
                _uiState.update { it.copy(fallingFx = emptyList()) }
            }

            val curSnap = _uiState.value
            val completedIce = curSnap.mode == Match3Mode.ICE_CAMPAIGN && curSnap.iceGrid.all { it == 0 }
            val stuckNoMoves = !completedIce && findPlayableGemMove(workingBoard, curSnap.mode) == null
            if (completedIce) {
                hubVm.playVictoryChime()
                if (duelRng == null) hubVm.awardOnce("campaign_match_" + cur.iceLevel, StarEconomy.campaign(StarEconomy.MATCH_ICE, cur.iceLevel), HubGame.MATCH_THREE)
            }
            val icePlan = if (completedIce && duelRng == null) {
                attemptFailRecorded = false
                iceCampaign.onLevelCompleted(curSnap.iceLevel)
            } else null
            val skipOffer = if (stuckNoMoves && duelRng == null && curSnap.mode == Match3Mode.ICE_CAMPAIGN && !attemptFailRecorded) {
                attemptFailRecorded = true
                iceCampaign.recordFailedAttempt(curSnap.iceLevel)
            } else null
            _uiState.update {
                it.copy(
                    isAnimating = false,
                    isLevelCompleted = completedIce,
                    noMoves = stuckNoMoves,
                    nextCampaignLevel = icePlan?.nextLevel ?: it.nextCampaignLevel,
                    pendingCampaignEvent = icePlan?.event ?: it.pendingCampaignEvent,
                    campaignDialog = skipOffer ?: it.campaignDialog,
                    inSkippedCleanup = if (curSnap.mode == Match3Mode.ICE_CAMPAIGN) iceCampaign.read().inSkippedCleanup else it.inSkippedCleanup
                )
            }
            saveSession()

            if (!completedIce) {
                hubVm.foxPraise.offer(FoxMoves.gems(combo, bothSpecial, runs.any { it.indices.size >= 5 }))
            }
            val activeBanner = _uiState.value.statusBanner
            if (activeBanner != null) {
                viewModelScope.launch {
                    delay(1700L)
                    _uiState.update { st -> if (st.statusBanner == activeBanner) st.copy(statusBanner = null) else st }
                }
            }
        }
    }

    private fun findMatchRuns(board: List<GemCell?>): List<MatchRun> {
        val runs = mutableListOf<MatchRun>()
        // Horizontal runs
        for (r in 0 until M3_SIZE) {
            var c = 0
            while (c < M3_SIZE) {
                val g = board[r * M3_SIZE + c]
                if (g == null) {
                    c++
                    continue
                }
                var end = c + 1
                while (end < M3_SIZE && board[r * M3_SIZE + end]?.colorIndex == g.colorIndex) {
                    end++
                }
                if (end - c >= 3) {
                    runs.add(MatchRun((c until end).map { r * M3_SIZE + it }, horizontal = true, colorIndex = g.colorIndex))
                }
                c = end
            }
        }
        // Vertical runs
        for (c in 0 until M3_SIZE) {
            var r = 0
            while (r < M3_SIZE) {
                val g = board[r * M3_SIZE + c]
                if (g == null) {
                    r++
                    continue
                }
                var end = r + 1
                while (end < M3_SIZE && board[end * M3_SIZE + c]?.colorIndex == g.colorIndex) {
                    end++
                }
                if (end - r >= 3) {
                    runs.add(MatchRun((r until end).map { it * M3_SIZE + c }, horizontal = false, colorIndex = g.colorIndex))
                }
                r = end
            }
        }
        return runs
    }

    private fun generatePlayableBoard(rng: Random = duelRng ?: Random, colors: Int = BASE_GEM_COUNT): List<GemCell?> {
        repeat(25) {
            val board = MutableList<GemCell?>(M3_SIZE * M3_SIZE) { null }
            for (r in 0 until M3_SIZE) {
                for (c in 0 until M3_SIZE) {
                    val forbidden = HashSet<Int>(2)
                    if (c >= 2) {
                        val c1 = board[r * M3_SIZE + c - 1]?.colorIndex
                        val c2 = board[r * M3_SIZE + c - 2]?.colorIndex
                        if (c1 != null && c1 == c2) forbidden.add(c1)
                    }
                    if (r >= 2) {
                        val c1 = board[(r - 1) * M3_SIZE + c]?.colorIndex
                        val c2 = board[(r - 2) * M3_SIZE + c]?.colorIndex
                        if (c1 != null && c1 == c2) forbidden.add(c1)
                    }
                    val allowed = (0 until colors).filter { it !in forbidden }
                    val chosen = allowed[rng.nextInt(allowed.size)]
                    board[r * M3_SIZE + c] = GemCell(chosen, GemSpecial.NONE)
                }
            }
            if (findValidSwap(board) != null) return board
        }
        val fallback = MutableList<GemCell?>(M3_SIZE * M3_SIZE) { GemCell((it + it / M3_SIZE) % colors) }
        // Guarantee an immediate valid horizontal swap at (0,0)-(1,0) -> match on col 0/1
        fallback[0] = GemCell(0)
        fallback[1] = GemCell(0)
        fallback[2] = GemCell(1)
        fallback[3] = GemCell(0)
        return fallback
    }

    fun saveSession() {
        val st = _uiState.value
        if (duelRng != null || st.board.all { it == null }) return
        val pfx = st.mode.prefPrefix
        val serialized = st.board.joinToString(",") { g ->
            if (g == null) "-" else "${g.colorIndex}:${g.special.ordinal}"
        }
        val editor = prefs.edit()
            .putString("${pfx}board", serialized)
            .putInt("${pfx}score", st.score)
            .putInt("${pfx}best_score", st.bestScore)
            .putInt("b_hammer", st.hammerCount)
            .putInt("b_bomb", st.bombCount)
            .putInt("b_shuffle", st.shuffleCount)
        if (st.mode == Match3Mode.ICE_CAMPAIGN) {
            val savedLvl = if (st.isLevelCompleted) {
                st.nextCampaignLevel ?: st.iceLevel
            } else {
                st.iceLevel
            }
            editor.putInt("ice_level", savedLvl.coerceIn(1, iceCampaign.totalLevels()))
            editor.putString("ice_grid", if (st.isLevelCompleted) "" else st.iceGrid.joinToString(","))
        }
        editor.apply()
        refreshMenuStats()
    }

    private fun restoreSession(mode: Match3Mode): Boolean {
        val pfx = mode.prefPrefix
        val raw = prefs.getString("${pfx}board", null) ?: return false
        return runCatching {
            val parts = raw.split(",")
            if (parts.size != M3_SIZE * M3_SIZE) return false
            val allowedColors = gemVariety(mode, false, prefs.getInt("${pfx}score", 0))
            val board = parts.map { tok ->
                if (tok == "-") {
                    GemCell(Random.nextInt(allowedColors))
                } else {
                    val p = tok.split(":")
                    val ci = (p.getOrNull(0)?.toIntOrNull() ?: 0).coerceIn(0, allowedColors - 1)
                    val sp = p.getOrNull(1)?.toIntOrNull()?.let(::restoredGemSpecial) ?: GemSpecial.NONE
                    GemCell(ci, sp)
                }
            }
            val iceLvl = prefs.getInt("ice_level", 1).coerceAtLeast(1)
            val iceGrid = if (mode == Match3Mode.ICE_CAMPAIGN) {
                val iceRaw = prefs.getString("ice_grid", null)
                if (iceRaw.isNullOrBlank()) return false
                val parsed = iceRaw.split(",").map { it.toIntOrNull() ?: 0 }
                if (parsed.size != M3_SIZE * M3_SIZE || parsed.all { it == 0 }) return false
                parsed
            } else {
                List(M3_SIZE * M3_SIZE) { 0 }
            }
            val score = prefs.getInt("${pfx}score", 0)
            val best = prefs.getInt("${pfx}best_score", score).coerceAtLeast(score)
            val stuck = findPlayableGemMove(board, mode) == null
            _uiState.value = Match3UiState(
                mode = mode,
                classicBestScore = prefs.getInt("best_score", 0),
                classicCurrentScore = prefs.getInt("score", 0),
                iceLevel = iceLvl,
                menuIceLevel = iceLvl,
                iceGrid = iceGrid,
                isLevelCompleted = false,
                board = board, noMoves = stuck,
                score = score,
                bestScore = best,
                hammerCount = prefs.getInt("b_hammer", 3),
                bombCount = prefs.getInt("b_bomb", 3),
                shuffleCount = prefs.getInt("b_shuffle", 3)
            )
            true
        }.getOrDefault(false)
    }
}

@Composable
fun Match3GameHost(
    hubVm: HubSettingsViewModel,
    maxSupportedRefreshHz: Int,
    duelSeed: Long? = null,
    resumeMode: String? = null,
    onOpenDuel: () -> Unit = {},
    onExitToHub: () -> Unit
) {
    val vm: Match3ViewModel = viewModel()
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
            Match3Mode.entries.firstOrNull { it.name == resumeMode }?.let {
                vm.selectMode(it)
                inModeMenu = false
            }
        }
    }
    RecordSoloJourney(hubVm, HubGame.MATCH_THREE, state.mode.name, duelSeed == null && !inModeMenu, state.bestScore.takeIf { state.mode == Match3Mode.CLASSIC })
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
    val iceLeft = state.iceGrid.count { it > 0 }
    LaunchedEffect(isDuel, iceLeft, state.isLevelCompleted, state.noMoves) {
        if (!isDuel) return@LaunchedEffect
        hubVm.duelManager.reportProgress(
            score = state.score,
            progressLabel = t("Лёд: $iceLeft", "Ice: $iceLeft"),
            force = state.isLevelCompleted
        )
        if (vm.uiState.value.noMoves) hubVm.duelManager.reportLocalLoss(state.score)
        else if (state.isLevelCompleted) hubVm.duelManager.reportLocalWin(state.score)
    }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showTutorial by rememberSaveable { mutableStateOf(false) }

    if (inModeMenu) {
        StudioModeMenuScreen(
            game = HubGame.MATCH_THREE,
            hubVm = hubVm,
            maxSupportedRefreshHz = maxSupportedRefreshHz,
            classicMode = StudioModeCardSpec(
                title = tr("Классика 8×8", "Classic 8×8"),
                badge = tr("КЛАССИКА", "CLASSIC"),
                subtitle = tr("Новые цвета на 1500 и 4500. Береги ходы и бонусные камни.", "New colors at 1,500 and 4,500. Save swaps and special gems."),
                statusText = if (state.classicBestScore > 0) tr("Рекорд: ${state.classicBestScore} • Текущий: ${state.classicCurrentScore}", "Best: ${state.classicBestScore} • Now: ${state.classicCurrentScore}") else tr("Старт с 6 цветов", "Start with 6 colors"),
                icon = ChillIconType.GEM,
                isChallenge = false,
                onClick = {
                    vm.selectMode(Match3Mode.CLASSIC)
                    inModeMenu = false
                    if (hubVm.shouldShowTutorial(HubGame.MATCH_THREE)) showTutorial = true
                }
            ),
            challengeMode = StudioModeCardSpec(
                title = tr("Лёд 8×8", "Ice 8×8"),
                badge = tr("УРОВНИ от ${StarEconomy.MATCH_ICE} ⭐", "LEVELS ${StarEconomy.MATCH_ICE}+ ⭐"),
                subtitle = tr("Расколи весь 1- и 2-слойный лёд под самоцветами, чтобы пройти уровень!", "Shatter all 1- and 2-layer ice tiles beneath the gems to win!"),
                statusText = tr("Уровень ${state.menuIceLevel}", "Level ${state.menuIceLevel}"),
                icon = ChillIconType.SNOWFLAKE,
                isChallenge = true,
                onClick = {
                    vm.selectMode(Match3Mode.ICE_CAMPAIGN)
                    inModeMenu = false
                    if (hubVm.shouldShowTutorial(HubGame.MATCH_THREE)) showTutorial = true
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
            !state.noMoves && !state.isLevelCompleted && state.campaignDialog == null -> showBackMenu = true
            else -> { vm.saveSession(); inModeMenu = true }
        }
    }

    val latestState by rememberUpdatedState(state)
    val latestVm by rememberUpdatedState(vm)
    val latestHubVm by rememberUpdatedState(hubVm)

    val restingLayer = rememberBoardLayer(palette, state.board, state.swapAnim, state.fallingFx, state.selectedIndex, state.hintPair)
    val backgroundLayer = rememberBoardLayer(palette, state.iceGrid, state.mode)
    val fallingIndices = remember(state.fallingFx) {
        state.fallingFx.mapTo(HashSet()) { it.toRow * M3_SIZE + it.col }
    }
    val boardClock = com.chill.box.core.rememberBoardClock()
    val signalMotion = com.chill.box.core.LocalMotionSignal.current
    var frameTimeNanos by remember { mutableLongStateOf(System.nanoTime()) }
    val scratchPath = remember { Path() }
    val studioTypeface = rememberStudioTypeface(palette.isRetro)
    val textPaint = remember(studioTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = studioTypeface
        }
    }

    val hasMotionFx = state.swapAnim != null || state.poppingFx.isNotEmpty() || state.fallingFx.isNotEmpty()
    LaunchedEffect(hasMotionFx, state.lastMatchStartNanos, state.hintPair, state.hintStartTimeNanos, state.selectedIndex, state.selectedAtNanos, state.boardSpawnNanos) {
        val popTxtEnd = if (state.lastMatchGain > 0 && state.lastMatchStartNanos > 0L) state.lastMatchStartNanos + GameAnimation.nanos(560) else 0L
        val hintEnd = maxOf(if (state.hintPair != null) state.hintStartTimeNanos + GameAnimation.nanos(2200) else 0L, popTxtEnd)
        val selEnd = if (state.selectedIndex != null) state.selectedAtNanos + GameAnimation.nanos(2600) else 0L
        val spawnEnd = state.boardSpawnNanos + GameAnimation.nanos(520)
        val maxEnd = maxOf(hintEnd, selEnd, spawnEnd)
        if (!hasMotionFx && System.nanoTime() >= maxEnd) return@LaunchedEffect
        while (true) {
            val moving = hasMotionFx || frameTimeNanos < maxOf(popTxtEnd, spawnEnd)
            if (moving) signalMotion()
            val now = boardClock.next { frameTimeNanos = it }
            if (!hasMotionFx && now >= maxEnd) break
            if (!moving) kotlinx.coroutines.delay(25L)
        }
    }

    val boardCanvas: @Composable (Modifier) -> Unit = { mod ->
        Canvas(
            modifier = mod
                .studioComboBloomShader(palette.useShaders, if(state.lastMatchCombo>=2) state.lastMatchStartNanos else 0L) { frameTimeNanos }
                .pointerInput(Unit) {
                val swipeSlopPx = 22.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (latestState.isAnimating) return@awaitEachGesture

                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val pad = 6f * this.density
                    val side = minOf(w - pad * 2f, h - pad * 2f).coerceAtLeast(160f * this.density)
                    val left = (w - side) / 2f
                    val top = (h - side) / 2f
                    val cell = side / M3_SIZE

                    val startCol = ((down.position.x - left) / cell).toInt()
                    val startRow = ((down.position.y - top) / cell).toInt()
                    if (startCol !in 0 until M3_SIZE || startRow !in 0 until M3_SIZE) return@awaitEachGesture

                    var swiped = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (!swiped) {
                                latestVm.onCellTapped(startCol, startRow, latestHubVm)
                            }
                            break
                        }
                        if (!swiped && change.positionChanged()) {
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            if (abs(dx) > swipeSlopPx || abs(dy) > swipeSlopPx) {
                                change.consume()
                                swiped = true
                                val (dc, dr) = if (abs(dx) >= abs(dy)) {
                                    (if (dx > 0f) 1 else -1) to 0
                                } else {
                                    0 to (if (dy > 0f) 1 else -1)
                                }
                                latestVm.onSwipeFrom(startCol, startRow, dc, dr, latestHubVm)
                            }
                        }
                    }
                }
            }
        ) {
            val pad = 6f * this.density
            val side = minOf(size.width - pad * 2f, size.height - pad * 2f).coerceAtLeast(160f * this.density)
            val left = (size.width - side) / 2f
            val top = (size.height - side) / 2f
            val cell = side / M3_SIZE
            val gap = (cell * 0.08f).coerceIn(2f, 5f)
            val framePad = 5f * this.density
            val wellCorner = if (palette.isRetro) CornerRadius(2f, 2f) else CornerRadius(cell * 0.22f, cell * 0.22f)
            cachedBoard(backgroundLayer) {
                drawStyledBoardFrame(
                    left = left - framePad,
                    top = top - framePad,
                    width = side + framePad * 2f,
                    height = side + framePad * 2f,
                    palette = palette,
                    cartoonCornerDp = 24f
                )

                for (r in 0 until M3_SIZE) {
                    for (c in 0 until M3_SIZE) {
                        val wx = left + c * cell + gap / 2f
                        val wy = top + r * cell + gap / 2f
                        val ws = cell - gap
                        drawStyledWell(x = wx, y = wy, size = ws, palette = palette)
                        val iceLayer = if (state.mode == Match3Mode.ICE_CAMPAIGN) state.iceGrid.getOrElse(r * M3_SIZE + c) { 0 } else 0
                        if (iceLayer > 0) {
                            val iceTopCol = when {
                                palette.isHighContrast -> if (iceLayer >= 2) Color(0xFF00E5FF) else Color(0xFF00B8D4).copy(alpha = 0.72f)
                                !palette.isDarkSurface -> if (iceLayer >= 2) Color(0xFF0284C7).copy(alpha = 0.90f) else Color(0xFF0EA5E9).copy(alpha = 0.68f)
                                else -> if (iceLayer >= 2) Color(0xFF0284C7).copy(alpha = 0.86f) else Color(0xFF38BDF8).copy(alpha = 0.58f)
                            }
                            val iceBotCol = when {
                                palette.isHighContrast -> if (iceLayer >= 2) Color(0xFF0091EA) else Color(0xFF006064).copy(alpha = 0.72f)
                                !palette.isDarkSurface -> if (iceLayer >= 2) Color(0xFF0369A1).copy(alpha = 0.94f) else Color(0xFF0284C7).copy(alpha = 0.76f)
                                else -> if (iceLayer >= 2) Color(0xFF075985).copy(alpha = 0.90f) else Color(0xFF0284C7).copy(alpha = 0.64f)
                            }
                            val outerRim = when {
                                palette.isHighContrast -> Color.White
                                !palette.isDarkSurface -> if (iceLayer >= 2) Color(0xFF0C4A6E) else Color(0xFF0369A1)
                                else -> if (iceLayer >= 2) Color(0xFFE0F2FE) else Color(0xFF7DD3FC)
                            }
                            drawRoundRect(
                                brush = Brush.verticalGradient(listOf(iceTopCol, iceBotCol), wy, wy + ws),
                                topLeft = Offset(wx, wy),
                                size = Size(ws, ws),
                                cornerRadius = wellCorner
                            )
                            drawLine(
                                color = Color.White.copy(alpha = if (iceLayer >= 2) 0.80f else 0.62f),
                                start = Offset(wx + ws * 0.14f, wy + ws * 0.34f),
                                end = Offset(wx + ws * 0.34f, wy + ws * 0.14f),
                                strokeWidth = if (iceLayer >= 2) 2.6f else 2.0f,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = Color.White.copy(alpha = if (iceLayer >= 2) 0.68f else 0.48f),
                                start = Offset(wx + ws * 0.66f, wy + ws * 0.86f),
                                end = Offset(wx + ws * 0.86f, wy + ws * 0.66f),
                                strokeWidth = if (iceLayer >= 2) 2.4f else 1.8f,
                                cap = StrokeCap.Round
                            )
                            drawRoundRect(
                                color = outerRim,
                                topLeft = Offset(wx + 1.2f, wy + 1.2f),
                                size = Size(ws - 2.4f, ws - 2.4f),
                                cornerRadius = wellCorner,
                                style = Stroke(width = if (iceLayer >= 2) 3.4f else 2.4f)
                            )
                            drawRoundRect(
                                color = Color.White.copy(alpha = if (iceLayer >= 2) 0.86f else 0.58f),
                                topLeft = Offset(wx + 3.6f, wy + 3.6f),
                                size = Size(ws - 7.2f, ws - 7.2f),
                                cornerRadius = wellCorner,
                                style = Stroke(width = if (iceLayer >= 2) 1.8f else 1.2f)
                            )
                            if (iceLayer >= 2) {
                                drawLine(
                                    color = Color.White.copy(alpha = 0.86f),
                                    start = Offset(wx + ws * 0.16f, wy + ws * 0.16f),
                                    end = Offset(wx + ws * 0.84f, wy + ws * 0.84f),
                                    strokeWidth = 2.4f,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
            }

            val swap = state.swapAnim
            val gemSize = cell * 0.80f
            val spawning = frameTimeNanos < state.boardSpawnNanos + GameAnimation.nanos(220) + (M3_SIZE-1)*GameAnimation.nanos(36)
            fun DrawScope.pieces(moving:Boolean) {
                for (idx in 0 until M3_SIZE * M3_SIZE) {

                    if (!spawning && (state.selectedIndex==idx || state.hintPair?.first==idx || state.hintPair?.second==idx) != moving) continue
                    if (swap != null && (idx == swap.a || idx == swap.b)) continue
                    if (idx in fallingIndices) continue
                    val gem = state.board[idx] ?: continue

                    val r = idx / M3_SIZE
                    val c = idx % M3_SIZE
                    val cx = left + (c + 0.5f) * cell
                    val cy = top + (r + 0.5f) * cell

                    val isSelected = state.selectedIndex == idx
                    val isHinted = state.hintPair?.let { it.first == idx || it.second == idx } == true
                    val hintPulse = if (isHinted) {
                        val elapsed = frameTimeNanos - state.hintStartTimeNanos
                        if (elapsed < GameAnimation.nanos(2200)) {
                            0.55f + 0.45f * sin(GameAnimation.seconds(elapsed) * 9.0).toFloat()
                        } else {
                            0.85f
                        }
                    } else {
                        0f
                    }

                    if (isSelected || hintPulse > 0f) {
                        val glowColor = if (isSelected) palette.accentSage else palette.accentBlue
                        drawRoundRect(
                            color = glowColor.copy(alpha = if (isSelected) 0.28f else 0.24f * hintPulse),
                            topLeft = Offset(left + c * cell + gap / 2f, top + r * cell + gap / 2f),
                            size = Size(cell - gap, cell - gap),
                            cornerRadius = wellCorner
                        )
                        drawRoundRect(
                            color = glowColor,
                            topLeft = Offset(left + c * cell + gap / 2f, top + r * cell + gap / 2f),
                            size = Size(cell - gap, cell - gap),
                            cornerRadius = wellCorner,
                            style = Stroke(width = if (palette.isHighContrast) 3.5f else 2.6f)
                        )
                    }

                    val diagDelay = (c + r) * GameAnimation.nanos(18)
                    val spawnRaw = ((frameTimeNanos - state.boardSpawnNanos - diagDelay) / GameAnimation.nanos(220).toFloat()).coerceIn(0f, 1f)
                    val spawnScale = if (spawnRaw >= 1f) 1f else ChillMotion.easeOutBack(spawnRaw, overshoot = 1.25f)
                    if (spawnScale <= 0.03f) continue
                    val selPulse = if (isSelected) {
                        val elapsedSel = frameTimeNanos - state.selectedAtNanos
                        if (elapsedSel < GameAnimation.nanos(2600)) {
                            1.08f + 0.05f * sin(GameAnimation.seconds(elapsedSel) * 8.0).toFloat()
                        } else {
                            1.08f
                        }
                    } else {
                        1f + hintPulse * 0.06f
                    }
                    drawMatch3Gem(
                        center = Offset(cx, cy),
                        size = gemSize * selPulse * spawnScale,
                        gem = gem,
                        palette = palette,
                        alpha = spawnRaw.coerceIn(0f, 1f),
                        scratchPath = scratchPath,
                        textPaint = textPaint
                    )
                }
            }
            if (!spawning) cachedBoard(restingLayer) { pieces(false) }
            if (spawning || state.selectedIndex != null || state.hintPair != null) pieces(true)

            if (swap != null) {
                val rawT = GameAnimation.progress(frameTimeNanos, swap.startTimeNanos, swap.durationNanos)
                val t = 1f - (1f - rawT) * (1f - rawT) * (1f - rawT)
                val ax = left + (swap.a % M3_SIZE + 0.5f) * cell
                val ay = top + (swap.a / M3_SIZE + 0.5f) * cell
                val bx = left + (swap.b % M3_SIZE + 0.5f) * cell
                val by = top + (swap.b / M3_SIZE + 0.5f) * cell

                val posA = Offset(ax + (bx - ax) * t, ay + (by - ay) * t)
                val posB = Offset(bx + (ax - bx) * t, by + (ay - by) * t)

                drawMatch3Gem(posB, gemSize, swap.gemB, palette, 1f, scratchPath, textPaint)
                drawMatch3Gem(posA, gemSize * (1f + 0.07f * sin(rawT * PI).toFloat()), swap.gemA, palette, 1f, scratchPath, textPaint)
            }

            for (fx in state.poppingFx) {
                val rawT = GameAnimation.progress(frameTimeNanos, fx.startTimeNanos, fx.durationNanos)
                val t = 1f - (1f - rawT) * (1f - rawT)
                val r = fx.index / M3_SIZE
                val c = fx.index % M3_SIZE
                val cx = left + (c + 0.5f) * cell
                val cy = top + (r + 0.5f) * cell
                val scale = (1f + 0.16f * sin(rawT * PI).toFloat()) * (1f - t * 0.65f)
                val popAlpha = (1f - t).coerceIn(0f, 1f)
                drawMatch3Gem(
                    center = Offset(cx, cy),
                    size = gemSize * scale.coerceAtLeast(0.05f),
                    gem = fx.gem,
                    palette = palette,
                    alpha = popAlpha,
                    scratchPath = scratchPath,
                    textPaint = textPaint
                )
                if (palette.areEffectsEnabled) {
                    val fxColor = palette.tileStyle(M3_COLORS[fx.gem.colorIndex.coerceIn(0, M3_COLORS.lastIndex)]).top
                    drawShockwaveBurst(
                        center = Offset(cx, cy),
                        baseRadius = gemSize * 0.52f,
                        color = fxColor,
                        progress = rawT,
                        shardCount = palette.powerProfile.shards,
                        isRetro = palette.isRetro
                    )
                }
            }

            if (palette.areEffectsEnabled) for (blast in state.blastFx) {
                val progress = (frameTimeNanos - blast.startTimeNanos) / GameAnimation.nanos(220).toFloat()
                if (progress !in 0f..1f) continue
                val center = Offset(
                    left + (blast.index % M3_SIZE + 0.5f) * cell,
                    top + (blast.index / M3_SIZE + 0.5f) * cell
                )
                drawCircle(Color(0xFFFFDDA3).copy(alpha = (1f - progress) * 0.65f),
                    radius = cell * (0.27f + progress * 0.78f), center = center)
                drawShockwaveBurst(center, cell * (blast.radius + 0.5f), Color(0xFFFFA65A),
                    progress, isRetro = palette.isRetro, shardCount = palette.powerProfile.shards)
            }

            if (palette.areEffectsEnabled && state.lastMatchGain > 0 && state.lastMatchStartNanos > 0L) {
                val pt = ((frameTimeNanos - state.lastMatchStartNanos) / GameAnimation.nanos(540).toFloat()).coerceIn(0f, 1f)
                if (pt < 1f) {
                    val mc = state.lastMatchCenterIdx % M3_SIZE
                    val mr = state.lastMatchCenterIdx / M3_SIZE
                    val px = (left + (mc + 0.5f) * cell).coerceIn(left + cell * 1.4f, left + side - cell * 1.4f)
                    val py = (top + (mr + 0.5f) * cell).coerceIn(top + cell * 1.2f, top + side - cell * 0.8f)
                    val label = if (state.lastMatchCombo >= 2) "+${state.lastMatchGain} ×${state.lastMatchCombo}!" else "+${state.lastMatchGain}"
                    drawFloatingScorePopup(
                        center = Offset(px, py),
                        text = label,
                        fillColor = Color(0xFFFFEE58),
                        outlineColor = palette.comicInk,
                        progress = pt,
                        baseTextSizePx = cell * 0.62f,
                        textPaint = textPaint
                    )
                }
            }

            for (fx in state.fallingFx) {
                val rawT = GameAnimation.progress(frameTimeNanos, fx.startTimeNanos, fx.durationNanos)
                val ease = ChillMotion.easeOutCubic(rawT)
                val landBounce = if (rawT > 0.72f) {
                    val bt = (rawT - 0.72f) / 0.28f
                    -sin(bt * PI).toFloat() * 0.09f
                } else {
                    0f
                }
                val curRow = fx.fromRow + (fx.toRow - fx.fromRow) * ease + landBounce
                if (curRow < -0.55f) continue
                val cx = left + (fx.col + 0.5f) * cell
                val cy = top + (curRow + 0.5f) * cell
                val alpha = if (curRow < 0f) (1f + curRow * 1.6f).coerceIn(0f, 1f) else 1f
                drawMatch3Gem(
                    center = Offset(cx, cy),
                    size = gemSize,
                    gem = fx.gem,
                    palette = palette,
                    alpha = alpha,
                    scratchPath = scratchPath,
                    textPaint = textPaint
                )
            }

            // Frost crystal corner markers drawn ABOVE gems so 1- & 2-layer ice stays unmistakably visible on Light themes
            if (state.mode == Match3Mode.ICE_CAMPAIGN) {
                val cornerRim = if (!palette.isDarkSurface && !palette.isHighContrast) Color(0xFF0369A1) else Color(0xFFE0F2FE)
                for (r in 0 until M3_SIZE) {
                    for (c in 0 until M3_SIZE) {
                        val iceLayer = state.iceGrid.getOrElse(r * M3_SIZE + c) { 0 }
                        if (iceLayer <= 0) continue
                        val wx = left + c * cell + gap / 2f
                        val wy = top + r * cell + gap / 2f
                        val ws = cell - gap
                        val tick = ws * 0.24f
                        drawLine(
                            color = cornerRim.copy(alpha = if (iceLayer >= 2) 0.96f else 0.82f),
                            start = Offset(wx + 2.5f, wy + tick),
                            end = Offset(wx + tick, wy + 2.5f),
                            strokeWidth = if (iceLayer >= 2) 3.2f else 2.4f,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color.White.copy(alpha = if (iceLayer >= 2) 0.94f else 0.78f),
                            start = Offset(wx + ws - tick, wy + ws - 2.5f),
                            end = Offset(wx + ws - 2.5f, wy + ws - tick),
                            strokeWidth = if (iceLayer >= 2) 2.8f else 2.0f,
                            cap = StrokeCap.Round
                        )
                        if (iceLayer >= 2) {
                            val br = (ws * 0.115f).coerceIn(3.8f, 6.8f)
                            val bc = Offset(wx + ws - br - 3f, wy + br + 3f)
                            drawCircle(color = Color(0xFF0369A1), radius = br, center = bc)
                            drawCircle(color = Color.White, radius = br, center = bc, style = Stroke(width = 1.6f))
                        }
                    }
                }
            }
        }
    }

    TactileBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val layoutInfo = computeWindowLayout(maxWidth.value, maxHeight.value)
            val isTablet = layoutInfo.isTablet
            val foxDock = com.chill.box.core.rememberFoxDock(hubSettings.isMascotWidgetVisible, minOf(maxWidth, maxHeight))

            val m3Boosters = listOf(
                StudioBoosterSpec(
                    icon = BoosterIcon.GEM_BREAK,
                    title = tr("Разбить камень", "Break gem"),
                    count = state.hammerCount,
                    price = StarEconomy.UTILITY,
                    active = state.activeBooster == Match3Booster.HAMMER,
                    enabled = !state.isAnimating,
                    onClick = { vm.onBoosterClicked(Match3Booster.HAMMER, hubVm) }
                ),
                StudioBoosterSpec(
                    icon = BoosterIcon.GEM_BLAST,
                    title = tr("Взрыв 3×3", "Blast 3×3"),
                    count = state.bombCount,
                    price = StarEconomy.MAJOR,
                    active = state.activeBooster == Match3Booster.BOMB_3X3,
                    enabled = !state.isAnimating,
                    onClick = { vm.onBoosterClicked(Match3Booster.BOMB_3X3, hubVm) }
                ),
                StudioBoosterSpec(
                    icon = BoosterIcon.GEM_NEW,
                    title = tr("Новое поле", "New board"),
                    count = state.shuffleCount,
                    price = StarEconomy.BASIC,
                    active = false,
                    enabled = !state.isAnimating,
                    onClick = { vm.onBoosterClicked(Match3Booster.SHUFFLE, hubVm) }
                )
            )
            val classicColors = gemVariety(state.mode, isDuel, state.score)
            val lastSwap = !isDuel && state.mode == Match3Mode.CLASSIC && !state.isAnimating &&
                !state.noMoves && remember(state.board) { lastGemSwap(state.board) }
            val selectedBonus = state.mode == Match3Mode.CLASSIC && state.selectedIndex?.let {
                state.board[it]?.special?.let { kind -> kind != GemSpecial.NONE }
            } == true
            val classicHint = if (selectedBonus) tr("Собери ряд или сведи бонусы", "Match its color or pair bonuses")
            else if (lastSwap) tr("Остался один обмен", "One swap left")
            else if (classicColors > BASE_GEM_COUNT)
                tr("Цветов: $classicColors • Собери ряд", "Colors: $classicColors • Match 3+")
            else tr("Смахни или коснись двух соседей", "Swipe or tap two adjacent gems")
            val m3StatusText = when (state.activeBooster) {
                Match3Booster.HAMMER -> tr("🔨 Коснись камня — расколем!", "🔨 Tap a gem to crack it")
                Match3Booster.BOMB_3X3 -> tr("💣 Выбери центр взрыва 3×3", "💣 Tap the center of a 3×3 blast")
                else -> state.statusBanner ?: if (state.mode == Match3Mode.ICE_CAMPAIGN) tr("Разбей лёд под самоцветами!", "Break the ice under the gems!") else classicHint
            }
            val m3StatusAccent = lastSwap || state.activeBooster != null || state.statusBanner != null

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
                                leftLabel = if (state.mode == Match3Mode.ICE_CAMPAIGN) tr("Уровень", "Level") else tr("Счёт", "Score"),
                                leftValue = if (state.mode == Match3Mode.ICE_CAMPAIGN) "${state.iceLevel}" else "${state.score}",
                                rightLabel = if (state.mode == Match3Mode.ICE_CAMPAIGN) tr("Лёд", "Ice") else tr("Рекорд", "Best"),
                                rightValue = if (state.mode == Match3Mode.ICE_CAMPAIGN) "${state.iceGrid.count { it > 0 }}" else "${state.bestScore}",
                                compact = compactH
                            )

                            if (isDuel) {
                                DuelOpponentHudBar(duel = duelState, goalHint = tr("Расколи лёд!", "Break ice!"))
                            }
                            TabletStatusBox(
                                text = m3StatusText,
                                accent = m3StatusAccent,
                                compact = compactH
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (compactH) 6.dp else 8.dp)
                        ) {
                            StudioBoosterDock(
                                boosters = m3Boosters,
                                compact = true,
                                ultraCompact = compactH
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TactileSecondaryButton(
                                    text = tr("💡 Ход", "💡 Hint"),
                                    enabled = !state.isAnimating,
                                    fillWidth = true,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = { vm.showHint(hubVm) }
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
                        iconType = if (state.mode == Match3Mode.ICE_CAMPAIGN) ChillIconType.SNOWFLAKE else ChillIconType.GEM,
                        onBack = {
                            if (isDuel) { onExitToHub() } else { vm.saveSession(); inModeMenu = true }
                        },
                        onOpenSettings = { showSettings = true },
                        secondaryIconLabel = "💡",
                        secondaryEnabled = !state.isAnimating,
                        onSecondaryClick = { vm.showHint(hubVm) },
                        modifier = Modifier.widthIn(max = maxContentW)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    StudioStatStrip(
                        leftLabel = if (state.mode == Match3Mode.ICE_CAMPAIGN) tr("УРОВЕНЬ", "LEVEL") else tr("СЧЁТ", "SCORE"),
                        leftValue = if (state.mode == Match3Mode.ICE_CAMPAIGN) state.iceLevel else state.score,
                        midLabel = if (state.mode == Match3Mode.ICE_CAMPAIGN) tr("ЛЁД", "ICE") else tr("РЕКОРД", "BEST"),
                        midValue = if (state.mode == Match3Mode.ICE_CAMPAIGN) state.iceGrid.count { it > 0 } else state.bestScore,
                        midIcon = if (state.mode == Match3Mode.ICE_CAMPAIGN) ChillIconType.SNOWFLAKE else ChillIconType.TROPHY,
                        stars = stars,
                        modifier = Modifier.widthIn(max = maxContentW)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    if (isDuel) {
                        DuelOpponentHudBar(duel = duelState, goalHint = tr("Расколи лёд!", "Break ice!"), modifier = Modifier.widthIn(max = maxContentW).padding(bottom = 4.dp))
                    }
                    StudioStatusBannerSlot(
                        text = m3StatusText,
                        accent = m3StatusAccent,
                        allowWrap = hubSettings.isMascotWidgetVisible,
                        modifier = foxDock.space(Modifier.widthIn(max = maxContentW).fillMaxWidth())
                    )

                    boardCanvas(
                        Modifier
                            .widthIn(max = maxContentW)
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    StudioBoosterDock(
                        boosters = m3Boosters,
                        modifier = Modifier
                            .widthIn(max = maxContentW)
                            .padding(bottom = 4.dp)
                    )
                }
            }

            if (hubSettings.isMascotWidgetVisible && !showSettings && !showAbout && !showTutorial &&
                (!isDuel || duelState.phase == DuelPhase.PLAYING) &&
                !state.isLevelCompleted
            ) {
                GameFoxy(hubVm, HubGame.MATCH_THREE, dock = if (layoutInfo.isLandscapeSplit) null else foxDock)
            }

            if (state.noMoves && state.campaignDialog == null && !isDuel) {
                GameDeadlockDialog(
                    title = tr("Ходы закончились", "Out of moves"),
                    subtitle = tr("Попробуем ещё раз!", "Let’s give it another go!"),
                    message = tr(
                        "Свободных комбинаций не осталось. Очки — ${state.score}.\nМожно вернуться на поле и выбрать бустер, начать заново или выйти из игры.",
                        "No valid swaps left. Score • ${state.score}.\nReturn to the board to pick a booster, restart, or exit the game."
                    ),
                    onUseBooster = vm::dismissNoMovesForBooster,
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
            VictoryConfettiOverlay(active = state.isLevelCompleted)
            if (state.isLevelCompleted && state.campaignDialog == null && !isDuel) {
                val hasPending = state.pendingCampaignEvent != null
                val nextNum = state.nextCampaignLevel ?: (state.iceLevel + 1)
                AlertDialog(
                    onDismissRequest = {},
                    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
                    modifier = TabletDialogModifier(),
                    containerColor = palette.surface,
                    titleContentColor = palette.textPrimary,
                    textContentColor = palette.textPrimary,
                    shape = palette.shape(28.dp),
                    title = { MascotDialogTitle(pose = MascotPose.NEXT_LEVEL, title = tr("Уровень ${state.iceLevel} позади!", "Level ${state.iceLevel} cleared!"), subtitle = tr("Слышишь? Последний хруст!", "Hear that last crack?"), mascotSize = 78.dp) },
                    text = { Text(tr("Весь лёд расколот! Можно снимать варежки. За первое прохождение +${StarEconomy.campaign(StarEconomy.MATCH_ICE, state.iceLevel)} ⭐.", "All the ice is gone! I can take my mittens off now. +${StarEconomy.campaign(StarEconomy.MATCH_ICE, state.iceLevel)} ⭐ on the first clear."), fontSize = 16.sp) },
                    confirmButton = {
                        TactilePrimaryButton(
                            text = if (hasPending) tr("Далее →", "Continue →") else tr("Уровень $nextNum", "Level $nextNum"),
                            onClick = vm::nextIceLevel,
                            modifier = Modifier.widthIn(min = 148.dp)
                        )
                    }
                )
            }
            if (!isDuel && state.mode == Match3Mode.ICE_CAMPAIGN) {
                CampaignDialogHost(
                    event = state.campaignDialog,
                    track = CampaignTrack.MATCH3_ICE,
                    onAcceptSkip = vm::acceptIceSkip,
                    onDeclineSkip = vm::declineIceSkip,
                    onStartSkippedCleanup = vm::startSkippedIceLevel,
                    onAcceptNewLevels = vm::acceptNewIceLevels,
                    onReplayFromStart = vm::replayIceFromStart,
                    onBackToMenu = { vm.saveSession(); inModeMenu = true }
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
                    game = HubGame.MATCH_THREE,
                    initialDontShowAgain = !hubVm.shouldShowTutorial(HubGame.MATCH_THREE),
                    onDismiss = { dontShowAgain ->
                        hubVm.setTutorialHidden(HubGame.MATCH_THREE, dontShowAgain)
                        showTutorial = false
                    }
                )
            }
        }
    }
}

private fun DrawScope.drawMatch3Gem(
    center: Offset,
    size: Float,
    gem: GemCell,
    palette: AppPalette,
    alpha: Float,
    scratchPath: Path,
    textPaint: Paint
) {
    val tileColor = M3_COLORS[gem.colorIndex.coerceIn(0, M3_COLORS.lastIndex)]
    val style = palette.tileStyle(tileColor)
    val r = size * 0.46f
    val depth = (size * 0.11f).coerceAtLeast(2.2f)
    val inkCol = if (palette.isHighContrast) Color.White else palette.comicInk
    val rimW = if (palette.isHighContrast) 2.8f else (size * 0.055f).coerceIn(1.8f, 2.8f)

    fun buildShape(cx: Float, cy: Float, radius: Float) {
        scratchPath.rewind()
        // Unit contours are precomputed once. The square and marble use their
        // own renderers. All polygon passes, including 16-bit bevels, share these.
        val points = gemFacets[gem.colorIndex]
        scratchPath.moveTo(cx + points[0].x * radius, cy + points[0].y * radius)
        for (i in 1 until points.lastIndex) {
            scratchPath.lineTo(cx + points[i].x * radius, cy + points[i].y * radius)
        }
        scratchPath.close()
    }

    if (palette.isRetro) {
        // Pixel-art silhouettes also distinguish the late classic colors.
        when (gem.colorIndex) {
            1 -> {
                val s = size * 0.80f
                drawStyledArcadeBlock(center.x - s / 2f, center.y - s / 2f, s, tileColor, palette, alpha)
            }
            5 -> {
                drawStyledArcadeMarble(center, r, tileColor, palette, alpha, showGroundShadow = false)
            }
            else -> {
                buildShape(center.x + depth * 0.35f, center.y + depth * 0.75f, r)
                drawPath(scratchPath, color = style.side.copy(alpha = alpha))

                buildShape(center.x, center.y - depth * 0.1f, r)
                drawPath(scratchPath, color = style.top.copy(alpha = alpha))
                drawPath(
                    scratchPath,
                    color = inkCol.copy(alpha = alpha * 0.92f),
                    style = Stroke(width = rimW, join = StrokeJoin.Miter)
                )
                if (!palette.isHighContrast) {
                    val px = (r * 0.34f).coerceAtLeast(2.5f)
                    drawRect(
                        color = Color.White.copy(alpha = alpha * 0.75f),
                        topLeft = Offset(center.x - r * 0.30f, center.y - r * 0.42f),
                        size = Size(px, px)
                    )
                }
            }
        }
    } else {
        // Preserve the silhouette and use distinct faces for the material.
        when (gem.colorIndex) {
            1 -> {
                val s = size * 0.84f
                drawStyledArcadeBlock(center.x - s / 2f, center.y - s / 2f, s, tileColor, palette, alpha)
            }
            5 -> {
                drawStyledArcadeMarble(center, r, tileColor, palette, alpha, showGroundShadow = false, softSpecular = !palette.isHighContrast)
            }
            else -> {
                buildShape(center.x, center.y + depth * 0.8f, r)
                drawPath(scratchPath, color = style.side.copy(alpha = alpha))

                buildShape(center.x, center.y - depth * 0.15f, r)
                if (palette.isArcade16 && r > 4f) {
                    // A stepped bezel, inset crown and two pixel glints.
                    // Reuse the silhouette and scratch path for all six polygon cuts.
                    val cy = center.y - depth * .15f
                    val px = (r * .115f).coerceAtLeast(1f)
                    drawPath(scratchPath, style.side, alpha)
                    buildShape(center.x, cy - px * .60f, r * .93f)
                    drawPath(scratchPath, style.rim, alpha)
                    buildShape(center.x, cy + px * .30f, r * .84f)
                    drawPath(scratchPath, style.top, alpha)
                    if (!palette.isHighContrast) {
                        buildShape(center.x, cy, r * .62f)
                        drawPath(scratchPath, style.side, alpha * .50f, style = Stroke(px * .68f))
                        drawPath(scratchPath, style.rim, alpha * .19f)
                    }
                    if (gem.special == GemSpecial.NONE && !palette.isHighContrast) {
                        drawRect(Color.White, Offset(center.x - 3 * px, cy - 3 * px), Size(2 * px, px), alpha * .92f)
                        drawRect(Color.White, Offset(center.x - 4 * px, cy - 2 * px), Size(px, px), alpha * .80f)
                    }
                    buildShape(center.x, cy, r)
                } else if (!palette.isHighContrast || palette.isLowPoly) {
                    if (palette.isCartoon) {
                        val crown = lerp(style.top, style.rim, 0.23f)
                        val baseShade = lerp(style.top, style.side, 0.28f)
                        drawPath(scratchPath, Brush.verticalGradient(
                            colors = listOf(crown, style.top, baseShade),
                            startY = center.y - r, endY = center.y + r
                        ), alpha = alpha)
                    } else {
                        drawPath(scratchPath, style.top, alpha = alpha)
                    }
                    // Join the outer and inner vertices into a cut stone. The original
                    // contour and centre are retained for every shape and power-up.
                    if ((palette.isCartoon || palette.isLowPoly) && r > 4f) {
                        val kind = gem.colorIndex
                        val edges = when (kind) { 0 -> 4; 2 -> 6; 3 -> 8; 6 -> 3; 7 -> 10; else -> 5 }
                        val origin = Offset(center.x, center.y - depth * .15f)
                        val vertices = gemFacets[kind]
                        fun vertex(i: Int): Offset = vertices[i] * r
                        var a = vertex(0)
                        val ratio = if (palette.isLowPoly) .62f else .56f
                        for (i in 1..edges) {
                            val b = vertex(i)
                            val lit = (a.x + b.x) * .55f + a.y + b.y < 0f
                            scratchPath.rewind()
                            scratchPath.moveTo(origin.x + a.x, origin.y + a.y)
                            scratchPath.lineTo(origin.x + b.x, origin.y + b.y)
                            scratchPath.lineTo(origin.x + b.x * ratio, origin.y + b.y * ratio)
                            scratchPath.lineTo(origin.x + a.x * ratio, origin.y + a.y * ratio)
                            scratchPath.close()
                            drawPath(scratchPath, if (lit) style.rim else style.side,
                                alpha = alpha * (if (lit) .69f else .45f))
                            a = b
                        }
                    }
                    // Style-tailored inner crystal facet & specular
                    buildShape(center.x, center.y - depth * 0.18f, r * (if (palette.isLowPoly) 0.62f else 0.56f))
                    if (!palette.isHighContrast) drawPath(scratchPath, style.rim.copy(alpha = alpha * (if (palette.isLowPoly) 0.36f else 0.26f)))
                    drawPath(
                        scratchPath,
                        color = style.rim.copy(alpha = alpha * (if (palette.isLowPoly) 0.72f else 0.55f)),
                        style = Stroke(width = if (palette.isLowPoly) 1.8f else 1.4f, join = if (palette.isLowPoly) StrokeJoin.Miter else StrokeJoin.Round)
                    )
                    if (palette.isArcade16 && gem.special == GemSpecial.NONE) {
                        val px = (r * 0.26f).coerceAtLeast(2.2f)
                        drawRect(Color.White.copy(alpha = alpha * 0.82f), Offset(center.x - r * 0.34f, center.y - r * 0.42f), Size(px, px))
                    } else if (palette.isCartoon && gem.special == GemSpecial.NONE) {
                        drawCircle(
                            color = Color.White.copy(alpha = alpha * 0.52f),
                            radius = r * 0.13f,
                            center = Offset(center.x - r * 0.24f, center.y - r * 0.32f)
                        )
                    }
                    // Rebuild outer path for crisp comic outline
                    buildShape(center.x, center.y - depth * 0.15f, r)
                } else {
                    drawPath(scratchPath, color = style.top.copy(alpha = alpha))
                }
                drawPath(
                    scratchPath,
                    color = inkCol.copy(alpha = alpha * (if (palette.isHighContrast) 1f else 0.88f)),
                    style = Stroke(width = rimW, join = StrokeJoin.Round)
                )
            }
        }
    }

    if (gem.special == GemSpecial.NONE) {
        if (palette.isHighContrast) {
            textPaint.color = style.textColor.toArgb()
            textPaint.textSize = r * 0.96f
            drawContext.canvas.nativeCanvas.drawText(
                (gem.colorIndex + 1).toString(), center.x,
                center.y + textPaint.textSize * 0.34f, textPaint
            )
        }
        return
    }

    // Recessed face keeps effect symbols readable even on pale gems.
    // Leave a visible band of the base gem around the symbol, including on diamonds.
    val angularBadge = palette.isRetro || palette.isLowPoly
    val badge = r * if (angularBadge) 0.52f else 0.56f
    val backing = if (palette.isHighContrast) Color.Black else style.side
    val ink = Color.White.copy(alpha = alpha)
    if (angularBadge) {
        scratchPath.rewind()
        val cut = badge * if (palette.isRetro) 0.32f else 0.48f
        scratchPath.moveTo(center.x - badge, center.y - badge + cut)
        scratchPath.lineTo(center.x - badge + cut, center.y - badge)
        scratchPath.lineTo(center.x + badge - cut, center.y - badge)
        scratchPath.lineTo(center.x + badge, center.y - badge + cut)
        scratchPath.lineTo(center.x + badge, center.y + badge - cut)
        scratchPath.lineTo(center.x + badge - cut, center.y + badge)
        scratchPath.lineTo(center.x - badge + cut, center.y + badge)
        scratchPath.lineTo(center.x - badge, center.y + badge - cut)
        scratchPath.close()
        drawPath(scratchPath, backing.copy(alpha = alpha))
        drawPath(scratchPath, ink.copy(alpha = alpha * 0.72f), style = Stroke(width = rimW * 0.56f))
    } else {
        drawCircle(backing.copy(alpha = alpha), badge, center + Offset(0f, badge * 0.10f))
        drawCircle(backing.copy(alpha = alpha), badge, center)
        drawCircle(ink.copy(alpha = alpha * 0.78f), badge, center, style = Stroke(width = rimW * 0.6f))
    }
    val length = badge * 0.77f
    val mark = badge * 0.34f
    val stroke = (badge * 0.14f).coerceAtLeast(1.2f)
    val finish = (if (palette.isHighContrast) Color.White else style.rim).copy(alpha = alpha)
    when (gem.special) {
        GemSpecial.STRIPE_H, GemSpecial.STRIPE_V -> {
            val horizontal = gem.special == GemSpecial.STRIPE_H
            fun at(forward: Float, across: Float) = center +
                if (horizontal) Offset(forward, across) else Offset(across, forward)
            scratchPath.rewind()
            val upperStart = at(-length, 0f)
            scratchPath.moveTo(upperStart.x, upperStart.y)
            val shoulder = length * 0.45f
            val neck = mark * 0.45f
            for (i in 0..1) {
                val direction = if (i == 0) 1f else -1f
                fun edge(forward: Float, across: Float) {
                    val point = at(direction * forward, direction * across)
                    scratchPath.lineTo(point.x, point.y)
                }
                edge(-shoulder, -mark)
                edge(-shoulder, -neck)
                edge(shoulder, -neck)
                edge(shoulder, -mark)
                edge(length, 0f)
            }
            scratchPath.close()
            drawPath(scratchPath, finish)
            drawPath(scratchPath, ink, style = Stroke(width = stroke * 0.42f, join = StrokeJoin.Round))
        }
        GemSpecial.BOMB -> {
            val bombCenter = center + Offset(-badge * .12f, badge * .13f)
            val body = badge * .49f
            val amber = Color(0xFFFFC367).copy(alpha = alpha)
            if (palette.isRetro || palette.isLowPoly) {
                scratchPath.rewind()
                scratchPath.moveTo(bombCenter.x, bombCenter.y - body)
                scratchPath.lineTo(bombCenter.x + body, bombCenter.y - body * .48f)
                scratchPath.lineTo(bombCenter.x + body, bombCenter.y + body * .44f)
                scratchPath.lineTo(bombCenter.x, bombCenter.y + body)
                scratchPath.lineTo(bombCenter.x - body, bombCenter.y + body * .44f)
                scratchPath.lineTo(bombCenter.x - body, bombCenter.y - body * .48f)
                scratchPath.close()
                drawPath(scratchPath, amber)
            } else {
                drawCircle(amber, body, bombCenter)
            }
            val lit = center + Offset(badge * .45f, -badge * .50f)
            drawLine(ink, bombCenter + Offset(body * .42f, -body * .64f), lit, stroke, StrokeCap.Round)
            drawCircle(ink, badge * .13f, lit)
            drawCircle(ink, body * .20f, bombCenter + Offset(-body * .24f, -body * .20f))
        }
        GemSpecial.NONE -> Unit
    }
}

// The normalized contours are independent of the board, palette and animation.
private val gemFacets = Array(M3_COLORS.size) { kind ->
    val edges = when (kind) { 0 -> 4; 2 -> 6; 3 -> 8; 6 -> 3; 7 -> 10; else -> 5 }
    Array(edges + 1) { i ->
        val angle = (i * 2.0 / edges - (if (kind == 2) 1.0 / 6.0 else .5)) * PI
        val extent = when (kind) {
            3 -> if (i % 2 == 0) 1.04f else .62f
            4 -> 1.02f
            6 -> 1.08f
            7 -> if (i % 2 == 0) 1.05f else .63f
            else -> 1f
        }
        val dx = if (kind == 0) .98f else extent
        val dy = if (kind == 0) 1.05f else extent
        Offset(dx * cos(angle).toFloat(), dy * sin(angle).toFloat() + when (kind) { 4 -> .06f; 6 -> .12f; else -> 0f })
    }
}

// Duels use the ice rules. In Classic a tap only selects or deselects.
internal val Match3Mode.tapActivatesBonus: Boolean get() = this == Match3Mode.ICE_CAMPAIGN

internal fun findPlayableGemMove(board: List<GemCell?>, mode: Match3Mode = Match3Mode.CLASSIC): Pair<Int, Int>? {
    if (!mode.tapActivatesBonus) return findValidSwap(board)
    val special = board.indexOfFirst { it != null && it.special != GemSpecial.NONE }
    return if (special >= 0) special to special else findValidSwap(board)
}

internal fun findValidSwap(board: List<GemCell?>): Pair<Int, Int>? = nthGemSwap(board, 1)

internal fun lastGemSwap(board: List<GemCell?>): Boolean {
    if (board.size != M3_SIZE * M3_SIZE || board.any { it == null }) return false
    return nthGemSwap(board, 2) == null && findValidSwap(board) != null
}

private fun nthGemSwap(board: List<GemCell?>, ordinal: Int): Pair<Int, Int>? {
        var left = ordinal
        val copy = board.toMutableList()
        fun tryPair(a: Int, b: Int): Boolean {
            val ga = copy[a] ?: return false
            val gb = copy[b] ?: return false
            if (ga.special != GemSpecial.NONE && gb.special != GemSpecial.NONE) return true
            if (ga.colorIndex == gb.colorIndex) return false
            copy[a] = gb
            copy[b] = ga
            val hasMatch = hasLocalMatch(copy, a) || hasLocalMatch(copy, b)
            copy[a] = ga
            copy[b] = gb
            return hasMatch
        }
        for (r in 0 until M3_SIZE) {
            for (c in 0 until M3_SIZE) {
                val idx = r * M3_SIZE + c
                if (c + 1 < M3_SIZE && tryPair(idx, idx + 1) && --left == 0) return idx to (idx + 1)
                if (r + 1 < M3_SIZE && tryPair(idx, idx + M3_SIZE) && --left == 0) return idx to (idx + M3_SIZE)
            }
        }
        return null
    }

    private fun hasLocalMatch(board: List<GemCell?>, idx: Int): Boolean {
        val g = board[idx] ?: return false
        val col = g.colorIndex
        val r = idx / M3_SIZE
        val c = idx % M3_SIZE

        var hCount = 1
        var x = c - 1
        while (x >= 0 && board[r * M3_SIZE + x]?.colorIndex == col) { hCount++; x-- }
        x = c + 1
        while (x < M3_SIZE && board[r * M3_SIZE + x]?.colorIndex == col) { hCount++; x++ }
        if (hCount >= 3) return true

        var vCount = 1
        var y = r - 1
        while (y >= 0 && board[y * M3_SIZE + c]?.colorIndex == col) { vCount++; y-- }
        y = r + 1
        while (y < M3_SIZE && board[y * M3_SIZE + c]?.colorIndex == col) { vCount++; y++ }
        return vCount >= 3
    }


internal fun restoredGemSpecial(ordinal: Int): GemSpecial =
    if (ordinal == 4) GemSpecial.BOMB else GemSpecial.entries.getOrNull(ordinal) ?: GemSpecial.NONE

internal fun specialForGemLine(length: Int, horizontal: Boolean): GemSpecial = when {
    length >= 5 -> GemSpecial.BOMB
    length == 4 -> if (horizontal) GemSpecial.STRIPE_H else GemSpecial.STRIPE_V
    else -> GemSpecial.NONE
}

internal fun gemSpecialArea(index: Int, special: GemSpecial): Set<Int> = when (special) {
    GemSpecial.STRIPE_H -> gemRow(index)
    GemSpecial.STRIPE_V -> gemColumn(index)
    GemSpecial.BOMB -> gemSquare(index, 1)
    GemSpecial.NONE -> emptySet()
}

internal fun combinedGemArea(index: Int, a: GemSpecial, b: GemSpecial): Set<Int> = when {
    a == GemSpecial.BOMB && b == GemSpecial.BOMB -> gemSquare(index, 2)
    a == GemSpecial.BOMB || b == GemSpecial.BOMB -> gemSquare(index, 1) + gemRow(index) + gemColumn(index)
    else -> gemRow(index) + gemColumn(index)
}

private fun gemRow(index: Int): Set<Int> =
    (0 until M3_SIZE).mapTo(linkedSetOf()) { index / M3_SIZE * M3_SIZE + it }

private fun gemColumn(index: Int): Set<Int> =
    (0 until M3_SIZE).mapTo(linkedSetOf()) { it * M3_SIZE + index % M3_SIZE }

private fun gemSquare(index: Int, radius: Int): Set<Int> = buildSet {
    val row = index / M3_SIZE
    val col = index % M3_SIZE
    for (r in maxOf(0, row - radius)..minOf(M3_SIZE - 1, row + radius)) {
        for (c in maxOf(0, col - radius)..minOf(M3_SIZE - 1, col + radius)) add(r * M3_SIZE + c)
    }
}

// Only the color matches from this cascade can fire. Splash damage clears gems silently.
internal fun expandMatchedBonuses(
    board: List<GemCell?>, cleared: MutableSet<Int>, blastRadii: MutableMap<Int, Int>
) {
    val matched = cleared.filter { board[it]?.special?.let { kind -> kind != GemSpecial.NONE } == true }
    for (index in matched) {
        val special = board[index]?.special ?: continue
        if (special == GemSpecial.BOMB) blastRadii[index] = 1
        cleared.addAll(gemSpecialArea(index, special))
    }
}

internal fun expandGemChain(
    board: List<GemCell?>,
    cleared: MutableSet<Int>,
    consumed: Set<Int>,
    blastRadii: MutableMap<Int, Int>
) {
    val pending = ArrayDeque(cleared)
    while (pending.isNotEmpty()) {
        val index = pending.removeFirst()
        if (index in consumed) continue
        val special = board[index]?.special ?: continue
        if (special == GemSpecial.NONE) continue
        if (special == GemSpecial.BOMB) blastRadii[index] = 1
        for (cell in gemSpecialArea(index, special)) {
            if (cleared.add(cell)) pending.addLast(cell)
        }
    }
}

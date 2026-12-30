package com.chill.box.games.watersort

import com.chill.box.core.GameAnimation

import com.chill.box.core.StarEconomy

import android.app.Application
import android.content.Context
import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.chill.box.core.CampaignDifficulty
import com.chill.box.core.ChillMotion
import com.chill.box.core.DEADLOCK_TITLE
import com.chill.box.core.GameTutorialDialog
import com.chill.box.core.DuelPhase
import com.chill.box.core.FoxMoves
import com.chill.box.core.GameFoxy
import com.chill.box.core.HubGame
import com.chill.box.core.HubSettingsViewModel
import com.chill.box.core.RecordSoloJourney
import com.chill.box.core.LocalAppPalette
import com.chill.box.core.SharedAboutDialog
import com.chill.box.core.studioWaterRippleShader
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
import com.chill.box.core.TabletDialogModifier
import com.chill.box.core.TabletDualStatCard
import com.chill.box.core.TabletSidebarPanel
import com.chill.box.core.TabletStatusBox
import com.chill.box.core.TactileBackground
import com.chill.box.core.TactilePrimaryButton
import com.chill.box.core.TactileSecondaryButton
import com.chill.box.core.DuelOpponentHudBar
import com.chill.box.core.TileColor
import com.chill.box.core.t
import com.chill.box.core.tr
import com.chill.box.core.computeWindowLayout
import com.chill.box.core.drawCuteSparkle
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Brush
import com.chill.box.core.drawShockwaveBurst
import com.chill.box.core.VictoryConfettiOverlay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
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

internal const val TUBE_CAPACITY = 4

enum class WaterSortMode(val prefPrefix: String, val titleRu: String, val titleEn: String) {
    CLASSIC("", "Колбы", "Flasks"),
    MYSTERY("mystery_", "Колбы • Загадка", "Flasks • Mystery");
    val title: String get() = t(titleRu, titleEn)
}

data class WaterPourAnim(
    val fromIndex: Int,
    val toIndex: Int,
    val color: TileColor,
    val movedCount: Int,
    val fromAfterSize: Int,
    val toBeforeSize: Int,
    val startTimeNanos: Long,
    val durationNanos: Long = GameAnimation.nanos(300)
)

data class WaterSortUiState(
    val mode: WaterSortMode = WaterSortMode.CLASSIC,
    val classicLevel: Int = 1,
    val mysteryLevel: Int = 1,
    val levelNumber: Int = 1,
    val tubes: List<List<TileColor>> = emptyList(),
    val hiddenLayers: List<Int> = emptyList(), // number of bottom hidden layers per tube in MYSTERY mode
    val selectedIndex: Int? = null,
    val moves: Int = 0,
    val canUndo: Boolean = false,
    val extraTubeUsed: Boolean = false,
    val isLevelCompleted: Boolean = false,
    val isStuck: Boolean = false,
    val isTrueDeadlock: Boolean = false,
    val pourAnim: WaterPourAnim? = null,
    val solvedPulseIndex: Int? = null,
    val solvedPulseStartNanos: Long = 0L,
    val extraTubeCount: Int = 3,
    val autoMoveCount: Int = 3,
    val shuffleCount: Int = 3,
    val statusBanner: String? = null,
    val campaignDialog: CampaignDialogEvent? = null,
    val nextCampaignLevel: Int? = null,
    val pendingCampaignEvent: CampaignDialogEvent? = null,
    val inSkippedCleanup: Boolean = false
)

class WaterSortViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("chillbox_watersort", Context.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(WaterSortUiState())
    val uiState: StateFlow<WaterSortUiState> = _uiState.asStateFlow()

    private data class WaterSnapshot(val tubes: List<List<TileColor>>, val hiddenLayers: List<Int>, val extraTubeUsed: Boolean)
    private val history = ArrayDeque<WaterSnapshot>()
    private val classicCampaign = CampaignProgressStore(prefs, CampaignTrack.WATER_SORT_CLASSIC)
    private val mysteryCampaign = CampaignProgressStore(prefs, CampaignTrack.WATER_SORT_MYSTERY)
    private var isDuelSession = false
    private var attemptFailRecorded = false

    private fun campaignFor(mode: WaterSortMode = _uiState.value.mode): CampaignProgressStore =
        if (mode == WaterSortMode.MYSTERY) mysteryCampaign else classicCampaign

    init {
        refreshMenuStats()
    }

    fun refreshMenuStats() {
        _uiState.update { st ->
            st.copy(
                classicLevel = prefs.getInt("level_number", 1).coerceAtLeast(1),
                mysteryLevel = prefs.getInt("mystery_level_number", 1).coerceAtLeast(1)
            )
        }
    }

    fun selectMode(mode: WaterSortMode) {
        cancelBoosterSearch()
        isDuelSession = false
        history.clear()
        val store = campaignFor(mode)
        if (!restoreSession(mode)) {
            val lvl = prefs.getInt("${mode.prefPrefix}level_number", 1).coerceIn(1, store.totalLevels())
            startLevel(lvl, mode)
        }
        val openEv = store.onModeOpened(_uiState.value.levelNumber)
        val snap = store.read()
        _uiState.update {
            it.copy(
                campaignDialog = openEv,
                inSkippedCleanup = snap.inSkippedCleanup
            )
        }
    }

    fun startDuel(seed: Long) {
        isDuelSession = true
        attemptFailRecorded = false
        history.clear()
        val rng = Random(seed)
        val tubes = generateSolvableTubes(6, rng)
        _uiState.value = WaterSortUiState(
            mode = WaterSortMode.CLASSIC,
            classicLevel = prefs.getInt("level_number", 1).coerceAtLeast(1),
            mysteryLevel = prefs.getInt("mystery_level_number", 1).coerceAtLeast(1),
            levelNumber = 1,
            tubes = tubes,
            hiddenLayers = List(tubes.size) { 0 },
            selectedIndex = null,
            moves = 0,
            canUndo = false,
            extraTubeUsed = false,
            isLevelCompleted = false,
            isStuck = false,
            isTrueDeadlock = false,
            pourAnim = null,
            solvedPulseIndex = null,
            extraTubeCount = 1,
            autoMoveCount = 1,
            shuffleCount = 1,
            statusBanner = null
        )
    }

    fun startLevel(levelNumber: Int, modeOverride: WaterSortMode = _uiState.value.mode) {
        history.clear()
        attemptFailRecorded = false
        val store = campaignFor(modeOverride)
        val lvl = levelNumber.coerceIn(1, store.totalLevels())
        val colorCount = CampaignDifficulty.flaskColors(lvl)
        val tubes = buildFlaskPuzzle(TileColor.entries.take(colorCount),
            CampaignDifficulty.flaskShuffleSteps(lvl), keepEmpty = lvl <= 24, rng = Random).tubes
        val hidden = if (modeOverride == WaterSortMode.MYSTERY) {
            tubes.map { computeInitialHiddenCount(it).coerceAtMost(CampaignDifficulty.hiddenFlaskLayers(lvl)) }
        } else {
            List(tubes.size) { 0 }
        }
        _uiState.value = WaterSortUiState(
            mode = modeOverride,
            classicLevel = if (modeOverride == WaterSortMode.CLASSIC) lvl else prefs.getInt("level_number", 1).coerceAtLeast(1),
            mysteryLevel = if (modeOverride == WaterSortMode.MYSTERY) lvl else prefs.getInt("mystery_level_number", 1).coerceAtLeast(1),
            levelNumber = lvl,
            tubes = tubes,
            hiddenLayers = hidden,
            selectedIndex = null,
            moves = 0,
            canUndo = false,
            extraTubeUsed = false,
            isLevelCompleted = false,
            isStuck = false,
            isTrueDeadlock = false,
            pourAnim = null,
            solvedPulseIndex = null,
            extraTubeCount = prefs.getInt("b_extra", _uiState.value.extraTubeCount.coerceAtLeast(3)),
            autoMoveCount = prefs.getInt("b_auto", _uiState.value.autoMoveCount.coerceAtLeast(3)),
            shuffleCount = prefs.getInt("b_shuffle", _uiState.value.shuffleCount.coerceAtLeast(3)),
            statusBanner = null,
            campaignDialog = null,
            nextCampaignLevel = null,
            pendingCampaignEvent = null,
            inSkippedCleanup = store.read().inSkippedCleanup
        )
        saveSession()
    }

    private fun computeInitialHiddenCount(tube: List<TileColor>): Int {
        if (tube.size <= 1) return 0
        val top = tube.last()
        var topRun = 0
        for (i in tube.lastIndex downTo 0) {
            if (tube[i] == top) topRun++ else break
        }
        return (tube.size - topRun).coerceAtLeast(0)
    }

    private fun revealTopIfNeeded(tube: List<TileColor>, currentHidden: Int): Int {
        if (currentHidden <= 0 || tube.isEmpty()) return 0
        var h = currentHidden.coerceAtMost(tube.size - 1)
        // Always reveal all contiguous layers matching the newly exposed top color!
        val top = tube.last()
        var topRun = 0
        for (i in tube.lastIndex downTo 0) {
            if (tube[i] == top) topRun++ else break
        }
        val maxHidden = (tube.size - topRun).coerceAtLeast(0)
        if (h > maxHidden) h = maxHidden
        return h
    }

    fun restartLevel() {
        val st = _uiState.value
        if (!isDuelSession && !st.isLevelCompleted && !attemptFailRecorded) {
            attemptFailRecorded = true
            val offer = campaignFor(st.mode).recordFailedAttempt(st.levelNumber)
            if (offer != null) {
                _uiState.update { it.copy(campaignDialog = offer) }
                return
            }
        }
        startLevel(st.levelNumber)
    }

    fun nextLevel() {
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
        val target = st.nextCampaignLevel ?: (st.levelNumber + 1).coerceAtMost(campaignFor(st.mode).totalLevels())
        startLevel(target)
    }

    fun acceptCampaignSkip() {
        val st = _uiState.value
        val store = campaignFor(st.mode)
        val (nextLvl, revealEv) = store.acceptSkipLevel(st.levelNumber)
        if (revealEv != null) {
            _uiState.update {
                it.copy(
                    isStuck = false,
                    campaignDialog = revealEv,
                    inSkippedCleanup = true
                )
            }
            prefs.edit().putInt("${st.mode.prefPrefix}level_number", nextLvl).putString("${st.mode.prefPrefix}tubes", "").apply()
            refreshMenuStats()
        } else {
            startLevel(nextLvl)
        }
    }

    fun declineCampaignSkip() {
        val st = _uiState.value
        campaignFor(st.mode).declineSkipOffer(st.levelNumber)
        _uiState.update { it.copy(campaignDialog = null) }
        startLevel(st.levelNumber)
    }

    fun startSkippedCleanupLevel(level: Int) {
        _uiState.update { it.copy(campaignDialog = null) }
        startLevel(level)
    }

    fun acceptNewLevels(resumeLevel: Int) {
        val st = _uiState.value
        val target = resumeLevel.coerceIn(1, campaignFor(st.mode).totalLevels())
        _uiState.update { it.copy(campaignDialog = null) }
        if (target != st.levelNumber || st.isLevelCompleted) {
            startLevel(target)
        }
    }

    fun dismissStuckForBooster() {
        _uiState.update { it.copy(isStuck = false, isTrueDeadlock = false) }
        showTempBanner(t("⚡ Выбери бустер снизу!", "⚡ Pick a booster below!"))
    }

    fun replayCampaignFromStart() {
        campaignFor(_uiState.value.mode).resetForReplayFromLevel1()
        _uiState.update { it.copy(campaignDialog = null, pendingCampaignEvent = null, nextCampaignLevel = null) }
        startLevel(1)
    }

    fun addExtraTube(hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.extraTubeUsed || cur.isLevelCompleted) return
        val useFree = cur.extraTubeCount > 0
        if (!useFree && !hubVm.trySpendStars(StarEconomy.UTILITY, if (!isDuelSession) HubGame.WATER_SORT else null)) {
            hubVm.playBlockedBump()
            showTempBanner(t("Подкопим? Нужно ${StarEconomy.UTILITY} ⭐", "Let’s save up! Need ${StarEconomy.UTILITY} ⭐"))
            return
        }
        history.addLast(WaterSnapshot(cur.tubes, cur.hiddenLayers, cur.extraTubeUsed))
        hubVm.playPlaceThud()
        _uiState.update { st ->
            st.copy(
                tubes = st.tubes + listOf(emptyList()),
                hiddenLayers = st.hiddenLayers + 0,
                selectedIndex = null,
                canUndo = history.isNotEmpty(),
                extraTubeUsed = true,
                extraTubeCount = if (useFree) st.extraTubeCount - 1 else st.extraTubeCount,
                isStuck = false,
                isTrueDeadlock = false,
                pourAnim = null,
                statusBanner = t("🧪 Лови пустую колбу!", "🧪 One empty flask, coming up!")
            )
        }
        clearBannerLater(t("🧪 Лови пустую колбу!", "🧪 One empty flask, coming up!"))
        saveSession()
    }

    private var boosterSearchJob: Job? = null
    private var autoRoute: Pair<List<List<TileColor>>, List<FlaskPour>>? = null

    fun cancelBoosterSearch() {
        boosterSearchJob?.cancel()
        autoRoute = null
    }

    fun autoPourBooster(hubVm: HubSettingsViewModel) {
        val start = _uiState.value
        if (start.isLevelCompleted || start.pourAnim != null || boosterSearchJob?.isActive == true) return
        boosterSearchJob = viewModelScope.launch {
            val route = autoRoute?.takeIf { it.first == start.tubes }?.second
                ?: withContext(Dispatchers.Default) { safeFlaskRoute(start.tubes) }
            val cur = _uiState.value
            if (cur.tubes !== start.tubes || cur.mode != start.mode || cur.pourAnim != null) return@launch
            val moves = route.orEmpty()
            val move = moves.firstOrNull()
            if (move == null) {
                hubVm.playBlockedBump()
                showTempBanner(t("Безопасный ход не найден. Бустер на месте!", "No safe move found. Booster kept!"))
                return@launch
            }
            val useFree = cur.autoMoveCount > 0
            if (!useFree && !hubVm.trySpendStars(StarEconomy.BASIC, if (!isDuelSession) HubGame.WATER_SORT else null)) {
                hubVm.playBlockedBump()
                showTempBanner(t("Подкопим? Нужно ${StarEconomy.BASIC} ⭐", "Let’s save up! Need ${StarEconomy.BASIC} ⭐"))
                return@launch
            }
            val message = t("⚡ Бульк! Автоход готов", "⚡ Glug! Auto-pour complete!")
            _uiState.update { it.copy(
                selectedIndex = move.from,
                autoMoveCount = if (useFree) it.autoMoveCount - 1 else it.autoMoveCount,
                statusBanner = message
            ) }
            onTubeTapped(move.to, hubVm, manual = false)
            if (moves.size > 1) autoRoute = _uiState.value.tubes to moves.drop(1) else autoRoute = null
            clearBannerLater(message)
        }
    }

    fun shuffleUnsolvedBooster(hubVm: HubSettingsViewModel) {
        val start = _uiState.value
        if (start.isLevelCompleted || start.pourAnim != null || boosterSearchJob?.isActive == true) return
        boosterSearchJob = viewModelScope.launch {
            val nextTubes = withContext(Dispatchers.Default) { findSafeFlaskShuffle(start.tubes) }
            val cur = _uiState.value
            if (cur.tubes !== start.tubes || cur.mode != start.mode || cur.pourAnim != null || cur.isLevelCompleted) return@launch
            if (nextTubes == null) {
                hubVm.playBlockedBump()
                showTempBanner(t("Решаемую раскладку не нашёл. Бустер на месте!", "No solvable shuffle found. Booster kept!"))
                return@launch
            }
            val useFree = cur.shuffleCount > 0
            if (!useFree && !hubVm.trySpendStars(StarEconomy.AREA, if (!isDuelSession) HubGame.WATER_SORT else null)) {
                hubVm.playBlockedBump()
                showTempBanner(t("Подкопим? Нужно " + StarEconomy.AREA + " ⭐", "Let’s save up! Need " + StarEconomy.AREA + " ⭐"))
                return@launch
            }
            history.addLast(WaterSnapshot(cur.tubes, cur.hiddenLayers, cur.extraTubeUsed))
            autoRoute = null
            val message = t("🔀 Перемешал цвета в колбах!", "🔀 I mixed up the colors!")
            hubVm.playClearPop()
            _uiState.update { st ->
                st.copy(
                    tubes = nextTubes,
                    hiddenLayers = nextTubes.mapIndexed { index, tube -> revealTopIfNeeded(tube, st.hiddenLayers.getOrElse(index) { 0 }) },
                    selectedIndex = null,
                    canUndo = true,
                    isStuck = false,
                    isTrueDeadlock = false,
                    shuffleCount = if (useFree) st.shuffleCount - 1 else st.shuffleCount,
                    statusBanner = message
                )
            }
            clearBannerLater(message)
            saveSession()
        }
    }

    private fun showTempBanner(msg: String) {
        _uiState.update { it.copy(statusBanner = msg) }
        clearBannerLater(msg)
    }

    private fun clearBannerLater(msg: String) {
        viewModelScope.launch {
            delay(1600L)
            _uiState.update { st -> if (st.statusBanner == msg) st.copy(statusBanner = null) else st }
        }
    }

    fun undo(hubVm: HubSettingsViewModel) {
        val prev = history.removeLastOrNull() ?: return
        hubVm.playUndoWhoosh()
        val stuckAfterUndo = !prev.tubes.all { it.isEmpty() || isTubeSolved(it) } && !hasAnyProductivePour(prev.tubes)
        val trueDeadlockAfterUndo = stuckAfterUndo && prev.extraTubeUsed &&
            (history.isEmpty() || !canOneStepUndoHelp(history.last().tubes, -1, -1))
        _uiState.update { st ->
            val wasExtraUndo = st.extraTubeUsed && !prev.extraTubeUsed
            st.copy(
                tubes = prev.tubes,
                hiddenLayers = prev.hiddenLayers,
                extraTubeUsed = prev.extraTubeUsed,
                selectedIndex = null,
                moves = if (wasExtraUndo) st.moves else (st.moves - 1).coerceAtLeast(0),
                canUndo = history.isNotEmpty(),
                isLevelCompleted = false,
                isStuck = stuckAfterUndo,
                isTrueDeadlock = trueDeadlockAfterUndo,
                pourAnim = null
            )
        }
        saveSession()
    }

    fun onTubeTapped(index: Int, hubVm: HubSettingsViewModel, manual: Boolean = true) {
        val cur = _uiState.value
        if (cur.isLevelCompleted || index !in cur.tubes.indices) return

        val sel = cur.selectedIndex
        if (sel == null) {
            if (cur.tubes[index].isNotEmpty() && !isTubeSolved(cur.tubes[index])) {
                hubVm.playTileTick(1)
                _uiState.update { it.copy(selectedIndex = index) }
            }
            return
        }

        if (sel == index) {
            _uiState.update { it.copy(selectedIndex = null) }
            return
        }

        val fromTube = cur.tubes[sel]
        val toTube = cur.tubes[index]
        val topColor = fromTube.lastOrNull()
        val canPour = topColor != null &&
            toTube.size < TUBE_CAPACITY &&
            (toTube.isEmpty() || toTube.last() == topColor)

        if (!canPour || topColor == null) {
            if (toTube.isNotEmpty() && !isTubeSolved(toTube)) {
                hubVm.playTileTick(0)
                _uiState.update { it.copy(selectedIndex = index) }
            } else {
                hubVm.playBlockedBump()
                _uiState.update { it.copy(selectedIndex = null) }
            }
            return
        }

        var run = 0
        for (i in fromTube.lastIndex downTo 0) {
            if (fromTube[i] == topColor) run++ else break
        }
        val moveCount = min(run, TUBE_CAPACITY - toTube.size)
        if (moveCount <= 0) return

        history.addLast(WaterSnapshot(cur.tubes, cur.hiddenLayers, cur.extraTubeUsed))
        if (history.size > 100) history.removeFirst()

        val nextTubes = cur.tubes.toMutableList()
        val fromAfter = fromTube.dropLast(moveCount)
        val toAfter = toTube + List(moveCount) { topColor }
        nextTubes[sel] = fromAfter
        nextTubes[index] = toAfter
        val nextHidden = cur.hiddenLayers.toMutableList()
        while (nextHidden.size < nextTubes.size) nextHidden.add(0)
        nextHidden[sel] = revealTopIfNeeded(fromAfter, nextHidden[sel])
        nextHidden[index] = revealTopIfNeeded(toAfter, nextHidden[index])

        val destSolved = isTubeSolved(toAfter)
        if (!isDuelSession) hubVm.recordMove(HubGame.WATER_SORT, if (destSolved) 1 else 0, moveCount)
        val completed = nextTubes.all { it.isEmpty() || isTubeSolved(it) }
        val stuckNow = !completed && !hasAnyProductivePour(nextTubes)
        val trueDeadlockNow = stuckNow && cur.extraTubeUsed

        when {
            completed -> { hubVm.playVictoryChime(); if (!isDuelSession) hubVm.awardOnce("campaign_water_" + cur.mode.name + "_" + cur.levelNumber, StarEconomy.campaign(if (cur.mode == WaterSortMode.MYSTERY) StarEconomy.FLASK_MYSTERY else StarEconomy.FLASK_CLASSIC, cur.levelNumber), HubGame.WATER_SORT) }
            destSolved -> hubVm.playClearPop()
            else -> hubVm.playWaterPour()
        }

        val nowNs = System.nanoTime()
        if (!completed && !stuckNow) {
            hubVm.foxPraise.offer(FoxMoves.flask(manual, destSolved, moveCount, fromAfter.isEmpty()))
        }
        val pour = WaterPourAnim(
            fromIndex = sel,
            toIndex = index,
            color = topColor,
            movedCount = moveCount,
            fromAfterSize = fromAfter.size,
            toBeforeSize = toTube.size,
            startTimeNanos = nowNs
        )

        _uiState.update { st ->
            st.copy(
                tubes = nextTubes,
                hiddenLayers = nextHidden,
                selectedIndex = null,
                moves = st.moves + 1,
                canUndo = history.isNotEmpty(),
                pourAnim = pour,
                solvedPulseIndex = if (destSolved) index else st.solvedPulseIndex,
                solvedPulseStartNanos = if (destSolved) nowNs + GameAnimation.nanos(240) else st.solvedPulseStartNanos
            )
        }

        val winPlan = if (completed && !isDuelSession) {
            attemptFailRecorded = false
            campaignFor(cur.mode).onLevelCompleted(cur.levelNumber)
        } else null
        val skipOffer = if (stuckNow && !isDuelSession && !attemptFailRecorded) {
            attemptFailRecorded = true
            campaignFor(cur.mode).recordFailedAttempt(cur.levelNumber)
        } else null

        viewModelScope.launch {
            delay(GameAnimation.millis(310))
            if (stuckNow) {
                hubVm.playDeadlock()
            }
            _uiState.update { st ->
                val clearedPour = if (st.pourAnim?.startTimeNanos == nowNs) null else st.pourAnim
                st.copy(
                    pourAnim = clearedPour,
                    isLevelCompleted = completed,
                    isStuck = stuckNow,
                    isTrueDeadlock = trueDeadlockNow,
                    nextCampaignLevel = winPlan?.nextLevel ?: st.nextCampaignLevel,
                    pendingCampaignEvent = winPlan?.event ?: st.pendingCampaignEvent,
                    campaignDialog = skipOffer ?: st.campaignDialog,
                    inSkippedCleanup = campaignFor(st.mode).read().inSkippedCleanup
                )
            }
            saveSession()
        }
        saveSession()
    }

    private fun isTubeSolved(tube: List<TileColor>): Boolean =
        tube.size == TUBE_CAPACITY && tube.all { it == tube.first() }

    private fun isMonoTube(tube: List<TileColor>): Boolean =
        tube.isNotEmpty() && tube.all { it == tube.first() }

    private fun isProductivePour(tubes: List<List<TileColor>>, fromIdx: Int, toIdx: Int): Boolean {
        if (fromIdx == toIdx) return false
        val from = tubes[fromIdx]
        val to = tubes[toIdx]
        if (from.isEmpty() || isTubeSolved(from)) return false
        if (to.size >= TUBE_CAPACITY) return false
        val topColor = from.last()
        if (to.isNotEmpty() && to.last() != topColor) return false
        // Moving a pure monochromatic tube into an empty tube changes nothing
        if (to.isEmpty() && isMonoTube(from)) return false
        return true
    }

    fun onlyOneUsefulPour(tubes: List<List<TileColor>>): Boolean {
        var found = false
        for (i in tubes.indices) for (j in tubes.indices) {
            if (!isProductivePour(tubes, i, j)) continue
            if (found) return false
            found = true
        }
        return found
    }

    private fun hasAnyProductivePour(tubes: List<List<TileColor>>): Boolean {
        for (i in tubes.indices) {
            for (j in tubes.indices) {
                if (isProductivePour(tubes, i, j)) return true
            }
        }
        return false
    }

    /**
     * Checks whether rolling back 1 move to [prevTubes] actually offers an alternative productive pour
     * that doesn't immediately dead-end as well.
     */
    private fun canOneStepUndoHelp(prevTubes: List<List<TileColor>>, failedFrom: Int, failedTo: Int): Boolean {
        for (i in prevTubes.indices) {
            for (j in prevTubes.indices) {
                if (i == failedFrom && j == failedTo) continue
                if (!isProductivePour(prevTubes, i, j)) continue
                val from = prevTubes[i]
                val to = prevTubes[j]
                val topColor = from.last()
                var run = 0
                for (k in from.lastIndex downTo 0) {
                    if (from[k] == topColor) run++ else break
                }
                val moveCount = min(run, TUBE_CAPACITY - to.size)
                if (moveCount <= 0) continue
                val sim = prevTubes.toMutableList()
                sim[i] = from.dropLast(moveCount)
                sim[j] = to + List(moveCount) { topColor }
                if (sim.all { it.isEmpty() || isTubeSolved(it) } || hasAnyProductivePour(sim)) {
                    return true
                }
            }
        }
        return false
    }

    private fun generateSolvableTubes(colorCount: Int, rng: Random = Random): List<List<TileColor>> {
        val colors = TileColor.entries.take(colorCount)
        repeat(40) {
            val pool = colors.flatMap { c -> List(TUBE_CAPACITY) { c } }.shuffled(rng)
            val filled = List(colorCount) { i ->
                pool.subList(i * TUBE_CAPACITY, (i + 1) * TUBE_CAPACITY)
            }
            if (filled.none { isTubeSolved(it) }) {
                return filled + listOf(emptyList(), emptyList())
            }
        }
        val fallback = colors.flatMap { c -> List(TUBE_CAPACITY) { c } }.shuffled(rng)
        return List(colorCount) { i ->
            fallback.subList(i * TUBE_CAPACITY, (i + 1) * TUBE_CAPACITY)
        } + listOf(emptyList(), emptyList())
    }

    fun saveSession() {
        if (isDuelSession) return
        val st = _uiState.value
        if (st.tubes.isEmpty()) return
        val pfx = st.mode.prefPrefix
        val serialized = st.tubes.joinToString("|") { tube ->
            if (tube.isEmpty()) "-" else tube.joinToString(",") { it.ordinal.toString() }
        }
        val hiddenStr = st.hiddenLayers.joinToString(",")
        val savedLvl = if (st.isLevelCompleted) {
            st.nextCampaignLevel ?: st.levelNumber
        } else {
            st.levelNumber
        }
        prefs.edit()
            .putInt("${pfx}level_number", savedLvl.coerceIn(1, campaignFor(st.mode).totalLevels()))
            .putString("${pfx}tubes", if (st.isLevelCompleted) "" else serialized)
            .putString("${pfx}hidden", hiddenStr)
            .putInt("${pfx}moves", st.moves)
            .putBoolean("${pfx}extra_used", st.extraTubeUsed)
            .putBoolean("${pfx}completed", st.isLevelCompleted)
            .putInt("b_extra", st.extraTubeCount)
            .putInt("b_auto", st.autoMoveCount)
            .putInt("b_shuffle", st.shuffleCount)
            .apply()
        refreshMenuStats()
    }

    private fun restoreSession(mode: WaterSortMode): Boolean {
        val pfx = mode.prefPrefix
        val raw = prefs.getString("${pfx}tubes", null) ?: return false
        if (raw.isBlank()) return false
        return runCatching {
            val palette = TileColor.entries
            val tubes = raw.split("|").map { part ->
                if (part == "-" || part.isBlank()) {
                    emptyList()
                } else {
                    part.split(",").mapNotNull { it.toIntOrNull()?.let { idx -> palette.getOrNull(idx) } }
                }
            }
            if (tubes.size < 5) return false
            val lvl = prefs.getInt("${pfx}level_number", 1).coerceAtLeast(1)
            val moves = prefs.getInt("${pfx}moves", 0)
            val extraUsed = prefs.getBoolean("${pfx}extra_used", false)
            val completed = prefs.getBoolean("${pfx}completed", false) || tubes.all { it.isEmpty() || isTubeSolved(it) }
            val stuck = !completed && !hasAnyProductivePour(tubes)
            val hiddenRaw = prefs.getString("${pfx}hidden", null)
            val hidden = if (mode == WaterSortMode.MYSTERY && !hiddenRaw.isNullOrBlank()) {
                val parsed = hiddenRaw.split(",").map { it.toIntOrNull() ?: 0 }
                tubes.mapIndexed { idx, t -> revealTopIfNeeded(t, parsed.getOrElse(idx) { 0 }) }
            } else if (mode == WaterSortMode.MYSTERY) {
                tubes.map { t -> computeInitialHiddenCount(t) }
            } else {
                List(tubes.size) { 0 }
            }
            _uiState.value = WaterSortUiState(
                mode = mode,
                classicLevel = prefs.getInt("level_number", 1).coerceAtLeast(1),
                mysteryLevel = prefs.getInt("mystery_level_number", 1).coerceAtLeast(1),
                levelNumber = lvl,
                tubes = tubes,
                hiddenLayers = hidden,
                selectedIndex = null,
                moves = moves,
                canUndo = false,
                extraTubeUsed = extraUsed,
                isLevelCompleted = completed,
                isStuck = stuck,
                isTrueDeadlock = stuck && extraUsed,
                extraTubeCount = prefs.getInt("b_extra", 3),
                autoMoveCount = prefs.getInt("b_auto", 3),
                shuffleCount = prefs.getInt("b_shuffle", 3)
            )
            true
        }.getOrDefault(false)
    }
}

private data class TubeRect(val index: Int, val rect: Rect)

private fun layoutTubes(tubesCount: Int, w: Float, h: Float, density: Float): List<TubeRect> {
    if (tubesCount <= 0) return emptyList()
    val horizPad = 14f * density
    val colGap = 14f * density
    val rowGap = 32f * density
    val topMargin = 26f * density
    val botMargin = 16f * density

    fun tubeWidthForRows(rows: Int): Float {
        val cols = if (rows == 2) (tubesCount + 1) / 2 else tubesCount
        val maxW = ((w - horizPad * 2f - colGap * (cols - 1)) / cols).coerceIn(32f * density, 76f * density)
        val maxH = ((h - topMargin - botMargin - rowGap * (rows - 1)) / rows).coerceIn(104f * density, 240f * density)
        return minOf(maxW, maxH * 0.34f)
    }

    val twoRows = tubesCount > 5 && tubeWidthForRows(2) >= tubeWidthForRows(1) * 0.96f
    val row1Count = if (twoRows) (tubesCount + 1) / 2 else tubesCount
    val row2Count = if (twoRows) tubesCount - row1Count else 0
    val rows = if (twoRows) 2 else 1

    val maxCols = maxOf(row1Count, row2Count).coerceAtLeast(1)
    val maxTubeW = ((w - horizPad * 2f - colGap * (maxCols - 1)) / maxCols).coerceIn(34f * density, 76f * density)
    val maxTubeH = ((h - topMargin - botMargin - rowGap * (rows - 1)) / rows).coerceIn(104f * density, 240f * density)
    val tubeW = minOf(maxTubeW, maxTubeH * 0.34f)
    val tubeH = (tubeW * 3.05f).coerceAtMost(maxTubeH)

    val totalH = rows * tubeH + (rows - 1) * rowGap
    val startY = ((h - totalH) / 2f).coerceAtLeast(topMargin)

    val out = ArrayList<TubeRect>(tubesCount)
    val counts = if (twoRows) listOf(row1Count, row2Count) else listOf(row1Count)
    var idx = 0
    counts.forEachIndexed { rowIdx, count ->
        val rowW = count * tubeW + (count - 1) * colGap
        val startX = (w - rowW) / 2f
        val y = startY + rowIdx * (tubeH + rowGap)
        for (c in 0 until count) {
            val x = startX + c * (tubeW + colGap)
            out.add(TubeRect(idx++, Rect(x, y, x + tubeW, y + tubeH)))
        }
    }
    return out
}

@Composable
fun WaterSortHost(
    hubVm: HubSettingsViewModel,
    maxSupportedRefreshHz: Int,
    duelSeed: Long? = null,
    resumeMode: String? = null,
    onOpenDuel: () -> Unit = {},
    onExitToHub: () -> Unit
) {
    val vm: WaterSortViewModel = viewModel()
    val state by vm.uiState.collectAsState()
    val hubSettings by hubVm.settings.collectAsState()
    val musicInfo by hubVm.musicInfo.collectAsState()
    val stars by hubVm.stars.collectAsState()
    val palette = LocalAppPalette.current

    val isDuel = duelSeed != null
    val duelState by hubVm.duelState.collectAsState()
    var inModeMenu by rememberSaveable(duelSeed) { mutableStateOf(duelSeed == null) }
    LaunchedEffect(inModeMenu) { if (inModeMenu) vm.cancelBoosterSearch() }
    DisposableEffect(vm) { onDispose { vm.cancelBoosterSearch() } }
    LaunchedEffect(resumeMode, duelSeed) {
        if (duelSeed == null && resumeMode != null) {
            WaterSortMode.entries.firstOrNull { it.name == resumeMode }?.let {
                vm.selectMode(it)
                inModeMenu = false
            }
        }
    }
    RecordSoloJourney(hubVm, HubGame.WATER_SORT, state.mode.name, duelSeed == null && !inModeMenu, null)
    LaunchedEffect(duelSeed) {
        if (duelSeed != null) { inModeMenu = false; vm.startDuel(duelSeed) }
    }
    val solvedTubesCount = state.tubes.count { it.size == TUBE_CAPACITY && it.all { c -> c == it.first() } }
    LaunchedEffect(isDuel, solvedTubesCount, state.isLevelCompleted, state.isStuck) {
        if (!isDuel) return@LaunchedEffect
        hubVm.duelManager.reportProgress(
            score = solvedTubesCount,
            progressLabel = t("Колб: $solvedTubesCount/6", "Flasks: $solvedTubesCount/6"),
            force = state.isLevelCompleted || state.isStuck
        )
        if (state.isLevelCompleted) hubVm.duelManager.reportLocalWin(6)
        else if (state.isStuck && state.isTrueDeadlock) hubVm.duelManager.reportLocalLoss(solvedTubesCount)
    }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showTutorial by rememberSaveable { mutableStateOf(false) }

    if (inModeMenu) {
        StudioModeMenuScreen(
            game = HubGame.WATER_SORT,
            hubVm = hubVm,
            maxSupportedRefreshHz = maxSupportedRefreshHz,
            classicMode = StudioModeCardSpec(
                title = tr("Классика", "Classic"),
                badge = tr("КЛАССИКА", "CLASSIC"),
                subtitle = tr("Сортируй цвета. Оставь место для следующего перелива.", "Sort colors and leave room for your next pour."),
                statusText = tr("Уровень ${state.classicLevel}", "Level ${state.classicLevel}"),
                icon = ChillIconType.TUBE_PLUS,
                isChallenge = false,
                onClick = {
                    vm.selectMode(WaterSortMode.CLASSIC)
                    inModeMenu = false
                    if (hubVm.shouldShowTutorial(HubGame.WATER_SORT)) showTutorial = true
                }
            ),
            challengeMode = StudioModeCardSpec(
                title = tr("Загадка (?)", "Mystery (?)"),
                badge = tr("ВЫЗОВ от ${StarEconomy.FLASK_MYSTERY} ⭐", "CHALLENGE ${StarEconomy.FLASK_MYSTERY}+ ⭐"),
                subtitle = tr("Виден только верхний цвет! Нижние слои открываются по мере переливания.", "Only the top layer is visible! Reveal hidden colors as you pour."),
                statusText = tr("Уровень ${state.mysteryLevel}", "Level ${state.mysteryLevel}"),
                icon = ChillIconType.HELP,
                isChallenge = true,
                onClick = {
                    vm.selectMode(WaterSortMode.MYSTERY)
                    inModeMenu = false
                    if (hubVm.shouldShowTutorial(HubGame.WATER_SORT)) showTutorial = true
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
            !state.isStuck && !state.isLevelCompleted && state.campaignDialog == null -> showBackMenu = true
            else -> { vm.saveSession(); inModeMenu = true }
        }
    }

    val latestState by rememberUpdatedState(state)
    val latestVm by rememberUpdatedState(vm)
    val latestHubVm by rememberUpdatedState(hubVm)

    val tubePath = remember { Path() }
    val streamPath = remember { Path() }
    val studioTypeface = rememberStudioTypeface(palette.isRetro)
    val textPaint = remember(studioTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = studioTypeface
        }
    }

    // Smooth per-tube spring lift progress (0f = resting, 1f = lifted) + VSYNC loop for pouring arc & sparkles!
    val liftState = remember { FloatArray(16) { 0f } }
    val boardClock = com.chill.box.core.rememberBoardClock()
    val signalMotion = com.chill.box.core.LocalMotionSignal.current
    var frameTimeNanos by remember { mutableLongStateOf(System.nanoTime()) }

    LaunchedEffect(state.selectedIndex, state.pourAnim, state.solvedPulseStartNanos) {
        var lastNs = System.nanoTime()
        val solvedEndNs = state.solvedPulseStartNanos + GameAnimation.nanos(480)
        while (true) {
            signalMotion()
            val now = boardClock.next { frameTimeNanos = it }
            val elapsed = now - lastNs
            lastNs = now
            val alpha = GameAnimation.blend(elapsed, 18.0)

            var anyMoving = false
            val count = latestState.tubes.size.coerceAtMost(liftState.size)
            val selIdx = latestState.selectedIndex
            for (i in 0 until count) {
                val target = if (i == selIdx) 1f else 0f
                val diff = target - liftState[i]
                if (abs(diff) > 0.004f) {
                    liftState[i] += diff * alpha
                    anyMoving = true
                } else {
                    liftState[i] = target
                }
            }
            val activePour = latestState.pourAnim != null
            val activePulse = now < solvedEndNs && latestState.solvedPulseIndex != null
            if (!anyMoving && !activePour && !activePulse) break
        }
    }

    val tubeGeometry = remember(state.tubes.size, palette) { TubeGeometry() }
    val tubesCanvas: @Composable (Modifier) -> Unit = { mod ->
        val activePour = state.pourAnim
        Canvas(
            modifier = mod
                .studioWaterRippleShader(palette.useShaders, activePour?.startTimeNanos ?: 0L,
                    activePour?.durationNanos ?: 0L) { frameTimeNanos }
                .pointerInput(Unit) {
                detectTapGestures { tap ->
                    val cur = latestState
                    val rects = layoutTubes(cur.tubes.size, size.width.toFloat(), size.height.toFloat(), this.density)
                    val pad = 10.dp.toPx()
                    val hit = rects.firstOrNull { tr ->
                        tap.x in (tr.rect.left - pad)..(tr.rect.right + pad) &&
                            tap.y in (tr.rect.top - pad * 2.5f)..(tr.rect.bottom + pad)
                    }
                    if (hit != null) {
                        latestVm.onTubeTapped(hit.index, latestHubVm)
                    }
                }
            }
        ) {
            if (tubeGeometry.size != size || tubeGeometry.dpi != this.density) {
                tubeGeometry.size = size
                tubeGeometry.dpi = this.density
                tubeGeometry.rects = layoutTubes(state.tubes.size, size.width, size.height, this.density)
                tubeGeometry.glass.clear()
            }
            val rects = tubeGeometry.rects
            val liftPx = 19f * this.density
            val pour = state.pourAnim
            val pourRawT = if (pour != null) {
                GameAnimation.progress(frameTimeNanos, pour.startTimeNanos, pour.durationNanos)
            } else {
                1f
            }
            val pourEase = ChillMotion.easeInOutCubic(pourRawT)

            var streamStart: Offset? = null
            var streamEnd: Offset? = null

            for (tr in rects) {
                val tube = state.tubes.getOrNull(tr.index) ?: continue
                val isSelected = state.selectedIndex == tr.index
                val isSolved = tube.size == TUBE_CAPACITY && tube.all { it == tube.first() } &&
                    !(pour != null && pour.toIndex == tr.index && pourRawT < 0.92f)

                val smoothLift = if (tr.index < liftState.size) liftState[tr.index] else 0f
                val isPourSource = pour != null && pour.fromIndex == tr.index && pourRawT < 1f
                val isPourDest = pour != null && pour.toIndex == tr.index && pourRawT < 1f

                val pourLiftBonus = if (isPourSource) sin(pourRawT * PI).toFloat() * liftPx * 1.15f else 0f
                val solvedBounce = if (state.solvedPulseIndex == tr.index && frameTimeNanos >= state.solvedPulseStartNanos) {
                    val p = ((frameTimeNanos - state.solvedPulseStartNanos) / GameAnimation.nanos(420).toFloat()).coerceIn(0f, 1f)
                    if (p < 1f) -ChillMotion.dampedBounce(p, frequency = 2.0, decay = 4.2) * 14f * this.density else 0f
                } else {
                    0f
                }

                val offsetY = -smoothLift * liftPx - pourLiftBonus + solvedBounce

                val left = tr.rect.left
                val top = tr.rect.top + offsetY
                val width = tr.rect.width
                val height = tr.rect.height
                val bottomRadius = when {
                    palette.isRetro -> width * 0.10f
                    palette.isLowPoly -> width * 0.34f
                    palette.isArcade16 -> width * 0.28f
                    else -> width * 0.48f
                }

                // Tilt source tube gently toward destination while pouring!
                val tiltDeg = if (isPourSource && pour != null) {
                    val destRect = rects.getOrNull(pour.toIndex)?.rect
                    val dirSign = if (destRect != null && destRect.center.x < tr.rect.center.x) -1f else 1f
                    sin(pourRawT * PI).toFloat() * 17f * dirSign
                } else {
                    0f
                }

                if (isPourSource && pour != null) {
                    val destRect = rects.getOrNull(pour.toIndex)?.rect
                    val lipX = if (destRect != null && destRect.center.x < tr.rect.center.x) left + width * 0.12f else left + width * 0.88f
                    streamStart = Offset(lipX, top + 2f * this.density)
                }
                if (isPourDest && pour != null) {
                    val usableH = height * 0.86f
                    val unitH = usableH / TUBE_CAPACITY
                    val curFillUnits = pour.toBeforeSize + pour.movedCount * pourEase
                    streamEnd = Offset(left + width * 0.5f, top + height - curFillUnits * unitH)
                }

                if (!palette.isHighContrast) {
                    val shadowScale = (1f - (smoothLift * 0.16f)).coerceIn(0.75f, 1f)
                    if (palette.isRetro) {
                        drawRect(
                            color = palette.comicInk.copy(alpha = 0.42f * shadowScale),
                            topLeft = Offset(left + 4f * this.density, tr.rect.bottom + 3f * this.density),
                            size = Size(width * shadowScale, 6f * this.density)
                        )
                    } else {
                        drawOval(
                            color = palette.shadowColor.copy(alpha = (if (palette.isDarkSurface) 0.36f else 0.16f) * shadowScale),
                            topLeft = Offset(left + width * (1f - 0.84f * shadowScale) / 2f, tr.rect.bottom + 3f * this.density),
                            size = Size(width * 0.84f * shadowScale, 8f * this.density)
                        )
                    }
                }

                rotate(degrees = tiltDeg, pivot = Offset(left + width / 2f, top + height * 0.55f)) {
                    tubePath.rewind()
                    tubePath.moveTo(left, top)
                    tubePath.lineTo(left, top + height - bottomRadius)
                    if (palette.isRetro || palette.isLowPoly) {
                        tubePath.lineTo(left + bottomRadius, top + height)
                        tubePath.lineTo(left + width - bottomRadius, top + height)
                        tubePath.lineTo(left + width, top + height - bottomRadius)
                    } else {
                        tubePath.quadraticTo(left, top + height, left + bottomRadius, top + height)
                        tubePath.lineTo(left + width - bottomRadius, top + height)
                        tubePath.quadraticTo(left + width, top + height, left + width, top + height - bottomRadius)
                    }
                    tubePath.lineTo(left + width, top)
                    tubePath.close()

                    drawPath(tubePath, color = palette.surfaceTop.copy(alpha = if (palette.isHighContrast || palette.isRetro) 0.94f else 0.68f))

                    val usableH = height * 0.86f
                    val unitH = usableH / TUBE_CAPACITY
                    clipPath(tubePath) {
                        // Draw settled layers (with "?" mystery veil on hidden bottom layers in MYSTERY mode)
                        val staticCount = if (isPourDest && pour != null) pour.toBeforeSize else tube.size
                        val hiddenCnt = if (state.mode == WaterSortMode.MYSTERY) state.hiddenLayers.getOrElse(tr.index) { 0 } else 0
                        for (idx in 0 until staticCount.coerceAtMost(tube.size)) {
                            val color = tube[idx]
                            val segBottom = top + height - idx * unitH
                            val segTop = segBottom - unitH
                            if (idx < hiddenCnt) {
                                val veilBase = if (palette.isDarkSurface) Color(0xFF2E3856) else Color(0xFF8392A8)
                                val veilStripe = if (palette.isDarkSurface) Color(0xFF3E4B70) else Color(0xFF97A6BC)
                                drawRect(if (idx % 2 == 0) veilBase else veilStripe, Offset(left, segTop), Size(width, unitH + 1f))
                                drawLine(
                                    color = palette.border.copy(alpha = 0.45f),
                                    start = Offset(left, segTop + 1f),
                                    end = Offset(left + width, segTop + 1f),
                                    strokeWidth = 2f
                                )
                                textPaint.color = Color.White.copy(alpha = 0.92f).toArgb()
                                textPaint.textSize = (width * 0.46f).coerceAtMost(unitH * 0.68f)
                                drawContext.canvas.nativeCanvas.drawText(
                                    "?",
                                    left + width / 2f,
                                    segTop + unitH / 2f + textPaint.textSize * 0.35f,
                                    textPaint
                                )
                            } else {
                                val style = palette.tileStyle(color)
                                drawLiquidLayer(left, segTop, width, unitH, style, palette)
                                if (palette.isHighContrast) {
                                    drawLiquidNumber(left, segTop, width, unitH, style, textPaint, color)
                                }
                            }
                        }

                        // Smoothly draining top liquid in source flask!
                        if (isPourSource && pour != null) {
                            val remainingFrac = pour.movedCount * (1f - pourEase)
                            if (remainingFrac > 0.01f) {
                                val style = palette.tileStyle(pour.color)
                                val segBottom = top + height - pour.fromAfterSize * unitH
                                val drainH = remainingFrac * unitH
                                val segTop = segBottom - drainH
                                drawLiquidLayer(left, segTop, width, drainH, style, palette)
                            }
                        }

                        // Smoothly rising poured liquid in destination flask with live wave meniscus!
                        if (isPourDest && pour != null) {
                            val addedFrac = pour.movedCount * pourEase
                            if (addedFrac > 0.01f) {
                                val style = palette.tileStyle(pour.color)
                                val segBottom = top + height - pour.toBeforeSize * unitH
                                val riseH = addedFrac * unitH
                                val segTop = segBottom - riseH
                                val waveAmp = sin(pourRawT * PI).toFloat() * (3.2f * this.density)
                                drawLiquidLayer(left, segTop, width, riseH, style, palette)
                                // Translucent animated meniscus oval on surface
                                drawOval(
                                    color = lerp(style.top, style.rim, if (palette.isCartoon) 0.62f else 0.35f),
                                    topLeft = Offset(left - 1f, segTop - waveAmp * 0.65f),
                                    size = Size(width + 2f, (5.5f * this.density) + waveAmp)
                                )
                            }
                        }
                    }

                    if (!palette.isHighContrast && !palette.isRetro) {
                        clipPath(tubePath) {
                            if (palette.isCartoon) {
                                val glass = tubeGeometry.glass.getOrPut(left) {
                                    Brush.horizontalGradient(
                                        0f to palette.shadowColor.copy(alpha = .35f),
                                        .075f to palette.accentBlue.copy(alpha = .16f),
                                        .115f to Color.White.copy(alpha = if (palette.isDarkSurface) .26f else .37f),
                                        .18f to Color.Transparent,
                                        .81f to Color.Transparent,
                                        .91f to palette.accentBlue.copy(alpha = .14f),
                                        .96f to Color.White.copy(alpha = .20f),
                                        1f to palette.shadowColor.copy(alpha = .29f),
                                        startX = left, endX = left + width
                                    )
                                }
                                drawRect(glass, Offset(left, top), Size(width, height))
                                drawOval(Color.White.copy(alpha = .25f),
                                    Offset(left + width * .22f, top + height - width * .20f),
                                    Size(width * .56f, width * .09f))
                            } else {
                                val edge = if (palette.isArcade16) width * .07f else width * .035f
                                drawRect(palette.surfaceHighlight.copy(alpha = .29f),
                                    Offset(left + width * .075f, top + height * .08f), Size(edge, height * .84f))
                                drawRect(palette.shadowColor.copy(alpha = .17f),
                                    Offset(left + width * .91f, top + height * .09f), Size(edge, height * .80f))
                            }
                        }
                    }

                    val borderColor = when {
                        isSelected || isPourSource -> palette.accentSage
                        isSolved -> palette.accentBlue
                        palette.isArcade16 && !palette.isHighContrast -> Color(0xFFD9A338)
                        else -> palette.border
                    }
                    val borderWidth = when {
                        isSelected || isPourSource -> (if (palette.isHighContrast) 4.5f else 3.6f) * this.density
                        palette.isHighContrast || palette.isRetro -> 2.8f * this.density
                        else -> 2.4f * this.density
                    }
                    drawPath(tubePath, color = borderColor, style = Stroke(width = borderWidth))

                    val lipOverhang = 4f * this.density
                    val lipCorner = if (palette.isRetro || palette.isLowPoly) CornerRadius.Zero else CornerRadius(4f * this.density, 4f * this.density)
                    drawRoundRect(
                        color = borderColor,
                        topLeft = Offset(left - lipOverhang, top - 3f * this.density),
                        size = Size(width + lipOverhang * 2f, 6f * this.density),
                        cornerRadius = lipCorner
                    )
                    if (palette.isCartoon && !palette.isHighContrast) {
                        drawRoundRect(
                            palette.surfaceHighlight.copy(alpha = if (palette.isDarkSurface) .48f else .64f),
                            Offset(left - lipOverhang * .45f, top - 1.9f * density),
                            Size(width + lipOverhang * .90f, 2.2f * density), lipCorner
                        )
                    }
                }

                if (isSolved && palette.areEffectsEnabled) {
                    if (state.solvedPulseIndex == tr.index && frameTimeNanos >= state.solvedPulseStartNanos) {
                        val sp = ((frameTimeNanos - state.solvedPulseStartNanos) / GameAnimation.nanos(420).toFloat()).coerceIn(0f, 1f)
                        if (sp < 1f) {
                            drawShockwaveBurst(
                                center = Offset(left + width * 0.5f, top + height * 0.15f),
                                baseRadius = width * 0.65f,
                                color = Color(0xFFFFD54F),
                                progress = sp,
                                shardCount = palette.powerProfile.shards,
                                isRetro = palette.isRetro
                            )
                        }
                    }
                    drawCuteSparkle(
                        center = Offset(left + width * 0.5f, top - 12f * this.density),
                        radius = 8.5f * this.density,
                        color = Color(0xFFFFD54F),
                        isRetro = palette.isRetro
                    )
                }
            }

            // Silky parabolic liquid stream arc + cute splash sparkle during pour!
            val pStart = streamStart
            val pEnd = streamEnd
            if (pour != null && pStart != null && pEnd != null && pourRawT in 0.04f..0.94f) {
                val style = palette.tileStyle(pour.color)
                val streamAlpha = sin(((pourRawT - 0.04f) / 0.90f).coerceIn(0f, 1f) * PI).toFloat()
                val ctrlX = (pStart.x + pEnd.x) / 2f
                val ctrlY = minOf(pStart.y, pEnd.y) - 42f * this.density
                streamPath.rewind()
                streamPath.moveTo(pStart.x, pStart.y)
                streamPath.quadraticTo(ctrlX, ctrlY, pEnd.x, pEnd.y)
                drawPath(
                    path = streamPath,
                    color = style.top.copy(alpha = streamAlpha * 0.92f),
                    style = Stroke(width = 7.5f * this.density, cap = StrokeCap.Round)
                )
                drawPath(
                    path = streamPath,
                    color = Color.White.copy(alpha = streamAlpha * 0.42f),
                    style = Stroke(width = 2.6f * this.density, cap = StrokeCap.Round)
                )
                if (palette.areEffectsEnabled) {
                    drawCuteSparkle(
                        center = Offset(pEnd.x, pEnd.y - 3f * this.density),
                        radius = 6f * this.density * streamAlpha,
                        color = Color.White.copy(alpha = streamAlpha),
                        isRetro = palette.isRetro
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

            val wsBoosters = listOf(
                StudioBoosterSpec(
                    icon = BoosterIcon.FLASK_EXTRA,
                    title = tr("Пустая колба", "Empty flask"),
                    count = state.extraTubeCount,
                    price = StarEconomy.UTILITY,
                    enabled = !state.extraTubeUsed && !state.isLevelCompleted,
                    badgeOverride = if (state.extraTubeUsed) tr("ИСП", "USED") else null,
                    onClick = { vm.addExtraTube(hubVm) }
                ),
                StudioBoosterSpec(
                    icon = BoosterIcon.FLASK_POUR,
                    title = tr("Автоперелив", "Auto-pour"),
                    count = state.autoMoveCount,
                    price = StarEconomy.BASIC,
                    enabled = !state.isLevelCompleted,
                    onClick = { vm.autoPourBooster(hubVm) }
                ),
                StudioBoosterSpec(
                    icon = BoosterIcon.FLASK_MIX,
                    title = tr("Смешать слои", "Mix layers"),
                    count = state.shuffleCount,
                    price = StarEconomy.AREA,
                    enabled = !state.isLevelCompleted,
                    onClick = { vm.shuffleUnsolvedBooster(hubVm) }
                )
            )
            val onePour = !isDuel && state.mode == WaterSortMode.CLASSIC && state.pourAnim == null &&
                remember(state.tubes) { vm.onlyOneUsefulPour(state.tubes) }
            val wsStatusText = state.statusBanner ?: if (onePour)
                tr("Один полезный перелив", "One useful pour left") else if (state.mode == WaterSortMode.MYSTERY) tr("Переливай, чтобы открыть «?»", "Pour to reveal each “?” layer") else tr("Каждому цвету — свою колбу!", "Give each color its own flask!")
            val wsStatusAccent = onePour || state.statusBanner != null

            if (layoutInfo.isLandscapeSplit) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(start = maxOf(24.dp, foxDock.side + 8.dp), end = 24.dp, top = 14.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tubesCanvas(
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
                                leftLabel = tr("Уровень", "Level"),
                                leftValue = "${state.levelNumber}",
                                rightLabel = tr("Ходы", "Moves"),
                                rightValue = "${state.moves}",
                                compact = compactH
                            )

                            if (isDuel) {
                                DuelOpponentHudBar(duel = duelState, goalHint = tr("Гонка!", "Race!"))
                            }
                            TabletStatusBox(
                                text = wsStatusText,
                                accent = wsStatusAccent,
                                compact = compactH
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (compactH) 6.dp else 8.dp)
                        ) {
                            StudioBoosterDock(
                                boosters = wsBoosters,
                                compact = true,
                                ultraCompact = compactH
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TactileSecondaryButton(
                                    text = tr("🔄 Заново", "🔄 Reset"),
                                    fillWidth = true,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = vm::restartLevel
                                )
                            }
                        }
                    }
                }
            } else {
                val maxContentW = if (isTablet) 760.dp else 560.dp
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = if (isTablet) 20.dp else 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StudioGameTopBar(
                        title = state.mode.title,
                        iconType = ChillIconType.TUBE_PLUS,
                        onBack = {
                            if (isDuel) { onExitToHub() } else { vm.saveSession(); inModeMenu = true }
                        },
                        onOpenSettings = { showSettings = true },
                        modifier = Modifier.widthIn(max = maxContentW)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    StudioStatStrip(
                        leftLabel = tr("УРОВЕНЬ", "LEVEL"),
                        leftValue = state.levelNumber,
                        midLabel = tr("ХОДЫ", "MOVES"),
                        midValue = state.moves,
                        midIcon = null,
                        stars = stars,
                        modifier = Modifier.widthIn(max = maxContentW)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    if (isDuel) {
                        DuelOpponentHudBar(duel = duelState, goalHint = tr("Гонка 6 колб!", "Race 6 flasks!"), modifier = Modifier.widthIn(max = maxContentW).padding(bottom = 4.dp))
                    }
                    StudioStatusBannerSlot(
                        text = wsStatusText,
                        accent = wsStatusAccent,
                        allowWrap = hubSettings.isMascotWidgetVisible,
                        modifier = foxDock.space(Modifier.widthIn(max = maxContentW).fillMaxWidth())
                    )

                    tubesCanvas(
                        Modifier
                            .widthIn(max = maxContentW)
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    StudioBoosterDock(
                        boosters = wsBoosters,
                        modifier = Modifier
                            .widthIn(max = maxContentW)
                            .padding(bottom = 4.dp)
                    )
                }
            }

            if (hubSettings.isMascotWidgetVisible && !showSettings && !showAbout && !showTutorial &&
                (!isDuel || duelState.phase == DuelPhase.PLAYING) &&
                !state.isLevelCompleted && !state.isStuck
            ) {
                GameFoxy(hubVm, HubGame.WATER_SORT, dock = if (layoutInfo.isLandscapeSplit) null else foxDock)
            }

            VictoryConfettiOverlay(active = state.isLevelCompleted)
            if (state.isLevelCompleted && state.campaignDialog == null && !isDuel) {
                val hasPending = state.pendingCampaignEvent != null
                val nextNum = state.nextCampaignLevel ?: (state.levelNumber + 1)
                AlertDialog(
                    onDismissRequest = {},
                    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
                    modifier = TabletDialogModifier(),
                    containerColor = palette.surface,
                    titleContentColor = palette.textPrimary,
                    textContentColor = palette.textPrimary,
                    shape = palette.shape(28.dp),
                    title = { MascotDialogTitle(pose = MascotPose.NEXT_LEVEL, title = tr("Уровень ${state.levelNumber} позади!", "Level ${state.levelNumber} cleared!"), subtitle = tr("И ни капли мимо!", "Not a drop spilled!"), mascotSize = 78.dp) },
                    text = { Text(tr("Каждый цвет в своей колбе. Всего ходов — ${state.moves}.", "Every color’s in its own flask. Moves • ${state.moves}"), fontSize = 16.sp) },
                    confirmButton = {
                        TactilePrimaryButton(
                            text = if (hasPending) tr("Далее →", "Continue →") else tr("Уровень $nextNum", "Level $nextNum"),
                            onClick = vm::nextLevel,
                            modifier = Modifier.widthIn(min = 148.dp)
                        )
                    }
                )
            }

            if (!isDuel) {
                CampaignDialogHost(
                    event = state.campaignDialog,
                    track = if (state.mode == WaterSortMode.MYSTERY) CampaignTrack.WATER_SORT_MYSTERY else CampaignTrack.WATER_SORT_CLASSIC,
                    onAcceptSkip = vm::acceptCampaignSkip,
                    onDeclineSkip = vm::declineCampaignSkip,
                    onStartSkippedCleanup = vm::startSkippedCleanupLevel,
                    onAcceptNewLevels = vm::acceptNewLevels,
                    onReplayFromStart = vm::replayCampaignFromStart,
                    onBackToMenu = { vm.saveSession(); inModeMenu = true }
                )
            }

            if (state.isStuck && !state.isLevelCompleted && state.campaignDialog == null && !isDuel) {
                val deadlock = state.isTrueDeadlock
                GameDeadlockDialog(
                    title = if (deadlock) DEADLOCK_TITLE else tr("Некуда перелить", "Nowhere to pour"),
                    subtitle = tr("Ищем выход вместе!", "Let’s figure this out together."),
                    message = tr(
                        "Ходов для переливания не осталось. Можно вернуться к колбам и выбрать бустер, начать уровень заново или выйти из игры.",
                        "No valid pours left. Return to the flasks to pick a booster, restart the level, or exit the game."
                    ),
                    onUseBooster = vm::dismissStuckForBooster,
                    onRestart = vm::restartLevel,
                    onExitGame = { vm.saveSession(); inModeMenu = true }
                )
            }

            if (showBackMenu && !isDuel) {
                GameBackMenuDialog(
                    gameTitle = state.mode.title,
                    onRestart = {
                        showBackMenu = false
                        vm.restartLevel()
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
                        vm.restartLevel()
                    },
                    onDismiss = { showSettings = false }
                )
            }

            if (showAbout) {
                SharedAboutDialog(onDismiss = { showAbout = false })
            }

            if (showTutorial) {
                GameTutorialDialog(
                    game = HubGame.WATER_SORT,
                    initialDontShowAgain = !hubVm.shouldShowTutorial(HubGame.WATER_SORT),
                    onDismiss = { dontShowAgain ->
                        hubVm.setTutorialHidden(HubGame.WATER_SORT, dontShowAgain)
                        showTutorial = false
                    }
                )
            }
        }
    }
}

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLiquidLayer(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    style: com.chill.box.core.TileVisualStyle,
    palette: com.chill.box.core.AppPalette
) {
    if (height <= 0f) return
    drawRect(style.top, Offset(left, top), Size(width, height + 1f))
    val edge = minOf(height, if (palette.isHighContrast) 3f else 1.8f * density)
    val shadowWidth = when {
        palette.isRetro -> .25f
        palette.isArcade16 -> .20f
        palette.isLowPoly -> .29f
        else -> .16f
    }
    drawRect(style.side.copy(alpha = if (palette.isRetro) .73f else .45f),
        Offset(left + width * (1f - shadowWidth), top), Size(width * shadowWidth, height))
    drawRect(if (palette.isHighContrast) Color.White else style.rim.copy(alpha = .82f),
        Offset(left, top), Size(width, edge))
    when {
        palette.isRetro -> Unit
        palette.isArcade16 -> drawRect(style.rim.copy(alpha = .52f),
            Offset(left + width * .17f, top + height * .20f), Size(width * .10f, height * .60f))
        palette.isLowPoly -> drawRect(style.rim.copy(alpha = .24f),
            Offset(left, top + edge), Size(width * .31f, (height - edge).coerceAtLeast(0f)))
        else -> {
            val meniscus = minOf(height * .24f, width * .11f)
            drawOval(style.rim.copy(alpha = .62f), Offset(left + width * .04f, top), Size(width * .92f, meniscus))
            drawOval(Color.White.copy(alpha = .40f), Offset(left + width * .24f, top + meniscus * .20f),
                Size(width * .33f, meniscus * .27f))
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLiquidNumber(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    style: com.chill.box.core.TileVisualStyle,
    textPaint: Paint,
    color: TileColor
) {
    textPaint.color = style.textColor.toArgb()
    textPaint.textSize = (width * .42f).coerceAtMost(height * .65f)
    drawContext.canvas.nativeCanvas.drawText(
        (color.ordinal + 1).toString(),
        left + width / 2f,
        top + height / 2f + textPaint.textSize * .35f,
        textPaint
    )
}

private class TubeGeometry {
    var size = Size.Zero
    var dpi = 0f
    var rects: List<TubeRect> = emptyList()
    val glass = mutableMapOf<Float, Brush>()
}

package com.chill.box.games.hexa

import com.chill.box.core.StarEconomy

import com.chill.box.core.GameAnimation

import com.chill.box.core.CampaignDialogEvent
import android.app.Application
import com.chill.box.core.FoxMoves
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chill.box.core.ChillSoundEngine
import com.chill.box.core.HubSettingsViewModel
import com.chill.box.core.t
import com.chill.box.core.CampaignProgressStore
import com.chill.box.core.CampaignTrack
import com.chill.box.core.TileColor
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

class HexGameViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("chill_hex_prefs_v3", Context.MODE_PRIVATE)
    private val hubSettingsPrefs = app.getSharedPreferences("chillbox_settings", Context.MODE_PRIVATE)
    private var sharedSound: ChillSoundEngine? = null
    private var sharedHubVm: HubSettingsViewModel? = null

    fun attachHubVm(hubVm: HubSettingsViewModel) {
        sharedSound = hubVm.soundEngine
        sharedHubVm = hubVm
        // One-time migration of any legacy Hexa-only coins into the shared ChillBox star bank
        if (!prefs.getBoolean("coins_migrated_to_shared_stars", false)) {
            val legacyCoins = prefs.getInt("coins", 0).coerceAtLeast(0)
            if (legacyCoins > 0) {
                hubVm.awardOnce("legacy_hex_coins", legacyCoins)
            }
            prefs.edit().putBoolean("coins_migrated_to_shared_stars", true).remove("coins").apply()
        }
        syncCoinsFromHub()
    }

    fun syncCoinsFromHub() {
        val bank = sharedHubVm?.stars?.value ?: hubSettingsPrefs.getInt("chillbox_stars", 500)
        _uiState.update { if (it.coins == bank) it else it.copy(coins = bank) }
    }

    private fun currentStarBank(): Int =
        sharedHubVm?.stars?.value ?: hubSettingsPrefs.getInt("chillbox_stars", _uiState.value.coins)

    private fun spendFromStarBank(cost: Int): Boolean {
        val hv = sharedHubVm
        if (hv != null) {
            val ok = hv.trySpendStars(cost, if (duelRng == null) com.chill.box.core.HubGame.HEXA_SORT else null)
            if (ok) syncCoinsFromHub()
            return ok
        }
        val cur = hubSettingsPrefs.getInt("chillbox_stars", 500)
        if (cur < cost) return false
        val next = (cur - cost).coerceAtLeast(0)
        hubSettingsPrefs.edit().putInt("chillbox_stars", next).apply()
        _uiState.update { it.copy(coins = next) }
        return true
    }

    private fun addToStarBank(amount: Int) {
        if (amount <= 0) return
        val hv = sharedHubVm
        if (hv != null) {
            hv.addStars(amount, if (duelRng == null) com.chill.box.core.HubGame.HEXA_SORT else null)
            syncCoinsFromHub()
        } else {
            val balance = com.chill.box.core.creditStars(
                hubSettingsPrefs.getInt("chillbox_stars", 500),
                hubSettingsPrefs.getLong("play_v1_pending", 0), amount.toLong()
            )
            val next = balance.bank
            hubSettingsPrefs.edit().putInt("chillbox_stars", next)
                .putLong("play_v1_pending", balance.pending).apply()
            _uiState.update { it.copy(coins = next) }
        }
    }

    private fun isSoundOn(): Boolean = hubSettingsPrefs.getBoolean("sound_enabled", true)
    private fun isHapticOn(): Boolean = hubSettingsPrefs.getBoolean("haptic_enabled", true)

    private val initialClassicLevel = prefs.getInt("classic_level_number", 1)
        .coerceIn(1, LevelRepository.TOTAL_LEVELS)
    private val initialMaxUnlocked = prefs.getInt("classic_max_unlocked", initialClassicLevel)
        .coerceIn(initialClassicLevel, LevelRepository.TOTAL_LEVELS)

    private val _uiState = MutableStateFlow(
        HexUiState(
            screen = HexSubScreen.MENU,
            mode = HexGameMode.CLASSIC,
            levelNumber = initialClassicLevel,
            maxUnlockedLevel = initialMaxUnlocked,
            levelName = LevelRepository.getLevelName(initialClassicLevel),
            classicTotalScore = prefs.getInt("classic_total_score", 0),
            infinityScore = prefs.getInt("infinity_score", 0),
            infinityBestScore = prefs.getInt("infinity_best_score", 0),
            infinityLastMilestone = prefs.getInt("infinity_last_milestone", 0),
            coins = hubSettingsPrefs.getInt("chillbox_stars", 500).coerceAtLeast(0),
            hammerCount = prefs.getInt("hammer_count", 3),
            moveCount = prefs.getInt("move_count", 3),
            refreshCount = prefs.getInt("refresh_count", 3),

            menuClassicLevel = initialClassicLevel,
            menuClassicTotalScore = prefs.getInt("classic_total_score", 0),
            menuInfinityCurrentScore = prefs.getInt("infinity_score", 0)
        )
    )
    val uiState: StateFlow<HexUiState> = _uiState.asStateFlow()

    private var currentConfig: LevelConfig = LevelRepository.getLevel(initialClassicLevel, HexGameMode.CLASSIC)
    private var nextEffectId = 1L
    private var reactionJob: Job? = null
    private var duelRng: Random? = null
    private var bannerJob: Job? = null
    private val campaignStore = CampaignProgressStore(prefs, CampaignTrack.HEXA_CLASSIC)
    private var attemptFailRecorded = false

    // --- NAVIGATION BETWEEN MENU & MODES ---

    /** Lands any in-flight tiles onto their target stacks so tiles are never lost on pause/exit. */
    private fun boardWithLandedInFlightTiles(state: HexUiState): Map<HexCoord, HexCell> {
        if (state.flyingTiles.isEmpty()) return state.board
        val merged = state.board.toMutableMap()
        for (fx in state.flyingTiles) {
            val dest = merged[fx.to] ?: continue
            merged[fx.to] = dest.copy(stack = dest.stack + fx.color)
        }
        return merged
    }

    fun startDuel(seed: Long) {
        reactionJob?.cancel()
        val rng = Random(seed)
        duelRng = rng
        val cfg = LevelRepository.getDuelLevel()
        currentConfig = cfg
        val board = buildInitialBoard(cfg, rng)
        val tray = generateTray(rng)
        _uiState.update {
            it.copy(
                screen = HexSubScreen.GAME,
                mode = HexGameMode.CLASSIC,
                levelNumber = 15,
                levelName = t("Дуэль", "Duel"),
                score = 0,
                targetScore = LevelRepository.LEVEL_TARGET_SCORE,
                board = board,
                tray = tray,
                traySpawnTimeNanos = System.nanoTime(),
                hammerCount = 1,
                moveCount = 1,
                refreshCount = 1,
                activeBooster = null,
                isAnimating = false,
                isLevelCompleted = false,
                isGameOver = false,
                flyingTiles = emptyList(),
                clearingTiles = emptyList(),
                stackPulses = emptyList(),
                unlockPulses = emptyList(),
                rewardBannerText = null
            )
        }
    }

    fun openMode(mode: HexGameMode) {
        if (duelRng != null) {
            _uiState.update { state ->
                state.copy(
                    hammerCount = prefs.getInt("hammer_count", 3),
                    moveCount = prefs.getInt("move_count", 3),
                    refreshCount = prefs.getInt("refresh_count", 3)
                )
            }
        }
        duelRng = null
        reactionJob?.cancel()
        _uiState.update { it.copy(rewardBannerText = null) }
        if (mode == HexGameMode.CLASSIC) {
            if (!restoreClassicSession()) {
                val lvl = prefs.getInt("classic_level_number", 1).coerceIn(1, LevelRepository.TOTAL_LEVELS)
                startClassicLevel(lvl, resetRunTotal = false)
            }
            val openEvent = campaignStore.onModeOpened(_uiState.value.levelNumber)
            val snap = campaignStore.read()
            _uiState.update {
                it.copy(
                    campaignDialog = openEvent,
                    inSkippedCleanup = snap.inSkippedCleanup
                )
            }
        } else {
            if (!restoreInfinitySession()) {
                startInfinitySession()
            }
        }
        _uiState.update { it.copy(screen = HexSubScreen.GAME) }
        triggerPendingReactionsIfNeeded()
    }

    private fun hasPendingBoardReactions(board: Map<HexCoord, HexCell>): Boolean {
        if (findSameColorComponents(board).isNotEmpty()) return true
        return board.values.any { !it.isLocked && it.topRunCount >= 10 }
    }

    private fun triggerPendingReactionsIfNeeded() {
        val st = _uiState.value
        if (st.isLevelCompleted) return
        if (!hasPendingBoardReactions(st.board)) return

        _uiState.update { it.copy(isAnimating = true, isGameOver = false) }
        reactionJob = viewModelScope.launch {
            resolveBoardReactions(recentlyTouched = emptySet())
            refillTrayIfEmpty()
            checkEndConditions()
            _uiState.update { it.copy(isAnimating = false) }
            saveCurrentModeSession()
        }
    }

    fun saveBeforeExit() {
        if (duelRng != null) return
        if (_uiState.value.screen == HexSubScreen.GAME) {
            saveCurrentModeSession()
        } else {
            saveSharedStats()
        }
    }

    fun returnToMenu() {
        reactionJob?.cancel()
        if (_uiState.value.screen == HexSubScreen.GAME) {
            saveCurrentModeSession()
        }
        _uiState.update {
            it.copy(
                screen = HexSubScreen.MENU,
                isAnimating = false,
                activeBooster = null,
                flyingTiles = emptyList(),
                clearingTiles = emptyList(),
                stackPulses = emptyList(),
                unlockPulses = emptyList(),
                rewardBannerText = null,
                menuClassicLevel = prefs.getInt("classic_level_number", it.levelNumber)
                    .coerceIn(1, LevelRepository.TOTAL_LEVELS),
                menuClassicTotalScore = prefs.getInt("classic_total_score", it.classicTotalScore),
                menuInfinityCurrentScore = prefs.getInt("infinity_score", it.infinityScore)
            )
        }
    }

    // --- PERSISTENCE (INDEPENDENT FOR CLASSIC AND INFINITY) ---

    private fun saveSharedStats() = sharedStatsEditor(_uiState.value).apply()

    private fun sharedStatsEditor(st: HexUiState) =
        prefs.edit()
            .putInt("hammer_count", st.hammerCount)
            .putInt("move_count", st.moveCount)
            .putInt("refresh_count", st.refreshCount)
            .putInt("classic_max_unlocked", st.maxUnlockedLevel)
            .putInt("infinity_best_score", st.infinityBestScore)

    private fun saveCurrentModeSession() {
        if (duelRng != null) return
        val st = _uiState.value
        val boardSerialized = serializeBoard(boardWithLandedInFlightTiles(st))
        val traySerialized = serializeTray(st.tray)

        if (st.mode == HexGameMode.CLASSIC) {
            sharedStatsEditor(st)
                .putInt("classic_level_number", st.levelNumber)
                .putInt("classic_score", st.score)
                .putInt("classic_total_score", st.classicTotalScore)
                .putString("classic_board", boardSerialized)
                .putString("classic_tray", traySerialized)
                .putBoolean("classic_completed", st.isLevelCompleted)
                .apply()
        } else {
            sharedStatsEditor(st)
                .putInt("infinity_score", st.infinityScore)
                .putInt("infinity_last_milestone", st.infinityLastMilestone)
                .putString("infinity_board", boardSerialized)
                .putString("infinity_tray", traySerialized)
                .apply()
        }
    }

    private fun serializeBoard(board: Map<HexCoord, HexCell>): String =
        board.values.joinToString(";") { cell ->
            val stackStr = cell.stack.joinToString(",") { it.ordinal.toString() }
            "${cell.coord.q}:${cell.coord.r}:${cell.unlockThreshold}:$stackStr"
        }

    private fun serializeTray(tray: List<List<TileColor>?>): String =
        tray.joinToString("|") { slot ->
            slot?.joinToString(",") { it.ordinal.toString() } ?: "-"
        }

    private fun parseBoard(boardStr: String, expectedSize: Int): Map<HexCoord, HexCell>? {
        if (boardStr.isBlank()) return null
        val palette = TileColor.entries
        val parsed = LinkedHashMap<HexCoord, HexCell>()
        for (entry in boardStr.split(";")) {
            if (entry.isBlank()) continue
            val parts = entry.split(":")
            if (parts.size < 4) continue
            val coord = HexCoord(parts[0].toInt(), parts[1].toInt())
            val threshold = parts[2].toInt()
            val stack = if (parts[3].isBlank()) {
                emptyList()
            } else {
                parts[3].split(",").mapNotNull { idx ->
                    idx.toIntOrNull()?.let { palette.getOrNull(it) }
                }
            }
            parsed[coord] = HexCell(coord, stack, threshold)
        }
        return if (parsed.size == expectedSize) parsed else null
    }

    private fun parseTray(trayStr: String): List<List<TileColor>?> {
        val palette = TileColor.entries
        val rawTray = trayStr.split("|")
        val parsed = List(3) { i ->
            val item = rawTray.getOrNull(i)
            if (item.isNullOrBlank() || item == "-") {
                null
            } else {
                item.split(",").mapNotNull { idx ->
                    idx.toIntOrNull()?.let { palette.getOrNull(it) }
                }.ifEmpty { null }
            }
        }
        return if (parsed.all { it == null }) generateTray() else parsed
    }

    private fun restoreClassicSession(): Boolean {
        val boardStr = prefs.getString("classic_board", null) ?: return false
        val trayStr = prefs.getString("classic_tray", null) ?: return false
        return runCatching {
            val savedLevel = prefs.getInt("classic_level_number", 1).coerceIn(1, LevelRepository.TOTAL_LEVELS)
            val savedScore = prefs.getInt("classic_score", 0).coerceAtLeast(0)
            val savedTotal = prefs.getInt("classic_total_score", savedScore).coerceAtLeast(savedScore)
            val savedCompleted = prefs.getBoolean("classic_completed", false)

            currentConfig = LevelRepository.getLevel(savedLevel, HexGameMode.CLASSIC)
            val savedBoard = parseBoard(boardStr, currentConfig.cells.size) ?: return false
            val parsedBoard = applyCampaignUnlocks(savedBoard, currentConfig.cells, savedScore)
            val parsedTray = parseTray(trayStr)
            // Existing colors must stay available until this attempt ends.
            val savedColors = parsedBoard.values.flatMap { it.stack } + parsedTray.filterNotNull().flatten()
            currentConfig = currentConfig.copy(availableColors = (currentConfig.availableColors + savedColors).distinct())
            val hasEmptyOpen = parsedBoard.values.any { !it.isLocked && it.stack.isEmpty() }

            _uiState.update { st ->
                st.copy(
                    mode = HexGameMode.CLASSIC,
                    levelNumber = savedLevel,
                    levelName = currentConfig.name,
                    score = savedScore,
                    classicTotalScore = savedTotal,
                    targetScore = currentConfig.targetScore,
                    board = parsedBoard,
                    tray = parsedTray,
                    flyingTiles = emptyList(),
                    clearingTiles = emptyList(),
                    stackPulses = emptyList(),
                    unlockPulses = emptyList(),
                    traySpawnTimeNanos = System.nanoTime(),
                    activeBooster = null,
                    isAnimating = false,
                    isLevelCompleted = savedCompleted || savedScore >= currentConfig.targetScore,
                    isGameOver = !(savedCompleted || savedScore >= currentConfig.targetScore) && !hasEmptyOpen,
                    rewardBannerText = null
                )
            }
            true
        }.getOrDefault(false)
    }

    private fun restoreInfinitySession(): Boolean {
        val boardStr = prefs.getString("infinity_board", null) ?: return false
        val trayStr = prefs.getString("infinity_tray", null) ?: return false
        return runCatching {
            val savedScore = prefs.getInt("infinity_score", 0).coerceAtLeast(0)
            val savedBest = prefs.getInt("infinity_best_score", savedScore).coerceAtLeast(savedScore)
            val savedMilestone = prefs.getInt(
                "infinity_last_milestone",
                savedScore / LevelRepository.INFINITY_BOOSTER_STEP
            )

            currentConfig = LevelRepository.infinityConfig(savedScore)
            val parsedBoard = parseBoard(boardStr, currentConfig.cells.size) ?: return false
            val parsedTray = parseTray(trayStr)
            val hasEmptyOpen = parsedBoard.values.any { !it.isLocked && it.stack.isEmpty() }

            _uiState.update { st ->
                st.copy(
                    mode = HexGameMode.INFINITY,
                    levelName = currentConfig.name,
                    score = savedScore,
                    infinityScore = savedScore,
                    infinityBestScore = savedBest,
                    infinityLastMilestone = savedMilestone,
                    targetScore = Int.MAX_VALUE,
                    board = parsedBoard,
                    tray = parsedTray,
                    flyingTiles = emptyList(),
                    clearingTiles = emptyList(),
                    stackPulses = emptyList(),
                    unlockPulses = emptyList(),
                    traySpawnTimeNanos = System.nanoTime(),
                    activeBooster = null,
                    isAnimating = false,
                    isLevelCompleted = false,
                    isGameOver = !hasEmptyOpen,
                    rewardBannerText = null
                )
            }
            true
        }.getOrDefault(false)
    }

    // --- LEVEL / SESSION LIFECYCLE ---

    fun startClassicLevel(levelNumber: Int, resetRunTotal: Boolean) {
        reactionJob?.cancel()
        attemptFailRecorded = false
        val clamped = levelNumber.coerceIn(1, LevelRepository.TOTAL_LEVELS)
        currentConfig = LevelRepository.getLevel(clamped, HexGameMode.CLASSIC)

        val rng = Random(71821 + clamped * 31)
        val board = buildInitialBoard(currentConfig, rng)

        _uiState.update { state ->
            state.copy(
                mode = HexGameMode.CLASSIC,
                levelNumber = clamped,
                levelName = currentConfig.name,
                score = 0,
                classicTotalScore = if (resetRunTotal) 0 else state.classicTotalScore,
                targetScore = currentConfig.targetScore,
                board = board,
                tray = generateTray(rng, if (clamped <= 25) board else emptyMap()),
                traySpawnTimeNanos = System.nanoTime(),
                flyingTiles = emptyList(),
                clearingTiles = emptyList(),
                stackPulses = emptyList(),
                unlockPulses = emptyList(),
                activeBooster = null,
                isAnimating = false,
                isLevelCompleted = false,
                isGameOver = false,
                rewardBannerText = null,
                campaignDialog = null,
                nextCampaignLevel = null,
                pendingCampaignEvent = null,
                inSkippedCleanup = campaignStore.read().inSkippedCleanup
            )
        }
        saveCurrentModeSession()
    }

    fun startInfinitySession() {
        reactionJob?.cancel()
        currentConfig = LevelRepository.getLevel(0, HexGameMode.INFINITY)

        val board = currentConfig.cells.mapValues { (coord, threshold) ->
            HexCell(coord = coord, stack = emptyList(), unlockThreshold = threshold)
        }
        val mutableBoard = board.toMutableMap()
        // Seed initial mixed stacks across the 7x8 (56-cell) playfield
        val openCells = board.values.shuffled().take(currentConfig.starterStacksCount)
        openCells.forEach { cell ->
            mutableBoard[cell.coord] = cell.copy(stack = generateNonMatchingStarterStack(cell.coord, mutableBoard))
        }

        _uiState.update { state ->
            state.copy(
                mode = HexGameMode.INFINITY,
                levelName = currentConfig.name,
                score = 0,
                infinityScore = 0,
                infinityLastMilestone = 0,
                targetScore = Int.MAX_VALUE,
                board = mutableBoard,
                tray = generateTray(guideBoard = mutableBoard),
                traySpawnTimeNanos = System.nanoTime(),
                flyingTiles = emptyList(),
                clearingTiles = emptyList(),
                stackPulses = emptyList(),
                unlockPulses = emptyList(),
                activeBooster = null,
                isAnimating = false,
                isLevelCompleted = false,
                isGameOver = false,
                rewardBannerText = null
            )
        }
        saveCurrentModeSession()
    }

    fun selectClassicLevel(levelNumber: Int) {
        val allowed = levelNumber.coerceIn(1, _uiState.value.maxUnlockedLevel)
        startClassicLevel(allowed, resetRunTotal = true)
    }

    fun nextClassicLevel() {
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
        val plannedNext = st.nextCampaignLevel
        if (plannedNext != null) {
            startClassicLevel(plannedNext, resetRunTotal = false)
            return
        }
        val cur = st.levelNumber
        if (cur >= LevelRepository.TOTAL_LEVELS) {
            startClassicLevel(1, resetRunTotal = true)
        } else {
            startClassicLevel(cur + 1, resetRunTotal = false)
        }
    }

    fun finishClassicRunAndRestart() {
        startClassicLevel(_uiState.value.levelNumber, resetRunTotal = true)
    }

    fun restartCurrent() {
        val st = _uiState.value
        if (st.mode == HexGameMode.CLASSIC) {
            if (duelRng == null && !st.isLevelCompleted && !attemptFailRecorded) {
                attemptFailRecorded = true
                val offer = campaignStore.recordFailedAttempt(st.levelNumber)
                if (offer != null) {
                    _uiState.update { it.copy(campaignDialog = offer) }
                    return
                }
            }
            finishClassicRunAndRestart()
        } else {
            startInfinitySession()
        }
    }

    fun acceptCampaignSkip() {
        val cur = _uiState.value.levelNumber
        val offerCost = (_uiState.value.campaignDialog as? CampaignDialogEvent.OfferSkip)?.costStars
            ?: com.chill.box.core.SKIP_OFFER_COST_STARS
        if (!spendFromStarBank(offerCost)) {
            _uiState.update {
                it.copy(
                    rewardBannerText = t(
                        "Нужно $offerCost ⭐ для пропуска. Загляни в другие игры или за подарком дня!",
                        "Need $offerCost ⭐ to skip. Earn stars in other games or claim your daily gift!"
                    )
                )
            }
            return
        }
        val (nextLvl, revealEv) = campaignStore.acceptSkipLevel(cur)
        val unlocked = maxOf(_uiState.value.maxUnlockedLevel, nextLvl.coerceIn(1, LevelRepository.TOTAL_LEVELS))
        if (revealEv != null) {
            _uiState.update {
                it.copy(
                    maxUnlockedLevel = unlocked,
                    isGameOver = false,
                    campaignDialog = revealEv,
                    inSkippedCleanup = true
                )
            }
            saveCurrentModeSession()
        } else {
            _uiState.update { it.copy(maxUnlockedLevel = unlocked) }
            startClassicLevel(nextLvl, resetRunTotal = false)
        }
    }

    fun declineCampaignSkip() {
        val cur = _uiState.value.levelNumber
        campaignStore.declineSkipOffer(cur)
        _uiState.update { it.copy(campaignDialog = null) }
        finishClassicRunAndRestart()
    }

    fun startSkippedCleanupLevel(levelNumber: Int) {
        val unlocked = maxOf(_uiState.value.maxUnlockedLevel, levelNumber.coerceIn(1, LevelRepository.TOTAL_LEVELS))
        _uiState.update { it.copy(maxUnlockedLevel = unlocked, campaignDialog = null, inSkippedCleanup = true) }
        startClassicLevel(levelNumber, resetRunTotal = false)
    }

    fun skipSkippedQueue() {
        val snap = campaignStore.read()
        val hasUpdate = campaignStore.hasNewUpdateAvailable(LevelRepository.TOTAL_LEVELS)
        if (hasUpdate) {
            campaignStore.acknowledgeUpdateContent(LevelRepository.TOTAL_LEVELS)
            val nextLvl = (snap.attemptLevel + 1).coerceIn(1, LevelRepository.TOTAL_LEVELS)
            _uiState.update { it.copy(campaignDialog = null, inSkippedCleanup = false) }
            startClassicLevel(nextLvl, resetRunTotal = false)
        } else {
            campaignStore.markContentExhaustedNotified(LevelRepository.TOTAL_LEVELS)
            _uiState.update {
                it.copy(
                    campaignDialog = CampaignDialogEvent.NoMoreLevelsFox(
                        track = CampaignTrack.HEXA_CLASSIC,
                        skippedCount = snap.skippedLevels.size
                    )
                )
            }
        }
    }

    fun acceptNewLevels(resumeLevel: Int) {
        val clamped = resumeLevel.coerceIn(1, LevelRepository.TOTAL_LEVELS)
        val unlocked = maxOf(_uiState.value.maxUnlockedLevel, clamped)
        _uiState.update { it.copy(maxUnlockedLevel = unlocked, campaignDialog = null) }
        if (clamped != _uiState.value.levelNumber || _uiState.value.isLevelCompleted) {
            startClassicLevel(clamped, resetRunTotal = false)
        } else {
            saveCurrentModeSession()
        }
    }

    fun replayCampaignFromStart() {
        campaignStore.resetForReplayFromLevel1()
        _uiState.update { it.copy(campaignDialog = null, pendingCampaignEvent = null, nextCampaignLevel = null) }
        startClassicLevel(1, resetRunTotal = true)
    }



    private fun emitStackPulse(coord: HexCoord) {
        val pulse = StackPulse(
            id = nextEffectId++,
            coord = coord,
            startTimeNanos = System.nanoTime()
        )
        _uiState.update { cur ->
            val filtered = cur.stackPulses.filterNot { it.coord == coord }
            cur.copy(stackPulses = filtered + pulse)
        }
        viewModelScope.launch {
            delay(GameAnimation.millis(270))
            _uiState.update { cur ->
                cur.copy(stackPulses = cur.stackPulses.filterNot { it.id == pulse.id })
            }
        }
    }

    private fun emitUnlockPulse(coord: HexCoord) {
        val pulse = UnlockPulse(
            id = nextEffectId++,
            coord = coord,
            startTimeNanos = System.nanoTime()
        )
        _uiState.update { cur ->
            cur.copy(unlockPulses = cur.unlockPulses + pulse)
        }
        viewModelScope.launch {
            delay(GameAnimation.millis(480))
            _uiState.update { cur ->
                cur.copy(unlockPulses = cur.unlockPulses.filterNot { it.id == pulse.id })
            }
        }
    }

    // --- GAMEPLAY ACTIONS ---

    fun placeTrayStack(slotIndex: Int, target: HexCoord) {
        val state = _uiState.value
        if (state.isAnimating || state.isGameOver || state.isLevelCompleted) return
        val stack = state.tray.getOrNull(slotIndex) ?: return
        val cell = state.board[target] ?: return
        if (cell.isLocked || cell.stack.isNotEmpty()) return

        sharedSound?.playPlaceThud(isSoundOn(), isHapticOn())

        val newBoard = state.board.toMutableMap()
        newBoard[target] = cell.copy(stack = stack)
        emitStackPulse(target)
        val newTray = state.tray.toMutableList().apply { this[slotIndex] = null }

        _uiState.update {
            it.copy(
                board = newBoard,
                tray = newTray,
                isAnimating = true
            )
        }

        reactionJob = viewModelScope.launch {
            val reactions = resolveBoardReactions(recentlyTouched = setOf(target))
            if (duelRng == null) sharedHubVm?.recordMove(com.chill.box.core.HubGame.HEXA_SORT, reactions, reactions)
            refillTrayIfEmpty()
            checkEndConditions()
            val result = _uiState.value
            if (!result.isLevelCompleted && !result.isGameOver) {
                sharedHubVm?.foxPraise?.offer(FoxMoves.stacks(reactions))
            }
            _uiState.update { it.copy(isAnimating = false) }
            saveCurrentModeSession()
        }
    }

    // --- BOOSTERS ---

    fun onBoosterClicked(type: BoosterType) {
        val state = _uiState.value
        if (state.isAnimating) return
        val price = LevelRepository.BOOSTER_PRICE

        when (type) {
            BoosterType.REFRESH -> {
                if (state.refreshCount > 0) {
                    _uiState.update {
                        it.copy(
                            refreshCount = it.refreshCount - 1,
                            tray = nextTray(it),
                            traySpawnTimeNanos = System.nanoTime(),
                            activeBooster = null
                        )
                    }
                    sharedSound?.playPlaceThud(isSoundOn(), isHapticOn())
                    saveCurrentModeSession()
                } else if (spendFromStarBank(price)) {
                    _uiState.update {
                        it.copy(
                            coins = currentStarBank(),
                            tray = nextTray(it),
                            traySpawnTimeNanos = System.nanoTime(),
                            activeBooster = null
                        )
                    }
                    sharedSound?.playPlaceThud(isSoundOn(), isHapticOn())
                    saveCurrentModeSession()
                } else {
                    showRewardBanner(t("Нужно $price ⭐. В копилке ${currentStarBank()}", "Need $price ⭐. You have ${currentStarBank()}"))
                }
            }
            BoosterType.HAMMER -> {
                if (state.activeBooster == BoosterType.HAMMER) {
                    val boardFull = state.board.values.none { !it.isLocked && it.stack.isEmpty() }
                    _uiState.update { it.copy(activeBooster = null, isGameOver = boardFull) }
                } else if (state.hammerCount > 0 || currentStarBank() >= price) {
                    _uiState.update { it.copy(activeBooster = BoosterType.HAMMER) }
                } else {
                    showRewardBanner(t("Нужно $price ⭐. В копилке ${currentStarBank()}", "Need $price ⭐. You have ${currentStarBank()}"))
                }
            }
            BoosterType.MOVE -> {
                if (state.activeBooster == BoosterType.MOVE) {
                    val boardFull = state.board.values.none { !it.isLocked && it.stack.isEmpty() }
                    _uiState.update { it.copy(activeBooster = null, isGameOver = boardFull) }
                } else if (state.moveCount > 0 || currentStarBank() >= price) {
                    _uiState.update { it.copy(activeBooster = BoosterType.MOVE) }
                } else {
                    showRewardBanner(t("Нужно $price ⭐. В копилке ${currentStarBank()}", "Need $price ⭐. You have ${currentStarBank()}"))
                }
            }
        }
    }

    fun activateHammerFromGameOver() {
        val state = _uiState.value
        if (state.hammerCount > 0 || currentStarBank() >= LevelRepository.BOOSTER_PRICE) {
            _uiState.update {
                it.copy(
                    isGameOver = false,
                    activeBooster = BoosterType.HAMMER
                )
            }
        }
    }

    fun dismissGameOverForBooster() {
        _uiState.update {
            it.copy(
                isGameOver = false,
                activeBooster = null
            )
        }
        showRewardBanner(t("⚡ Выбери бустер снизу!", "⚡ Pick a booster below!"))
    }

    fun applyHammer(coord: HexCoord) {
        val state = _uiState.value
        if (state.isAnimating || state.activeBooster != BoosterType.HAMMER) return
        val cell = state.board[coord] ?: return
        if (cell.stack.isEmpty()) return

        val price = LevelRepository.BOOSTER_PRICE
        val canUseFree = state.hammerCount > 0
        if (!canUseFree && !spendFromStarBank(price)) {
            _uiState.update { it.copy(activeBooster = null) }
            return
        }

        val newBoard = state.board.toMutableMap()
        newBoard[coord] = cell.copy(stack = emptyList())
        sharedSound?.playClearPop(isSoundOn(), isHapticOn())

        _uiState.update {
            it.copy(
                board = newBoard,
                hammerCount = if (canUseFree) it.hammerCount - 1 else it.hammerCount,
                coins = currentStarBank(),
                activeBooster = null,
                isGameOver = false
            )
        }
        saveCurrentModeSession()
    }

    fun applyMoveBooster(from: HexCoord, to: HexCoord) {
        val state = _uiState.value
        if (state.isAnimating || state.activeBooster != BoosterType.MOVE) return
        if (from == to) return
        val fromCell = state.board[from] ?: return
        val toCell = state.board[to] ?: return
        if (fromCell.stack.isEmpty() || toCell.isLocked || toCell.stack.isNotEmpty()) return

        val price = LevelRepository.BOOSTER_PRICE
        val canUseFree = state.moveCount > 0
        if (!canUseFree && !spendFromStarBank(price)) {
            _uiState.update { it.copy(activeBooster = null) }
            return
        }

        val newBoard = state.board.toMutableMap()
        newBoard[to] = toCell.copy(stack = fromCell.stack)
        newBoard[from] = fromCell.copy(stack = emptyList())
        emitStackPulse(to)

        sharedSound?.playPlaceThud(isSoundOn(), isHapticOn())

        _uiState.update {
            it.copy(
                board = newBoard,
                moveCount = if (canUseFree) it.moveCount - 1 else it.moveCount,
                coins = currentStarBank(),
                activeBooster = null,
                isAnimating = true
            )
        }

        reactionJob = viewModelScope.launch {
            resolveBoardReactions(recentlyTouched = setOf(to))
            checkEndConditions()
            _uiState.update { it.copy(isAnimating = false) }
            saveCurrentModeSession()
        }
    }

    private fun showRewardBanner(text: String) {
        bannerJob?.cancel()
        _uiState.update { it.copy(rewardBannerText = text) }
        bannerJob = viewModelScope.launch {
            delay(3400L)
            _uiState.update { it.copy(rewardBannerText = null) }
        }
    }

    // --- CORE MERGE & CLEAR ENGINE (CONNECTED COMPONENT COLLECTOR) ---

    private suspend fun resolveBoardReactions(recentlyTouched: Set<HexCoord>): Int {
        var priorityCoords = recentlyTouched
        var comboChain = 0

        while (true) {
            val boardNow = _uiState.value.board

            // 1. Clear any stack with >= 10 top tiles ONLY if no adjacent unlocked hex shares its top color.
            //    This guarantees adjacent same-color stacks always merge into it before clearing.
            val clearTarget = boardNow.values.firstOrNull { cell ->
                !cell.isLocked &&
                    cell.topRunCount >= 10 &&
                    cell.coord.neighbors().none { nbCoord ->
                        val nb = boardNow[nbCoord]
                        nb != null && !nb.isLocked && nb.topColor == cell.topColor
                    }
            }

            if (clearTarget != null) {
                animateClearTopRun(clearTarget.coord, comboChain)
                comboChain++
                priorityCoords = setOf(clearTarget.coord)
                continue
            }

            // 2. Find all connected components (size >= 2) of unlocked hexes sharing the same top color.
            val components = findSameColorComponents(boardNow)
            if (components.isEmpty()) break

            val bestComponent = components.maxByOrNull { comp ->
                var weight = 0
                if (comp.any { it in priorityCoords }) weight += 200
                val totalRun = comp.sumOf { boardNow[it]?.topRunCount ?: 0 }
                if (totalRun >= 10) weight += 80
                weight + comp.size * 10 + totalRun
            } ?: break

            // 3. Pick ONE collector target in the component and pour ALL other hexes from leaves inward
            //    along a BFS spanning tree, so bridges are never broken and every adjacent hex merges in!
            val target = chooseComponentTarget(bestComponent, boardNow, priorityCoords)
            val pouringPlan = buildPouringPlan(bestComponent, target)

            for ((from, to) in pouringPlan) {
                animateTransfer(from, to, comboChain)
                comboChain++
            }

            priorityCoords = bestComponent.toSet()
        }
        return comboChain
    }

    private fun findSameColorComponents(board: Map<HexCoord, HexCell>): List<List<HexCoord>> {
        val visited = HashSet<HexCoord>()
        val result = mutableListOf<List<HexCoord>>()

        for (cell in board.values) {
            if (cell.isLocked || cell.stack.isEmpty() || cell.coord in visited) continue
            val color = cell.topColor ?: continue

            val comp = mutableListOf<HexCoord>()
            val queue = ArrayDeque<HexCoord>()
            visited.add(cell.coord)
            queue.addLast(cell.coord)

            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                comp.add(cur)
                for (nbCoord in cur.neighbors()) {
                    if (nbCoord in visited) continue
                    val nb = board[nbCoord] ?: continue
                    if (!nb.isLocked && nb.topColor == color) {
                        visited.add(nbCoord)
                        queue.addLast(nbCoord)
                    }
                }
            }

            if (comp.size >= 2) {
                result.add(comp)
            }
        }
        return result
    }

    private fun chooseComponentTarget(
        component: List<HexCoord>,
        board: Map<HexCoord, HexCell>,
        priorityCoords: Set<HexCoord>
    ): HexCoord {
        val compSet = component.toHashSet()
        return component.maxBy { candidate ->
            val cell = board[candidate] ?: return@maxBy Int.MIN_VALUE
            var score = 0

            // 1. Strongly prefer monochrome stacks (keeps pure stacks clean & peels mixed stacks for combos)
            if (cell.isMonochrome) {
                score += 1000
            } else {
                val secondIdx = cell.stack.size - cell.topRunCount - 1
                val secondColor = cell.stack.getOrNull(secondIdx)
                val revealsCombo = secondColor != null && candidate.neighbors().any { nbCoord ->
                    val nb = board[nbCoord]
                    nb != null && !nb.isLocked && nb.topColor == secondColor
                }
                if (!revealsCombo) score += 300
            }

            // 2. Prefer central hubs inside the component so branches pour directly in 1 hop
            val degreeInComp = candidate.neighbors().count { it in compSet }
            score += degreeInComp * 40

            val dist = HashMap<HexCoord, Int>(component.size)
            val queue = ArrayDeque<HexCoord>()
            dist[candidate] = 0
            queue.addLast(candidate)
            while (queue.isNotEmpty()) {
                val u = queue.removeFirst()
                val du = dist[u] ?: 0
                for (nb in u.neighbors()) {
                    if (nb in compSet && nb !in dist) {
                        dist[nb] = du + 1
                        queue.addLast(nb)
                    }
                }
            }
            val totalDist = dist.values.sum()
            score -= totalDist * 15

            // 3. Prefer the stack that already has more top-color tiles
            score += cell.topRunCount * 8

            // 4. Tie-breaker: recently touched cell
            if (candidate in priorityCoords) score += 4

            score
        }
    }

    private fun buildPouringPlan(
        component: List<HexCoord>,
        target: HexCoord
    ): List<Pair<HexCoord, HexCoord>> {
        val compSet = component.toHashSet()
        val parent = HashMap<HexCoord, HexCoord?>(component.size)
        val depth = HashMap<HexCoord, Int>(component.size)
        val queue = ArrayDeque<HexCoord>()

        parent[target] = null
        depth[target] = 0
        queue.addLast(target)

        while (queue.isNotEmpty()) {
            val u = queue.removeFirst()
            val du = depth[u] ?: 0
            for (nb in u.neighbors()) {
                if (nb in compSet && nb !in parent) {
                    parent[nb] = u
                    depth[nb] = du + 1
                    queue.addLast(nb)
                }
            }
        }

        // Leaves (furthest from target) pour into their parent first, cascading inward into target
        return component
            .filter { it != target && parent[it] != null }
            .sortedByDescending { depth[it] ?: 0 }
            .mapNotNull { node -> parent[node]?.let { p -> node to p } }
    }

    private suspend fun animateTransfer(from: HexCoord, to: HexCoord, comboOffset: Int) {
        val initialFrom = _uiState.value.board[from] ?: return
        val color = initialFrom.topColor ?: return
        val count = initialFrom.topRunCount
        if (count == 0) return

        val flightMs = 220L
        val flightNanos = GameAnimation.nanos(flightMs)
        val stepDelayMs = 38L

        coroutineScope {
            repeat(count) { i ->
                var launchedFlying: FlyingTile? = null
                var soundOn = false
                var hapticOn = false

                _uiState.update { cur ->
                    val fCell = cur.board[from] ?: return@update cur
                    val tCell = cur.board[to] ?: return@update cur
                    if (fCell.stack.lastOrNull() != color) return@update cur

                    val fromIndex = fCell.stack.lastIndex
                    val toIndex = tCell.stack.size + cur.flyingTiles.count { it.to == to }
                    val updatedBoard = cur.board.toMutableMap()
                    updatedBoard[from] = fCell.copy(stack = fCell.stack.dropLast(1))

                    val flying = FlyingTile(
                        id = nextEffectId++,
                        color = color,
                        from = from,
                        fromIndex = fromIndex,
                        to = to,
                        toIndex = toIndex,
                        startTimeNanos = System.nanoTime(),
                        durationNanos = flightNanos
                    )
                    launchedFlying = flying
                    soundOn = isSoundOn()
                    hapticOn = isHapticOn()

                    cur.copy(
                        board = updatedBoard,
                        flyingTiles = cur.flyingTiles + flying
                    )
                }

                val activeFlying = launchedFlying ?: return@coroutineScope
                sharedSound?.playTileTick(i + comboOffset, soundOn, hapticOn)

                launch {
                    delay(GameAnimation.millis(flightMs))
                    _uiState.update { cur ->
                        val targetCell = cur.board[to] ?: return@update cur
                        val b = cur.board.toMutableMap()
                        b[to] = targetCell.copy(stack = targetCell.stack + color)
                        cur.copy(
                            board = b,
                            flyingTiles = cur.flyingTiles.filterNot { it.id == activeFlying.id }
                        )
                    }
                    if (i == count - 1) {
                        emitStackPulse(to)
                    }
                }

                if (i < count - 1) {
                    delay(GameAnimation.millis(stepDelayMs))
                }
            }
        }

        delay(GameAnimation.millis(16))
    }

    private suspend fun animateClearTopRun(coord: HexCoord, comboChain: Int) {
        val cell = _uiState.value.board[coord] ?: return
        val color = cell.topColor ?: return
        val count = cell.topRunCount
        if (count < 10) return

        val popDurationMs = 290L
        val popDurationNanos = GameAnimation.nanos(popDurationMs)

        coroutineScope {
            repeat(count) { i ->
                var launchedEffect: ClearingTile? = null
                var awardedBooster: BoosterType? = null
                var awardedMilestoneScore = 0
                var unlockedCoords: List<HexCoord> = emptyList()
                var soundOn = false
                var hapticOn = false

                _uiState.update { cur ->
                    val curCell = cur.board[coord] ?: return@update cur
                    if (curCell.stack.lastOrNull() != color) return@update cur

                    val idx = curCell.stack.lastIndex
                    val newBoard = cur.board.toMutableMap()
                    newBoard[coord] = curCell.copy(stack = curCell.stack.dropLast(1))

                    val newScore = cur.score + 1
                    val newlyUnlocked = mutableListOf<HexCoord>()
                    for ((c, hex) in newBoard) {
                        if (hex.isLocked && newScore >= hex.unlockThreshold) {
                            newBoard[c] = hex.copy(unlockThreshold = 0)
                            newlyUnlocked.add(c)
                        }
                    }
                    unlockedCoords = newlyUnlocked

                    val effect = ClearingTile(
                        id = nextEffectId++,
                        color = color,
                        coord = coord,
                        stackIndex = idx,
                        startTimeNanos = System.nanoTime(),
                        durationNanos = popDurationNanos,
                        scoreLabel = clearScoreLabel(i + 1, count)
                    )
                    launchedEffect = effect
                    soundOn = isSoundOn()
                    hapticOn = isHapticOn()

                    if (cur.mode == HexGameMode.CLASSIC) {
                        cur.copy(
                            score = newScore,
                            classicTotalScore = cur.classicTotalScore + if (duelRng == null) 1 else 0,
                            board = newBoard,
                            clearingTiles = cur.clearingTiles + effect
                        )
                    } else {
                        val newMilestone = newScore / LevelRepository.INFINITY_BOOSTER_STEP
                        val reachedNew = newMilestone > cur.infinityLastMilestone
                        val granted = if (reachedNew) {
                            when (newMilestone % 3) {
                                1 -> BoosterType.HAMMER
                                2 -> BoosterType.MOVE
                                else -> BoosterType.REFRESH
                            }
                        } else {
                            null
                        }
                        if (granted != null) {
                            awardedBooster = granted
                            awardedMilestoneScore = newMilestone * LevelRepository.INFINITY_BOOSTER_STEP
                        }

                        cur.copy(
                            score = newScore,
                            infinityScore = newScore,
                            infinityBestScore = maxOf(cur.infinityBestScore, newScore),
                            infinityLastMilestone = maxOf(cur.infinityLastMilestone, newMilestone),
                                                        hammerCount = cur.hammerCount + if (granted == BoosterType.HAMMER) 1 else 0,
                            moveCount = cur.moveCount + if (granted == BoosterType.MOVE) 1 else 0,
                            refreshCount = cur.refreshCount + if (granted == BoosterType.REFRESH) 1 else 0,
                            board = newBoard,
                            clearingTiles = cur.clearingTiles + effect
                        )
                    }
                }

                val activeEffect = launchedEffect ?: return@coroutineScope

                if (unlockedCoords.isNotEmpty()) {
                    unlockedCoords.forEach { emitUnlockPulse(it) }
                }

                awardedBooster?.let { b ->
                    showRewardBanner(t("🎁 $awardedMilestoneScore очков! +1 ${b.title} ${b.icon}", "🎁 $awardedMilestoneScore pts! +1 ${b.title} ${b.icon}"))
                }

                if (i % 2 == 0) {
                    sharedSound?.playTileTick(minOf(9, 4 + i / 2), soundOn, hapticOn)
                }

                launch {
                    delay(GameAnimation.millis(popDurationMs))
                    _uiState.update { cur ->
                        cur.copy(clearingTiles = cur.clearingTiles.filterNot { it.id == activeEffect.id })
                    }
                }

                if (i < count - 1) {
                    delay(GameAnimation.millis(30))
                }
            }
        }

        addToStarBank(count / 5)
        sharedSound?.playClearPop(isSoundOn(), isHapticOn())
        delay(GameAnimation.millis(25))
    }

    private fun nextTray(state: HexUiState, refill: Boolean = false): List<List<TileColor>> {
        if (state.mode == HexGameMode.INFINITY) {
            currentConfig = LevelRepository.infinityConfig(state.infinityScore)
            return generateTray(guideBoard = state.board)
        }
        val guide = refill && duelRng == null && state.levelNumber <= 25
        return generateTray(guideBoard = if (guide) state.board else emptyMap())
    }

    private fun refillTrayIfEmpty() {
        val st = _uiState.value
        if (st.tray.all { it == null }) {
            _uiState.update { it.copy(tray = nextTray(it, refill = true), traySpawnTimeNanos = System.nanoTime()) }
        }
    }

    private fun checkEndConditions() {
        val st = _uiState.value
        if (st.mode == HexGameMode.CLASSIC && st.score >= st.targetScore) {
            sharedSound?.playVictoryChime(isSoundOn(), isHapticOn())
            if (duelRng != null) {
                _uiState.update { it.copy(isLevelCompleted = true) }
                return
            }
            attemptFailRecorded = false
            val wasSkipped = campaignStore.isLevelInSkippedQueue(st.levelNumber) || st.inSkippedCleanup
            if (wasSkipped) {
                addToStarBank(if (st.levelNumber % 20 == 0) 36 else 18)
            }
            sharedHubVm?.awardOnce("campaign_hex_" + st.levelNumber, StarEconomy.campaign(0, st.levelNumber), com.chill.box.core.HubGame.HEXA_SORT)
            val plan = campaignStore.onLevelCompleted(st.levelNumber)
            val nextUnlocked = (plan.nextLevel ?: (st.levelNumber + 1)).coerceIn(1, LevelRepository.TOTAL_LEVELS)
            val isMilestone = st.levelNumber % 20 == 0
            _uiState.update {
                it.copy(
                    isLevelCompleted = true,
                    maxUnlockedLevel = maxOf(it.maxUnlockedLevel, nextUnlocked),
                    hammerCount = it.hammerCount + (if (it.levelNumber % 3 == 1) 1 else 0) + (if (isMilestone) 1 else 0),
                    moveCount = it.moveCount + if (it.levelNumber % 3 == 2) 1 else 0,
                    refreshCount = it.refreshCount + if (it.levelNumber % 3 == 0) 1 else 0,
                    nextCampaignLevel = plan?.nextLevel,
                    pendingCampaignEvent = plan.event,
                    inSkippedCleanup = campaignStore.read().inSkippedCleanup
                )
            }
            return
        }

        val hasEmptyOpenCell = st.board.values.any { !it.isLocked && it.stack.isEmpty() }
        if (!hasEmptyOpenCell) {
            sharedSound?.playDeadlock(isSoundOn(), isHapticOn())
            val skipOffer = if (duelRng == null && st.mode == HexGameMode.CLASSIC && !attemptFailRecorded) {
                attemptFailRecorded = true
                campaignStore.recordFailedAttempt(st.levelNumber)
            } else {
                null
            }
            _uiState.update {
                it.copy(
                    isGameOver = true,
                    campaignDialog = skipOffer ?: it.campaignDialog
                )
            }
        }
    }

    private fun buildInitialBoard(
        config: LevelConfig,
        rng: Random = duelRng ?: Random
    ): Map<HexCoord, HexCell> {
        val board = config.cells.mapValues { (coord, threshold) ->
            HexCell(coord = coord, stack = emptyList(), unlockThreshold = threshold)
        }
        val mutableBoard = board.toMutableMap()
        val openCells = board.values.filter { !it.isLocked }.shuffled(rng).take(config.starterStacksCount)
        openCells.forEach { cell ->
            mutableBoard[cell.coord] = cell.copy(
                stack = generateNonMatchingStarterStack(cell.coord, mutableBoard, rng)
            )
        }
        return mutableBoard
    }

    private fun generateTray(
        rng: Random = duelRng ?: Random,
        guideBoard: Map<HexCoord, HexCell> = emptyMap()
    ): List<List<TileColor>> {
        val stacks = ArrayList<List<TileColor>>(3)
        var monochromeCount = 0
        val usedTopColors = HashSet<TileColor>()

        for (slot in 0 until 3) {
            // Never deal more than 1 monochrome stack per tray, and reserve forced complex stacks for Classic
            val allowMono = monochromeCount == 0 && slot != 2
            val forceRich = currentConfig.number != 0 && slot == 2 && currentConfig.maxColorsPerStack >= 3 &&
                stacks.none { it.distinct().size >= 3 }
            var candidate = generateRandomStack(
                allowMonochrome = allowMono,
                minColorsOverride = if (forceRich) 3 else null,
                rng = rng
            )
            // Avoid giving 3 stacks with identical top colors so every deal asks for real planning
            if (slot == 2 && usedTopColors.size == 1 && candidate.lastOrNull() in usedTopColors) {
                repeat(4) {
                    val alt = generateRandomStack(
                        allowMonochrome = false,
                        minColorsOverride = if (forceRich) 3 else null,
                        rng = rng
                    )
                    if (alt.lastOrNull() !in usedTopColors) {
                        candidate = alt
                        return@repeat
                    }
                }
            }
            if (candidate.distinct().size == 1) monochromeCount++
            candidate.lastOrNull()?.let { usedTopColors.add(it) }
            stacks.add(candidate)
        }
        val reachableTops = guideBoard.values.filter { !it.isLocked && it.stack.isEmpty() }
            .flatMap { cell -> cell.coord.neighbors().mapNotNull { guideBoard[it]?.topColor } }
        if (reachableTops.isNotEmpty() && stacks.none { it.last() in reachableTops }) {
            val useful = reachableTops.random(rng)
            val last = stacks.last()
            val formerTop = last.last()
            // Swap colors throughout the stack to preserve its layer counts.
            stacks[stacks.lastIndex] = last.map { color ->
                when (color) { formerTop -> useful; useful -> formerTop; else -> color }
            }
        }
        return stacks.shuffled(rng)
    }

    private fun generateNonMatchingStarterStack(
        coord: HexCoord,
        board: Map<HexCoord, HexCell>,
        rng: Random = duelRng ?: Random
    ): List<TileColor> {
        val forbiddenTops = coord.neighbors().mapNotNull { board[it]?.topColor }.toSet()
        val palette = currentConfig.availableColors
        val allowedTops = palette.filterNot { it in forbiddenTops }.ifEmpty { palette }
        val topColor = allowedTops.random(rng)
        val stack = mutableListOf<TileColor>()

        val otherColors = palette.filterNot { it == topColor }.shuffled(rng)
        if (otherColors.isNotEmpty() && rng.nextFloat() < currentConfig.starterMixedChance) {
            val extraLayers = if (currentConfig.maxColorsPerStack >= 3 && otherColors.size >= 2 && rng.nextFloat() < .40f) 2 else 1
            for (i in 0 until extraLayers) {
                repeat(rng.nextInt(1, 3)) { stack.add(otherColors[i]) }
            }
        }
        repeat(rng.nextInt(2, 4)) { stack.add(topColor) }
        return stack
    }

    private fun generateRandomStack(
        allowMonochrome: Boolean = true,
        minColorsOverride: Int? = null,
        rng: Random = duelRng ?: Random
    ): List<TileColor> {
        val palette = currentConfig.availableColors
        val maxColors = currentConfig.maxColorsPerStack.coerceAtMost(palette.size).coerceAtLeast(2)
        val baseMin = (minColorsOverride ?: currentConfig.minColorsInMixed).coerceIn(2, maxColors)

        val groupsCount = if (allowMonochrome && minColorsOverride == null && rng.nextFloat() < currentConfig.monochromeChance) {
            1
        } else if (baseMin == maxColors) {
            maxColors
        } else {
            // Bias slightly toward richer multi-color stacks (e.g. 3 colors over 2) so deals stay engaging
            val roll = rng.nextFloat()
            when {
                maxColors >= 4 && baseMin <= 2 -> when {
                    roll < 0.30f -> 2
                    roll < 0.75f -> 3
                    else -> 4
                }
                maxColors == 3 && baseMin <= 2 -> if (roll < 0.42f) 2 else 3
                else -> rng.nextInt(baseMin, maxColors + 1)
            }
        }

        val chosenColors = palette.shuffled(rng).take(groupsCount)
        val stack = mutableListOf<TileColor>()
        val maxPerGroup = currentConfig.maxTilesPerGroup
        val maxTotalTiles = 9

        for (idx in chosenColors.indices) {
            val color = chosenColors[idx]
            val remainingGroups = chosenColors.size - idx - 1
            val budget = (maxTotalTiles - stack.size - remainingGroups).coerceAtLeast(1)
            val upper = when {
                groupsCount == 1 -> maxPerGroup.coerceAtMost(budget)
                groupsCount >= 4 -> 2.coerceAtMost(budget)
                groupsCount == 3 -> 3.coerceAtMost(budget)
                else -> maxPerGroup.coerceAtMost(budget)
            }
            val lower = when {
                groupsCount == 1 -> 2.coerceAtMost(upper)
                groupsCount == 2 -> 2.coerceAtMost(upper)
                else -> 1
            }
            val amount = if (lower >= upper) lower else rng.nextInt(lower, upper + 1)
            repeat(amount) { stack.add(color) }
        }
        return stack
    }

    override fun onCleared() {
        super.onCleared()
        reactionJob?.cancel()
        bannerJob?.cancel()
        // sharedSound lifecycle is managed by HubSettingsViewModel
    }
}

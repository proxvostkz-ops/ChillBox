package com.chill.box.games.arrows

import android.app.Application
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.withFrameNanos
import com.chill.box.core.cachedBoard
import com.chill.box.core.rememberBoardLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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
import com.chill.box.core.HubGame
import com.chill.box.core.HubSettingsViewModel
import com.chill.box.core.LocalAppPalette
import com.chill.box.core.SharedAboutDialog
import com.chill.box.core.StudioStatusBannerSlot
import com.chill.box.core.StudioStatStrip
import com.chill.box.core.StudioGameTopBar
import com.chill.box.core.StudioModeMenuScreen
import com.chill.box.core.StudioModeCardSpec
import com.chill.box.core.rememberStudioTypeface
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import android.graphics.Paint
import com.chill.box.core.StudioBoosterSpec
import com.chill.box.core.StudioBoosterDock
import com.chill.box.core.ChillIconType
import com.chill.box.core.MascotDialogTitle
import com.chill.box.core.MascotPose
import com.chill.box.core.SharedIconButton
import com.chill.box.core.SharedSettingsDialog
import com.chill.box.core.TactileBackground
import com.chill.box.core.TactilePrimaryButton
import com.chill.box.core.TactileSecondaryButton
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.window.DialogProperties
import com.chill.box.core.TabletDialogModifier
import com.chill.box.core.TabletDualStatCard
import com.chill.box.core.TabletSidebarPanel
import com.chill.box.core.TabletStatusBox
import com.chill.box.core.computeWindowLayout
import com.chill.box.core.drawShockwaveBurst
import com.chill.box.core.VictoryConfettiOverlay
import com.chill.box.core.drawStyledArcadeBlock
import com.chill.box.core.drawStyledBoardFrame
import com.chill.box.core.drawStyledWell
import com.chill.box.core.ChillMotion
import com.chill.box.core.DEADLOCK_TITLE
import com.chill.box.core.DEADLOCK_MESSAGE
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
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class ArrowsMode(val prefPrefix: String, val titleRu: String, val titleEn: String) {
    CLASSIC("", "Стрелки", "Arrows"),
    FROZEN("frozen_", "Стрелки • Заморозка", "Arrows • Frost");
    val title: String get() = t(titleRu, titleEn)
}

enum class ArrowsBooster { REMOVE_ANY, VOLLEY_3, REORIENT }

enum class ArrowDir(val dx: Int, val dy: Int) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0)
}

data class ArrowTile(
    val id: Long,
    val col: Int,
    val row: Int,
    val dir: ArrowDir,
    val color: TileColor,
    val freezeCount: Int = 0
)

data class FlyingArrowFx(
    val tile: ArrowTile,
    val startTimeNanos: Long,
    val durationNanos: Long = 260_000_000L
)

data class BlockedBumpFx(
    val tileId: Long,
    val dir: ArrowDir,
    val startTimeNanos: Long,
    val durationNanos: Long = 220_000_000L
)

data class ArrowsUiState(
    val mode: ArrowsMode = ArrowsMode.CLASSIC,
    val classicLevel: Int = 1,
    val frozenLevel: Int = 1,
    val levelNumber: Int = 1,
    val gridSize: Int = 4,
    val tiles: List<ArrowTile> = emptyList(),
    val flyingArrows: List<FlyingArrowFx> = emptyList(),
    val blockedBump: BlockedBumpFx? = null,
    val hintedTileId: Long? = null,
    val hintStartTimeNanos: Long = 0L,
    val moves: Int = 0,
    val canUndo: Boolean = false,
    val isLevelCompleted: Boolean = false,
    val isDeadlocked: Boolean = false,
    val levelStartNanos: Long = System.nanoTime(),
    val removeCount: Int = 3,
    val volleyCount: Int = 3,
    val reorientCount: Int = 3,
    val activeBooster: ArrowsBooster? = null,
    val statusBanner: String? = null
)

class ArrowsViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("chillbox_arrows", Context.MODE_PRIVATE)
    private val _uiState = MutableStateFlow(ArrowsUiState())
    val uiState: StateFlow<ArrowsUiState> = _uiState.asStateFlow()

    private val history = ArrayDeque<List<ArrowTile>>()
    private var nextTileId = 1L

    init {
        refreshMenuStats()
    }

    fun refreshMenuStats() {
        _uiState.update { st ->
            st.copy(
                classicLevel = prefs.getInt("level_number", 1).coerceAtLeast(1),
                frozenLevel = prefs.getInt("frozen_level_number", 1).coerceAtLeast(1)
            )
        }
    }

    fun selectMode(mode: ArrowsMode) {
        history.clear()
        if (!restoreSession(mode)) {
            val lvl = prefs.getInt("${mode.prefPrefix}level_number", 1).coerceAtLeast(1)
            startLevel(lvl, mode)
        }
    }

    fun startDuel(seed: Long) {
        history.clear()
        val rng = Random(seed)
        val gridSize = 6
        val tiles = generateSolvableBoard(gridSize, frozenMode = false, level = 12, rng = rng)
        _uiState.value = ArrowsUiState(
            mode = ArrowsMode.CLASSIC,
            classicLevel = prefs.getInt("level_number", 1).coerceAtLeast(1),
            frozenLevel = prefs.getInt("frozen_level_number", 1).coerceAtLeast(1),
            levelNumber = 1,
            gridSize = gridSize,
            tiles = tiles,
            flyingArrows = emptyList(),
            blockedBump = null,
            hintedTileId = null,
            moves = 0,
            canUndo = false,
            isLevelCompleted = false,
            isDeadlocked = false,
            levelStartNanos = System.nanoTime(),
            removeCount = 1,
            volleyCount = 1,
            reorientCount = 1,
            activeBooster = null,
            statusBanner = null
        )
    }

    fun startLevel(levelNumber: Int, modeOverride: ArrowsMode = _uiState.value.mode) {
        history.clear()
        val lvl = levelNumber.coerceAtLeast(1)
        val gridSize = when {
            lvl <= 3 -> 4
            lvl <= 10 -> 5
            lvl <= 25 -> 6
            else -> 7
        }
        val tiles = generateSolvableBoard(gridSize, frozenMode = modeOverride == ArrowsMode.FROZEN, level = lvl)
        _uiState.value = ArrowsUiState(
            mode = modeOverride,
            classicLevel = if (modeOverride == ArrowsMode.CLASSIC) lvl else prefs.getInt("level_number", 1).coerceAtLeast(1),
            frozenLevel = if (modeOverride == ArrowsMode.FROZEN) lvl else prefs.getInt("frozen_level_number", 1).coerceAtLeast(1),
            levelNumber = lvl,
            gridSize = gridSize,
            tiles = tiles,
            flyingArrows = emptyList(),
            blockedBump = null,
            hintedTileId = null,
            moves = 0,
            canUndo = false,
            isLevelCompleted = false,
            isDeadlocked = false,
            levelStartNanos = System.nanoTime(),
            removeCount = prefs.getInt("b_remove", _uiState.value.removeCount.coerceAtLeast(3)),
            volleyCount = prefs.getInt("b_volley", _uiState.value.volleyCount.coerceAtLeast(3)),
            reorientCount = prefs.getInt("b_reorient", _uiState.value.reorientCount.coerceAtLeast(3)),
            activeBooster = null,
            statusBanner = null
        )
        saveSession()
    }

    fun restartLevel() {
        startLevel(_uiState.value.levelNumber)
    }

    fun nextLevel() {
        startLevel(_uiState.value.levelNumber + 1)
    }

    fun undo(hubVm: HubSettingsViewModel) {
        val prev = history.removeLastOrNull() ?: return
        hubVm.playUndoWhoosh()
        _uiState.update { st ->
            st.copy(
                tiles = prev,
                hintedTileId = null,
                moves = (st.moves - 1).coerceAtLeast(0),
                canUndo = history.isNotEmpty(),
                isLevelCompleted = false,
                isDeadlocked = prev.isNotEmpty() && prev.none { isPathClear(it, prev, st.gridSize) }
            )
        }
        saveSession()
    }

    fun showHint(hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        val freeTile = cur.tiles.firstOrNull { isPathClear(it, cur.tiles, cur.gridSize) } ?: return
        hubVm.playTileTick(3)
        _uiState.update { it.copy(hintedTileId = freeTile.id, hintStartTimeNanos = System.nanoTime()) }
    }

    fun onBoosterClicked(type: ArrowsBooster, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isLevelCompleted) return
        when (type) {
            ArrowsBooster.REMOVE_ANY -> {
                if (cur.activeBooster == ArrowsBooster.REMOVE_ANY) {
                    _uiState.update { it.copy(activeBooster = null) }
                } else if (cur.removeCount > 0 || hubVm.stars.value >= 120) {
                    hubVm.playButtonClick()
                    _uiState.update { it.copy(activeBooster = ArrowsBooster.REMOVE_ANY, isDeadlocked = false) }
                } else {
                    hubVm.playBlockedBump()
                    showTempBanner(t("Подкопим? Нужно 120 ⭐", "Let’s save up! Need 120 ⭐"))
                }
            }
            ArrowsBooster.VOLLEY_3 -> {
                val freeNow = cur.tiles.firstOrNull { isPathClear(it, cur.tiles, cur.gridSize) }
                if (freeNow == null) {
                    hubVm.playBlockedBump()
                    showTempBanner(t("Всем стрелкам путь закрыт", "All the arrows are blocked"))
                    return
                }
                val useFree = cur.volleyCount > 0
                if (!useFree && !hubVm.trySpendStars(140)) {
                    hubVm.playBlockedBump()
                    showTempBanner(t("Подкопим? Нужно 140 ⭐", "Let’s save up! Need 140 ⭐"))
                    return
                }
                _uiState.update { st ->
                    st.copy(
                        activeBooster = null,
                        volleyCount = if (useFree) st.volleyCount - 1 else st.volleyCount,
                        statusBanner = t("⚡ Залп ×3! Полетели!", "⚡ Triple volley! Off they go!")
                    )
                }
                clearBannerLater(t("⚡ Залп ×3! Полетели!", "⚡ Triple volley! Off they go!"))
                viewModelScope.launch {
                    repeat(3) {
                        val stNow = _uiState.value
                        if (stNow.isLevelCompleted) return@launch
                        val target = stNow.tiles.firstOrNull { isPathClear(it, stNow.tiles, stNow.gridSize) } ?: return@launch
                        onCellTapped(target.col, target.row, hubVm)
                        delay(110L)
                    }
                }
                saveSession()
            }
            ArrowsBooster.REORIENT -> {
                if (cur.tiles.isEmpty()) return
                val useFree = cur.reorientCount > 0
                if (!useFree && !hubVm.trySpendStars(120)) {
                    hubVm.playBlockedBump()
                    showTempBanner(t("Подкопим? Нужно 120 ⭐", "Let’s save up! Need 120 ⭐"))
                    return
                }
                history.addLast(cur.tiles)
                val colorForDir = mapOf(
                    ArrowDir.UP to TileColor.SAGE,
                    ArrowDir.DOWN to TileColor.DUSTY_ROSE,
                    ArrowDir.LEFT to TileColor.POWDER_BLUE,
                    ArrowDir.RIGHT to TileColor.APRICOT
                )
                val occupied = HashSet<Pair<Int, Int>>()
                val fresh = mutableListOf<ArrowTile>()
                val coords = cur.tiles.map { it.col to it.row }.shuffled(Random)
                fun rayFree(col: Int, row: Int, dir: ArrowDir): Boolean {
                    var cx = col + dir.dx
                    var cy = row + dir.dy
                    while (cx in 0 until cur.gridSize && cy in 0 until cur.gridSize) {
                        if ((cx to cy) in occupied) return false
                        cx += dir.dx
                        cy += dir.dy
                    }
                    return true
                }
                for ((c, r) in coords) {
                    val valid = ArrowDir.entries.filter { rayFree(c, r, it) }
                    val dir = if (valid.isNotEmpty()) valid[Random.nextInt(valid.size)] else ArrowDir.entries[Random.nextInt(4)]
                    occupied.add(c to r)
                    fresh.add(ArrowTile(nextTileId++, c, r, dir, colorForDir[dir] ?: TileColor.SAGE))
                }
                hubVm.playClearPop()
                _uiState.update { st ->
                    st.copy(
                        tiles = fresh,
                        canUndo = history.isNotEmpty(),
                        isDeadlocked = false,
                        activeBooster = null,
                        hintedTileId = null,
                        reorientCount = if (useFree) st.reorientCount - 1 else st.reorientCount,
                        levelStartNanos = System.nanoTime(),
                        statusBanner = t("🔀 Стрелки сменили курс!", "🔀 The arrows switched directions!")
                    )
                }
                clearBannerLater(t("🔀 Стрелки сменили курс!", "🔀 The arrows switched directions!"))
                saveSession()
            }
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

    fun onCellTapped(col: Int, row: Int, hubVm: HubSettingsViewModel) {
        val cur = _uiState.value
        if (cur.isLevelCompleted) return
        val tile = cur.tiles.firstOrNull { it.col == col && it.row == row } ?: return

        // Targeted Hammer booster: blasts ANY arrow even if blocked!
        if (cur.activeBooster == ArrowsBooster.REMOVE_ANY) {
            val useFree = cur.removeCount > 0
            if (!useFree && !hubVm.trySpendStars(120)) {
                hubVm.playBlockedBump()
                _uiState.update { it.copy(activeBooster = null) }
                showTempBanner(t("Подкопим? Нужно 120 ⭐", "Let’s save up! Need 120 ⭐"))
                return
            }
            history.addLast(cur.tiles)
            val remaining = cur.tiles.filterNot { it.id == tile.id }.map { t -> if (t.freezeCount > 0) t.copy(freezeCount = t.freezeCount - 1) else t }
            val completed = remaining.isEmpty()
            val fx = FlyingArrowFx(tile = tile, startTimeNanos = System.nanoTime())
            if (completed) {
                hubVm.playVictoryChime()
                hubVm.addStars(if (cur.mode == ArrowsMode.FROZEN) 45 else 30)
            } else {
                hubVm.playClearPop()
            }
            _uiState.update { st ->
                st.copy(
                    tiles = remaining,
                    flyingArrows = st.flyingArrows + fx,
                    activeBooster = null,
                    hintedTileId = null,
                    canUndo = history.isNotEmpty(),
                    removeCount = if (useFree) st.removeCount - 1 else st.removeCount,
                    isLevelCompleted = completed,
                    isDeadlocked = !completed && remaining.none { isPathClear(it, remaining, st.gridSize) },
                    statusBanner = t("🔨 Готово! Стрелка убрана", "🔨 Arrow gone!")
                )
            }
            clearBannerLater(t("🔨 Готово! Стрелка убрана", "🔨 Arrow gone!"))
            viewModelScope.launch {
                delay(280L)
                _uiState.update { st -> st.copy(flyingArrows = st.flyingArrows.filterNot { it.tile.id == tile.id }) }
            }
            saveSession()
            return
        }

        if (isPathClear(tile, cur.tiles, cur.gridSize)) {
            history.addLast(cur.tiles)
            if (history.size > 60) history.removeFirst()

            val remaining = cur.tiles.filterNot { it.id == tile.id }.map { t -> if (t.freezeCount > 0) t.copy(freezeCount = t.freezeCount - 1) else t }
            val completed = remaining.isEmpty()
            val deadlocked = !completed && remaining.none { isPathClear(it, remaining, cur.gridSize) }
            val fx = FlyingArrowFx(tile = tile, startTimeNanos = System.nanoTime())

            when {
                completed -> { hubVm.playVictoryChime(); hubVm.addStars(if (cur.mode == ArrowsMode.FROZEN) 45 else 30) }
                deadlocked -> hubVm.playDeadlock()
                else -> hubVm.playTileTick((cur.moves % 10))
            }

            _uiState.update { st ->
                st.copy(
                    tiles = remaining,
                    flyingArrows = st.flyingArrows + fx,
                    blockedBump = null,
                    hintedTileId = if (st.hintedTileId == tile.id) null else st.hintedTileId,
                    moves = st.moves + 1,
                    canUndo = history.isNotEmpty(),
                    isLevelCompleted = completed,
                    isDeadlocked = deadlocked
                )
            }

            viewModelScope.launch {
                delay(280L)
                _uiState.update { st -> st.copy(flyingArrows = st.flyingArrows.filterNot { it.tile.id == tile.id }) }
            }
            saveSession()
        } else {
            hubVm.playBlockedBump()
            val bump = BlockedBumpFx(tile.id, tile.dir, System.nanoTime())
            val msg = if (tile.freezeCount > 0) t("❄️ Чтобы снять лёд, убери ещё ${tile.freezeCount}", "❄️ Clear ${tile.freezeCount} more to thaw it") else null
            _uiState.update { it.copy(blockedBump = bump, statusBanner = msg ?: it.statusBanner) }
            if (msg != null) clearBannerLater(msg)
            viewModelScope.launch {
                delay(240L)
                _uiState.update { st ->
                    if (st.blockedBump?.startTimeNanos == bump.startTimeNanos) st.copy(blockedBump = null) else st
                }
            }
        }
    }

    private fun isPathClear(tile: ArrowTile, allTiles: List<ArrowTile>, gridSize: Int): Boolean {
        if (tile.freezeCount > 0) return false
        val occupied = allTiles.mapTo(HashSet()) { it.col to it.row }
        var cx = tile.col + tile.dir.dx
        var cy = tile.row + tile.dir.dy
        while (cx in 0 until gridSize && cy in 0 until gridSize) {
            if ((cx to cy) in occupied) return false
            cx += tile.dir.dx
            cy += tile.dir.dy
        }
        return true
    }

    /**
     * Reverse-order placement guarantees 100% deadlock-free solvability:
     * Every newly placed arrow has a clear ray to the border against all previously placed arrows.
     */
    private fun generateSolvableBoard(gridSize: Int, frozenMode: Boolean = false, level: Int = 1, rng: Random = Random): List<ArrowTile> {
        val occupied = HashSet<Pair<Int, Int>>()
        val tiles = mutableListOf<ArrowTile>()
        val allCoords = buildList {
            for (r in 0 until gridSize) for (c in 0 until gridSize) add(c to r)
        }
        val colorForDir = mapOf(
            ArrowDir.UP to TileColor.SAGE,
            ArrowDir.DOWN to TileColor.DUSTY_ROSE,
            ArrowDir.LEFT to TileColor.POWDER_BLUE,
            ArrowDir.RIGHT to TileColor.APRICOT
        )

        fun rayFreeOfOccupied(col: Int, row: Int, dir: ArrowDir): Boolean {
            var cx = col + dir.dx
            var cy = row + dir.dy
            while (cx in 0 until gridSize && cy in 0 until gridSize) {
                if ((cx to cy) in occupied) return false
                cx += dir.dx
                cy += dir.dy
            }
            return true
        }

        repeat(3) {
            for ((c, r) in allCoords.shuffled(rng)) {
                if ((c to r) in occupied) continue
                val validDirs = ArrowDir.entries.filter { rayFreeOfOccupied(c, r, it) }
                if (validDirs.isEmpty()) continue
                val dir = validDirs[rng.nextInt(validDirs.size)]
                occupied.add(c to r)
                tiles.add(
                    ArrowTile(
                        id = nextTileId++,
                        col = c,
                        row = r,
                        dir = dir,
                        color = colorForDir[dir] ?: TileColor.SAGE
                    )
                )
            }
        }

        if (!frozenMode || tiles.size < 6) return tiles
        // Reverse order: tiles[lastIndex] peels first (peelStep = 0), tiles[0] peels last (peelStep = size - 1).
        // Freezing tiles with freezeCount <= peelStep guarantees 100% solvability!
        val n = tiles.size
        val targetLocks = (n * (0.28f + (level.coerceAtMost(12) * 0.015f))).toInt().coerceIn(3, n / 2)
        val candidateIndices = (0 until (n - 3).coerceAtLeast(1)).shuffled(rng).take(targetLocks).toSet()
        return tiles.mapIndexed { idx, tile ->
            if (idx in candidateIndices) {
                val maxSafe = (n - 1 - idx).coerceIn(1, 9)
                val lockVal = ((maxSafe + 1) / 2..maxSafe).random(rng).coerceIn(2, 9)
                tile.copy(freezeCount = lockVal.coerceAtMost(maxSafe))
            } else {
                tile
            }
        }
    }

    fun saveSession() {
        val st = _uiState.value
        val pfx = st.mode.prefPrefix
        if (st.isLevelCompleted) {
            prefs.edit()
                .putInt("${pfx}level_number", st.levelNumber + 1)
                .putString("${pfx}tiles", "")
                .putInt("${pfx}moves", 0)
                .putInt("b_remove", st.removeCount)
                .putInt("b_volley", st.volleyCount)
                .putInt("b_reorient", st.reorientCount)
                .apply()
            refreshMenuStats()
            return
        }
        if (st.tiles.isEmpty()) return
        val serialized = st.tiles.joinToString(";") { t ->
            "${t.col}:${t.row}:${t.dir.ordinal}:${t.color.ordinal}:${t.freezeCount}"
        }
        prefs.edit()
            .putInt("${pfx}level_number", st.levelNumber)
            .putInt("${pfx}grid_size", st.gridSize)
            .putString("${pfx}tiles", serialized)
            .putInt("${pfx}moves", st.moves)
            .putInt("b_remove", st.removeCount)
            .putInt("b_volley", st.volleyCount)
            .putInt("b_reorient", st.reorientCount)
            .apply()
        refreshMenuStats()
    }

    private fun restoreSession(mode: ArrowsMode): Boolean {
        val pfx = mode.prefPrefix
        val raw = prefs.getString("${pfx}tiles", null) ?: return false
        if (raw.isBlank()) return false
        return runCatching {
            val gridSize = prefs.getInt("${pfx}grid_size", 4).coerceIn(4, 7)
            val lvl = prefs.getInt("${pfx}level_number", 1).coerceAtLeast(1)
            val moves = prefs.getInt("${pfx}moves", 0)
            val dirs = ArrowDir.entries
            val colors = TileColor.entries
            val tiles = raw.split(";").mapNotNull { entry ->
                val p = entry.split(":")
                if (p.size < 4) return@mapNotNull null
                val c = p[0].toIntOrNull() ?: return@mapNotNull null
                val r = p[1].toIntOrNull() ?: return@mapNotNull null
                val d = p[2].toIntOrNull()?.let { dirs.getOrNull(it) } ?: return@mapNotNull null
                val col = p[3].toIntOrNull()?.let { colors.getOrNull(it) } ?: return@mapNotNull null
                val frz = p.getOrNull(4)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                ArrowTile(nextTileId++, c, r, d, col, frz)
            }
            if (tiles.isEmpty()) return false
            _uiState.value = ArrowsUiState(
                mode = mode,
                classicLevel = prefs.getInt("level_number", 1).coerceAtLeast(1),
                frozenLevel = prefs.getInt("frozen_level_number", 1).coerceAtLeast(1),
                levelNumber = lvl,
                gridSize = gridSize,
                tiles = tiles,
                moves = moves,
                isDeadlocked = tiles.none { isPathClear(it, tiles, gridSize) },
                removeCount = prefs.getInt("b_remove", 3),
                volleyCount = prefs.getInt("b_volley", 3),
                reorientCount = prefs.getInt("b_reorient", 3)
            )
            true
        }.getOrDefault(false)
    }
}

@Composable
fun ArrowsGameHost(
    hubVm: HubSettingsViewModel,
    maxSupportedRefreshHz: Int,
    duelSeed: Long? = null,
    onOpenDuel: () -> Unit = {},
    onExitToHub: () -> Unit
) {
    val vm: ArrowsViewModel = viewModel()
    val state by vm.uiState.collectAsState()
    val hubSettings by hubVm.settings.collectAsState()
    val musicInfo by hubVm.musicInfo.collectAsState()
    val stars by hubVm.stars.collectAsState()
    val palette = LocalAppPalette.current

    val isDuel = duelSeed != null
    val duelState by hubVm.duelState.collectAsState()
    var inModeMenu by rememberSaveable(duelSeed) { mutableStateOf(duelSeed == null) }
    LaunchedEffect(duelSeed) {
        if (duelSeed != null) { inModeMenu = false; vm.startDuel(duelSeed) }
    }
    LaunchedEffect(isDuel, state.tiles.size, state.isLevelCompleted, state.isDeadlocked) {
        if (!isDuel) return@LaunchedEffect
        val leftCount = state.tiles.size
        hubVm.duelManager.reportProgress(
            score = (36 - leftCount).coerceAtLeast(0),
            progressLabel = t("Ост.: $leftCount", "Left: $leftCount"),
            force = state.isLevelCompleted || state.isDeadlocked
        )
        if (state.isLevelCompleted) hubVm.duelManager.reportLocalWin(36)
        else if (state.isDeadlocked) hubVm.duelManager.reportLocalLoss((36 - leftCount).coerceAtLeast(0))
    }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showTutorial by rememberSaveable { mutableStateOf(false) }

    if (inModeMenu) {
        StudioModeMenuScreen(
            game = HubGame.ARROWS,
            hubVm = hubVm,
            maxSupportedRefreshHz = maxSupportedRefreshHz,
            classicMode = StudioModeCardSpec(
                title = tr("Классика", "Classic"),
                badge = tr("КЛАССИКА", "CLASSIC"),
                subtitle = tr("Убирай стрелки со свободным путём к краю поля.", "Tap arrows with an open path to clear the board."),
                statusText = tr("Уровень ${state.classicLevel}", "Level ${state.classicLevel}"),
                icon = ChillIconType.ARROW_TILE,
                isChallenge = false,
                onClick = {
                    vm.selectMode(ArrowsMode.CLASSIC)
                    inModeMenu = false
                    if (hubVm.shouldShowTutorial(HubGame.ARROWS)) showTutorial = true
                }
            ),
            challengeMode = StudioModeCardSpec(
                title = tr("Заморозка", "Frost Mode"),
                badge = tr("ВЫЗОВ +45 ⭐", "CHALLENGE +45 ⭐"),
                subtitle = tr("Ледяные стрелки размораживаются только после снятия указанного числа других!", "Icy arrows thaw only after you clear the shown count of other arrows!"),
                statusText = tr("Уровень ${state.frozenLevel}", "Level ${state.frozenLevel}"),
                icon = ChillIconType.SNOWFLAKE,
                isChallenge = true,
                onClick = {
                    vm.selectMode(ArrowsMode.FROZEN)
                    inModeMenu = false
                    if (hubVm.shouldShowTutorial(HubGame.ARROWS)) showTutorial = true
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

    BackHandler(enabled = true) {
        if (isDuel) { onExitToHub() } else { vm.saveSession(); inModeMenu = true }
    }

    val latestState by rememberUpdatedState(state)
    val latestVm by rememberUpdatedState(vm)
    val latestHubVm by rememberUpdatedState(hubVm)

    val backgroundLayer = rememberBoardLayer(palette, state.gridSize)
    val signalMotion = com.chill.box.core.LocalMotionSignal.current
    var frameTimeNanos by remember { mutableLongStateOf(System.nanoTime()) }
    val reusableArrowPath = remember { Path() }
    val studioTypeface = rememberStudioTypeface(palette.isRetro)
    val badgePaint = remember(studioTypeface) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = studioTypeface
        }
    }
    val hasActiveFx = state.flyingArrows.isNotEmpty() || state.blockedBump != null
    LaunchedEffect(hasActiveFx, state.hintedTileId, state.hintStartTimeNanos, state.levelStartNanos) {
        val hintAnimEndNanos = if (state.hintedTileId != null) {
            state.hintStartTimeNanos + 2_200_000_000L
        } else {
            0L
        }
        val spawnEndNanos = state.levelStartNanos + 480_000_000L
        val targetEnd = maxOf(hintAnimEndNanos, spawnEndNanos)
        if (!hasActiveFx && System.nanoTime() >= targetEnd) return@LaunchedEffect
        while (true) {
            val moving = hasActiveFx || frameTimeNanos < spawnEndNanos
            if (moving) signalMotion()
            val now = withFrameNanos { vsync ->
                frameTimeNanos = vsync
                vsync
            }
            if (!hasActiveFx && now >= targetEnd) break
            if (!moving) kotlinx.coroutines.delay(25L)
        }
    }

    val boardCanvas: @Composable (Modifier) -> Unit = { mod ->
        Canvas(
            modifier = mod.pointerInput(Unit) {
                detectTapGestures { tap ->
                    val cur = latestState
                    val w = size.width.toFloat()
                    val h = size.height.toFloat()
                    val side = minOf(w - 12f * this.density, h - 12f * this.density).coerceAtLeast(160f * this.density)
                    val left = (w - side) / 2f
                    val top = (h - side) / 2f
                    val cell = side / cur.gridSize
                    val col = ((tap.x - left) / cell).toInt()
                    val row = ((tap.y - top) / cell).toInt()
                    if (col in 0 until cur.gridSize && row in 0 until cur.gridSize) {
                        latestVm.onCellTapped(col, row, latestHubVm)
                    }
                }
            }
        ) {
            val side = minOf(size.width - 12f * this.density, size.height - 12f * this.density).coerceAtLeast(160f * this.density)
            val left = (size.width - side) / 2f
            val top = (size.height - side) / 2f
            val cell = side / state.gridSize
            val gap = (cell * 0.10f).coerceIn(3f, 8f)
            val pad = 6f * this.density

            cachedBoard(backgroundLayer) {
                drawStyledBoardFrame(
                    left = left - pad,
                    top = top - pad,
                    width = side + pad * 2f,
                    height = side + pad * 2f,
                    palette = palette,
                    cartoonCornerDp = 24f
                )

                for (r in 0 until state.gridSize) {
                    for (c in 0 until state.gridSize) {
                        drawStyledWell(
                            x = left + c * cell + gap / 2f,
                            y = top + r * cell + gap / 2f,
                            size = cell - gap,
                            palette = palette
                        )
                    }
                }
            }

            for (tile in state.tiles) {
                var bumpOffset = Offset.Zero
                val bump = state.blockedBump
                if (bump != null && bump.tileId == tile.id) {
                    val t = ((frameTimeNanos - bump.startTimeNanos) / bump.durationNanos.toFloat()).coerceIn(0f, 1f)
                    val kick = ChillMotion.dampedBounce(t, frequency = 2.6, decay = 3.8) * cell * 0.25f
                    bumpOffset = Offset(bump.dir.dx * kick, bump.dir.dy * kick)
                }

                val isHinted = state.hintedTileId == tile.id
                val hintPulse = if (isHinted) {
                    val elapsed = frameTimeNanos - state.hintStartTimeNanos
                    if (elapsed < 2_200_000_000L) {
                        0.55f + 0.45f * sin((elapsed / 1_000_000_000.0) * 8.0).toFloat()
                    } else {
                        0.85f
                    }
                } else {
                    0f
                }

                val diagDelayNs = (tile.col + tile.row) * 26_000_000L
                val spawnRaw = ((frameTimeNanos - state.levelStartNanos - diagDelayNs) / 230_000_000f).coerceIn(0f, 1f)
                val spawnScale = if (spawnRaw >= 1f) 1f else ChillMotion.easeOutBack(spawnRaw, overshoot = 1.3f)
                if (spawnScale <= 0.03f) continue
                val baseS = cell - gap
                val ds = baseS * spawnScale
                val x = left + tile.col * cell + gap / 2f + (baseS - ds) / 2f + bumpOffset.x
                val y = top + tile.row * cell + gap / 2f + (baseS - ds) / 2f + bumpOffset.y
                drawArrowBlock(
                    x = x,
                    y = y,
                    size = ds,
                    tile = tile,
                    palette = palette,
                    alpha = spawnRaw.coerceIn(0f, 1f),
                    hintPulse = hintPulse,
                    scratchPath = reusableArrowPath,
                    badgePaint = badgePaint
                )
            }

            val travelDist = side * 0.95f
            for (fx in state.flyingArrows) {
                val rawT = ((frameTimeNanos - fx.startTimeNanos) / fx.durationNanos.toFloat()).coerceIn(0f, 1f)
                val dist = if (rawT < 0.16f) {
                    -sin((rawT / 0.16f) * PI).toFloat() * cell * 0.14f
                } else {
                    val ft = (rawT - 0.16f) / 0.84f
                    ft * ft * ft * travelDist
                }
                val x = left + fx.tile.col * cell + gap / 2f + fx.tile.dir.dx * dist
                val y = top + fx.tile.row * cell + gap / 2f + fx.tile.dir.dy * dist
                val flyAlpha = (1f - rawT * rawT).coerceIn(0f, 1f)
                drawArrowBlock(
                    x = x,
                    y = y,
                    size = cell - gap,
                    tile = fx.tile,
                    palette = palette,
                    alpha = flyAlpha,
                    hintPulse = 0f,
                    scratchPath = reusableArrowPath,
                    badgePaint = badgePaint
                )
                if (palette.areEffectsEnabled) {
                    val s = cell - gap
                    drawShockwaveBurst(
                        center = Offset(x + s / 2f - fx.tile.dir.dx * s * 0.45f, y + s / 2f - fx.tile.dir.dy * s * 0.45f),
                        baseRadius = s * 0.42f,
                        color = palette.tileStyle(fx.tile.color).top,
                        progress = rawT,
                        shardCount = palette.powerProfile.shards,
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

            val arBoosters = listOf(
                StudioBoosterSpec(
                    icon = ChillIconType.HAMMER,
                    title = tr("Убрать", "Remove"),
                    count = state.removeCount,
                    price = 120,
                    active = state.activeBooster == ArrowsBooster.REMOVE_ANY,
                    enabled = !state.isLevelCompleted,
                    onClick = { vm.onBoosterClicked(ArrowsBooster.REMOVE_ANY, hubVm) }
                ),
                StudioBoosterSpec(
                    icon = ChillIconType.BOLT,
                    title = tr("Залп ×3", "Volley ×3"),
                    count = state.volleyCount,
                    price = 140,
                    enabled = !state.isLevelCompleted,
                    onClick = { vm.onBoosterClicked(ArrowsBooster.VOLLEY_3, hubVm) }
                ),
                StudioBoosterSpec(
                    icon = ChillIconType.SHUFFLE,
                    title = tr("Перевернуть", "Flip"),
                    count = state.reorientCount,
                    price = 120,
                    enabled = !state.isLevelCompleted,
                    onClick = { vm.onBoosterClicked(ArrowsBooster.REORIENT, hubVm) }
                )
            )
            val arStatusText = when (state.activeBooster) {
                ArrowsBooster.REMOVE_ANY -> tr("🔨 Коснись стрелки — уберу её", "🔨 Tap an arrow and I’ll clear it")
                else -> state.statusBanner ?: if (state.mode == ArrowsMode.FROZEN) tr("Выпускай стрелки, чтобы снять лёд", "Free arrows to melt the ice") else tr("Выпусти стрелки (${state.gridSize}×${state.gridSize})", "Let the arrows fly (${state.gridSize}×${state.gridSize})")
            }
            val arStatusAccent = state.activeBooster != null || state.statusBanner != null

            if (layoutInfo.isLandscapeSplit) {
                // --- TABLET LANDSCAPE SPLIT MODE ---
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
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
                                leftLabel = tr("Уровень", "Level"),
                                leftValue = "${state.levelNumber}",
                                rightLabel = tr("Осталось", "Left"),
                                rightValue = "${state.tiles.size}",
                                compact = compactH
                            )

                            if (isDuel) {
                                DuelOpponentHudBar(duel = duelState, goalHint = tr("Гонка!", "Race!"))
                            }
                            TabletStatusBox(
                                text = arStatusText,
                                accent = arStatusAccent,
                                compact = compactH
                            )
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(if (compactH) 6.dp else 8.dp)
                        ) {
                            StudioBoosterDock(
                                boosters = arBoosters,
                                compact = true,
                                ultraCompact = compactH
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TactileSecondaryButton(
                                    text = tr("💡 Ход", "💡 Hint"),
                                    fillWidth = true,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = { vm.showHint(hubVm) }
                                )
                                TactileSecondaryButton(
                                    text = tr("↩ Назад", "↩ Undo"),
                                    enabled = state.canUndo,
                                    fillWidth = true,
                                    compact = true,
                                    modifier = Modifier.weight(1f),
                                    onClick = { vm.undo(hubVm) }
                                )
                            }
                        }
                    }
                }
            } else {
                // --- PORTRAIT MODE (PHONE & TABLET PORTRAIT) ---
                val maxContentW = layoutInfo.maxPortraitContentDp
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .safeDrawingPadding()
                        .padding(horizontal = if (isTablet) 20.dp else 10.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    StudioGameTopBar(
                        title = state.mode.title,
                        iconType = ChillIconType.ARROW_TILE,
                        onBack = {
                            if (isDuel) { onExitToHub() } else { vm.saveSession(); inModeMenu = true }
                        },
                        onOpenSettings = { showSettings = true },
                        secondaryIconLabel = "💡",
                        onSecondaryClick = { vm.showHint(hubVm) },
                        actionIconLabel = "↩",
                        actionEnabled = state.canUndo,
                        onActionClick = { vm.undo(hubVm) },
                        modifier = Modifier.widthIn(max = maxContentW)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    StudioStatStrip(
                        leftLabel = tr("УРОВЕНЬ", "LEVEL"),
                        leftValue = state.levelNumber,
                        midLabel = tr("ОСТАЛОСЬ", "LEFT"),
                        midValue = state.tiles.size,
                        midIcon = null,
                        stars = stars,
                        modifier = Modifier.widthIn(max = maxContentW)
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    if (isDuel) {
                        DuelOpponentHudBar(duel = duelState, goalHint = tr("Гонка!", "Race!"), modifier = Modifier.widthIn(max = maxContentW).padding(bottom = 4.dp))
                    }
                    StudioStatusBannerSlot(
                        text = arStatusText,
                        accent = arStatusAccent,
                        modifier = Modifier.widthIn(max = maxContentW)
                    )

                    boardCanvas(
                        Modifier
                            .widthIn(max = maxContentW)
                            .fillMaxWidth()
                            .weight(1f)
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    StudioBoosterDock(
                        boosters = arBoosters,
                        modifier = Modifier
                            .widthIn(max = maxContentW)
                            .padding(bottom = 4.dp)
                    )
                }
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
                    title = { MascotDialogTitle(pose = MascotPose.NEXT_LEVEL, title = tr("Поле ${state.levelNumber} свободно!", "Board ${state.levelNumber} is clear!"), subtitle = tr("Только ветер в ушах!", "Whoosh! Feel that breeze?"), mascotSize = 78.dp) },
                    text = { Text(tr("Все стрелки на воле. Ходов — ${state.moves}.", "Every arrow’s free! Moves • ${state.moves}"), fontSize = 16.sp) },
                    confirmButton = {
                        TactilePrimaryButton(
                            text = tr("Уровень ${state.levelNumber + 1}", "Level ${state.levelNumber + 1}"),
                            onClick = vm::nextLevel,
                            modifier = Modifier.widthIn(min = 148.dp)
                        )
                    }
                )
            }

            if (state.isDeadlocked && !state.isLevelCompleted && !isDuel) {
                AlertDialog(
                    onDismissRequest = {},
                    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
                    modifier = TabletDialogModifier(),
                    containerColor = palette.surface,
                    titleContentColor = palette.textPrimary,
                    textContentColor = palette.textPrimary,
                    shape = palette.shape(28.dp),
                    title = { MascotDialogTitle(pose = MascotPose.TRY_AGAIN, title = DEADLOCK_TITLE, subtitle = tr("Зато какой был полёт!", "What a flight, though!"), mascotSize = 76.dp) },
                    text = { Text(DEADLOCK_MESSAGE, fontSize = 16.sp, lineHeight = 22.sp) },
                    confirmButton = {
                        TactilePrimaryButton(
                            text = tr("Новая игра", "New Game"),
                            onClick = vm::restartLevel,
                            modifier = Modifier.widthIn(min = 140.dp)
                        )
                    }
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
                    game = HubGame.ARROWS,
                    initialDontShowAgain = !hubVm.shouldShowTutorial(HubGame.ARROWS),
                    onDismiss = { dontShowAgain ->
                        hubVm.setTutorialHidden(HubGame.ARROWS, dontShowAgain)
                        showTutorial = false
                    }
                )
            }
        }
    }
}

private fun DrawScope.drawArrowBlock(
    x: Float,
    y: Float,
    size: Float,
    tile: ArrowTile,
    palette: AppPalette,
    alpha: Float,
    hintPulse: Float,
    scratchPath: Path,
    badgePaint: Paint
) {
    val style = palette.tileStyle(tile.color)
    drawStyledArcadeBlock(
        x = x,
        y = y,
        size = size,
        color = tile.color,
        palette = palette,
        alpha = alpha,
        highlight = hintPulse > 0f
    )

    val cx = x + size / 2f
    val cy = y + size * (if (palette.isRetro) 0.50f else 0.44f)
    val arm = size * 0.22f
    val head = size * 0.15f
    val dx = tile.dir.dx.toFloat()
    val dy = tile.dir.dy.toFloat()
    val px = -dy
    val py = dx

    val start = Offset(cx - dx * arm, cy - dy * arm)
    val tip = Offset(cx + dx * arm, cy + dy * arm)
    val wing1 = Offset(tip.x - dx * head + px * head, tip.y - dy * head + py * head)
    val wing2 = Offset(tip.x - dx * head - px * head, tip.y - dy * head - py * head)

    val stroke = Stroke(
        width = (size * 0.10f).coerceIn(3f, 7f),
        cap = if (palette.isRetro) StrokeCap.Square else StrokeCap.Round,
        join = if (palette.isRetro) StrokeJoin.Miter else StrokeJoin.Round
    )
    scratchPath.rewind()
    scratchPath.moveTo(start.x, start.y)
    scratchPath.lineTo(tip.x, tip.y)
    scratchPath.moveTo(wing1.x, wing1.y)
    scratchPath.lineTo(tip.x, tip.y)
    scratchPath.lineTo(wing2.x, wing2.y)
    drawPath(scratchPath, color = style.textColor.copy(alpha = alpha), style = stroke)

    // Frost glaze & countdown badge for frozen arrows!
    if (tile.freezeCount > 0) {
        val iceColor = Color(0xFF38BDF8)
        val iceCorner = if (palette.isRetro) CornerRadius(2f, 2f) else CornerRadius(size * 0.24f, size * 0.24f)
        drawRoundRect(
            color = iceColor.copy(alpha = 0.34f * alpha),
            topLeft = Offset(x, y),
            size = Size(size, size),
            cornerRadius = iceCorner
        )
        drawRoundRect(
            color = Color(0xFFE0F7FF).copy(alpha = 0.94f * alpha),
            topLeft = Offset(x + 1.5f, y + 1.5f),
            size = Size(size - 3f, size - 3f),
            cornerRadius = iceCorner,
            style = Stroke(width = (size * 0.075f).coerceIn(2f, 4.5f))
        )
        val br = (size * 0.22f).coerceIn(9f, 19f)
        val bc = Offset(x + size - br * 0.85f, y + br * 0.85f)
        drawCircle(color = Color(0xFF0284C7).copy(alpha = alpha), radius = br, center = bc)
        drawCircle(color = Color.White.copy(alpha = alpha), radius = br, center = bc, style = Stroke(width = 2f))
        badgePaint.color = Color.White.copy(alpha = alpha).toArgb()
        badgePaint.textSize = br * 1.25f
        drawContext.canvas.nativeCanvas.drawText(
            tile.freezeCount.toString(),
            bc.x,
            bc.y + badgePaint.textSize * 0.35f,
            badgePaint
        )
    }
}

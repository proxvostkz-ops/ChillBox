package com.chill.box.games.hexa

import com.chill.box.core.GameAnimation

import com.chill.box.core.CampaignDialogEvent
import com.chill.box.core.TileColor
import com.chill.box.core.t

data class HexCoord(val q: Int, val r: Int) {
    fun neighbors(): List<HexCoord> = listOf(
        HexCoord(q, r - 1),     // Top
        HexCoord(q, r + 1),     // Bottom
        HexCoord(q + 1, r - 1), // Top-Right
        HexCoord(q + 1, r),     // Bottom-Right
        HexCoord(q - 1, r),     // Top-Left
        HexCoord(q - 1, r + 1)  // Bottom-Left
    )
}

data class HexCell(
    val coord: HexCoord,
    val stack: List<TileColor> = emptyList(),
    val unlockThreshold: Int = 0
) {
    val isLocked: Boolean get() = unlockThreshold > 0
    val topColor: TileColor? get() = stack.lastOrNull()

    val topRunCount: Int
        get() {
            val top = topColor ?: return 0
            var count = 0
            for (i in stack.lastIndex downTo 0) {
                if (stack[i] == top) count++ else break
            }
            return count
        }

    val isMonochrome: Boolean
        get() = stack.isNotEmpty() && topRunCount == stack.size
}

enum class BoosterType(val titleRu: String, val titleEn: String, val icon: String) {
    HAMMER("Молоток", "Hammer", "🔨"),
    MOVE("Перенос", "Move", "↪️"),
    REFRESH("Обновление", "Refresh", "🌀");
    val title: String get() = t(titleRu, titleEn)
}

enum class HexGameMode { CLASSIC, INFINITY }

enum class HexSubScreen { MENU, GAME }

data class FlyingTile(
    val id: Long,
    val color: TileColor,
    val from: HexCoord,
    val fromIndex: Int,
    val to: HexCoord,
    val toIndex: Int,
    val startTimeNanos: Long,
    val durationNanos: Long = GameAnimation.nanos(220)
)

// A run can end above other colors. Only its last removed tile carries the total.
internal fun clearScoreLabel(removed: Int, runSize: Int): String? =
    if (removed == runSize && runSize >= 10) "+$removed" else null

data class ClearingTile(
    val id: Long,
    val color: TileColor,
    val coord: HexCoord,
    val stackIndex: Int,
    val startTimeNanos: Long,
    val durationNanos: Long = GameAnimation.nanos(290),
    val scoreLabel: String? = null
)

data class StackPulse(
    val id: Long,
    val coord: HexCoord,
    val startTimeNanos: Long,
    val durationNanos: Long = GameAnimation.nanos(240)
)

data class UnlockPulse(
    val id: Long,
    val coord: HexCoord,
    val startTimeNanos: Long,
    val durationNanos: Long = GameAnimation.nanos(440)
)

data class LevelConfig(
    val number: Int,
    val name: String,
    val targetScore: Int,
    val availableColors: List<TileColor>,
    val cells: Map<HexCoord, Int>,
    val minColorsInMixed: Int,
    val maxColorsPerStack: Int,
    val monochromeChance: Float,
    val maxTilesPerGroup: Int,
    val starterStacksCount: Int,
    val starterMixedChance: Float = 0.85f
)

data class HexUiState(
    val screen: HexSubScreen = HexSubScreen.MENU,
    val mode: HexGameMode = HexGameMode.CLASSIC,
    val levelNumber: Int = 1,
    val maxUnlockedLevel: Int = 1,
    val levelName: String = t("Классический гекс", "Classic Hex"),
    val score: Int = 0,
    val classicTotalScore: Int = 0,
    val targetScore: Int = LevelRepository.LEVEL_TARGET_SCORE,
    val infinityScore: Int = 0,
    val infinityBestScore: Int = 0,
    val infinityLastMilestone: Int = 0,
    val coins: Int = 0,
    val board: Map<HexCoord, HexCell> = emptyMap(),
    val tray: List<List<TileColor>?> = listOf(null, null, null),
    val traySpawnTimeNanos: Long = 0L,
    val flyingTiles: List<FlyingTile> = emptyList(),
    val clearingTiles: List<ClearingTile> = emptyList(),
    val stackPulses: List<StackPulse> = emptyList(),
    val unlockPulses: List<UnlockPulse> = emptyList(),
    val activeBooster: BoosterType? = null,
    val hammerCount: Int = 3,
    val moveCount: Int = 3,
    val refreshCount: Int = 3,
    val isAnimating: Boolean = false,
    val isLevelCompleted: Boolean = false,
    val isGameOver: Boolean = false,
    val rewardBannerText: String? = null,
    val menuClassicLevel: Int = 1,
    val menuClassicTotalScore: Int = 0,
    val menuInfinityCurrentScore: Int = 0,
    val campaignDialog: CampaignDialogEvent? = null,
    val nextCampaignLevel: Int? = null,
    val pendingCampaignEvent: CampaignDialogEvent? = null,
    val inSkippedCleanup: Boolean = false
)

/** Applies an easier unlock schedule to an in-progress board without moving or clearing stacks. */
internal fun applyCampaignUnlocks(
    board: Map<HexCoord, HexCell>,
    schedule: Map<HexCoord, Int>,
    score: Int
): Map<HexCoord, HexCell> = board.mapValues { (coord, cell) ->
    val newThreshold = minOf(cell.unlockThreshold, schedule[coord] ?: cell.unlockThreshold)
    val unlockThreshold = if (score >= newThreshold) 0 else newThreshold
    if (unlockThreshold == cell.unlockThreshold) cell else cell.copy(unlockThreshold = unlockThreshold)
}

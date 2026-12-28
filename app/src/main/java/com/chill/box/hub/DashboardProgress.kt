package com.chill.box.hub

import android.content.Context
import android.content.SharedPreferences
import com.chill.box.core.CampaignProgressStore
import com.chill.box.core.CampaignSnapshot
import com.chill.box.core.CampaignTrack
import com.chill.box.core.HubGame

internal data class DashboardGame(val game: HubGame, val modes: List<DashboardMode>)

internal sealed interface DashboardMode {
    val titleRu: String
    val titleEn: String
    val fraction: Float

    data class Campaign(
        override val titleRu: String,
        override val titleEn: String,
        val level: Int,
        val total: Int,
        val complete: Boolean = false,
        val milestone: Boolean = false,
        val cleared: Int = if (complete) total else (level - 1).coerceAtLeast(0)
    ) : DashboardMode {
        override val fraction: Float get() = level.toFloat() / total
    }

    data class Score(
        override val titleRu: String,
        override val titleEn: String,
        val best: Int
    ) : DashboardMode {
        override val fraction: Float = 1f
    }
}

internal fun campaignPosition(
    titleRu: String,
    titleEn: String,
    savedLevel: Int,
    total: Int,
    snapshot: CampaignSnapshot,
    completedSavedBoard: Boolean = false
): DashboardMode.Campaign {
    val completedPackEnd = snapshot.lastSeenTotalLevels.takeIf { it > 0 } ?: total
    val complete = snapshot.allLevelsCompleted && completedPackEnd >= total
    val resumeLevel = when {
        complete -> total
        snapshot.allLevelsCompleted -> completedPackEnd + 1
        completedSavedBoard && (snapshot.attemptLevel > 1 || snapshot.inSkippedCleanup) -> snapshot.attemptLevel
        completedSavedBoard -> savedLevel.coerceIn(1, total) + (if (savedLevel < total) 1 else 0)
        else -> savedLevel
    }
    val passed = when {
        complete -> total
        snapshot.inSkippedCleanup -> total - snapshot.skippedLevels.distinct().size
        else -> resumeLevel - 1 - snapshot.skippedLevels.distinct().count { it in 1 until resumeLevel }
    }
    return DashboardMode.Campaign(titleRu, titleEn, resumeLevel.coerceIn(1, total), total, complete,
        cleared = passed.coerceIn(0, total))
}

// Brix Dig has no last board. Show the next 200-level milestone as its scale.
internal fun brixDigPosition(savedLevel: Int): DashboardMode.Campaign {
    val level = savedLevel.coerceAtLeast(1)
    val target = (((level.toLong() - 1) / 200 + 1) * 200).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    return DashboardMode.Campaign("Раскопки", "Dig", level, target, milestone = true)
}

internal fun readDashboardProgress(context: Context): List<DashboardGame> {
    fun prefs(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)
    fun campaign(
        save: SharedPreferences, key: String, track: CampaignTrack,
        ru: String, en: String, completedSavedBoard: Boolean = false
    ): DashboardMode.Campaign {
        val store = CampaignProgressStore(save, track)
        return campaignPosition(ru, en, save.getInt(key, 1), store.totalLevels(), store.read(), completedSavedBoard)
    }
    fun SharedPreferences.score(key: String, ru: String = "Классика", en: String = "Classic") =
        DashboardMode.Score(ru, en, getInt(key, 0).coerceAtLeast(0))

    return HubGame.entries.map { game ->
        val modes = when (game) {
            HubGame.HEXA_SORT -> prefs("chill_hex_prefs_v3").let { save ->
                listOf(
                    campaign(save, "classic_level_number", CampaignTrack.HEXA_CLASSIC, "Классика", "Classic",
                        save.getBoolean("classic_completed", false)),
                    save.score("infinity_best_score", "Бесконечность", "Infinity")
                )
            }
            HubGame.BLOCK_BLAST -> prefs("chillbox_blockblast").let { save ->
                listOf(save.score("best_score"), campaign(save, "dig_level", CampaignTrack.BLOCK_BLAST_DIG, "Раскопки", "Dig"))
            }
            HubGame.WATER_SORT -> prefs("chillbox_watersort").let { save ->
                listOf(
                    campaign(save, "level_number", CampaignTrack.WATER_SORT_CLASSIC, "Классика", "Classic"),
                    campaign(save, "mystery_level_number", CampaignTrack.WATER_SORT_MYSTERY, "Загадка", "Mystery")
                )
            }
            HubGame.TETRIS -> prefs("chillbox_tetris").let { save ->
                listOf(save.score("best_score"), brixDigPosition(save.getInt("dig_level", 1)))
            }
            HubGame.ARROWS -> prefs("chillbox_arrows").let { save ->
                listOf(
                    campaign(save, "level_number", CampaignTrack.ARROWS_CLASSIC, "Классика", "Classic"),
                    campaign(save, "frozen_level_number", CampaignTrack.ARROWS_FROZEN, "Заморозка", "Frost")
                )
            }
            HubGame.GAME_2048 -> prefs("chillbox_2048").let { save ->
                listOf(save.score("best_score"), save.score("fib_best_score", "Фибоначчи", "Fibonacci"))
            }
            HubGame.MATCH_THREE -> prefs("chillbox_match3").let { save ->
                listOf(save.score("best_score"), campaign(save, "ice_level", CampaignTrack.MATCH3_ICE, "Лёд", "Ice"))
            }
            HubGame.LINES_98 -> prefs("chillbox_lines98").let { save ->
                listOf(save.score("best_score"), save.score("blind_best_score", "Вслепую", "Blind"))
            }
        }
        DashboardGame(game, modes)
    }
}

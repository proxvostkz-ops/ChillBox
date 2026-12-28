package com.chill.box.city

import com.chill.box.core.HubGame
import com.chill.box.core.scoreMilestones
import com.chill.box.hub.DashboardGame
import com.chill.box.hub.DashboardMode

// 63 is reserved for City Hall in every saved and shared map.
internal val collectibleIds = 64..71
internal const val ART_SLOTS = 72
internal fun isPlan(id: Int) = id in 1..LAST_TOWN_PLAN || id in collectibleIds
internal data class Prize(val id: Int, val game: HubGame, val ru: String, val en: String,
                          val sourceRu: String, val sourceEn: String) {
    val points = game == HubGame.GAME_2048 || game == HubGame.LINES_98
    val goals = if (points) scoreMilestones(game).let { listOf(it[2], it[4], it[6]) } else listOf(50,100,200)
    val plan = Plan(id, ru, en, 0, 0, sourceRu, sourceEn)
    fun progress(row: DashboardGame): PrizeProgress {
        require(row.game == game)
        val best = row.modes.maxOfOrNull {
            when (it) {
                is DashboardMode.Score -> if (points) it.best else 0
                is DashboardMode.Campaign -> if (!points) it.cleared else 0
            }
        } ?: 0
        return PrizeProgress(this, best)
    }
}
internal data class PrizeProgress(val prize: Prize, val best: Int) {
    val level = prize.goals.count { best >= it }
    fun status(ru: Boolean): String {
        val target = prize.goals.getOrNull(level) ?: return if (ru) "Все три облика открыты" else "All three designs unlocked"
        return (if (prize.points) (if (ru) "Рекорд" else "Best score") else
            (if (ru) "Пройдено" else "Cleared")) + " · $best / $target"
    }
}
internal val prizes = listOf(
    Prize(64, HubGame.HEXA_SORT, "Башня шести граней", "Six-Sided Tower", "Гекса-стопки · Классика", "Hexa Stacks · Classic"),
    Prize(65, HubGame.BLOCK_BLAST, "Архитектурный центр", "Architecture Centre", "Блоки 8×8 · Раскопки", "Blocks 8×8 · Dig"),
    Prize(66, HubGame.WATER_SORT, "Научная лаборатория", "Science Lab", "Колбы · один из режимов", "Flasks · either mode"),
    Prize(67, HubGame.TETRIS, "Пиксельный небоскрёб", "Pixel Tower", "Бриксы · Раскопки", "Brix · Dig"),
    Prize(68, HubGame.ARROWS, "Башня ветров", "Wind Tower", "Стрелки · один из режимов", "Arrows · either mode"),
    Prize(69, HubGame.GAME_2048, "Цифровой университет", "Digital University", "Числа 2048 · один из режимов", "2048 · either mode"),
    Prize(70, HubGame.MATCH_THREE, "Хрустальный дворец", "Crystal Palace", "Три в ряд · Лёд", "Match 3 · Ice"),
    Prize(71, HubGame.LINES_98, "Парк цветных фонтанов", "Rainbow Fountain Park", "Линии 98 · один из режимов", "Lines 98 · either mode")
)
internal val townPlans by lazy { catalog + prizes.map { it.plan } }
internal fun townPlan(id: Int) = if (id in collectibleIds) prizes[id-64].plan else catalog.getOrNull(id-1)

// Decorative rewards have no purchase, demolition or production value.
internal fun Town.placePrize(index: Int, progress: PrizeProgress): Trade {
    val old = cells[index]
    val id = progress.prize.id
    require(progress.level > 0 && (old.id == 0 || old.id == id && old.lv < progress.level))
    require(cells.indices.none { it != index && cells[it].id == id })
    return Trade(change(index, Lot(id, progress.level)))
}

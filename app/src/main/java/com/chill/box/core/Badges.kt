package com.chill.box.core

import com.chill.box.city.Town

internal data class Badge(
    val id: String, val group: String, val ru: String, val en: String,
    val value: Long, val goal: Int, val reward: Int
)

internal fun badges(stats: Map<HubGame, PlayStats>, days: Int, town: Town? = null,
                    includeTown: Boolean = true, changedGame: HubGame? = null): List<Badge> = buildList {
    val prizes = listOf(15, 30, 60, 120)
    fun series(group: String, key: String, ru: String, en: String, value: Long,
               vararg goals: Int) {
        goals.forEachIndexed { i, goal ->
            add(Badge("badge_${group}_${key}_$goal", group, ru, en, value, goal, prizes[i]))
        }
    }
    for (game in HubGame.entries) {
        if (changedGame != null && game != changedGame) continue
        val s = stats[game] ?: PlayStats()
        val g = game.name
        when (game) {
            HubGame.HEXA_SORT -> {
                series(g, "reaction", "Реакции", "Reactions", s.actions, 10, 100, 500, 2000)
                series(g, "chain", "Цепочка за ход", "Chain in one move", s.peak, 2, 3, 4, 6)
            }
            HubGame.BLOCK_BLAST -> {
                series(g, "lines", "Собранные линии", "Lines cleared", s.actions, 10, 100, 500, 2000)
                series(g, "combo", "Комбо", "Combo", s.peak, 2, 4, 6, 10)
            }
            HubGame.WATER_SORT -> {
                series(g, "solved", "Собранные колбы", "Flasks filled", s.actions, 5, 50, 250, 1000)
                series(g, "alchemy", "Лисий алхимик · уровни", "Fox alchemist · levels", s.levels, 5, 20, 50, 200)
            }
            HubGame.TETRIS -> {
                series(g, "rows", "Убранные ряды", "Rows cleared", s.actions, 10, 100, 500, 2000)
                series(g, "quad", "Архитектор · четыре ряда", "Architect · four-row clears", s.specials, 1, 5, 25, 100)
            }
            HubGame.ARROWS -> {
                series(g, "shots", "Выпущенные стрелки", "Arrows launched", s.actions, 20, 100, 500, 2000)
                series(g, "clean", "Снайпер · поля без ошибок", "Sharpshooter · flawless boards", s.clean, 1, 10, 50, 100)
            }
            HubGame.GAME_2048 -> {
                series(g, "merge", "Слияния", "Merges", s.actions, 50, 500, 2000, 10000)
                series(g, "tile", "Математик · плитка от", "Mathematician · tile of at least", s.peak, 256, 1024, 2048, 8192)
            }
            HubGame.MATCH_THREE -> {
                series(g, "jewel", "Ювелир · бонусные гемы", "Jeweller · special gems", s.specials, 10, 50, 100, 500)
                series(g, "cascade", "Цепная реакция · каскад", "Chain reaction · cascade", s.peak, 2, 4, 5, 7)
            }
            HubGame.LINES_98 -> {
                series(g, "balls", "Убранные шары", "Balls cleared", s.actions, 25, 100, 500, 2000)
                series(g, "single", "Шары за один ход", "Balls in a single move", s.peak, 5, 6, 7, 9)
            }
        }
    }
    series("all", "games", "Освоено игр", "Games played", stats.values.count { it.moves > 0 || it.levels > 0 }.toLong(), 1, 3, 5, 8)
    series("all", "days", "Старый друг · дни игры", "Old friend · days played", days.toLong(), 3, 7, 30, 100)
    series("all", "levels", "Покоритель вершин · уровни", "Summit seeker · levels", stats.values.sumOf { it.levels }, 10, 50, 200, 500)
    series("all", "moves", "Всего ходов", "Total moves", stats.values.sumOf { it.moves }, 100, 1000, 5000, 20000)
    if (includeTown) {
        val s = town?.stats
        series("town", "size", "Мэр · размер города", "Mayor · city size", town?.n?.toLong() ?: 0, 10, 12, 14, 16)
        series("town", "population", "Жители", "Residents", s?.population?.toLong() ?: 0, 12, 50, 100, 300)
        series("town", "active", "Работающие здания", "Active buildings", s?.active?.toLong() ?: 0, 5, 20, 50, 100)
        series("town", "types", "Типы работающих зданий", "Active building types", s?.types?.toLong() ?: 0, 5, 10, 25, 40)
        val ecology = if (s != null && s.population >= 100) s.ecology.score.toLong() else 0L
        series("town", "green", "Экология при 100+ жителях", "Ecology with 100+ residents", ecology, 60, 75, 90, 95)
    }
}

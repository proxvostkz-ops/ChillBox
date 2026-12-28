package com.chill.box.core

import java.time.LocalDate

internal fun weekStart(day: LocalDate): Long = day.toEpochDay() - day.dayOfWeek.value + 1

internal data class Goal(val id: String, val ru: String, val en: String, val count: Long, val target: Int, val reward: Int) {
    val done get() = count >= target
}

internal data class Week(val start: Long, val tasks: List<Goal>, val replaced: Boolean) {
    val completed get() = tasks.count { it.done }
    val bonusKey get() = "week_${start}_bonus"
    fun key(goal: Goal) = "week_${start}_${goal.id}"
    fun rewards() = buildMap {
        for (task in tasks) if (task.done) put(key(task), task.reward)
        if (completed >= 3) put(bonusKey, 35)
    }
}

internal fun weeklyGoals(start: Long, stats: Map<HubGame, PlayStats>, replaceId: String?): Week {
    fun game(g: HubGame) = stats[g] ?: PlayStats()
    val pool = listOf(
        Goal("gems", "Создай бонусные гемы", "Create special gems", game(HubGame.MATCH_THREE).specials, 10, 20),
        Goal("rows", "Очисти ряды в Бриксах", "Clear rows in Brix", game(HubGame.TETRIS).actions, 15, 20),
        Goal("flasks", "Пройди уровни в Колбах", "Clear Flasks levels", game(HubGame.WATER_SORT).levels, 3, 20),
        Goal("arrows", "Выпусти стрелки", "Release arrows", game(HubGame.ARROWS).actions, 30, 20),
        Goal("blocks", "Собери линии в Блоках", "Clear lines in Blocks", game(HubGame.BLOCK_BLAST).actions, 15, 20),
        Goal("merge", "Объедини числа", "Merge numbers", game(HubGame.GAME_2048).actions, 60, 20),
        Goal("orbs", "Убери шары ходами в Линиях", "Clear balls with moves in Lines", game(HubGame.LINES_98).actions, 30, 20),
        Goal("stacks", "Запусти реакции в Гекса-стопках", "Trigger reactions in Hexa Stacks", game(HubGame.HEXA_SORT).actions, 15, 20)
    )
    val offset = Math.floorMod(Math.floorDiv(start, 7L), pool.size.toLong()).toInt()
    val tasks = mutableListOf(Goal("levels", "Пройди новые уровни", "Clear new levels",
        stats.values.sumOf { it.levels }, 5, 25))
    repeat(3) { tasks.add(pool[(offset + it) % pool.size]) }
    tasks.add(Goal("variety", "Сыграй в разные игры", "Play different games",
        stats.values.count { it.moves > 0 }.toLong(), 4, 30))
    val index = tasks.indexOfFirst { it.id == replaceId }
    if (index >= 0) {
        val alt = pool[(offset + 3) % pool.size]
        tasks[index] = alt.copy(reward = tasks[index].reward)
    }
    return Week(start, tasks, index >= 0)
}


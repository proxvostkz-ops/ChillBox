package com.chill.box.core

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext

internal data class ResumeGame(val game: HubGame, val mode: String) {
    @Composable
    fun label(): String = game.title + " · " + when (mode) {
        "INFINITY" -> tr("Бесконечность", "Infinity")
        "DIG_GEMS", "DIG_GOLD" -> tr("Раскопки", "Dig")
        "MYSTERY" -> tr("Загадка", "Mystery")
        "FROZEN" -> tr("Заморозка", "Frost")
        "FIBONACCI" -> tr("Фибоначчи", "Fibonacci")
        "ICE_CAMPAIGN" -> tr("Лёд", "Ice")
        "BLIND" -> tr("Вслепую", "Blind")
        else -> tr("Классика", "Classic")
    }
}

internal fun scoreMilestones(game: HubGame): List<Int> = when (game) {
    HubGame.HEXA_SORT -> listOf(500, 1_000, 2_500, 5_000, 10_000, 25_000, 50_000)
    HubGame.BLOCK_BLAST -> listOf(100, 250, 500, 1_000, 2_500, 5_000, 10_000)
    HubGame.TETRIS -> listOf(300, 1_000, 2_500, 5_000, 10_000, 25_000, 50_000)
    HubGame.GAME_2048 -> listOf(250, 500, 1_000, 2_500, 5_000, 10_000, 25_000)
    HubGame.MATCH_THREE -> listOf(500, 1_500, 3_000, 7_500, 15_000, 30_000, 60_000)
    HubGame.LINES_98 -> listOf(25, 75, 150, 300, 600, 1_000, 2_000)
    else -> emptyList()
}

@Composable
internal fun RecordSoloJourney(hub: HubSettingsViewModel, game: HubGame, mode: String, active: Boolean, bestScore: Int?) {
    val context = LocalContext.current
    val milestone = tr("Личный рубеж пройден!", "Personal milestone reached!")
    LaunchedEffect(hub, game, mode, active, bestScore) {
        if (active) {
            val reward = hub.rememberSoloGame(game, mode, bestScore)
            if (reward > 0) Toast.makeText(context, milestone + " +" + reward + " ⭐", Toast.LENGTH_SHORT).show()
        }
    }
}

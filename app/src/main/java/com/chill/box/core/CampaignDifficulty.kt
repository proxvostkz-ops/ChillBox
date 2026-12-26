package com.chill.box.core

internal object CampaignDifficulty {
    fun flaskColors(level: Int): Int = when {
        level <= 8 -> 3
        level <= 24 -> 4
        level <= 48 -> 5
        level <= 85 -> 6
        else -> 7
    }

    fun flaskShuffleSteps(level: Int): Int = when {
        level <= 8 -> 6
        level <= 24 -> 10
        level <= 48 -> 16
        level <= 85 -> 22
        else -> 28
    }

    fun hiddenFlaskLayers(level: Int): Int = when {
        level <= 12 -> 1
        level <= 30 -> 2
        else -> 3
    }

    fun arrowGrid(level: Int): Int = when {
        level <= 10 -> 4
        level <= 30 -> 5
        level <= 65 -> 6
        else -> 7
    }

    fun arrowCount(level: Int, grid: Int): Int = when (grid) {
        4 -> 8 + (level - 1).coerceIn(0, 9) / 2
        5 -> 14 + (level - 11).coerceIn(0, 19) / 3
        6 -> 22 + (level - 31).coerceIn(0, 34) / 3
        else -> 34 + (level - 66).coerceIn(0, 75) / 5
    }

    fun arrowFreezeCount(level: Int, tiles: Int): Int {
        val percentage = (12 + (level - 1).coerceIn(0, 108) / 3)
        return (tiles * percentage / 100).coerceIn(1, (tiles / 2).coerceAtLeast(1))
    }

    fun arrowFreezeTurns(level: Int): Int = (1 + (level - 1).coerceIn(0, 104) / 13).coerceAtMost(9)

    data class Excavation(val gems: Int, val rubble: Int)
    fun blockDig(level: Int): Excavation {
        val step = (level - 1).coerceIn(0, 112)
        return Excavation(3 + step / 10, 5 + step / 7)
    }

    fun brixDigRows(level: Int): Int = 2 + (level - 1).coerceIn(0, 72) / 8
    fun brixDigChannel(level: Int): Int = when {
        level <= 8 -> 3
        level <= 24 -> 2
        else -> 1
    }
    fun brixDigSpeed(level: Int): Int = (1 + (level - 1).coerceIn(0, 63) / 9)

    fun iceCells(level: Int): Int = 8 + (level - 1).coerceIn(0, 112) / 4
    fun iceDoubleCells(level: Int): Int = ((level.coerceIn(1, 125) - 25) / 5).coerceIn(0, 12)
}

package com.chill.box.core

internal object StarEconomy {
    const val BASIC = 140
    const val UTILITY = 170
    const val TACTICAL = 190
    const val AREA = 220
    const val CONTROL = 240
    const val LINE = 260
    const val MAJOR = 280
    const val POWER = 320
    const val HEX = 240
    const val ARROWS_CLASSIC = 14
    const val ARROWS_FROZEN = 20
    const val BLOCK_DIG = 20
    const val MATCH_ICE = 20
    const val TETRIS_DIG = 22
    const val FLASK_CLASSIC = 16
    const val FLASK_MYSTERY = 22
    const val DUEL_WIN = 30
    const val PREMIUM_GIFT = 1000

    fun dailyGift(streak: Int): Int = 40 + ((streak.coerceAtLeast(1) - 1) % 5) * 10
}

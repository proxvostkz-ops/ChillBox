package com.chill.box.core

internal object StarEconomy {
    const val BASIC = 132
    const val UTILITY = 168
    const val TACTICAL = 192
    const val AREA = 216
    const val CONTROL = 228
    const val LINE = 252
    const val MAJOR = 276
    const val POWER = 312
    const val HEX = 228
    const val ARROWS_CLASSIC = 14
    const val ARROWS_FROZEN = 20
    const val BLOCK_DIG = 20
    const val MATCH_ICE = 20
    const val TETRIS_DIG = 22
    const val FLASK_CLASSIC = 16
    const val FLASK_MYSTERY = 22
    const val DUEL_WIN = 30
    const val PREMIUM_GIFT = 1000

    private val gifts = intArrayOf(25, 30, 35, 40, 45, 50, 75)
    fun dailyGift(streak: Int): Int = gifts[(streak.coerceAtLeast(1) - 1) % gifts.size]

    fun campaign(base: Int, level: Int): Int {
        val percent = when {
            level <= 20 -> 100
            level <= 50 -> 115
            level <= 100 -> 130
            level <= 150 -> 150
            level <= 200 -> 175
            else -> 200
        }
        val bonus = when {
            level == 200 -> 500
            level % 100 == 0 -> 250
            level % 50 == 0 -> 100
            level % 10 == 0 -> 25
            else -> 0
        }
        return (base * percent + 50) / 100 + bonus
    }
    fun milestoneReward(index: Int): Int = 8 + index.coerceIn(0, 6) * 3
}

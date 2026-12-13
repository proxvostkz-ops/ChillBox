package com.chill.box.core

enum class PowerProfile(val targetHz: Int, val confetti: Int, val shards: Int) {
    ECO(60, 13, 2),
    BALANCED(120, 31, 4),
    MAXIMUM(Int.MAX_VALUE, 44, 6);

    companion object {
        fun load(saved: String?, legacyHighRefresh: Boolean): PowerProfile =
            entries.firstOrNull { it.name == saved }
                ?: if (legacyHighRefresh) BALANCED else ECO
    }

    fun effective(powerSaver: Boolean, hot: Boolean): PowerProfile =
        if (powerSaver || hot) ECO else this

    // Zero releases the refresh preference to Android. Do not select a fixed display mode.
    fun displayRequest(rates: List<Float>, active: Boolean): Float {
        if (!active && this != ECO) return 0f
        return rates.filter { it > 0f && it <= targetHz.toFloat() + .5f }.maxOrNull()
            ?: if (rates.isEmpty()) 0f else targetHz.toFloat()
    }
}

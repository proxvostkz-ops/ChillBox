package com.chill.box.core

import android.content.SharedPreferences
import android.os.SystemClock
import java.time.LocalDate

// Totals and the last 31 calendar days. New fields append to the serialized row.
internal data class PlayStats(
    val moves: Long = 0, val actions: Long = 0, val peak: Long = 0,
    val levels: Long = 0, val earned: Long = 0, val spent: Long = 0,
    val sessions: Long = 0, val seconds: Long = 0, val specials: Long = 0,
    val ice: Long = 0, val clean: Long = 0, val days: Long = 0
) {
    operator fun plus(b: PlayStats) = PlayStats(
        moves + b.moves, actions + b.actions, maxOf(peak, b.peak), levels + b.levels,
        earned + b.earned, spent + b.spent, sessions + b.sessions, seconds + b.seconds,
        specials + b.specials, ice + b.ice, clean + b.clean, days + b.days
    )

    fun encode() = longArrayOf(moves, actions, peak, levels, earned, spent, sessions,
        seconds, specials, ice, clean, days).joinToString(",")

    companion object {
        fun decode(raw: String?): PlayStats {
            if (raw.isNullOrEmpty()) return PlayStats()
            val parts = raw.split(',')
            fun value(i: Int) = parts.getOrNull(i)?.toLongOrNull()?.takeIf { it >= 0 } ?: 0L
            return PlayStats(value(0), value(1), value(2), value(3), value(4), value(5),
                value(6), value(7), value(8), value(9), value(10), value(11))
        }
    }
}

internal class PlayLedger(private val prefs: SharedPreferences) {
    private var lastGame: HubGame? = null
    private var lastAt = 0L
    private var remainder = 0L

    fun stop() { lastGame = null }

    private fun key(game: HubGame) = "play_v1_" + game.name
    private fun slot(game: HubGame, day: Long) = key(game) + "_" + Math.floorMod(day, 31L)
    private val totals = mutableMapOf<HubGame, Pair<String?, PlayStats>>()
    @Synchronized fun total(game: HubGame): PlayStats {
        val raw = prefs.getString(key(game), null)
        totals[game]?.let { if (it.first == raw) return it.second }
        return PlayStats.decode(raw).also { totals[game] = raw to it }
    }

    private val weekly = mutableMapOf<HubGame, PlayStats>()
    private var cachedDay = Long.MIN_VALUE
    @Synchronized fun thisWeek(game: HubGame, date: LocalDate): PlayStats {
        val day = date.toEpochDay()
        if (cachedDay != day) {
            weekly.clear()
            cachedDay = day
        }
        return weekly.getOrPut(game) { period(game, date.dayOfWeek.value, day) }
    }

    fun importLevels(editor: SharedPreferences.Editor, game: HubGame, count: Long) {
        val old = total(game)
        if (count > old.levels) editor.putString(key(game), old.copy(levels = count).encode())
    }

    private fun dayRow(game: HubGame, day: Long): PlayStats {
        val raw = prefs.getString(slot(game, day), null)
        return PlayStats.decode(raw?.takeIf { it.startsWith("$day:") }?.substringAfter(':'))
    }

    fun period(game: HubGame, days: Int, today: Long = LocalDate.now().toEpochDay()): PlayStats {
        if (days == 0) return total(game)
        return (0 until days).fold(PlayStats()) { sum, i -> sum + dayRow(game, today - i) }
    }

    @Synchronized fun record(editor: SharedPreferences.Editor, game: HubGame, change: PlayStats) {
        val day = LocalDate.now().toEpochDay()
        val today = dayRow(game, day)
        var delta = change
        if (change.moves > 0) {
            if (day > prefs.getLong("play_v1_last", -1)) {
                editor.putLong("play_v1_last", day).putInt("play_v1_days", prefs.getInt("play_v1_days", 0) + 1)
            }
            val now = SystemClock.elapsedRealtime()
            val elapsed = now - lastAt
            val fresh = lastGame != game || elapsed !in 0..120_000L
            remainder = if (fresh) 0 else remainder + elapsed
            delta = change.copy(sessions = if (fresh) 1 else 0, seconds = remainder / 1000,
                days = if (today.moves == 0L) 1 else 0)
            remainder %= 1000
            lastGame = game
            lastAt = now
        }
        if (day == cachedDay) weekly[game]?.let { weekly[game] = it + delta }
        editor.putString(key(game), (total(game) + delta).encode())
            .putString(slot(game, day), "$day:" + (today + delta).encode())
    }
}

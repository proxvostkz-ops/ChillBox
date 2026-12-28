package com.chill.box.games.watersort

import com.chill.box.core.TileColor
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.random.Random

internal data class FlaskPour(val from: Int, val to: Int, val amount: Int)
internal data class FlaskPuzzle(val tubes: List<List<TileColor>>, val solution: List<FlaskPour>)

/**
 * Scramble from a solved board. Every recorded inverse is a productive
 * pour under the same top-run and capacity rules the player uses.
 */
internal fun buildFlaskPuzzle(
    colors: List<TileColor>,
    steps: Int,
    keepEmpty: Boolean,
    rng: Random
): FlaskPuzzle {
    require(colors.size in 2..7 && colors.distinct().size == colors.size && steps > 0)
    val capacity = TUBE_CAPACITY
    repeat(10) {
        var tubes = colors.map { color -> List(capacity) { color } } + listOf(emptyList(), emptyList())
        val visited = hashSetOf(tubes)
        val inverse = mutableListOf<FlaskPour>()
        repeat(steps) {
            val options = mutableListOf<FlaskPour>()
            val empty = tubes.count { it.isEmpty() }
            for (source in tubes.indices) {
                val from = tubes[source]
                val color = from.lastOrNull() ?: continue
                val run = from.asReversed().takeWhile { it == color }.size
                for (target in tubes.indices) {
                    if (source == target) continue
                    val to = tubes[target]
                    if (to.lastOrNull() == color || (keepEmpty && to.isEmpty() && empty <= 1)) continue
                    val limit = minOf(run - 1, capacity - to.size)
                    for (amount in 1..limit) options.add(FlaskPour(source, target, amount))
                }
            }
            for (move in options.shuffled(rng)) {
                val from = tubes[move.from]
                val next = tubes.toMutableList()
                next[move.from] = from.dropLast(move.amount)
                next[move.to] = next[move.to] + from.takeLast(move.amount)
                if (!visited.add(next)) continue
                tubes = next
                inverse.add(FlaskPour(move.to, move.from, move.amount))
                break
            }
        }
        val mixed = tubes.count { tube -> tube.distinct().size > 1 }
        if (mixed >= 2 && inverse.size >= minOf(steps, colors.size + 1)) {
            return FlaskPuzzle(tubes, inverse.asReversed())
        }
    }

    // A cyclic exchange of top layers always has a short solution using one spare flask.
    val tubes = colors.mapIndexed { i, color -> List(capacity - 1) { color } + colors[(i + 1) % colors.size] }
        .plus(listOf(emptyList(), emptyList()))
    val spare = colors.size
    val solution = buildList {
        add(FlaskPour(0, spare, 1))
        for (source in colors.lastIndex downTo 1) add(FlaskPour(source, (source + 1) % colors.size, 1))
        add(FlaskPour(spare, 1, 1))
    }
    return FlaskPuzzle(tubes, solution)
}

/** Finds a first move backed by a complete solution, within a bounded search. */
internal fun safeFlaskRoute(tubes: List<List<TileColor>>, budget: Int = 85_000): List<FlaskPour>? {
    val visited = HashSet<List<Int>>()
    fun encode(tube: List<TileColor>): Int = tube.fold(0) { key, color -> (key shl 4) or (color.ordinal + 1) }
    fun mono(tube: List<TileColor>): Boolean = tube.all { it == tube.first() }
    var remaining = budget
    val path = ArrayList<FlaskPour>()
    fun search(board: List<List<TileColor>>): Boolean {
        if (board.all { it.isEmpty() || (it.size == TUBE_CAPACITY && mono(it)) }) return true
        if (remaining <= 0 || path.size >= 160) return false
        if (!visited.add(board.map(::encode).sorted())) return false
        remaining--
        val choices = ArrayList<Pair<Int, FlaskPour>>()
        for (source in board.indices) {
            val from = board[source]
            val color = from.lastOrNull() ?: continue
            val plain = mono(from)
            if (from.size == TUBE_CAPACITY && plain) continue
            val run = from.asReversed().takeWhile { it == color }.size
            for (target in board.indices) {
                if (source == target) continue
                val to = board[target]
                if (to.size >= TUBE_CAPACITY || (to.isEmpty() && plain) || (to.isNotEmpty() && to.last() != color)) continue
                val amount = minOf(run, TUBE_CAPACITY - to.size)
                val priority = when {
                    to.isEmpty() -> 0
                    mono(to) && to.size + amount == TUBE_CAPACITY -> 3
                    mono(to) -> 2
                    else -> 1
                }
                choices.add(priority to FlaskPour(source, target, amount))
            }
        }
        for ((_, move) in choices.sortedByDescending { it.first }) {
            val next = board.toMutableList()
            next[move.from] = board[move.from].dropLast(move.amount)
            next[move.to] = board[move.to] + board[move.from].takeLast(move.amount)
            path.add(move)
            if (search(next)) return true
            path.removeAt(path.lastIndex)
            if (remaining <= 0) return false
        }
        return false
    }
    return if (search(tubes)) path else null
}

/** Redistributes only unfinished flasks, and returns a board backed by a solution. */
internal suspend fun findSafeFlaskShuffle(
    tubes: List<List<TileColor>>,
    rng: Random = Random
): List<List<TileColor>>? {
    val unsolved = tubes.indices.filter { index ->
        val tube = tubes[index]
        tube.isNotEmpty() && (tube.size < TUBE_CAPACITY || tube.any { it != tube.first() })
    }
    if (unsolved.size < 2) return null
    val colors = unsolved.flatMap(tubes::get)
    val seen = hashSetOf(tubes)
    val context = currentCoroutineContext()
    repeat(16) {
        context.ensureActive()
        val pool = colors.shuffled(rng)
        val candidate = tubes.toMutableList()
        var offset = 0
        for (index in unsolved) {
            val end = offset + tubes[index].size
            candidate[index] = pool.subList(offset, end)
            offset = end
        }
        if (!seen.add(candidate)) return@repeat
        // A completed board would bypass the normal victory check on the next pour.
        val route = safeFlaskRoute(candidate, budget = 5_000)
        if (!route.isNullOrEmpty()) return candidate
    }
    return null
}

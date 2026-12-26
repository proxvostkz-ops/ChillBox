package com.chill.box.games.watersort

import com.chill.box.core.TileColor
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

package com.chill.box.games.watersort

import com.chill.box.core.CampaignDifficulty
import com.chill.box.core.TileColor
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlaskPuzzleTest {
    @Test fun generatedCampaignBoardsHaveProductiveSolutions() {
        for (level in listOf(1, 8, 9, 16, 25, 49, 86, 200)) {
            repeat(32) { seed ->
                val colors = TileColor.entries.take(CampaignDifficulty.flaskColors(level))
                val puzzle = buildFlaskPuzzle(colors, CampaignDifficulty.flaskShuffleSteps(level), level <= 24, Random(seed))
                assertEquals(colors.size + 2, puzzle.tubes.size)
                assertTrue(puzzle.tubes.any { it.distinct().size > 1 })
                if (level <= 24) assertTrue(puzzle.tubes.any { it.isEmpty() })
                val tubes = puzzle.tubes.toMutableList()
                for ((from, to, amount) in puzzle.solution) {
                    val source = tubes[from]
                    val target = tubes[to]
                    val color = source.last()
                    assertTrue(target.isEmpty() || target.last() == color)
                    assertTrue(source.size < 4 || source.any { it != color })
                    assertTrue(target.isNotEmpty() || source.any { it != color })
                    val head = source.asReversed().takeWhile { it == color }.size
                    assertEquals(minOf(head, 4 - target.size), amount)
                    assertTrue(amount > 0)
                    tubes[from] = source.dropLast(amount)
                    tubes[to] = target + source.takeLast(amount)
                }
                assertTrue("Unsolved level=$level seed=$seed", tubes.all { it.isEmpty() || it.size == 4 && it.distinct().size == 1 })
                assertEquals(colors.toSet(), tubes.flatten().toSet())
            }
        }
    }
}

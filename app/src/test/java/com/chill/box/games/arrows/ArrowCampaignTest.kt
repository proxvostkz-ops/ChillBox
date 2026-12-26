package com.chill.box.games.arrows

import com.chill.box.core.CampaignDifficulty
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArrowCampaignTest {
    @Test fun everyGeneratedFreezeBoardHasAValidRemovalOrder() {
        for (level in listOf(1, 10, 16, 31, 66, 200)) {
            val side = CampaignDifficulty.arrowGrid(level)
            val count = CampaignDifficulty.arrowCount(level, side)
            repeat(25) { seed ->
                var id = 1L
                val tiles = buildArrowField(side, true, level, Random(seed), count) { id++ }
                assertEquals(count, tiles.size)
                val occupied = tiles.map { it.col to it.row }.toMutableSet()
                assertEquals(tiles.size, occupied.size)
                for ((step, tile) in tiles.asReversed().withIndex()) {
                    assertTrue(tile.freezeCount <= step)
                    occupied.remove(tile.col to tile.row)
                    var c = tile.col + tile.dir.dx
                    var r = tile.row + tile.dir.dy
                    while (c in 0 until side && r in 0 until side) {
                        assertTrue((c to r) !in occupied)
                        c += tile.dir.dx
                        r += tile.dir.dy
                    }
                }
                assertTrue(occupied.isEmpty())
            }
        }
    }
}

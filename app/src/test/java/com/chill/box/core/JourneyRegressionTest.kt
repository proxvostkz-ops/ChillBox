package com.chill.box.core

import com.chill.box.games.hexa.LevelRepository
import com.chill.box.games.hexa.HexCell
import com.chill.box.games.hexa.HexCoord
import com.chill.box.games.hexa.clearScoreLabel
import com.chill.box.games.game2048.Game2048Mode
import com.chill.box.games.game2048.nextStepValue
import com.chill.box.games.watersort.safeFlaskRoute
import com.chill.box.hub.moveNumberChallenge
import com.chill.box.hub.numberChallenge
import org.junit.Assert.*
import org.junit.Test

class JourneyRegressionTest {
    @Test fun fullBankKeepsReward() {
        assertEquals(StarBalance(999999, 25), creditStars(999999, 0, 25))
    }
    @Test fun partialRewardRefillsAfterSpending() {
        val full = creditStars(999990, 0, 25)
        assertEquals(StarBalance(999999, 16), full)
        assertEquals(StarBalance(999883, 0), creditStars(full.bank - 132, full.pending, 0))
    }
    @Test fun overflowSurvivesRepeatedCredits() {
        assertEquals(StarBalance(999999, 2000), creditStars(999999, 1000, 1000))
        assertEquals(StarBalance(500, 0), creditStars(500, 0, 0))
    }

    @Test fun hexScoreShowsTheWholeRunExactlyOnce() {
        for (size in listOf(9, 10, 11, 17, 24, 50)) {
            val cell = HexCell(HexCoord(0,0), List(size) { TileColor.SAGE })
            val labels = (1..size).mapNotNull { clearScoreLabel(it, cell.topRunCount) }
            assertEquals(if (size < 10) emptyList() else listOf("+$size"), labels)
        }
    }

    @Test fun hexChainCountsEachColorSeparately() {
        val cell = HexCell(HexCoord(0,0), List(13) { TileColor.SAGE } + List(21) { TileColor.APRICOT })
        val rest = cell.copy(stack = cell.stack.dropLast(cell.topRunCount))
        assertNull(clearScoreLabel(10, cell.topRunCount))
        assertEquals("+21", clearScoreLabel(21, cell.topRunCount))
        assertEquals("+13", clearScoreLabel(13, rest.topRunCount))
    }

    @Test fun challengeRestoresFlasksWithoutMovingOrReversingLayers() {
        val tubes = listOf(emptyList(), listOf(2, 1, 1), listOf(1), listOf(1, 2, 2, 2))
        val state = com.chill.box.hub.packChallengeTubes(tubes)
        assertEquals(tubes, com.chill.box.hub.unpackChallengeTubes(state))
    }

    @Test fun autoPourAvoidsTheGreedyDeadEnd() {
        val palette = TileColor.entries.take(4)
        val tubes = listOf(listOf(3, 1, 3, 2), listOf(1, 4, 2), listOf(1, 4, 2),
            listOf(4, 2, 3, 3), listOf(4), listOf(1)).map { tube -> tube.map { palette[it - 1] } }
        val route = requireNotNull(safeFlaskRoute(tubes))
        assertNotEquals(0 to 1, route.first().from to route.first().to)
        var next = tubes
        for (move in route) {
            val from = next[move.from]
            val to = next[move.to]
            assertTrue(to.isEmpty() || to.last() == from.last())
            assertEquals(minOf(4 - to.size, from.asReversed().takeWhile { it == from.last() }.size), move.amount)
            next = next.toMutableList().apply {
                set(move.from, from.dropLast(move.amount))
                set(move.to, to + from.takeLast(move.amount))
            }
        }
        assertTrue(next.all { it.isEmpty() || (it.size == 4 && it.distinct().size == 1) })
    }

    @Test fun cappedTilesNeverShrink() {
        assertEquals(32_768, nextStepValue(16_384, Game2048Mode.CLASSIC))
        assertEquals(65_536, nextStepValue(65_536, Game2048Mode.CLASSIC))
        assertEquals(28_657, nextStepValue(28_657, Game2048Mode.FIBONACCI))
    }

    @Test fun fixedNumberChallengeIsSolvableInItsMoveBudget() {
        val solved = listOf(0, 1, 1).fold(numberChallenge, ::moveNumberChallenge)
        assertTrue(128 in solved)
        assertEquals(1, solved.count { it != 0 })
    }

    @Test fun starRewardsRemainBoundedAndPredictable() {
        assertEquals(listOf(25, 30, 35, 40, 45, 50, 75, 25), (1..8).map(StarEconomy::dailyGift))
        assertEquals(535, StarEconomy.campaign(20, 200))
        assertEquals(276, StarEconomy.campaign(20, 100))
        assertEquals(8, StarEconomy.milestoneReward(0))
        assertEquals(26, StarEconomy.milestoneReward(6))
    }
    @Test fun infinityEasesInAndCapsAtSevenColors() {
        for ((score, colors) in listOf(0 to 5, 4999 to 5, 5000 to 6, 14999 to 6, 15000 to 7, Int.MAX_VALUE to 7)) {
            val config = LevelRepository.infinityConfig(score)
            assertEquals(TileColor.entries.take(colors), config.availableColors)
            assertEquals(if (colors == 5) 2 else 3, config.maxColorsPerStack)
            assertEquals(56, config.cells.size)
        }
    }

    @Test fun boosterPricesIncreaseByOneFifth() {
        val old = listOf(110, 140, 160, 180, 190, 210, 230, 260, 190)
        assertEquals(old.map { it * 6 / 5 }, listOf(StarEconomy.BASIC, StarEconomy.UTILITY,
            StarEconomy.TACTICAL, StarEconomy.AREA, StarEconomy.CONTROL, StarEconomy.LINE,
            StarEconomy.MAJOR, StarEconomy.POWER, LevelRepository.BOOSTER_PRICE))
    }
}

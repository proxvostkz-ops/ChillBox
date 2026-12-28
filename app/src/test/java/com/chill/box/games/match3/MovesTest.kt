package com.chill.box.games.match3

import org.junit.Assert.*
import org.junit.Test

class MovesTest {
    @Test fun classicColorRampIsSoloOnly() {
        for ((score, count) in listOf(0 to 6, 1499 to 6, 1500 to 7, 4499 to 7, 4500 to 8, Int.MAX_VALUE to 8)) {
            assertEquals(count, gemVariety(Match3Mode.CLASSIC, false, score))
            for (mode in Match3Mode.entries) assertEquals(6, gemVariety(mode, true, score))
            assertEquals(6, gemVariety(Match3Mode.ICE_CAMPAIGN, false, score))
        }
    }

    @Test fun lateGemsAndSpecialsAreLegalMoves() {
        for (color in 6..7) {
            val gems = board()
            assertFalse(lastGemSwap(gems))
            for (idx in listOf(0, 2, 9)) gems[idx] = GemCell(color)
            assertNotNull(findValidSwap(gems))
            assertTrue(lastGemSwap(gems))
            gems[40] = GemCell(color, GemSpecial.STRIPE_H)
            assertTrue(lastGemSwap(gems))
            gems[40] = GemCell(color)
            for (idx in listOf(61, 63, 54)) gems[idx] = GemCell(color)
            assertFalse(lastGemSwap(gems))
        }
    }

    private fun board() = MutableList(64){ GemCell((it/8+it%8)%5) }
    @Test fun noMoveDoesNotMutateBoard(){
        val gems=board()
        assertNull(findValidSwap(gems))
        assertEquals(board(),gems)
    }
    @Test fun singleSpecialKeepsOnlyIcePlayableWithoutSwaps() {
        val gems = board()
        assertNull(findPlayableGemMove(gems))
        gems[17] = GemCell(gems[17].colorIndex, GemSpecial.BOMB)
        assertNull(findValidSwap(gems))
        assertNull(findPlayableGemMove(gems, Match3Mode.CLASSIC))
        assertEquals(17 to 17, findPlayableGemMove(gems, Match3Mode.ICE_CAMPAIGN))
        assertFalse(Match3Mode.CLASSIC.tapActivatesBonus)
        assertTrue(Match3Mode.ICE_CAMPAIGN.tapActivatesBonus)
    }

    @Test fun classicOffersTwoAdjacentSpecialsEvenIfColorsMatch() {
        for (a in GemSpecial.entries.drop(1)) for (b in GemSpecial.entries.drop(1)) {
            val gems = board()
            gems[0] = GemCell(0, a)
            gems[1] = GemCell(0, b)
            assertEquals(0 to 1, findPlayableGemMove(gems))
        }
    }

    @Test fun matchedBombClearsWithoutTriggeringUnmatchedStripe() {
        val gems = board()
        gems[27] = GemCell(4, GemSpecial.BOMB)
        gems[19] = GemCell(2, GemSpecial.STRIPE_H)
        val cleared = mutableSetOf(26,27,28)
        val blasts = mutableMapOf<Int, Int>()
        expandMatchedBonuses(gems, cleared, blasts)
        assertEquals(gemSpecialArea(27, GemSpecial.BOMB), cleared)
        assertEquals(mapOf(27 to 1), blasts)
    }

    @Test fun classicColorMatchCanActivateMultipleBonuses() {
        val gems = board()
        gems[26] = GemCell(1, GemSpecial.STRIPE_V)
        gems[27] = GemCell(1)
        gems[28] = GemCell(1, GemSpecial.BOMB)
        val cleared = mutableSetOf(26,27,28)
        val blasts = mutableMapOf<Int, Int>()
        expandMatchedBonuses(gems, cleared, blasts)
        assertEquals(gemSpecialArea(26, GemSpecial.STRIPE_V) + gemSpecialArea(28, GemSpecial.BOMB), cleared)
        assertEquals(mapOf(28 to 1), blasts)
    }

    @Test fun fourGemsClearInTheSameDirectionAsTheMatch() {
        assertEquals(GemSpecial.STRIPE_H, specialForGemLine(4, horizontal = true))
        assertEquals(GemSpecial.STRIPE_V, specialForGemLine(4, horizontal = false))
        assertEquals((24..31).toSet(), gemSpecialArea(27, GemSpecial.STRIPE_H))
        assertEquals((3..59 step 8).toSet(), gemSpecialArea(27, GemSpecial.STRIPE_V))
    }

    @Test fun anyPairOfStripesClearsOneCrossAtTheDestination() {
        val stripes = listOf(GemSpecial.STRIPE_H, GemSpecial.STRIPE_V)
        val cross = (24..31).toSet() + (3..59 step 8).toSet()
        for (first in stripes) for (second in stripes) {
            assertEquals(cross, combinedGemArea(27, first, second))
        }
    }

    @Test fun fiveOrMoreCreatesABombInEitherDirection() {
        for (length in 5..8) {
            assertEquals(GemSpecial.BOMB, specialForGemLine(length, horizontal = true))
            assertEquals(GemSpecial.BOMB, specialForGemLine(length, horizontal = false))
        }
        assertEquals(setOf(18, 19, 20, 26, 27, 28, 34, 35, 36), gemSpecialArea(27, GemSpecial.BOMB))
    }

    @Test fun doubleBombClearsFiveByFiveAndClipsAtBoardEdges() {
        val square = (1..5).flatMap { row -> (1..5).map { col -> row * 8 + col } }.toSet()
        assertEquals(square, combinedGemArea(27, GemSpecial.BOMB, GemSpecial.BOMB))
        assertEquals(setOf(0, 1, 2, 8, 9, 10, 16, 17, 18), combinedGemArea(0, GemSpecial.BOMB, GemSpecial.BOMB))
    }

    @Test fun fusedStripesDoNotClearAnExtraRowAndOtherSpecialsCanChain() {
        val gems = board()
        val source = 19
        val destination = 27
        gems[source] = GemCell(0, GemSpecial.STRIPE_H)
        gems[destination] = GemCell(0, GemSpecial.STRIPE_H)
        gems[30] = GemCell(1, GemSpecial.BOMB)
        val cross = combinedGemArea(destination, GemSpecial.STRIPE_H, GemSpecial.STRIPE_H)
        val cleared = cross.toMutableSet()
        val blasts = mutableMapOf<Int, Int>()
        expandGemChain(gems, cleared, setOf(source, destination), blasts)
        assertEquals(cross + gemSpecialArea(30, GemSpecial.BOMB), cleared)
        assertFalse(16 in cleared)
        assertEquals(mapOf(30 to 1), blasts)
    }

    @Test fun oldColorSpecialRestoresAsBomb() {
        assertEquals(GemSpecial.BOMB, restoredGemSpecial(4))
        assertEquals(GemSpecial.STRIPE_H, restoredGemSpecial(1))
        assertEquals(GemSpecial.NONE, restoredGemSpecial(-1))
    }

    @Test fun adjacentSpecialsStillCount(){
        val gems=board()
        gems[0]=GemCell(0,GemSpecial.STRIPE_H)
        gems[1]=GemCell(1,GemSpecial.BOMB)
        assertEquals(0 to 1,findValidSwap(gems))
    }
    @Test fun exchangeToCompleteLine(){
        val gems=board()
        gems[2]=GemCell(0)
        gems[9]=GemCell(0)
        assertNotNull(findValidSwap(gems))
    }
}

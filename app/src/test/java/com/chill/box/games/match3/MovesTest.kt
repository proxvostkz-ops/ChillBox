package com.chill.box.games.match3

import org.junit.Assert.*
import org.junit.Test

class MovesTest {
    private fun board() = MutableList(64){ GemCell((it/8+it%8)%5) }
    @Test fun noMoveDoesNotMutateBoard(){
        val gems=board()
        assertNull(findValidSwap(gems))
        assertEquals(board(),gems)
    }
    @Test fun singleSpecialKeepsBoardPlayableWithoutSwaps() {
        val gems = board()
        assertNull(findPlayableGemMove(gems))
        gems[17] = GemCell(gems[17].colorIndex, GemSpecial.COLOR)
        assertNull(findValidSwap(gems))
        assertEquals(17 to 17, findPlayableGemMove(gems))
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

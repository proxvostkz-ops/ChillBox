package com.chill.box.core

import org.junit.Assert.*
import org.junit.Test

class FoxPraiseTest {
    @Test fun everydayMovesAreQuiet() {
        assertNull(FoxMoves.stacks(2))
        assertNull(FoxMoves.blocks(1, 2))
        assertNull(FoxMoves.blocks(0, 4))
        assertNull(FoxMoves.flask(true, true, 1, false))
        assertNull(FoxMoves.flask(true, false, 3, true))
        assertNull(FoxMoves.flask(false, true, 3, true))
        assertNull(FoxMoves.rows(2))
        assertNull(FoxMoves.arrows(1))
        assertNull(FoxMoves.numbers(2, 128, false))
        assertNull(FoxMoves.numbers(2, 144, true))
        assertNull(FoxMoves.gems(2, false, false))
        assertNull(FoxMoves.orbs(5))
    }

    @Test fun everyGameHasAWinningMove() {
        val moments = listOf(
            FoxMoves.stacks(3), FoxMoves.blocks(2, 1), FoxMoves.flask(true, true, 2, false),
            FoxMoves.rows(3), FoxMoves.arrows(2), FoxMoves.numbers(3, 16, false),
            FoxMoves.gems(3, false, false), FoxMoves.orbs(6)
        )
        assertEquals(HubGame.entries.toSet(), moments.map { it?.game }.toSet())
        assertEquals(FoxMoment.STREAK, FoxMoves.blocks(1, 3))
        assertEquals(FoxMoment.FLASK, FoxMoves.flask(true, true, 1, true))
        assertEquals(FoxMoment.QUAD, FoxMoves.rows(4))
        assertEquals(FoxMoment.BIG_TILE, FoxMoves.numbers(1, 256, false))
        assertEquals(FoxMoment.BIG_TILE, FoxMoves.numbers(1, 233, true))
        assertEquals(FoxMoment.GEMS, FoxMoves.gems(1, true, false))
        assertEquals(FoxMoment.GEMS, FoxMoves.gems(1, false, true))
        assertEquals(FoxMoment.CASCADE, FoxMoves.gems(5, true, true))
    }

    @Test fun noReplayAcrossGamesOrAfterReopening() {
        val praise = FoxPraise()
        praise.offer(FoxMoment.STACKS)
        assertTrue(praise.moves.replayCache.isEmpty())
        assertNull(praise.reply(HubGame.ARROWS, FoxMoment.STACKS, 1L))
        assertNotNull(praise.reply(HubGame.ARROWS, FoxMoment.ARROWS, 2L))
    }

    @Test fun cooldownSpansDifferentEventsButNotDifferentGames() {
        val praise = FoxPraise()
        val game = HubGame.TETRIS
        val first = praise.reply(game, FoxMoment.QUAD, 0L)
        assertNotNull(first)
        assertNull(praise.reply(game, FoxMoment.ROWS, 11_999L))
        assertNotNull(praise.reply(HubGame.LINES_98, FoxMoment.ORBS, 10L))
        val second = praise.reply(game, FoxMoment.QUAD, 12_000L)
        assertNotNull(second)
        assertNotEquals(first, second)
    }

    @Test fun everyMomentHasRotatingLocalizedLines() {
        for (moment in FoxMoment.entries) {
            val praise = FoxPraise()
            val cycle = List(moment.replies.size) { index ->
                val pair = requireNotNull(praise.reply(moment.game, moment, index * 12_000L))
                assertTrue(pair.first.any { it in 'А'..'я' })
                assertTrue(pair.second.isNotEmpty() && pair.second.none { it in 'А'..'я' })
                pair
            }
            assertTrue(cycle.size >= 3)
            assertEquals(cycle.size, cycle.map { it.first }.toSet().size)
            assertEquals(cycle.size, cycle.map { it.second }.toSet().size)
            assertEquals(cycle.first(), praise.reply(moment.game, moment, cycle.size * 12_000L))
        }
    }

    @Test fun dragClampsToUsableArea() {
        val center = FoxAnchor(0.5f, 0.5f)
        assertEquals(FoxAnchor(0f, 1f), center.dragged(-800f, 1000f, 200, 450))
        assertEquals(FoxAnchor(1f, 0f), center.dragged(800f, -1000f, 200, 450))
        assertEquals(FoxAnchor(0.75f, 0.25f), center.dragged(50f, -100f, 200, 400))
        assertEquals(center, center.dragged(0f, 0f, 0, 0))
    }

    @Test fun speechStaysOnScreenAndOffTheAvatar() {
        for ((width, height) in listOf(320 to 480, 740 to 360, 1024 to 640, 360 to 800)) {
            for (size in listOf(48, 56)) {
                for (i in 0..10) for (j in 0..10) {
                    val x = (width - size) * i / 10
                    val y = (height - size) * j / 10
                    for (w in listOf(80, 224)) for (h in listOf(30, 110)) {
                        val pos = foxBubble(width, height, x, y, size, w, h, 5)
                        assertTrue(pos.x in 0..width - w && pos.y in 0..height - h)
                        assertTrue(pos.x + w <= x || pos.x >= x + size ||
                            pos.y + h <= y || pos.y >= y + size)
                    }
                }
            }
        }
    }
}

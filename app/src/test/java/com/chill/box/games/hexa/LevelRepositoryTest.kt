package com.chill.box.games.hexa

import com.chill.box.core.TileColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelRepositoryTest {

    @Test
    fun earlyBoardsLeaveRoomToLearnWithFewerColorsAndLayers() {
        val first = LevelRepository.getLevel(1, HexGameMode.CLASSIC)
        assertTrue(first.cells.values.all { it == 0 })
        assertEquals(3, first.availableColors.size)
        assertEquals(1, first.starterStacksCount)

        val sixteenth = LevelRepository.getLevel(16, HexGameMode.CLASSIC)
        assertEquals(4, sixteenth.availableColors.size)
        assertEquals(2, sixteenth.maxColorsPerStack)
        assertEquals(2, sixteenth.starterStacksCount)
        assertTrue(sixteenth.cells.values.count { it == 0 } - sixteenth.starterStacksCount >= 14)
        assertTrue(sixteenth.cells.values.all { it <= 50 })
    }

    @Test
    fun campaignDifficultyIncreasesAcrossChapters() {
        val boards = (1..200).map { LevelRepository.getLevel(it, HexGameMode.CLASSIC) }
        for ((early, later) in boards.zipWithNext()) {
            assertTrue(early.availableColors.size <= later.availableColors.size)
            assertTrue(early.maxColorsPerStack <= later.maxColorsPerStack)
            assertTrue(early.monochromeChance >= later.monochromeChance)
        }
        val meanFree = boards.chunked(50).map { chapter ->
            chapter.map { (it.cells.values.count { t -> t == 0 } - it.starterStacksCount).toDouble() / it.cells.size }.average()
        }
        assertTrue(meanFree.zipWithNext().all { (early, later) -> early > later })
        assertEquals(10, boards.last().availableColors.size)
        assertEquals(880, boards.last().cells.values.max())
    }

    @Test
    fun upgradingUnlocksCellsWithoutChangingStacksOrRelockingOpenCells() {
        val occupied = HexCoord(0, 0)
        val openedByUpdate = HexCoord(1, 0)
        val cheaperLock = HexCoord(0, 1)
        val otherCell = HexCoord(-1, 0)
        val stack = listOf(TileColor.SAGE, TileColor.SAGE)
        val board = linkedMapOf(
            occupied to HexCell(occupied, stack, 0),
            openedByUpdate to HexCell(openedByUpdate, emptyList(), 140),
            cheaperLock to HexCell(cheaperLock, emptyList(), 210),
            otherCell to HexCell(otherCell, emptyList(), 90)
        )
        val schedule = mapOf(occupied to 300, openedByUpdate to 0, cheaperLock to 40, otherCell to 10)
        val migrated = applyCampaignUnlocks(board, schedule, score = 20)
        assertEquals(board.keys, migrated.keys)
        assertEquals(stack, migrated.getValue(occupied).stack)
        assertEquals(listOf(0, 0, 40, 0), migrated.values.map { it.unlockThreshold })
        assertEquals(migrated, applyCampaignUnlocks(migrated, schedule, score = 20))
    }

    @Test
    fun localDuelsKeepTheirOriginalLevel15Settings() {
        val duel = LevelRepository.getDuelLevel()
        assertEquals(15, duel.number)
        assertEquals(6, duel.availableColors.size)
        assertEquals(3, duel.maxColorsPerStack)
        assertEquals(4, duel.starterStacksCount)
        assertEquals(0.85f, duel.starterMixedChance, 0f)
        assertEquals(1000, duel.targetScore)
    }

    @Test
    fun donutMovedFromLevel4ToLevel50WithAll200Unique() {
        val lvl4 = LevelRepository.getLevel(4, HexGameMode.CLASSIC)
        assertEquals("Широкий кристалл", lvl4.name)
        assertEquals(23, lvl4.cells.size)
        assertTrue(HexCoord(0, 0) in lvl4.cells)

        val lvl50 = LevelRepository.getLevel(50, HexGameMode.CLASSIC)
        assertEquals("Бублик", lvl50.name)
        assertEquals(18, lvl50.cells.size)
        assertFalse(HexCoord(0, 0) in lvl50.cells)

        val shapes = HashSet<Set<HexCoord>>(200)
        for (n in 1..LevelRepository.BASE_LEVELS) {
            val cfg = LevelRepository.getLevel(n, HexGameMode.CLASSIC)
            assertTrue("Duplicate board shape at level $n (${cfg.name})", shapes.add(cfg.cells.keys))
            assertTrue("Level $n has fewer than 10 open cells", cfg.cells.values.count { it == 0 } >= 10)
        }
        assertEquals(200, shapes.size)
    }
}

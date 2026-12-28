package com.chill.box.core

import org.junit.Assert.*
import org.junit.Test

class FoxCollectionTest {
    @Test fun onlyThreeSoloMovesCountAndDaysMayBeSkipped() {
        var state = Friendship(0, -1, 0)
        repeat(2) { state = state.afterMove(1) }
        assertEquals(0, state.days)
        state = state.afterMove(3)
        assertEquals(1, state.moves)
        repeat(12) { state = state.afterMove(3) }
        assertEquals(1, state.days)
        repeat(3) { state = state.afterMove(2) }
        assertEquals(1, state.days)
        repeat(3) { state = state.afterMove(40) }
        assertEquals(2, state.days)
    }

    @Test fun oldDaysArePreservedAndNotDoubled() {
        val old = Friendship(12, 55, 3)
        assertEquals(old, old.afterMove(55))
        assertEquals(13, (1..3).fold(old) { s, _ -> s.afterMove(56) }.days)
    }

    @Test fun everyOutfitCanBeEarnedWithoutPremium() {
        val start = FoxProgress(Friendship(0, -1, 0), 0, 0, 0)
        assertEquals(12, FoxOutfit.entries.size)
        assertEquals(listOf(FoxOutfit.CLASSIC), FoxOutfit.entries.filter(start::owns))
        assertEquals(FoxOutfit.CLASSIC, start.resolve("PROFESSOR"))
        assertEquals(FoxOutfit.CLASSIC, start.resolve("unknown"))
        val full = FoxProgress(Friendship(30, 33, 3), 5000, 100, 8)
        for (outfit in FoxOutfit.entries) assertEquals(outfit, full.resolve(outfit.name))
        assertEquals(FoxOutfit.PROFESSOR, start.copy(levels = 3).resolve("PROFESSOR"))
    }

    @Test fun ranksFollowTotalDays() {
        val days = listOf(0, 3, 7, 14, 30, 60, 100, 200, 365)
        for ((index, day) in days.withIndex()) {
            val state = FoxProgress(Friendship(day, day.toLong(), 3), 0, 0, 0)
            assertEquals(index, state.rank.ordinal)
        }
        assertTrue(isCloudSetting("play_v1_fox_days", 2))
        assertTrue(isCloudSetting("play_v1_fox_outfit", 2))
    }
    @Test fun eachOutfitHasAnIllustrationForEveryPose() {
        val ids = FoxOutfit.entries.flatMap { outfit -> MascotPose.entries.map { outfit.portrait(it) } }
        assertEquals(144, ids.distinct().size)
        for (pose in MascotPose.entries) assertEquals(pose.resId, FoxOutfit.CLASSIC.portrait(pose))
    }

    @Test fun foxHasADistinctVoiceForEveryRank() {
        val ranks = FoxRank.entries
        assertEquals(9, ranks.map { it.greeting().first }.distinct().size)
        assertEquals(9, ranks.map { it.atPlay().second }.distinct().size)
        assertTrue(ranks.all { it.celebration().first.contains(it.ru) && it.celebration().second.contains(it.en) })
    }
}

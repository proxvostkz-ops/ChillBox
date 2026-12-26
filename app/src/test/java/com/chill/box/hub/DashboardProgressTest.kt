package com.chill.box.hub

import com.chill.box.core.CampaignSnapshot
import org.junit.Assert.*
import org.junit.Test

class DashboardProgressTest {
    @Test fun scoreModeHasFullBarEvenWithoutARecord() {
        assertEquals(1f, DashboardMode.Score("Классика", "Classic", 0).fraction, 0f)
    }

    @Test fun legacyCompletedBoardResumesFromSavedPosition() {
        val current = campaignPosition("Классика", "Classic", 39, 200,
            CampaignSnapshot(), completedSavedBoard = true)
        assertEquals(40, current.level)
    }

    @Test fun currentLevelAndPackSizeComeFromTheirOwnSources() {
        val current = campaignPosition("Лёд", "Ice", 40, 250, CampaignSnapshot(attemptLevel = 39))
        assertEquals(40, current.level)
        assertEquals(250, current.total)
        assertEquals(.16f, current.fraction, .0001f)
        assertFalse(current.complete)
    }

    @Test fun completedHexBoardShowsResumeLevelEvenDuringSkippedCleanup() {
        val current = campaignPosition("Классика", "Classic", 200, 200,
            CampaignSnapshot(attemptLevel = 16, inSkippedCleanup = true), completedSavedBoard = true)
        assertEquals(16, current.level)
        assertFalse(current.complete)
    }

    @Test fun expansionResumesAfterTheCompletedPack() {
        val done = CampaignSnapshot(attemptLevel = 200, allLevelsCompleted = true, lastSeenTotalLevels = 200)
        assertTrue(campaignPosition("Лёд", "Ice", 200, 200, done).complete)
        val expanded = campaignPosition("Лёд", "Ice", 200, 250, done)
        assertEquals(201, expanded.level)
        assertFalse(expanded.complete)
    }

    @Test fun endlessDigKeepsTheExactLevelPast200() {
        assertEquals(200, brixDigPosition(200).total)
        val next = brixDigPosition(201)
        assertEquals(201, next.level)
        assertEquals(400, next.total)
        assertTrue(next.milestone)
    }
}

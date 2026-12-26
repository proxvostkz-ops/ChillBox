package com.chill.box.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CampaignDifficultyTest {
    @Test fun earlyCampaignsAreLighterThanLaterBoards() {
        val levels = (1..200).toList()
        val profiles = listOf<(Int) -> Int>(
            CampaignDifficulty::flaskColors,
            CampaignDifficulty::flaskShuffleSteps,
            CampaignDifficulty::hiddenFlaskLayers,
            { CampaignDifficulty.arrowCount(it, CampaignDifficulty.arrowGrid(it)) },
            CampaignDifficulty::arrowFreezeTurns,
            { CampaignDifficulty.blockDig(it).gems },
            { CampaignDifficulty.blockDig(it).rubble },
            CampaignDifficulty::brixDigRows,
            CampaignDifficulty::brixDigSpeed,
            CampaignDifficulty::iceCells,
            CampaignDifficulty::iceDoubleCells
        )
        for (profile in profiles) {
            val values = levels.map(profile)
            assertTrue(values.zipWithNext().all { (a, b) -> a <= b })
            assertTrue(values.first() < values.last())
        }
        assertEquals(4, CampaignDifficulty.flaskColors(16))
        assertEquals(1, CampaignDifficulty.arrowFreezeTurns(1))
        assertEquals(2, CampaignDifficulty.brixDigRows(1))
        assertEquals(3, CampaignDifficulty.brixDigChannel(1))
        assertEquals(0, CampaignDifficulty.iceDoubleCells(16))
    }
}

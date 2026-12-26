package com.chill.box.core

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class InMemoryCampaignStore : CampaignKeyValueStore {
    private val ints = mutableMapOf<String, Int>()
    private val bools = mutableMapOf<String, Boolean>()
    private val strings = mutableMapOf<String, String>()

    override fun getInt(key: String, defaultValue: Int): Int = ints[key] ?: defaultValue
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = bools[key] ?: defaultValue
    override fun getString(key: String, defaultValue: String): String = strings[key] ?: defaultValue
    override fun writeBatch(
        ints: Map<String, Int>,
        booleans: Map<String, Boolean>,
        strings: Map<String, String>
    ) {
        this.ints.putAll(ints)
        this.bools.putAll(booleans)
        this.strings.putAll(strings)
    }
}

class CampaignProgressionTest {

    @Test
    fun advancingIceFrom39LeavesOtherGamesAtTheirOwnLevels() {
        val ice = CampaignProgressStore(InMemoryCampaignStore(), CampaignTrack.MATCH3_ICE)
        val flasks = CampaignProgressStore(InMemoryCampaignStore(), CampaignTrack.WATER_SORT_CLASSIC)
        val dig = CampaignProgressStore(InMemoryCampaignStore(), CampaignTrack.BLOCK_BLAST_DIG)
        ice.onLevelCompleted(38)
        flasks.onLevelCompleted(6)
        dig.onLevelCompleted(15)

        val completion = ice.onLevelCompleted(39)
        assertEquals(40, completion.nextLevel)
        assertEquals(40, ice.read().attemptLevel)
        assertEquals(7, flasks.read().attemptLevel)
        assertEquals(16, dig.read().attemptLevel)
    }

    @Test
    fun classicAndMysteryKeepSeparateProgressWithinTheSameGame() {
        val prefs = InMemoryCampaignStore()
        val classic = CampaignProgressStore(prefs, CampaignTrack.WATER_SORT_CLASSIC)
        val mystery = CampaignProgressStore(prefs, CampaignTrack.WATER_SORT_MYSTERY)
        classic.onLevelCompleted(14)
        mystery.onLevelCompleted(2)
        classic.onLevelCompleted(15)

        assertEquals(16, classic.read().attemptLevel)
        assertEquals(3, mystery.read().attemptLevel)
    }

    @After
    fun tearDown() {
        CampaignPackCatalog.clearDynamicPacks()
    }

    @Test
    fun offersSkipStrictlyOnFifteenthConsecutiveFailureAndResetsOnDecline() {
        val store = CampaignProgressStore(InMemoryCampaignStore(), CampaignTrack.BLOCK_BLAST_DIG)
        assertNull(store.onModeOpened(1))

        repeat(14) {
            assertNull(store.recordFailedAttempt(7))
        }
        val offer = store.recordFailedAttempt(7)
        assertNotNull(offer)
        assertEquals(7, offer?.levelNumber)
        assertEquals(15, offer?.attempts)

        // Declining resets streak so next try doesn't spam immediately
        store.declineSkipOffer(7)
        assertEquals(0, store.read().consecutiveFails)
        assertNull(store.recordFailedAttempt(7))
    }

    @Test
    fun hiddenSkippedLevelsAreRevealedOnlyAfterBeatingRemainingLevels() {
        val store = CampaignProgressStore(InMemoryCampaignStore(), CampaignTrack.WATER_SORT_MYSTERY)
        assertNull(store.onModeOpened(1))

        // Player skips level 12 and level 45
        val (after12, reveal12) = store.acceptSkipLevel(12)
        assertEquals(13, after12)
        assertNull(reveal12)
        assertFalse(store.read().inSkippedCleanup)

        val (after45, reveal45) = store.acceptSkipLevel(45)
        assertEquals(46, after45)
        assertNull(reveal45)
        assertEquals(listOf(12, 45), store.read().skippedLevels)

        // Beating level 199 moves to 200 without revealing skipped queue yet
        val plan199 = store.onLevelCompleted(199)
        assertEquals(200, plan199.nextLevel)
        assertNull(plan199.event)

        // Beating final level 200 unlocks the hidden skipped queue!
        val plan200 = store.onLevelCompleted(200)
        assertEquals(12, plan200.nextLevel)
        assertTrue(plan200.event is CampaignDialogEvent.SkippedQueueUnlocked)
        val unlocked = plan200.event as CampaignDialogEvent.SkippedQueueUnlocked
        assertEquals(listOf(12, 45), unlocked.skippedLevels)
        assertTrue(store.read().inSkippedCleanup)

        // Beating 12 moves to 45
        val plan12 = store.onLevelCompleted(12)
        assertEquals(45, plan12.nextLevel)
        assertNull(plan12.event)

        // Beating 45 finishes the entire campaign!
        val plan45 = store.onLevelCompleted(45)
        assertNull(plan45.nextLevel)
        assertTrue(plan45.event is CampaignDialogEvent.CampaignAllCleared)
        assertTrue(store.read().allLevelsCompleted)
        assertTrue(store.read().skippedLevels.isEmpty())
    }

    @Test
    fun seamlessPackExpansionNotifiesClearedAndMidCampaignPlayers() {
        val clearedKv = InMemoryCampaignStore()
        val clearedStore = CampaignProgressStore(clearedKv, CampaignTrack.MATCH3_ICE)
        assertNull(clearedStore.onModeOpened(1))
        val done = clearedStore.onLevelCompleted(200)
        assertTrue(done.event is CampaignDialogEvent.CampaignAllCleared)

        val midKv = InMemoryCampaignStore()
        val midStore = CampaignProgressStore(midKv, CampaignTrack.MATCH3_ICE)
        assertNull(midStore.onModeOpened(42))

        // Add +50 new levels dynamically (201..250)
        CampaignPackCatalog.registerDynamicPack(
            CampaignTrack.MATCH3_ICE,
            CampaignLevelPack("m3_ice_vol2", 50, "Зимний пакет (201–250)", "Winter Pack (201–250)")
        )
        assertEquals(250, CampaignPackCatalog.totalLevels(CampaignTrack.MATCH3_ICE))

        // Player who cleared 100% gets notified and resumes at level 201!
        val evCleared = clearedStore.onModeOpened(200)
        assertTrue(evCleared is CampaignDialogEvent.NewLevelsAdded)
        val added1 = evCleared as CampaignDialogEvent.NewLevelsAdded
        assertEquals(50, added1.addedCount)
        assertEquals(201, added1.fromLevel)
        assertEquals(250, added1.toLevel)
        assertEquals(201, added1.resumeLevel)
        assertFalse(clearedStore.read().allLevelsCompleted)

        // Mid-campaign player also gets notified and resumes right where they were (42)!
        val evMid = midStore.onModeOpened(42)
        assertTrue(evMid is CampaignDialogEvent.NewLevelsAdded)
        val added2 = evMid as CampaignDialogEvent.NewLevelsAdded
        assertEquals(42, added2.resumeLevel)

        // Opening a second time does not re-notify
        assertNull(clearedStore.onModeOpened(201))
    }
}

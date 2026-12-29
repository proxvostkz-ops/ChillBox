package com.chill.box.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PowerProfileTest {
    private val rates = listOf(60f, 90f, 120f, 144f)

    @Test fun migratePreviousRefreshChoice() {
        assertEquals(PowerProfile.BALANCED, PowerProfile.load(null, true))
        assertEquals(PowerProfile.ECO, PowerProfile.load(null, false))
        assertEquals(PowerProfile.BALANCED, PowerProfile.load("invalid", true))
        for (mode in PowerProfile.entries) assertEquals(mode, PowerProfile.load(mode.name, false))
    }

    @Test fun thermalAndSaverOverridesAreTemporary() {
        for (mode in PowerProfile.entries) {
            assertEquals(PowerProfile.ECO, mode.effective(false, true))
            assertEquals(PowerProfile.ECO, mode.effective(true, false))
            assertEquals(PowerProfile.ECO, mode.effective(true, true))
            assertEquals(mode, mode.effective(false, false))
        }
    }

    @Test fun idleReleasesBoost() {
        for (mode in listOf(PowerProfile.BALANCED, PowerProfile.MAXIMUM)) {
            assertEquals(0f, mode.displayRequest(rates, false), 0f)
        }
        assertEquals(60f, PowerProfile.ECO.displayRequest(rates, false), 0f)
    }

    @Test fun activeRefreshAndFractionalRates() {
        assertEquals(60f, PowerProfile.ECO.displayRequest(rates, true), 0f)
        assertEquals(60f, PowerProfile.BALANCED.displayRequest(rates, true), 0f)
        assertEquals(144f, PowerProfile.MAXIMUM.displayRequest(rates, true), 0f)
        assertEquals(59.94f, PowerProfile.ECO.displayRequest(listOf(59.94f, 90f), true), 0f)
        assertEquals(60f, PowerProfile.ECO.displayRequest(listOf(90f), true), 0f)
        assertEquals(60f, PowerProfile.BALANCED.displayRequest(listOf(60f, 90f), true), 0f)
        assertEquals(0f, PowerProfile.MAXIMUM.displayRequest(emptyList(), true), 0f)
    }

    @Test fun particleBudgetsAreOrdered() {
        assertEquals(listOf(13, 31, 44), PowerProfile.entries.map { it.confetti })
        assertEquals(listOf(2, 4, 6), PowerProfile.entries.map { it.shards })
        assertTrue(PowerProfile.entries.all { it.shards > 0 })
    }

    @Test fun animationRateIsIndependentOfDisplayRefresh() {
        for (hz in listOf(60, 90, 120, 144)) for (profile in PowerProfile.entries) {
            val cadence = AnimationCadence()
            val count = (0 until hz * 10).count {
                cadence.accept(it * 1_000_000_000L / hz, profile.animationFps)
            }
            val fps = when (profile) {
                PowerProfile.ECO -> 30
                PowerProfile.BALANCED -> 60
                PowerProfile.MAXIMUM -> hz
            }
            assertEquals(fps * 10, count)
        }
    }

    @Test fun communicationTemporarilyOverridesAllChoices() {
        for (choice in PowerProfile.entries) {
            assertEquals(PowerProfile.ECO, choice.effective(false, false, calling = true))
            assertEquals(choice, choice.effective(false, false, calling = false))
        }
    }

    @Test fun thermalStagesDoNotRaiseAnEcoSelection() {
        assertEquals(PowerProfile.BALANCED, PowerProfile.MAXIMUM.effective(false, false, warm = true))
        assertEquals(PowerProfile.ECO, PowerProfile.ECO.effective(false, false, warm = true))
        assertEquals(PowerProfile.ECO, PowerProfile.MAXIMUM.effective(false, true, warm = true))
    }

    @Test fun cadenceResumesWithoutReplayAndRespondsToProfileChanges() {
        val clock = AnimationCadence()
        assertTrue(clock.accept(0L, 60))
        assertTrue(!clock.accept(8_333_333L, 60))
        assertTrue(clock.accept(5_000_000_000L, 60))
        assertTrue(!clock.accept(5_008_333_333L, 60))
        assertTrue(clock.accept(5_010_000_000L, 30))
        assertTrue(!clock.accept(5_026_666_666L, 30))
        assertTrue(clock.accept(5_030_000_000L, Int.MAX_VALUE))
    }
}

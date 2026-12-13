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
        assertEquals(120f, PowerProfile.BALANCED.displayRequest(rates, true), 0f)
        assertEquals(144f, PowerProfile.MAXIMUM.displayRequest(rates, true), 0f)
        assertEquals(59.94f, PowerProfile.ECO.displayRequest(listOf(59.94f, 90f), true), 0f)
        assertEquals(60f, PowerProfile.ECO.displayRequest(listOf(90f), true), 0f)
        assertEquals(90f, PowerProfile.BALANCED.displayRequest(listOf(60f, 90f), true), 0f)
        assertEquals(0f, PowerProfile.MAXIMUM.displayRequest(emptyList(), true), 0f)
    }

    @Test fun particleBudgetsAreOrdered() {
        assertEquals(listOf(13, 31, 44), PowerProfile.entries.map { it.confetti })
        assertEquals(listOf(2, 4, 6), PowerProfile.entries.map { it.shards })
        assertTrue(PowerProfile.entries.all { it.shards > 0 })
    }
}

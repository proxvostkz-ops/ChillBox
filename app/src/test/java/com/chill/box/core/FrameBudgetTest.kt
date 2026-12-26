package com.chill.box.core

import org.junit.Assert.*
import org.junit.Test

class FrameBudgetTest {
    private val budget = FrameBudget()
    private var time = 0L
    private fun frame(ms: Long): Boolean {
        time += 20
        return budget.sample(ms * 1_000_000, time)
    }

    @Test fun isolatedMissesAndInvalidFramesDoNotLowerQuality() {
        repeat(8) { frame(25) }
        repeat(100) { assertFalse(frame(0)) }
        repeat(28) { frame(12) }
        assertFalse(budget.limited)
    }

    @Test fun idleGapSeparatesBursts() {
        repeat(20) { frame(25) }
        time += 2_000
        repeat(16) { frame(25) }
        assertFalse(budget.limited)
        repeat(19) { assertFalse(frame(14)) }
        assertTrue(frame(14))
        assertTrue(budget.limited)
        budget.reset()
        assertFalse(budget.limited)
    }

    @Test fun recoveryNeedsTimeAndConsistentHeadroom() {
        repeat(9) { frame(23) }
        repeat(26) { assertFalse(frame(12)) }
        assertTrue(frame(12))
        repeat(200) { assertFalse(frame(9)) }
        assertTrue(budget.limited)
        time += 16_000
        repeat(179) { assertFalse(frame(9)) }
        assertTrue(frame(9))
        assertFalse(budget.limited)
    }
}

package com.chill.box.city

import org.junit.Assert.*
import org.junit.Test

class TownPerformanceTest {
    @Test fun accrualAndPayoutReuseLayoutStats() {
        val town = Town(at=1, accrual=DAY * 2)
        val next = town.settle(1000)
        val paid = next.collect()
        assertSame(town.stats, next.stats)
        assertSame(town.stats, paid.stats)
        assertEquals(302, paid.funds)
        assertEquals(0L, paid.accrual)
    }

    @Test fun changingOrMovingABuildingRecomputesStats() {
        val initial = Town()
        val built = initial.change(0, Lot(16))
        val moved = built.swap(0, 1)
        assertNotSame(initial.stats, built.stats)
        assertNotSame(built.stats, moved.stats)
        assertEquals(evaluate(moved), moved.settle(moved.at + DAY).stats)
    }
}

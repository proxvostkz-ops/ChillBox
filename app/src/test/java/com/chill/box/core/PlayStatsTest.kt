package com.chill.box.core

import org.junit.Assert.*
import org.junit.Test

class PlayStatsTest {
    @Test fun totalsAndPeaks() {
        val stats = PlayStats(moves = 3, peak = 7, spent = 120) + PlayStats(moves = 5, peak = 2)
        assertEquals(8L, stats.moves)
        assertEquals(7L, stats.peak)
        assertEquals(stats, PlayStats.decode(stats.encode()))
        assertEquals(PlayStats(moves = 4), PlayStats.decode("4,broken,-1"))
    }
}

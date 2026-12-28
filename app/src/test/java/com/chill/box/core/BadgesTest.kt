package com.chill.box.core

import org.junit.Assert.*
import org.junit.Test

class BadgesTest {
    @Test fun collectionHasStableUniqueKeysAndNoFreeUnlocks() {
        val list = badges(emptyMap(), 0)
        assertEquals(100, list.size)
        assertEquals(100, list.map { it.id }.distinct().size)
        assertFalse(list.any { it.value >= it.goal })
        for (game in HubGame.entries) assertEquals(8, list.count { it.group == game.name })
    }

    @Test fun cityIsOptionalAndSavedLevelsQualify() {
        val list = badges(mapOf(HubGame.WATER_SORT to PlayStats(levels = 50)), 0, includeTown = false)
        assertEquals(80, list.size)
        assertEquals(3, list.count { "alchemy" in it.id && it.value >= it.goal })
    }
}

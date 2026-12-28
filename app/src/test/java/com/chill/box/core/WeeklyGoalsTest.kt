package com.chill.box.core

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class WeeklyGoalsTest {
    @Test fun localMonday() {
        val start = LocalDate.of(2026, 12, 28)
        assertEquals(start.toEpochDay(), weekStart(start.plusDays(6)))
        assertEquals(start.toEpochDay() + 7, weekStart(start.plusDays(7)))
    }

    @Test fun distinctTasksAndReplacement() {
        for (i in -10L..10L) {
            val week = weeklyGoals(i * 7, emptyMap(), null)
            assertTrue(week.rewards().isEmpty())
            for (goal in week.tasks) {
                val alt = weeklyGoals(week.start, emptyMap(), goal.id)
                assertTrue(alt.replaced)
                assertEquals(5, alt.tasks.map { it.id }.distinct().size)
                assertFalse(alt.tasks.any { it.id == goal.id })
                assertEquals(115, alt.tasks.sumOf { it.reward })
            }
        }
    }

    @Test fun bonusThresholdAndKeys() {
        val stats = HubGame.entries.associateWith { PlayStats(moves = 1, actions = 100, levels = 10, specials = 10) }
        val week = weeklyGoals(0, stats, null)
        assertEquals(150, week.rewards().values.sum())
        assertTrue(week.rewards().keys.intersect(weeklyGoals(7, stats, null).rewards().keys).isEmpty())
        for (n in 0..5) assertEquals(n >= 3, week.copy(tasks = week.tasks.take(n)).rewards().containsKey(week.bonusKey))
    }
}

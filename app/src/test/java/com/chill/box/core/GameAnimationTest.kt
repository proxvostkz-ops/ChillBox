package com.chill.box.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameAnimationTest {
    @Test
    fun durationUsesNinetyPercentPlaybackSpeed() {
        assertEquals(200_000_000L, GameAnimation.nanos(180))
        assertEquals(184L, GameAnimation.millis(165))
        for (duration in listOf(25L, 170L, 220L, 310L, 420L, 2600L)) {
            val waitNanos = GameAnimation.millis(duration) * 1_000_000
            assertTrue(waitNanos - GameAnimation.nanos(duration) in 0L until 1_000_000L)
        }
    }

    @Test
    fun skippedFramesAdvanceProgressToTheActualElapsedTime() {
        val start = 3_000_000_000L
        val duration = GameAnimation.nanos(180)
        assertEquals(0f, GameAnimation.progress(start - 1L, start, duration), 0f)
        assertEquals(0.5f, GameAnimation.progress(start + 100_000_000L, start, duration), 0f)
        assertEquals(1f, GameAnimation.progress(start + 250_000_000L, start, duration), 0f)
    }

    @Test
    fun smoothingCoversTheSameDistanceAcrossFrameRatesAndDroppedFrames() {
        val total = 200_000_000L
        for (response in listOf(18.0, 26.0, 32.0)) {
            val expected = GameAnimation.blend(total, response)
            val regularFrames = listOf(30, 60, 90, 120).map { fps ->
                val frames = fps / 5
                (1..frames).map { frame -> total * frame / frames - total * (frame - 1) / frames }
            }
            for (intervals in regularFrames + listOf(listOf(10_000_000L, 180_000_000L, 10_000_000L))) {
                var position = 0f
                for (elapsed in intervals) {
                    position += (1f - position) * GameAnimation.blend(elapsed, response)
                }
                assertEquals(expected, position, 0.00001f)
            }
        }
    }
}

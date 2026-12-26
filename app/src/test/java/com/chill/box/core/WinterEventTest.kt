package com.chill.box.core

import java.time.LocalDate
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WinterEventTest {
    @Test fun releaseUsesInclusiveWinterDates() {
        assertFalse(WinterEvent.visible(LocalDate.of(2026, 12, 14), preview = false))
        assertTrue(WinterEvent.visible(LocalDate.of(2026, 12, 15), preview = false))
        assertTrue(WinterEvent.visible(LocalDate.of(2027, 1, 15), preview = false))
        assertFalse(WinterEvent.visible(LocalDate.of(2027, 1, 16), preview = false))
    }

    @Test fun previewCanShowWinterOutsideTheSeason() {
        assertTrue(WinterEvent.visible(LocalDate.of(2027, 6, 1), preview = true))
    }
}

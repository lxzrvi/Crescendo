package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerTimeTest {
    @Test fun zeroMinutesAndHoursAreReadable() {
        assertEquals("0:00", formatPlayerTime(0))
        assertEquals("0:00", formatPlayerTime(-100))
        assertEquals("1:21", formatPlayerTime(81_000))
        assertEquals("1:02:03", formatPlayerTime(3_723_000))
    }
}

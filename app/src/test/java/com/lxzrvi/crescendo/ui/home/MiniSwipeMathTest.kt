package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniSwipeMathTest {
    @Test fun rubberBandIsDirectAtFirstAndResistsBeyondTheThreshold() {
        assertEquals(20f, rubberBandDistance(20f, 36f, 200f), 0.001f)
        assertEquals(-20f, rubberBandDistance(-20f, 36f, 200f), 0.001f)
        assertEquals(36f, rubberBandDistance(36f, 36f, 200f), 0.001f)
        val stretched = rubberBandDistance(150f, 36f, 200f)
        assertTrue(stretched in 36f..150f)
        assertTrue(rubberBandDistance(1_000_000f, 36f, 200f) < 200f)
    }

    @Test fun thresholdAndDirectionWorkInBothLayoutDirections() {
        assertEquals(0, miniSwipeDirection(-35f, 36f, false))
        assertEquals(1, miniSwipeDirection(-36f, 36f, false))
        assertEquals(-1, miniSwipeDirection(36f, 36f, false))
        assertEquals(-1, miniSwipeDirection(-50f, 36f, true))
        assertEquals(1, miniSwipeDirection(50f, 36f, true))
        assertEquals(0, miniSwipeDirection(0f, 0f, false))
    }
    @Test fun gesturesLockToOneAxisRatherThanOpeningAndSkippingTogether() {
        assertEquals(SwipeAxis.Horizontal, swipeAxis(-24f, -10f))
        assertEquals(SwipeAxis.Vertical, swipeAxis(-10f, -24f))
        assertEquals(SwipeAxis.Vertical, swipeAxis(10f, 10f))
        assertEquals(SwipeAxis.Undecided, swipeAxis(0f, 0f))
    }
}

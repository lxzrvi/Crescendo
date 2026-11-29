package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SongMenuGeometryTest {
    @Test fun opensBelowWhenThereIsRoomWithoutMovingOrCoveringTheSong() {
        val p = placeSongMenu(80, 100, 180, 180, 400, 800, 24, 24, 250, 205, 6, 8, 110)
        assertTrue(!p.above)
        assertEquals(186, p.y)
        assertEquals(205, p.height)
        assertTrue(p.x >= 8 && p.x + p.width <= 392)
    }

    @Test fun opensAboveNearTheBottomAndStaysOnScreen() {
        val p = placeSongMenu(300, 650, 390, 720, 400, 800, 24, 24, 250, 205, 6, 8, 110)
        assertTrue(p.above)
        assertTrue(p.y + p.height <= 644)
        assertEquals(142, p.x)
        assertTrue(p.y >= 32)
    }

    @Test fun veryShortWindowsKeepTopActionsVisibleAndScrollable() {
        val p = placeSongMenu(0, 75, 140, 130, 260, 180, 10, 10, 250, 205, 6, 8, 110)
        assertTrue(p.height in 1..144)
        assertTrue(p.y >= 18 && p.y + p.height <= 162)
        assertTrue(p.x >= 8 && p.x + p.width <= 252)
    }
}

package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerBackdropMathTest {
    @Test fun coverColorsIgnoreTransparentPixelsAndKeepDistinctHues() {
        val red = 0xffff0000.toInt()
        val blue = 0xff0000ff.toInt()
        val green = 0xff00ff00.toInt()
        val colors = playerCoverColors(intArrayOf(red, red, blue, green, 0x0000ff00), 5)
        assertEquals(3, colors.size)
        assertEquals(red, colors.first())
        assertTrue(colors.contains(blue))
        assertTrue(colors.contains(green))
        assertEquals(emptyList<Int>(), playerCoverColors(intArrayOf(red), 0))
        assertEquals(emptyList<Int>(), playerCoverColors(intArrayOf(0x00ffffff), 5))
    }

    @Test fun blobLayoutIsStablePerTrackAndRespectsDrawingBounds() {
        val colors = listOf(0xffff0000.toInt(), 0xff00ff00.toInt(), 0xff0000ff.toInt())
        val first = playerColorBlobs("song-a", colors)
        assertEquals(first, playerColorBlobs("song-a", colors))
        assertNotEquals(first, playerColorBlobs("song-b", colors))
        for (blob in first) {
            assertTrue(blob.x in 0.08f..0.92f)
            assertTrue(blob.y in 0.5f..1f)
            assertTrue(blob.size in 0.42f..0.84f)
            assertTrue(blob.alpha in 0f..1f)
        }
    }
}

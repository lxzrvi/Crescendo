package com.lxzrvi.crescendo.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackOrderTest {
    @Test fun explicitSkipsWrapAndHandleMissingOrSingleSongs() {
        val ids = listOf("one", "two", "three")
        assertEquals("two", adjacentPlaybackId(ids, "one", 1))
        assertEquals("three", adjacentPlaybackId(ids, "one", -1))
        assertEquals("one", adjacentPlaybackId(ids, "three", 1))
        assertEquals("one", adjacentPlaybackId(ids, "missing", 1))
        assertEquals("three", adjacentPlaybackId(ids, "missing", -1))
        assertEquals("one", adjacentPlaybackId(listOf("one"), "one", -1))
        assertNull(adjacentPlaybackId(emptyList(), "one", 1))
        assertNull(adjacentPlaybackId(ids, "one", 0))
    }

    @Test fun repeatCyclesOffAllOneOff() {
        assertEquals(PlaybackRepeatMode.All, nextRepeatMode(PlaybackRepeatMode.Off))
        assertEquals(PlaybackRepeatMode.One, nextRepeatMode(PlaybackRepeatMode.All))
        assertEquals(PlaybackRepeatMode.Off, nextRepeatMode(PlaybackRepeatMode.One))
    }
}

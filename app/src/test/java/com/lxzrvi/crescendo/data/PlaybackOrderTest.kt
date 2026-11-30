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

    @Test fun queueReflectsRealPendingOrderAndRepeatMode() {
        val order = listOf("one", "two", "three")
        assertEquals(listOf("two", "three"), upcomingPlaybackIds(order, "one", emptyList(), emptyList(), PlaybackRepeatMode.Off))
        assertEquals(emptyList<String>(), upcomingPlaybackIds(order, "three", emptyList(), emptyList(), PlaybackRepeatMode.Off))
        assertEquals(listOf("one", "two", "three"), upcomingPlaybackIds(order, "three", emptyList(), emptyList(), PlaybackRepeatMode.All))
        assertEquals(listOf("one"), upcomingPlaybackIds(order, "one", listOf("two"), emptyList(), PlaybackRepeatMode.One))
        assertEquals(listOf("three"), upcomingPlaybackIds(order, "one", listOf("three"), listOf("two"), PlaybackRepeatMode.Off))
        assertEquals(listOf("two", "three"), upcomingPlaybackIds(order, "one", emptyList(), listOf("two"), PlaybackRepeatMode.Off))
        assertEquals(listOf("external", "one", "two", "three"),
            upcomingPlaybackIds(order, "one", listOf("external"), emptyList(), PlaybackRepeatMode.Off))
    }

    @Test fun selectingDuplicateQueueOccurrencesConsumesTheCorrectPendingEntries() {
        val order = listOf("one", "two", "three")
        val queued = listOf("two", "three")
        val forward = listOf("older")
        assertEquals(listOf("two", "three", "one", "two", "three"),
            upcomingPlaybackIds(order, "one", queued, forward, PlaybackRepeatMode.All))
        assertEquals(QueueSelection("two", 1, 1),
            queueSelectionAt(order, "one", queued, forward, PlaybackRepeatMode.All, 0))
        assertEquals(QueueSelection("two", 2, 1),
            queueSelectionAt(order, "one", queued, forward, PlaybackRepeatMode.All, 3))
        assertEquals(QueueSelection("two", 0, 2),
            queueSelectionAt(order, "one", emptyList(), queued, PlaybackRepeatMode.All, 3))
        assertEquals(QueueSelection("one", 0, 0),
            queueSelectionAt(order, "one", queued, forward, PlaybackRepeatMode.One, 0))
        assertNull(queueSelectionAt(order, "one", queued, forward, PlaybackRepeatMode.All, 5))
        assertNull(queueSelectionAt(order, "one", queued, forward, PlaybackRepeatMode.All, -1))
    }

    @Test fun repeatCyclesOffAllOneOff() {
        assertEquals(PlaybackRepeatMode.All, nextRepeatMode(PlaybackRepeatMode.Off))
        assertEquals(PlaybackRepeatMode.One, nextRepeatMode(PlaybackRepeatMode.All))
        assertEquals(PlaybackRepeatMode.Off, nextRepeatMode(PlaybackRepeatMode.One))
    }
}

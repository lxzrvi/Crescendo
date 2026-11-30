package com.lxzrvi.crescendo.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicPreferencesTest {
    @Test fun shortSongFilterKeepsUnknownAndTheThirtySecondBoundary() {
        assertTrue(isVisibleSongDuration(0L, true))
        assertTrue(isVisibleSongDuration(-1L, true))
        assertFalse(isVisibleSongDuration(29_999L, true))
        assertTrue(isVisibleSongDuration(30_000L, true))
        assertTrue(isVisibleSongDuration(1L, false))
    }
}

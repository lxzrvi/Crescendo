package com.lxzrvi.crescendo.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaRescanTest {
    @Test fun refreshIndicatorHasAtMostOneFollowupPass() {
        assertTrue(shouldKeepRefreshIndicator(refreshing = true, manualPass = true, changed = true))
        assertFalse(shouldKeepRefreshIndicator(refreshing = true, manualPass = false, changed = true))
        assertFalse(shouldKeepRefreshIndicator(refreshing = true, manualPass = true, changed = false))
        assertFalse(shouldKeepRefreshIndicator(refreshing = false, manualPass = true, changed = true))
    }

    @Test fun recognizesCommonAudioExtensionsWithoutIndexingHiddenOrOtherFiles() {
        listOf("song.mp3", "track.FLAC", "voice.opus", "album.m4a", "long.m4b").forEach {
            assertTrue(it, isPotentialAudioFile(it))
        }
        listOf(".hidden.mp3", "song", "cover.jpg", "song.mp3.tmp", "").forEach {
            assertFalse(it, isPotentialAudioFile(it))
        }
    }
}

package com.lxzrvi.crescendo.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsTextTest {
    @Test fun onlineCacheExpiresAfterOneDayAndRejectsFutureTimestamps() {
        val now = 2_000_000_000L
        assertTrue(isOnlineLyricsCacheFresh(now - 1_000L, now))
        assertFalse(isOnlineLyricsCacheFresh(now - 24L * 60L * 60L * 1_000L, now))
        assertFalse(isOnlineLyricsCacheFresh(now + 1L, now))
        assertFalse(isOnlineLyricsCacheFresh(0L, now))
    }

    @Test fun lrcHandlesMultipleTimesOffsetsAndSorting() {
        val result = parseLyricsText("""
            [ti:Example]
            [offset:-100]
            [00:02.5][00:01.25] Second
            [00:00.090] First
            [00:03.456]<00:03.500>Third
        """.trimIndent(), "Local lyrics")!!
        assertEquals(listOf(0L, 1_150L, 2_400L, 3_356L), result.synced.map { it.timeMs })
        assertEquals(listOf("First", "Second", "Second", "Third"), result.synced.map { it.text })
        assertNull(result.plain)
        assertEquals("Local lyrics", result.source)
    }

    @Test fun plainTextAndEmptyOrMetadataOnlyFilesAreHandled() {
        assertEquals("First line\nSecond line", parseLyricsText("First line\r\nSecond line", "Local")?.plain)
        assertNull(parseLyricsText("   \n[ar:Someone]\n[ti:Song]", "Local"))
        assertTrue(parseLyricsText("[00:60.00] invalid", "Local")!!.synced.isEmpty())
    }

    @Test fun activeLineFollowsPlaybackAndSeeksBackwards() {
        val lines = listOf(LyricLine(1_000L, "a"), LyricLine(2_000L, "b"), LyricLine(2_000L, "c"))
        assertEquals(-1, activeLyricIndex(lines, 999L))
        assertEquals(0, activeLyricIndex(lines, 1_000L))
        assertEquals(2, activeLyricIndex(lines, 2_000L))
        assertEquals(0, activeLyricIndex(lines, 1_500L))
        assertEquals(-1, activeLyricIndex(emptyList(), 5_000L))
    }

    @Test fun onlineFallbackRequiresTheRightSongAndNearbyDuration() {
        val expected = LyricsMetadata("Hello", "Artist", "Album", 210_000L)
        val same = LyricsMetadata("  hello ", "ARTIST", "Album", 212_000L)
        assertEquals(2.0, lyricsMatchScore(expected, same)!!, 0.0001)
        assertTrue(lyricsMatchScore(expected, same.copy(album = "Other"))!! > lyricsMatchScore(expected, same)!!)
        assertNull(lyricsMatchScore(expected, same.copy(title = "Different")))
        assertNull(lyricsMatchScore(expected, same.copy(artist = "Another")))
        assertNull(lyricsMatchScore(expected, same.copy(durationMs = 216_000L)))
        assertNull(lyricsMatchScore(expected, same.copy(durationMs = 0L)))
    }
}

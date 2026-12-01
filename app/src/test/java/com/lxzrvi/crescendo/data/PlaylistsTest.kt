package com.lxzrvi.crescendo.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistsTest {
    @Test fun addIsOrderedAndIdempotentAndRemoveDoesNotTouchOtherSongs() {
        val initial = UserPlaylist("p", "Road trip", listOf("external:1", "sd:1"))
        assertEquals(initial, addPlaylistSong(initial, "external:1"))
        assertEquals(initial, addPlaylistSong(initial, ""))
        val added = addPlaylistSong(initial, "external:2")
        assertEquals(listOf("external:1", "sd:1", "external:2"), added.songIds)
        assertEquals(listOf("sd:1", "external:2"), removePlaylistSong(added, "external:1").songIds)
        assertEquals(added, removePlaylistSong(added, "missing"))
    }

    @Test fun namesAreTrimmedAndLimited() {
        assertEquals("Night drive", normalizePlaylistName("  Night drive  "))
        assertEquals(60, normalizePlaylistName("x".repeat(100)).length)
        assertEquals("", normalizePlaylistName("   "))
    }

    @Test fun creatingFromASongIncludesItInTheInitialSnapshot() {
        assertEquals(UserPlaylist("id", "Drive", listOf("sd:1")), newPlaylist("id", "  Drive  ", "sd:1"))
        assertEquals(UserPlaylist("id", "Drive", emptyList()), newPlaylist("id", "Drive", " "))
        assertNull(newPlaylist("id", "   ", "sd:1"))
    }
}

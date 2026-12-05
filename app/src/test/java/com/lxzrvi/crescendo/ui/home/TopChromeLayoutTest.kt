package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopChromeLayoutTest {
    @Test fun searchExpandsLeftwardWhileTheProfileStaysFixedOnTheRight() {
        val collapsed = topBarSlotWidths(rowWidth = 336f, expansion = 0f)
        val expanded = topBarSlotWidths(rowWidth = 336f, expansion = 1f)
        assertEquals(48f, collapsed.search, 0.001f)
        assertEquals(48f, collapsed.profile, 0.001f)
        assertTrue(collapsed.brand > 0f)
        assertEquals(48f, expanded.profile, 0.001f)
        assertEquals(8f, expanded.gap, 0.001f)
        assertEquals(280f, expanded.search, 0.001f)
        assertEquals(0f, expanded.brand, 0.001f)
    }

    @Test fun mainNavigationHasExactlyTheRequestedFourTabs() {
        assertEquals(listOf("Home", "Liked", "Playlist", "Library"), appTabDestinations.map { it.label })
        assertFalse(appTabDestinations.contains(Destination.Settings))
    }

    @Test fun headerSlotsNeverOverflowAcrossWindowWidthsOrAnimationProgress() {
        for (width in 48..600 step 7) {
            for (step in 0..20) {
                val progress = step / 20f
                val slots = topBarSlotWidths(width.toFloat(), progress)
                assertTrue(slots.brand >= 0f)
                assertTrue(slots.profile >= 0f)
                assertTrue(slots.gap >= 0f)
                assertTrue(slots.search >= 0f)
                assertEquals(width.toFloat(), slots.brand + slots.profile + slots.gap + slots.search, 0.001f)
            }
        }
    }
}

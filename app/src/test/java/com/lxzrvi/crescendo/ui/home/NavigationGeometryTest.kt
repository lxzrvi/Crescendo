package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationGeometryTest {
    @Test
    fun tabsKeepTheirWidthWhileTheDockSlidesInOnTheRight() {
        for (width in listOf(320f, 360f, 420f, 600f)) {
            val base = navigationGeometry(width, 0f, 0f, true, false)
            for (compact in listOf(0.25f, 0.7f, 1f)) {
                val g = navigationGeometry(width, compact, 0f, true, false)
                assertEquals(base.navWidth, g.navWidth, 0.001f)
                assertEquals(g.navStart + g.navWidth + g.gap, g.searchStart, 0.001f)
                assertTrue(g.navStart <= base.navStart + 0.001f)
                assertTrue(g.searchStart + g.searchWidth <= width)
                assertEquals(g.navStart, width - (g.searchStart + g.searchWidth + (g.dockWidth + g.gap) * compact), 0.001f)
            }
        }
    }

    @Test
    fun dockIsRightOfSearchWhenFullyDocked() {
        for (width in listOf(320f, 360f, 480f, 600f)) {
            val g = navigationGeometry(width, 1f, 0f, true, false)
            assertEquals(g.searchStart + g.searchWidth + g.gap, g.miniStart, 0.001f)
            assertEquals(g.dockWidth, g.miniWidth, 0.001f)
            assertTrue(g.miniStart + g.miniWidth <= width - g.edge + 0.001f)
            assertEquals(g.navStart, width - (g.miniStart + g.miniWidth), 0.001f)
        }
    }

    @Test
    fun veryNarrowWindowKeepsTheMiniAboveAndFourTabTargetsUsable() {
        assertFalse(navigationCanDock(260f))
        val g = navigationGeometry(260f, 1f, 0f, true, false)
        assertEquals(g.edge, g.miniStart, 0.001f)
        assertEquals(260f - 2f * g.edge, g.miniWidth, 0.001f)
        assertTrue(g.navWidth / 4f >= 36f)
    }

    @Test
    fun keyboardSearchExpandsBetweenTabsAndTheDock() {
        for (width in listOf(320f, 360f, 480f)) {
            val g = navigationGeometry(width, 1f, 1f, true, true)
            assertEquals(g.navStart + g.navWidth + g.gap, g.searchStart, 0.001f)
            assertEquals(g.searchStart + g.searchWidth + g.gap, g.miniStart, 0.001f)
            assertEquals(width - g.edge, g.miniStart + g.miniWidth, 0.01f)
        }
    }

    @Test
    fun narrowKeyboardUsesItsOwnRowAndKeepsSearchUsable() {
        assertTrue(navigationCanKeyboardDock(260f))
        val g = navigationGeometry(260f, 1f, 1f, true, true)
        assertEquals(g.edge, g.searchStart, 0.001f)
        assertTrue(g.searchWidth >= 120f)
        assertEquals(g.searchStart + g.searchWidth + g.gap, g.miniStart, 0.001f)
        assertEquals(260f - g.edge, g.miniStart + g.miniWidth, 0.001f)

        assertFalse(navigationCanKeyboardDock(180f))
        val tiny = navigationGeometry(180f, 1f, 1f, true, true)
        assertEquals(tiny.edge, tiny.searchStart, 0.001f)
        assertEquals(180f - 2f * tiny.edge, tiny.searchWidth, 0.001f)
        assertEquals(tiny.edge, tiny.miniStart, 0.001f)
        assertEquals(tiny.searchWidth, tiny.miniWidth, 0.001f) // Player stays above Search.
    }

    @Test
    fun geometryNeverExtendsPastTheWindowDuringTransitions() {
        for (width in listOf(100f, 180f, 220f, 260f, 320f, 360f, 600f)) {
            for (ime in listOf(false, true)) for (morph in listOf(0f, 0.5f, 1f)) {
                for (compact in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
                    val g = navigationGeometry(width, compact, morph, true, ime)
                    assertTrue(g.searchStart >= -0.001f)
                    assertTrue(g.searchStart + g.searchWidth <= width + 0.001f)
                    assertTrue(g.miniStart >= -0.001f)
                    assertTrue(g.miniStart + g.miniWidth <= width + 0.001f)
                }
            }
        }
    }

    @Test
    fun absentPlayerDoesNotReserveDockSpace() {
        val g = navigationGeometry(360f, 1f, 0f, false, false)
        assertEquals(g.navStart + g.navWidth + g.gap, g.searchStart, 0.001f)
        assertEquals(g.navStart, 360f - (g.searchStart + g.searchWidth), 0.001f)
    }
}

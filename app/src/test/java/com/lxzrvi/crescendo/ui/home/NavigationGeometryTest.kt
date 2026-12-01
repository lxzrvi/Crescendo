package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationGeometryTest {
    @Test fun tabsGetACompactPillWithoutShrinkingSearchOrTheMiniPlayer() {
        for (width in listOf(320f, 360f, 420f)) {
            val geometry = navigationGeometry(width, 1f, 0f, true, false)
            assertEquals(64f, geometry.barHeight, 0.001f)
            assertEquals(geometry.barHeight, geometry.searchWidth, 0.001f)
            assertTrue(geometry.miniWidth >= geometry.barHeight)
            assertTrue(navigationPillHeight(geometry.navWidth) < (geometry.navWidth - 8f) / 4f)
            assertTrue(navigationPillHeight(geometry.navWidth) <= 40f)
        }
    }

    @Test fun tabsKeepWidthWhileTheDockSlidesBetweenTabsAndSearch() {
        for (width in listOf(320f, 360f, 420f, 600f)) {
            val base = navigationGeometry(width, 0f, 0f, true, false)
            for (compact in listOf(0.25f, 0.7f, 1f)) {
                val g = navigationGeometry(width, compact, 0f, true, false)
                assertEquals(base.navWidth, g.navWidth, 0.001f)
                assertEquals(g.navStart + g.navWidth + g.gap + (g.dockWidth + g.gap) * compact,
                    g.searchStart, 0.001f)
                assertTrue(g.navStart <= base.navStart + 0.001f)
                assertTrue(g.searchStart + g.searchWidth <= width)
                assertEquals(g.navStart, width - (g.searchStart + g.searchWidth), 0.001f)
            }
        }
    }

    @Test fun fullyDockedPlayerIsBetweenTabsAndSearch() {
        for (width in listOf(320f, 360f, 480f, 600f)) {
            val g = navigationGeometry(width, 1f, 0f, true, false)
            assertEquals(g.navStart + g.navWidth + g.gap, g.miniStart, 0.001f)
            assertEquals(g.miniStart + g.miniWidth + g.gap, g.searchStart, 0.001f)
            assertEquals(g.dockWidth, g.miniWidth, 0.001f)
            assertEquals(g.navStart, width - (g.searchStart + g.searchWidth), 0.001f)
        }
    }

    @Test fun veryNarrowWindowKeepsTheMiniAboveAndFourTabTargetsUsable() {
        assertFalse(navigationCanDock(260f))
        val g = navigationGeometry(260f, 1f, 0f, true, false)
        assertEquals(g.edge, g.miniStart, 0.001f)
        assertEquals(260f - 2f * g.edge, g.miniWidth, 0.001f)
        assertTrue(g.navWidth / 4f >= 36f)
    }

    @Test fun keyboardSearchKeepsPlayerImmediatelyBeforeSearch() {
        for (width in listOf(320f, 360f, 480f)) {
            val g = navigationGeometry(width, 1f, 1f, true, true)
            assertEquals(g.navStart + g.navWidth + g.gap, g.miniStart, 0.001f)
            assertEquals(g.miniStart + g.miniWidth + g.gap, g.searchStart, 0.001f)
            assertEquals(width - g.edge, g.searchStart + g.searchWidth, 0.01f)
        }
    }

    @Test fun narrowKeyboardUsesItsOwnRowAndKeepsSearchUsable() {
        assertTrue(navigationCanKeyboardDock(260f))
        val g = navigationGeometry(260f, 1f, 1f, true, true)
        assertEquals(g.edge, g.miniStart, 0.001f)
        assertEquals(g.miniStart + g.miniWidth + g.gap, g.searchStart, 0.001f)
        assertTrue(g.searchWidth >= 120f)
        assertEquals(260f - g.edge, g.searchStart + g.searchWidth, 0.001f)

        assertFalse(navigationCanKeyboardDock(180f))
        val tiny = navigationGeometry(180f, 1f, 1f, true, true)
        assertEquals(tiny.edge, tiny.searchStart, 0.001f)
        assertEquals(180f - 2f * tiny.edge, tiny.searchWidth, 0.001f)
        assertEquals(tiny.edge, tiny.miniStart, 0.001f)
        assertEquals(tiny.searchWidth, tiny.miniWidth, 0.001f)
    }

    @Test fun geometryNeverExtendsPastTheWindowDuringTransitions() {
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

    @Test fun absentPlayerDoesNotReserveDockSpace() {
        val g = navigationGeometry(360f, 1f, 0f, false, false)
        assertEquals(g.navStart + g.navWidth + g.gap, g.searchStart, 0.001f)
        assertEquals(g.navStart, 360f - (g.searchStart + g.searchWidth), 0.001f)
    }
}

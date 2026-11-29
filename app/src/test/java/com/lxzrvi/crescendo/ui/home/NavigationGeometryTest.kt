package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationGeometryTest {
    @Test
    fun barAndSearchStayAdjacentAndCenteredAtManyWidths() {
        for (width in listOf(260f, 320f, 360f, 420f, 600f)) {
            for (compact in listOf(0f, 0.25f, 0.7f, 1f)) {
                for (hasMini in listOf(false, true)) {
                    val g = navigationGeometry(width, compact, 0f, hasMini, false)
                    val space = if (hasMini) (g.dockWidth + g.gap) * compact else 0f
                    assertEquals(g.navStart + g.navWidth + g.gap + space, g.searchStart, 0.001f)
                    assertEquals(g.navStart, width - (g.searchStart + g.searchWidth), 0.001f)
                    assertTrue(g.navWidth >= 0f && g.searchStart + g.searchWidth <= width)
                }
            }
        }
    }

    @Test
    fun dockBecomesCircularWhenTightAndWiderWhenThereIsRoom() {
        val narrow = navigationGeometry(320f, 1f, 0f, true, false)
        val wide = navigationGeometry(480f, 1f, 0f, true, false)
        assertEquals(narrow.barHeight, narrow.dockWidth, 0.001f)
        assertTrue(wide.dockWidth > wide.barHeight)
        assertEquals(narrow.navStart + narrow.navWidth + narrow.gap, narrow.miniStart, 0.001f)
        assertEquals(narrow.miniStart + narrow.miniWidth + narrow.gap, narrow.searchStart, 0.001f)
    }

    @Test
    fun keyboardSearchAndDockStayTogetherAboveTheIme() {
        val g = navigationGeometry(360f, 1f, 1f, true, true)
        assertEquals(g.edge, g.miniStart, 0.001f)
        assertEquals(g.miniStart + g.miniWidth + g.gap, g.searchStart, 0.001f)
        assertEquals(360f - g.edge, g.searchStart + g.searchWidth, 0.001f)
    }
}

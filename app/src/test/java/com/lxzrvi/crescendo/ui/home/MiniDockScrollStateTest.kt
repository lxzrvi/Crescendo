package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MiniDockScrollStateTest {
    @Test fun jitterAndDirectionChangesDoNotMakeDockFlicker() {
        val state = MiniDockScrollState(70f, 42f, 120f, 80f)
        assertFalse(state.onScroll(-30f, true, 130f))
        assertTrue(state.onScroll(-41f, true, 140f))
        assertTrue(state.onScroll(12f, false, 0f))
        assertTrue(state.onScroll(-1f, false, 0f)) // changes direction, reset upward distance
        assertTrue(state.onScroll(41f, false, 0f))
        assertFalse(state.onScroll(2f, false, 0f))
    }

    @Test fun reachingTopOrChangingPageResetsTheDock() {
        val state = MiniDockScrollState(70f, 42f, 120f, 80f)
        assertTrue(state.onScroll(-80f, false, 0f))
        assertFalse(state.onScroll(1f, true, 20f))
        assertTrue(state.onScroll(-80f, false, 0f))
        state.reset()
        assertFalse(state.docked)
    }
}

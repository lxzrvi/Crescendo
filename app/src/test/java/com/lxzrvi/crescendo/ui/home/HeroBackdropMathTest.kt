package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroBackdropMathTest {
    @Test fun fadesToTransparentAtEveryEdgeAndNeverReturnsAfterFading() {
        for (column in 0..100) {
            val x = column / 100f
            assertEquals(1f, heroBackdropAlpha(x, 0f), 0.0001f)
            assertEquals(0f, heroBackdropAlpha(x, 1f), 0.0001f)
            var previous = 1f
            for (row in 0..1000) {
                val alpha = heroBackdropAlpha(x, row / 1000f)
                assertTrue(alpha in 0f..1f)
                assertTrue(alpha <= previous + 0.0001f)
                previous = alpha
            }
        }
    }

    @Test fun fieldVariesSmoothlyAcrossOldStripBoundaries() {
        for (strip in 1..11) for (row in 500..950 step 10) {
            val x = strip / 12f
            val before = heroBackdropAlpha(x - 0.0001f, row / 1000f)
            val after = heroBackdropAlpha(x + 0.0001f, row / 1000f)
            assertTrue(kotlin.math.abs(before - after) < 0.01f)
        }
    }
}

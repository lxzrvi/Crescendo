package com.lxzrvi.crescendo.ui.theme

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccentContrastTest {
    @Test fun usesWhicheverOfBlackOrWhiteHasTheHigherContrast() {
        assertFalse(useDarkTextOnAccent(0f))
        assertFalse(useDarkTextOnAccent(0.17f))
        assertTrue(useDarkTextOnAccent(0.20f))
        assertTrue(useDarkTextOnAccent(1f))
    }
}

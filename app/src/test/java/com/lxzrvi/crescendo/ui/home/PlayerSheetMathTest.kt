package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerSheetMathTest {
    @Test fun bothDragDirectionsUseOneClampedProgress() {
        val open = sheetProgressAfterDrag(0f, 200f, 800)
        assertEquals(0.25f, open, 0.0001f)
        assertEquals(0.125f, sheetProgressAfterDrag(open, -100f, 800), 0.0001f)
        assertEquals(1f, sheetProgressAfterDrag(0.9f, 800f, 800), 0.0001f)
        assertEquals(0f, sheetProgressAfterDrag(0.1f, -800f, 800), 0.0001f)
    }

    @Test fun predictiveBackStartsAtTheExistingPositionAndCanReturnToIt() {
        assertEquals(0.8f, sheetBackPreview(0.8f, 0f), 0.0001f)
        assertEquals(0.4f, sheetBackPreview(0.8f, 0.5f), 0.0001f)
        assertEquals(0f, sheetBackPreview(0.8f, 1f), 0.0001f)
    }

    @Test fun statusEffectIsAbsentAtTopAndFadesInMonotonically() {
        assertEquals(0f, statusScrollStrength(0, 0, 100f), 0.0001f)
        assertEquals(0.5f, statusScrollStrength(0, 50, 100f), 0.0001f)
        assertEquals(1f, statusScrollStrength(0, 100, 100f), 0.0001f)
        assertEquals(1f, statusScrollStrength(1, 0, 100f), 0.0001f)
    }
}

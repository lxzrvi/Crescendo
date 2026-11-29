package com.lxzrvi.crescendo.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverColorsTest {
    private val red = 0xffda2929.toInt()
    private val darkerRed = 0xffc32325.toInt()
    private val blue = 0xff2869db.toInt()
    private val black = 0xff101010.toInt()

    @Test
    fun twoProminentDifferentColorsBeatNearDuplicateShades() {
        val picked = selectProminentCoverColors(listOf(
            CoverColorCandidate(black, 900),
            CoverColorCandidate(red, 650),
            CoverColorCandidate(darkerRed, 450),
            CoverColorCandidate(blue, 220),
        ))
        assertEquals(2, picked.size)
        assertTrue(picked.contains(red))
        assertTrue(picked.contains(blue))
    }

    @Test
    fun tinyFlecksDoNotOverrideProminentShades() {
        val picked = selectProminentCoverColors(listOf(
            CoverColorCandidate(red, 1000),
            CoverColorCandidate(darkerRed, 700),
            CoverColorCandidate(blue, 1),
        ))
        assertEquals(listOf(red, darkerRed), picked)
    }

    @Test
    fun expandedPaletteKeepsSeveralRealProminentColorsButRejectsTinyFlecks() {
        val green = 0xff25a45c.toInt()
        val yellow = 0xffdfb82a.toInt()
        val fleck = 0xffe02bdc.toInt()
        val picked = selectProminentCoverColors(listOf(
            CoverColorCandidate(red, 500), CoverColorCandidate(blue, 400),
            CoverColorCandidate(green, 300), CoverColorCandidate(yellow, 250),
            CoverColorCandidate(fleck, 1),
        ), maxColors = 5)
        assertTrue(picked.size >= 4)
        assertTrue(picked.containsAll(listOf(red, blue, green, yellow)))
        assertTrue(!picked.contains(fleck))
        assertEquals(1, selectProminentCoverColors(listOf(CoverColorCandidate(red, 5),
            CoverColorCandidate(blue, 5)), maxColors = 1).size)
    }

    @Test
    fun missingAndMonochromeCoversStaySafe() {
        assertTrue(selectProminentCoverColors(emptyList()).isEmpty())
        assertEquals(listOf(red), selectProminentCoverColors(listOf(CoverColorCandidate(red, 200))))
        assertTrue(selectProminentCoverColors(listOf(CoverColorCandidate(red, 0))).isEmpty())
    }
}

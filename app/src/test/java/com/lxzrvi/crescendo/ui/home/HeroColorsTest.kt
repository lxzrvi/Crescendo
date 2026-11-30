package com.lxzrvi.crescendo.ui.home

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroColorsTest {
    @Test
    fun everyPaletteFieldFollowsTheSameContinuousWrappedPosition() {
        val black = 0xff000000.toInt()
        val white = 0xffffffff.toInt()
        val gray = 0xff808080.toInt()
        val start = HeroColors(black, black, black, black, black, black, black)
        val end = HeroColors(white, white, white, white, white, white, white)
        val middle = HeroColors(gray, gray, gray, gray, gray, gray, gray)
        assertEquals(start, heroPaletteAt(0f, listOf(start, end)))
        assertEquals(middle, heroPaletteAt(0.5f, listOf(start, end)))
        assertEquals(end, heroPaletteAt(1f, listOf(start, end)))
        assertEquals(middle, heroPaletteAt(-0.5f, listOf(start, end)))
        assertEquals(start, heroPaletteAt(2f, listOf(start, end)))
    }

    @Test
    fun wordmarkAndDefaultTextRemainReadableForVariedArtInBothThemes() {
        val random = Random(2026)
        val white = 0xffffffff.toInt()
        val black = 0xff000000.toInt()
        repeat(2000) {
            val swatches = List(5) { (0xff000000L or random.nextInt(0x1000000).toLong()).toInt() }
            val edge = (0xff000000L or random.nextInt(0x1000000).toLong()).toInt()
            listOf(true, false).forEach { dark ->
                val palette = heroColors(swatches, edge, swatches.first(), dark)
                listOf(palette.main, palette.second, palette.third, palette.fourth, palette.fifth, palette.lower).forEach { background ->
                    assertTrue("wordmark contrast", colorContrast(palette.title, background) >= 4.5)
                    assertTrue("default text contrast", colorContrast(if (dark) white else black, background) >= 4.5)
                }
                // A transition can temporarily combine the old title and new palette;
                // this conservative bound protects every such intermediate cover.
                val worstCase = if (dark) 0xff484848.toInt() else 0xffe5e5e5.toInt()
                assertTrue("transition contrast", colorContrast(palette.title, worstCase) >= 4.5)
            }
        }
    }

    @Test
    fun changingArtworkChangesTheTintedWordmark() {
        val red = 0xffc92732.toInt()
        val blue = 0xff254bd9.toInt()
        assertNotEquals(heroColors(listOf(red), null, red, true).title,
            heroColors(listOf(blue), null, blue, true).title)
        assertNotEquals(heroColors(listOf(red), null, red, false).title,
            heroColors(listOf(blue), null, blue, false).title)
    }
    @Test
    fun colorfulCoversProduceVisiblyTintedRatherThanNearlyGrayTitles() {
        fun spread(color: Int): Int {
            val channels = listOf((color ushr 16) and 255, (color ushr 8) and 255, color and 255)
            return channels.max() - channels.min()
        }
        for (dark in listOf(true, false)) for (color in listOf(0xffc92732.toInt(), 0xff254bd9.toInt())) {
            assertTrue("wordmark must retain a visible hue", spread(heroColors(listOf(color), null, color, dark).title) >= 40)
        }
    }
}

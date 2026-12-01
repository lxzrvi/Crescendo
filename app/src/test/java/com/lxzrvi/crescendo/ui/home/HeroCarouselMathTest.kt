package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroCarouselMathTest {
    @Test
    fun featuredSetAndAutomaticIntervalMatchTheRequestedCarousel() {
        assertEquals(6, HERO_MAX_CARDS)
        assertEquals(60_000L, HERO_AUTO_ADVANCE_MS)
    }

    @Test
    fun onlyTheFrontCardIsVisibleAtRestAndIndicesWrapBothWays() {
        for (position in -12..12) {
            val selected = carouselIndex(position.toFloat(), 6)
            for (index in 0 until 6) {
                val motion = carouselCardMotion(index, position.toFloat(), 6)
                if (index == selected) assertEquals(1f, motion.alpha, 0.0001f)
                else assertEquals(0f, motion.alpha, 0.0001f)
            }
        }
        assertEquals(5, carouselIndex(-1f, 6))
        assertEquals(0, carouselIndex(6f, 6))
        assertEquals(0, carouselIndex(0f, 0))
    }

    @Test
    fun turningCrossfadesNeighborsAndIsContinuousAcrossTheWrap() {
        val outgoing = carouselCardMotion(0, 0.5f, 6)
        val incoming = carouselCardMotion(1, 0.5f, 6)
        val rear = carouselCardMotion(3, 0.5f, 6)
        assertTrue(outgoing.alpha > 0.75f && incoming.alpha > 0.75f)
        assertTrue(rear.alpha < outgoing.alpha)
        assertTrue("Back cards stay visible while turning", rear.alpha > 0.15f)
        assertEquals(carouselCardMotion(0, -0.2f, 6).angleRadians,
            carouselCardMotion(0, 5.8f, 6).angleRadians, 0.0001f)
        assertEquals(1f, carouselCardMotion(0, 0f, 1).alpha, 0.0001f)
    }

    @Test
    fun frontOpacityIsMonotonicAndRearFacesFadeToZeroAtRest() {
        for (count in 2..6) {
            var previous = 1f
            for (step in 0..100) {
                val value = carouselCardMotion(0, step / 100f, count).alpha
                assertTrue("count=$count step=$step", value <= previous + 0.0001f)
                previous = value
            }
            assertTrue(carouselCardMotion(0, 0.5f, count).alpha > 0.75f)
            assertTrue(carouselCardMotion(1, 0.5f, count).alpha > 0.75f)
        }
        assertEquals(0f, carouselCardMotion(3, 0.001f, 6).alpha, 0.001f)
        assertEquals(0f, carouselCardMotion(3, -0.001f, 6).alpha, 0.001f)
    }
    @Test
    fun noAlphaJumpAtTheHalfSlotOrWhenReversingDirection() {
        for (count in 2..6) for (index in 0 until count) {
            val before = carouselCardMotion(index, 0.5f - 0.0001f, count).alpha
            val after = carouselCardMotion(index, 0.5f + 0.0001f, count).alpha
            assertTrue("count=$count index=$index: $before -> $after", kotlin.math.abs(before - after) < 0.01f)
        }
    }

    @Test
    fun progressEndpointsAndSeekAgreeInLtrAndRtl() {
        val width = 120f
        val thumb = 14f
        for (rtl in listOf(false, true)) {
            val first = heroThumbStart(0f, 6, width, thumb, 0, rtl)
            val last = heroThumbStart(5f, 6, width, thumb, 0, rtl)
            assertEquals(if (rtl) width - thumb else 0f, first, 0.001f)
            assertEquals(if (rtl) 0f else width - thumb, last, 0.001f)
            assertEquals(0f, heroTrackFraction(first + thumb / 2f, width, thumb, rtl), 0.001f)
            assertEquals(1f, heroTrackFraction(last + thumb / 2f, width, thumb, rtl), 0.001f)
            assertEquals(heroThumbStart(6f, 6, width, thumb, 0, rtl),
                heroThumbStart(5.9999f, 6, width, thumb, -1, rtl), 0.01f)
        }
    }
}

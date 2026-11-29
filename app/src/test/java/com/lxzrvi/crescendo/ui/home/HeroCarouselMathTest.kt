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
    fun turningRevealsNeighborsWithDepthAndIsContinuousAcrossTheWrap() {
        val outgoing = carouselCardMotion(0, 0.5f, 6)
        val incoming = carouselCardMotion(1, 0.5f, 6)
        val rear = carouselCardMotion(3, 0.5f, 6)
        assertTrue(outgoing.alpha > 0.7f && incoming.alpha > 0.7f)
        assertTrue(rear.alpha < outgoing.alpha)
        assertTrue("A flipped rear face should remain visible during the turn", rear.alpha > 0.2f)
        assertEquals(carouselCardMotion(0, -0.2f, 6).angleRadians,
            carouselCardMotion(0, 5.8f, 6).angleRadians, 0.0001f)
        assertEquals(1f, carouselCardMotion(0, 0f, 1).alpha, 0.0001f)
    }

    @Test
    fun smallLibrariesKeepBothTurningCoversVisibleAndHideTheRearSeam() {
        for (count in 2..4) {
            assertTrue(carouselCardMotion(0, 0.5f, count).alpha > 0.75f)
            assertTrue(carouselCardMotion(1, 0.5f, count).alpha > 0.75f)
        }
        assertEquals(0f, carouselCardMotion(3, 0.001f, 6).alpha, 0.0001f)
        assertEquals(0f, carouselCardMotion(3, -0.001f, 6).alpha, 0.0001f)
    }
}

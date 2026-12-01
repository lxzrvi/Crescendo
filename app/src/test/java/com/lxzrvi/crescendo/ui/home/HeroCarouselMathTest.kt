package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class HeroCarouselMathTest {
    @Test fun continuousRotationHasASlowDefaultSpeed() {
        assertEquals(6, HERO_MAX_CARDS)
        assertEquals(0.10f, HERO_DEFAULT_SLOTS_PER_SECOND, 0.0001f)
        assertEquals(HERO_DEFAULT_SLOTS_PER_SECOND,
            carouselRelaxVelocity(HERO_DEFAULT_SLOTS_PER_SECOND, 0.05f), 0.0001f)
    }

    @Test fun velocityRelaxesSmoothlyAfterEitherDragDirectionOrScrolling() {
        var fast = 2f
        var backwards = -2f
        repeat(120) {
            val nextFast = carouselRelaxVelocity(fast, 0.05f)
            val nextBack = carouselRelaxVelocity(backwards, 0.05f)
            assertTrue(nextFast <= fast && nextFast >= HERO_DEFAULT_SLOTS_PER_SECOND)
            assertTrue(nextBack >= backwards && nextBack <= HERO_DEFAULT_SLOTS_PER_SECOND)
            fast = nextFast
            backwards = nextBack
        }
        assertEquals(HERO_DEFAULT_SLOTS_PER_SECOND, fast, 0.001f)
        assertEquals(HERO_DEFAULT_SLOTS_PER_SECOND, backwards, 0.001f)
        assertEquals(carouselRelaxVelocity(carouselRelaxVelocity(2f, 0.05f), 0.05f),
            carouselRelaxVelocity(2f, 0.10f), 0.0001f)
    }

    @Test fun sideAndRearCardsStayVisibleButFadedAndIndicesWrapBothWays() {
        for (position in -12..12) {
            val selected = carouselIndex(position.toFloat(), 6)
            for (index in 0 until 6) {
                val motion = carouselCardMotion(index, position.toFloat(), 6)
                if (index == selected) assertEquals(1f, motion.alpha, 0.0001f)
                else assertTrue(motion.alpha > 0f && motion.alpha < 1f)
            }
        }
        assertTrue(carouselCardMotion(1, 0f, 6).alpha > carouselCardMotion(3, 0f, 6).alpha)
        assertEquals(5, carouselIndex(-1f, 6))
        assertEquals(0, carouselIndex(6f, 6))
        assertEquals(0, carouselIndex(0f, 0))
    }

    @Test fun turningCrossfadesNeighborsAndIsContinuousAcrossTheWrap() {
        val outgoing = carouselCardMotion(0, 0.5f, 6)
        val incoming = carouselCardMotion(1, 0.5f, 6)
        val rear = carouselCardMotion(3, 0.5f, 6)
        assertTrue(outgoing.alpha > 0.75f && incoming.alpha > 0.75f)
        assertTrue(rear.alpha < outgoing.alpha && rear.alpha > 0f)
        assertEquals(carouselCardMotion(0, -0.2f, 6).angleRadians,
            carouselCardMotion(0, 5.8f, 6).angleRadians, 0.0001f)
        assertEquals(1f, carouselCardMotion(0, 0f, 1).alpha, 0.0001f)
    }

    @Test fun noAlphaJumpAtHalfSlotOrWhenReversingDirection() {
        for (count in 2..6) for (index in 0 until count) {
            val before = carouselCardMotion(index, 0.5f - 0.0001f, count).alpha
            val after = carouselCardMotion(index, 0.5f + 0.0001f, count).alpha
            assertTrue("count=$count index=$index: $before -> $after", abs(before - after) < 0.01f)
        }
    }

    @Test fun progressEndpointsAndSeekAgreeInLtrAndRtl() {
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

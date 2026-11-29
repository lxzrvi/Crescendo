package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GooGeometryTest {
    private fun circle(x: Float, y: Float, radius: Float, join: Float = 0f) =
        GooPrimitive(x, y, radius, radius, radius, join)

    @Test
    fun smoothUnionCreatesARealNeckWithoutFillingDistantSpace() {
        val nodes = listOf(circle(40f, 50f, 15f), circle(77f, 50f, 15f, 36f))
        assertTrue(gooDistance(nodes, 58.5f, 50f) < 0f)
        assertTrue(gooDistance(nodes, 58.5f, 5f) > 0f)
        assertEquals(-1f, gooSmoothMin(-1f, 8f, 0f), 0.0001f)
        assertTrue(gooSmoothMin(0f, 0f, 20f) < 0f)
    }

    @Test
    fun marchingSquaresTracesConnectedAndDisconnectedClosedContours() {
        val first = circle(40f, 50f, 15f)
        val connected = gooContours(120f, 100f, 2f, listOf(first, circle(77f, 50f, 15f, 36f)))
        val detached = gooContours(120f, 100f, 2f, listOf(first, circle(90f, 50f, 15f)))
        assertEquals(1, connected.size)
        assertEquals(2, detached.size)
        assertTrue(connected.single().size > 20)
        assertTrue((connected + detached).flatten().all { it.x.isFinite() && it.y.isFinite() })
    }

    @Test
    fun navigationAndSearchShareOneConnectedContour() {
        val bar = GooPrimitive(135f, 40f, 123f, 28f, 28f, 0f)
        val search = GooPrimitive(292f, 40f, 28f, 28f, 28f, 38f)
        assertTrue(gooDistance(listOf(bar, search), 261f, 40f) < 0f)
        assertEquals(1, gooContours(332f, 80f, 2.5f, listOf(bar, search)).size)
    }

    @Test
    fun fullyOpenedProfileKeepsItsCenterClearInsteadOfAddingABackgroundShape() {
        val nodes = listOf(circle(116f, 34f, 26f), circle(54f, 34f, 25f, 32f),
            circle(54f, 96f, 25f, 32f), circle(116f, 96f, 25f, 32f))
        assertTrue(gooDistance(nodes, 85f, 65f) > 0f)
        assertEquals(2, gooContours(150f, 150f, 2.2f, nodes).size)
    }

    @Test
    fun profileContourSurvivesEveryStageOfTheStaggeredMorph() {
        for (step in 0..20) {
            val p = step / 20f
            val nodes = mutableListOf(circle(116f, 34f, 24f + 2f * p))
            listOf(Triple(-62f, 0f, p), Triple(-62f, 62f, (p - 0.15f).coerceAtLeast(0f)),
                Triple(0f, 62f, (p - 0.30f).coerceAtLeast(0f))).forEach { (x, y, amount) ->
                if (amount > 0f) nodes.add(circle(116f + x * amount, 34f + y * amount,
                    25f * amount, 32f * amount))
            }
            assertFalse("missing contour at $p", gooContours(150f, 150f, 2.2f, nodes).isEmpty())
        }
    }
}

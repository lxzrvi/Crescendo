package com.lxzrvi.crescendo.ui.home

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt

internal const val HERO_MAX_CARDS = 6
internal const val HERO_AUTO_ADVANCE_MS = 60_000L

internal data class CarouselCardMotion(val angleRadians: Float, val depth: Float, val alpha: Float)

internal fun carouselIndex(position: Float, count: Int): Int {
    if (count <= 0) return 0
    val index = position.roundToInt() % count
    return if (index < 0) index + count else index
}

/** Cylinder slots wrap continuously in either direction, including at the last card. */
internal fun carouselCardMotion(index: Int, position: Float, count: Int): CarouselCardMotion {
    if (count <= 1) return CarouselCardMotion(0f, 1f, 1f)
    var relative = (index - position) % count
    if (relative < -count / 2f) relative += count
    if (relative > count / 2f) relative -= count
    val angle = relative * (2f * PI.toFloat() / count)
    val depth = ((cos(angle) + 1f) / 2f).coerceIn(0f, 1f)
    val betweenSlots = abs(position - position.roundToInt())
    val movingReveal = (betweenSlots * 4f).coerceIn(0f, 1f)
    val closestCard = abs(relative) <= 0.5f
    // At rest every side/rear card is exactly transparent; as the cylinder turns,
    // depth makes the other real covers emerge smoothly behind the front cover.
    val alpha = (0.08f + 0.92f * depth * depth) * if (closestCard) 1f else movingReveal
    return CarouselCardMotion(angle, depth, alpha.coerceIn(0f, 1f))
}

package com.lxzrvi.crescendo.ui.home

import kotlin.math.abs
import kotlin.math.sign

/** Direct until the threshold, then increasingly resistant without a hard stop. */
internal fun rubberBandDistance(distance: Float, freeTravel: Float, limit: Float): Float {
    val free = freeTravel.coerceAtLeast(0f)
    val range = (limit - free).coerceAtLeast(1f)
    val magnitude = abs(distance)
    val extra = (magnitude - free).coerceAtLeast(0f)
    return sign(distance) * (minOf(magnitude, free) + range * (1f - 1f / (1f + extra / range)))
}

/** +1 is next, -1 is previous. Mirrored layouts mirror the finger direction. */
internal fun miniSwipeDirection(distance: Float, threshold: Float, rtl: Boolean): Int {
    if (abs(distance) < threshold.coerceAtLeast(0f) || distance == 0f) return 0
    val physical = if (distance < 0f) 1 else -1
    return if (rtl) -physical else physical
}

/** Lock an entire gesture to its first decisive axis, so opening never skips a track. */
internal enum class SwipeAxis { Undecided, Horizontal, Vertical }

internal fun swipeAxis(x: Float, y: Float): SwipeAxis = when {
    x == 0f && y == 0f -> SwipeAxis.Undecided
    abs(x) > abs(y) -> SwipeAxis.Horizontal
    else -> SwipeAxis.Vertical
}

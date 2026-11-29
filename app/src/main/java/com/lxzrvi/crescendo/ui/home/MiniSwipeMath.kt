package com.lxzrvi.crescendo.ui.home

import kotlin.math.abs

/** +1 is next, -1 is previous. Mirrored layouts mirror the finger direction. */
internal fun miniSwipeDirection(distance: Float, threshold: Float, rtl: Boolean): Int {
    if (abs(distance) < threshold.coerceAtLeast(0f) || distance == 0f) return 0
    val physical = if (distance < 0f) 1 else -1
    return if (rtl) -physical else physical
}

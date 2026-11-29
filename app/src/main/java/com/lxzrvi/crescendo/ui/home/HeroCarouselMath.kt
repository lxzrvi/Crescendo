package com.lxzrvi.crescendo.ui.home

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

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
    // At rest only the front is shown. During a turn the reversed faces must
    // also be visible behind it, not disappear merely because cos(angle) < 0.
    // Fade the exact 180-degree seam to zero before the wrapped angle flips.
    val visibleDepth = ((depth - 0.10f) / 0.90f).coerceIn(0f, 1f)
    val falloff = when {
        count <= 2 -> 0.25f
        count <= 4 -> 0.50f
        else -> 2f
    }
    val seamFade = (abs(sin(angle)) * 4f).coerceIn(0f, 1f)
    val frontAlpha = visibleDepth.pow(falloff)
    val sideAlpha = (movingReveal * seamFade * (0.42f + 0.65f * depth)).coerceIn(0f, 1f)
    // Do not switch formulas abruptly at the half-slot. Both neighbouring
    // cards use the same smooth blend there, including when a swipe reverses.
    val blend = ((abs(relative) - 0.35f) / 0.30f).coerceIn(0f, 1f)
    val smoothBlend = blend * blend * (3f - 2f * blend)
    val alpha = frontAlpha * (1f - smoothBlend) + sideAlpha * smoothBlend
    return CarouselCardMotion(angle, depth, alpha.coerceIn(0f, 1f))
}

/** A drag at either physical end selects the first or last actual slot. */
internal fun heroTrackFraction(x: Float, width: Float, thumb: Float, rtl: Boolean): Float {
    val travel = (width - thumb).coerceAtLeast(1f)
    val logical = ((x - thumb / 2f) / travel).coerceIn(0f, 1f)
    return if (rtl) 1f - logical else logical
}

/** The period extends beyond both ends so the two copies wrap without jumping. */
internal fun heroThumbStart(position: Float, count: Int, width: Float, thumb: Float, copy: Int, rtl: Boolean): Float {
    val travel = (width - thumb).coerceAtLeast(0f)
    if (count <= 1) return if (rtl) travel else 0f
    val wrapped = (position % count + count) % count
    val step = travel / (count - 1)
    val logical = (wrapped + copy * count) * step
    return if (rtl) travel - logical else logical
}

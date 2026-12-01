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

/** Front cards fade smoothly; the rear faces appear only while turning. */
internal fun carouselCardMotion(index: Int, position: Float, count: Int): CarouselCardMotion {
    if (count <= 1) return CarouselCardMotion(0f, 1f, 1f)
    var relative = (index - position) % count
    if (relative < -count / 2f) relative += count
    if (relative > count / 2f) relative -= count
    val angle = relative * (2f * PI.toFloat() / count)
    val depth = ((cos(angle) + 1f) / 2f).coerceIn(0f, 1f)
    val t = ((abs(relative) - 0.30f) / 0.70f).coerceIn(0f, 1f)
    val front = 1f - t * t * (3f - 2f * t)
    val offGrid = abs(position - position.roundToInt()) / 0.10f
    val moving = offGrid.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
    val alpha = maxOf(front, 0.62f * moving * (0.35f + 0.65f * depth))
    return CarouselCardMotion(angle, depth, alpha)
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

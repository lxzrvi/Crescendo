package com.lxzrvi.crescendo.ui.home

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt

internal const val HERO_MAX_CARDS = 6
internal const val HERO_DEFAULT_SLOTS_PER_SECOND = 0.10f

/** Exponential damping approaches the same slow positive speed from either direction. */
internal fun carouselRelaxVelocity(velocity: Float, seconds: Float): Float {
    val current = if (velocity.isFinite()) velocity.coerceIn(-4f, 4f) else HERO_DEFAULT_SLOTS_PER_SECOND
    val t = seconds.coerceIn(0f, 0.25f)
    return HERO_DEFAULT_SLOTS_PER_SECOND + (current - HERO_DEFAULT_SLOTS_PER_SECOND) * exp(-1.65f * t)
}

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
    // Even when nearly still, dim side and rear faces remain visible. The
    // depth component is continuous as either neighboring card reaches front.
    val sideAlpha = 0.08f + 0.42f * depth * depth
    val alpha = front + (1f - front) * sideAlpha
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

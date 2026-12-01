package com.lxzrvi.crescendo.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** One continuous position drives the covers, label, progress and cover-color field. */
internal class HeroCarouselState(private val scope: CoroutineScope) {
    var position by mutableFloatStateOf(0f)
        private set
    var dragging by mutableStateOf(false)
        private set
    private var automatic = false
    private var velocity = HERO_DEFAULT_SLOTS_PER_SECOND
    private var dragVelocity = 0f
    private var lastDragNanos = 0L
    private var settleJob: Job? = null

    /** Freeze the actual artwork while its stationary song menu is visible. */
    fun freeze() {
        settleJob?.cancel()
        settleJob = null
        dragging = false
        velocity = HERO_DEFAULT_SLOTS_PER_SECOND
    }

    fun beginDrag() {
        settleJob?.cancel()
        dragging = true
        dragVelocity = 0f
        lastDragNanos = System.nanoTime()
    }

    private fun moveDrag(newPosition: Float) {
        if (!dragging) return
        val now = System.nanoTime()
        val seconds = ((now - lastDragNanos) / 1_000_000_000f).coerceIn(0.001f, 0.15f)
        val instant = ((newPosition - position) / seconds).coerceIn(-4f, 4f)
        dragVelocity = dragVelocity * 0.55f + instant * 0.45f
        position = newPosition
        lastDragNanos = now
    }

    fun dragBy(slots: Float) = moveDrag(position + slots)

    /** Map the glass track to the nearest unwrapped cylinder turn. */
    fun dragToFraction(fraction: Float, count: Int) {
        if (!dragging || count <= 1) return
        val desired = fraction.coerceIn(0f, 1f) * (count - 1)
        val turns = ((position - desired) / count).roundToInt()
        moveDrag(desired + turns * count)
    }

    fun endDrag() {
        if (!dragging) return
        dragging = false
        // A pause before lifting the finger should not produce a surprising fling.
        val pauseSeconds = (System.nanoTime() - lastDragNanos) / 1_000_000_000f
        velocity = if (pauseSeconds > 0.18f) HERO_DEFAULT_SLOTS_PER_SECOND else dragVelocity
        if (!automatic) settleTo(position.roundToInt().toFloat())
    }

    /** A vertical Home scroll briefly adds energy without changing scroll behavior. */
    fun boostFromScroll(consumedPixels: Float) {
        if (!automatic || dragging || settleJob?.isActive == true) return
        velocity = (maxOf(velocity, HERO_DEFAULT_SLOTS_PER_SECOND) + abs(consumedPixels) * 0.0035f)
            .coerceAtMost(2f)
    }

    fun advance(direction: Int) {
        if (dragging || direction == 0) return
        val target = position.roundToInt() + if (direction > 0) 1 else -1
        settleTo(target.toFloat())
    }

    private fun settleTo(target: Float) {
        settleJob?.cancel()
        settleJob = scope.launch {
            Animatable(position).animateTo(target, CarouselSpring) { position = value }
            velocity = HERO_DEFAULT_SLOTS_PER_SECOND
        }
    }

    /** Smoothly relax finger/scroll momentum to the slow default, without snapping. */
    suspend fun runAutomatic(count: Int) {
        automatic = true
        var previousFrame = 0L
        try {
            while (true) withFrameNanos { frame ->
                if (previousFrame != 0L && !dragging && settleJob?.isActive != true) {
                    // Never jump through many covers when a frame or window is delayed.
                    val seconds = ((frame - previousFrame) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    velocity = carouselRelaxVelocity(velocity, seconds)
                    position += velocity * seconds
                    // Avoid losing fractional precision after exceptionally long sessions.
                    if (count > 1 && abs(position) > 4096f) {
                        position -= (position / count).roundToInt() * count
                    }
                }
                previousFrame = frame
            }
        } finally {
            automatic = false
        }
    }
}

private val CarouselSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 260f)

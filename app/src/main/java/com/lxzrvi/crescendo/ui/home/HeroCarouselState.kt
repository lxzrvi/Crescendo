package com.lxzrvi.crescendo.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Finger movement is direct; only the released cylinder is spring-settled. */
internal class HeroCarouselState(private val scope: CoroutineScope) {
    private val rotation = Animatable(0f)
    private var dragPosition by mutableFloatStateOf(0f)
    var dragging by mutableStateOf(false)
        private set
    var interaction by mutableIntStateOf(0)
        private set
    private var settleJob: Job? = null

    val position: Float get() = if (dragging) dragPosition else rotation.value

    fun beginDrag() {
        val current = position
        settleJob?.cancel()
        dragPosition = current
        dragging = true
        interaction++
    }

    fun dragBy(slots: Float) {
        if (dragging) dragPosition += slots
    }

    /** Map the glass track to the nearest unwrapped cylinder turn. */
    fun dragToFraction(fraction: Float, count: Int) {
        if (!dragging || count <= 1) return
        val desired = fraction.coerceIn(0f, 1f) * count - 0.5f
        val turns = ((dragPosition - desired) / count).roundToInt()
        dragPosition = desired + turns * count
    }

    fun endDrag() {
        if (!dragging) return
        val released = dragPosition
        val generation = ++interaction
        settleJob?.cancel()
        settleJob = scope.launch {
            // Publish the identical position before changing ownership to the spring.
            rotation.snapTo(released)
            if (generation != interaction) return@launch
            dragging = false
            rotation.animateTo(released.roundToInt().toFloat(), CarouselSpring)
        }
    }

    fun advance(direction: Int) {
        if (dragging || direction == 0) return
        interaction++
        settleJob?.cancel()
        val target = rotation.value.roundToInt() + if (direction > 0) 1 else -1
        settleJob = scope.launch { rotation.animateTo(target.toFloat(), CarouselSpring) }
    }

    suspend fun settleIfNeeded() {
        if (!dragging && settleJob?.isActive != true) {
            val nearest = rotation.value.roundToInt().toFloat()
            if (kotlin.math.abs(rotation.value - nearest) > 0.001f) rotation.animateTo(nearest, CarouselSpring)
        }
    }

    suspend fun advanceAutomatically() {
        if (!dragging) rotation.animateTo((rotation.value.roundToInt() + 1).toFloat(), CarouselSpring)
    }
}

private val CarouselSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 240f)

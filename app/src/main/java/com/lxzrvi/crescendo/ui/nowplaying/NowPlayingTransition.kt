package com.lxzrvi.crescendo.ui.nowplaying

import com.styropyr0.prismal.PrismalBackdrop
import dev.chrisbanes.haze.HazeState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * Mini player ⇄ Now Playing as one container transform driven by a single number:
 * 0 = the pill, 1 = full screen. Taps animate it, drags set it directly, so the surface never
 * jumps when a finger takes over a running animation.
 *
 * The mini player reports where its pill and thumbnail are; Now Playing grows out of the pill
 * (clip), carries its content up with it and flies the cover out of the thumbnail.
 */
object NowPlayingSheet {
    val progress = Animatable(0f)

    /** 0..1 while a finger swells the pill; the player starts from the swollen shape, not the resting one. */
    val press = Animatable(0f)

    /** Scale of the pill right now, about its centre ([swellPx] is how much wider a full press makes it). */
    fun swell(swellPx: Float): Float =
        if (pill.width <= 0f) 1f
        else 1f + swellPx / pill.width * press.value * (1f - progress.value.coerceIn(0f, 1f))

    /** A part of the pill, moved along with the swell. */
    fun swollen(r: Rect, swellPx: Float): Rect {
        if (r.isEmpty) return r
        val s = swell(swellPx)
        val c = pill.center
        return Rect(c.x + (r.left - c.x) * s, c.y + (r.top - c.y) * s, c.x + (r.right - c.x) * s, c.y + (r.bottom - c.y) * s)
    }

    /** Bounds of the mini player pill and of its thumbnail, in root coordinates. */
    var pill by mutableStateOf(Rect.Zero)
    var thumb by mutableStateOf(Rect.Zero)

    /** Where the mini player's two text lines are, and their colours, so they can travel too. */
    var title by mutableStateOf(Rect.Zero)
    var artist by mutableStateOf(Rect.Zero)
    var titleColor by mutableStateOf(Color.White)
    var artistColor by mutableStateOf(Color.White)

    /** The pill's own fill and button places, so the growing shape can start as an exact copy of it. */
    var surface by mutableStateOf(Color(0xFF232323))
    /** Hairline colour taken from the playing cover. */
    var accent by mutableStateOf(Color.White)
    /** What the pill's glass is made of; the growing shape keeps blurring with it. */
    val haze = HazeState()
    /** The open player itself, for cards that float over it from outside. */
    val playerHaze = HazeState()
    /** The live layer the pill's glass samples; the growing shape keeps sampling it. */
    var liquid by mutableStateOf<PrismalBackdrop?>(null)
    var glass by mutableStateOf(Color(0x99232323))
    var backdrop by mutableStateOf(Color.Black)
    var playRect by mutableStateOf(Rect.Zero)
    var nextRect by mutableStateOf(Rect.Zero)

    /** A finger is on the pill: compose the player now so the first drag frame is already smooth. */
    var armed by mutableStateOf(false)

    /** True while the surface is meant to be open (arms predictive back). */
    var target by mutableStateOf(false)
        private set

    private val openState = derivedStateOf { armed || target || progress.value > .001f }
    val open: Boolean get() = openState.value

    /** Finger-follow. */
    suspend fun drag(p: Float) = progress.snapTo(p.coerceIn(0f, 1f))

    /** [velocity] is in progress units per second. */
    suspend fun expand(velocity: Float = 0f) {
        target = true
        progress.animateTo(1f, spring(dampingRatio = .88f, stiffness = 320f, visibilityThreshold = .001f), velocity)
    }

    suspend fun collapse(velocity: Float = 0f) {
        target = false
        progress.animateTo(0f, spring(dampingRatio = 1f, stiffness = 340f, visibilityThreshold = .001f), velocity)
    }

    /** Release after swiping the pill up. [velocityY] is px/s (negative = upwards). */
    suspend fun settle(velocityY: Float, travelPx: Float) {
        val v = -velocityY / travelPx.coerceAtLeast(1f)
        when {
            velocityY < -900f -> expand(v)
            velocityY > 900f -> collapse(v)
            progress.value > .3f -> expand(v)
            else -> collapse(v)
        }
    }
}

/** Rounded rectangle anywhere inside the layer – the growing container. */
internal class RectShape(private val rect: Rect, private val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(rect, CornerRadius(radius.coerceAtLeast(0f))))
}

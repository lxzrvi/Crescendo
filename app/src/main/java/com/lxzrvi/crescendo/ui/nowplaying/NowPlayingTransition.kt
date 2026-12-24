@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.lxzrvi.crescendo.ui.nowplaying

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Apple-Music style expansion between the *existing* MiniPlayer and the *existing* Now Playing screen.
 *
 * [NowPlayingSheet.state] is a seekable `false → true` transition (false = pill, true = full screen).
 * The MiniPlayer is shown with `transition.AnimatedVisibility(visible = { !it })`, Now Playing with
 * `visible = { it }`; both tag the same four shared keys (container, artwork, title, artist) so the pill's
 * bounds morph into the screen, the thumbnail flies into the cover and the texts scale – and the exact
 * same animation runs in reverse on close. Because the state is seekable, the very same transition also
 * follows the finger (mini swipe-up, Now Playing swipe-down, predictive back).
 *
 * Nothing in either screen is duplicated: the modifiers below are the only additions.
 */
class NowPlayingTransition(val shared: SharedTransitionScope, val transition: Transition<Boolean>)

val LocalNowPlayingTransition = staticCompositionLocalOf<NowPlayingTransition?> { null }

/** The AnimatedVisibility scope of the surface currently being composed (mini or full). */
val LocalNowPlayingVisibility = staticCompositionLocalOf<AnimatedVisibilityScope?> { null }

/** Wraps the app stage; everything inside can opt into the shared transition through the locals. */
@Composable
fun NowPlayingTransitionLayout(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    SharedTransitionLayout(modifier) {
        val transition = rememberTransition(NowPlayingSheet.state, label = "nowPlaying")
        val np = remember(this, transition) { NowPlayingTransition(this, transition) }
        CompositionLocalProvider(LocalNowPlayingTransition provides np) {
            Box(Modifier) { content() }
        }
    }
}

/* shared-content keys */
internal const val NP_KEY_CONTAINER = "np-container"
internal const val NP_KEY_ART = "np-art"
internal const val NP_KEY_TITLE = "np-title"
internal const val NP_KEY_ARTIST = "np-artist"

/** Rounded-corner clip for the morphing container: 28dp while it is a pill, 0 once it fills the width. */
private class PillClip(private val fullWidthPx: Float, private val radiusPx: Float) : SharedTransitionScope.OverlayClip {
    override fun getClipPath(sharedContentState: SharedTransitionScope.SharedContentState, bounds: Rect, layoutDirection: LayoutDirection, density: Density): Path {
        val inset = ((fullWidthPx - bounds.width) / (radiusPx * 1.2f)).coerceIn(0f, 1f)
        val r = radiusPx * inset
        return Path().apply { addRoundRect(RoundRect(bounds, r, r)) }
    }
}

/** Container morph: pill ⇄ screen. Applied to the MiniPlayer surface and the Now Playing root. */
@Composable
fun Modifier.npContainer(np: NowPlayingTransition?, scope: AnimatedVisibilityScope?): Modifier {
    if (np == null || scope == null) return this
    val density = androidx.compose.ui.platform.LocalDensity.current
    val fullW = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width.toFloat()
    val clip = remember(fullW, density) { PillClip(fullW, with(density) { 28.dp.toPx() }) }
    return with(np.shared) {
        this@npContainer.sharedBounds(
            sharedContentState = rememberSharedContentState(NP_KEY_CONTAINER),
            animatedVisibilityScope = scope,
            enter = fadeIn(),
            exit = fadeOut(),
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
            clipInOverlayDuringTransition = clip,
        )
    }
}

/** Artwork: the mini thumbnail flies into the big cover (same image, so a true shared element). */
@Composable
fun Modifier.npArt(np: NowPlayingTransition?, scope: AnimatedVisibilityScope?): Modifier {
    if (np == null || scope == null) return this
    return with(np.shared) {
        this@npArt.sharedElement(
            sharedContentState = rememberSharedContentState(NP_KEY_ART),
            animatedVisibilityScope = scope,
            zIndexInOverlay = 1f,
        )
    }
}

/** Title / artist: scaled between the two text sizes and cross-faded. */
@Composable
fun Modifier.npText(np: NowPlayingTransition?, scope: AnimatedVisibilityScope?, key: String): Modifier {
    if (np == null || scope == null) return this
    return with(np.shared) {
        this@npText.sharedBounds(
            sharedContentState = rememberSharedContentState(key),
            animatedVisibilityScope = scope,
            enter = fadeIn(),
            exit = fadeOut(),
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.Fit, Alignment.CenterStart),
            zIndexInOverlay = 2f,
        )
    }
}

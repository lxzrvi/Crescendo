package com.lxzrvi.crescendo.ui.detail

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.ui.music.MusicViewModel
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Where a tapped cover was on screen (root coordinates) and how round it was. */
data class Origin(val rect: Rect, val corner: Float)

/** Hand-over from the tapped card to the page that opens. */
object FlyOrigin {
    private var next: Origin? = null
    fun set(origin: Origin?) { next = origin }
    fun take(): Origin? = next.also { next = null }
}

/** Remembers a list cover's bounds so the page can grow out of it. */
class CoverSpot {
    private var coords: LayoutCoordinates? = null
    fun track(): Modifier = Modifier.onGloballyPositioned { coords = it }
    fun remember(cornerDp: Float) {
        FlyOrigin.set(coords?.takeIf { it.isAttached }?.let { Origin(it.boundsInRoot(), cornerDp) })
    }
}

/** One open page. */
data class DetailEntry(val key: Int, val card: MediaCard, val origin: Origin?)

internal val Ease = CubicBezierEasing(.22f, 1f, .36f, 1f)

/**
 * Stack of artist / album / playlist pages. A page fades in while the cover flies from the tapped card
 * to its place in the header, and flies back when the page closes.
 */
@Composable
fun DetailHost(vm: MusicViewModel) {
    val pages by vm.pages.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    LaunchedEffect(pages.size) { if (pages.isNotEmpty()) focus.clearFocus() }
    pages.forEachIndexed { index, entry ->
        key(entry.key) { DetailPage(vm, entry, top = index == pages.lastIndex) }
    }
}

@Composable
private fun DetailPage(vm: MusicViewModel, entry: DetailEntry, top: Boolean) {
    val scope = rememberCoroutineScope()
    val fade = remember { Animatable(0f) }
    val flight = remember { Animatable(0f) }
    val back = remember { Animatable(0f) }
    var closing by remember { mutableStateOf(false) }
    /* where the cover belongs inside the page, and the picture that is flying there */
    var target by remember { mutableStateOf(Rect.Zero) }
    var picture by remember { mutableStateOf<Any?>(entry.card.thumbnail) }
    var host by remember { mutableStateOf(Rect.Zero) }

    LaunchedEffect(Unit) { fade.animateTo(1f, tween(320)) }
    LaunchedEffect(target.isEmpty) { if (!target.isEmpty && !closing) flight.animateTo(1f, tween(440, easing = Ease)) }

    fun close() {
        if (closing) return
        closing = true
        scope.launch { flight.animateTo(0f, tween(360, easing = Ease)) }
        scope.launch {
            fade.animateTo(0f, tween(360))
            vm.closePage(entry.key)
        }
    }

    PredictiveBackHandler(top && !closing) { events ->
        try {
            events.collect { back.snapTo(it.progress) }
            close()
        } catch (e: CancellationException) {
            scope.launch { back.animateTo(0f, tween(220)) }
        }
    }

    val flying = entry.origin != null && picture != null && flight.value < 1f && !target.isEmpty
    Box(Modifier.fillMaxSize().onGloballyPositioned { host = it.boundsInRoot() }) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    alpha = fade.value
                    val b = back.value
                    scaleX = 1f - .08f * b
                    scaleY = scaleX
                    shape = RoundedCornerShape((32 * (b * 3f).coerceAtMost(1f)).dp)
                    clip = b > 0f
                }
                /* nothing falls through to the page underneath */
                .pointerInput(Unit) {}
        ) {
            val report: (Rect, Any?) -> Unit = { rect, image ->
                /* only while opening: later scrolling must not move the landing spot */
                if (flight.value == 0f && !closing) target = rect
                picture = image
            }
            if (entry.card is MediaCard.Artist) ArtistScreen(vm, entry.card, ::close, report)
            else CollectionScreen(vm, entry.card, ::close, hideCover = { flying }, report = report)
        }

        val from = entry.origin
        if (flying && from != null) {
            val density = LocalDensity.current
            val t = flight.value
            val rect = lerp(from.rect, target, t).translate(-host.left, -host.top)
            val endCorner = if (entry.card is MediaCard.Artist) 0f else 22f
            with(density) {
                AsyncImage(
                    picture, null,
                    Modifier.offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                        .size(rect.width.toDp(), rect.height.toDp())
                        .graphicsLayer { alpha = if (entry.card is MediaCard.Artist) 1f - t else 1f }
                        .clip(RoundedCornerShape(lerp(from.corner, endCorner, t).dp)),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}

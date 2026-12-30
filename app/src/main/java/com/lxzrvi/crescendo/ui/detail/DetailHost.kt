package com.lxzrvi.crescendo.ui.detail

import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.coroutineScope
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.ui.music.MusicViewModel
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Where a tapped cover was on screen (root coordinates), how round it was and which view it is. */
data class Origin(val rect: Rect, val corner: Float, val spot: CoverSpot)

/** Hand-over from the tapped card to the page that opens. */
object FlyOrigin {
    private var next: Origin? = null
    fun set(origin: Origin?) { next = origin }
    fun take(): Origin? = next.also { next = null }

    /** Covers that are in the air right now: the one left behind is not drawn. */
    val hidden = mutableStateListOf<CoverSpot>()
}

/** Full bounds, not cut off at the screen edge, including any scale on the way up. */
internal fun LayoutCoordinates.fullBounds(): Rect =
    Rect(localToRoot(Offset.Zero), localToRoot(Offset(size.width.toFloat(), size.height.toFloat())))

/** Remembers a list cover's bounds so the page can grow out of it. */
class CoverSpot {
    private var coords: LayoutCoordinates? = null
    fun track(): Modifier = Modifier
        .onGloballyPositioned { coords = it }
        .graphicsLayer { alpha = if (this@CoverSpot in FlyOrigin.hidden) 0f else 1f }
    fun bounds(): Rect? = coords?.takeIf { it.isAttached }?.fullBounds()
    fun remember(cornerDp: Float) {
        FlyOrigin.set(coords?.takeIf { it.isAttached }?.let { Origin(it.fullBounds(), cornerDp, this) })
    }
}

/** One open page. */
data class DetailEntry(val key: Int, val card: MediaCard, val origin: Origin?)

internal val Ease = CubicBezierEasing(.22f, 1f, .36f, 1f)
private val FlyBack = CubicBezierEasing(.4f, 0f, .15f, 1f)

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
    /* where the cover belongs inside the page right now, and the picture that is flying there */
    var live by remember { mutableStateOf(Rect.Zero) }
    var target by remember { mutableStateOf(Rect.Zero) }
    var picture by remember { mutableStateOf<Any?>(entry.card.thumbnail) }
    var host by remember { mutableStateOf(Rect.Zero) }

    LaunchedEffect(Unit) { fade.animateTo(1f, tween(320)) }
    /* the cover only takes off once its picture is really there: nothing blinks on a first open */
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(target.isEmpty) {
        if (!target.isEmpty && !closing) {
            withTimeoutOrNull(260) { snapshotFlow { ready }.first { it } }
            ready = true
            flight.animateTo(1f, tween(440, easing = Ease))
        }
    }

    var from by remember { mutableStateOf(entry.origin) }

    fun close() {
        if (closing) return
        closing = true
        /* fly back from where the cover is now (from just above the screen if it was scrolled away),
           to where the tapped cover is now */
        val visible = from != null && !live.isEmpty
        if (visible) target = if (live.bottom < host.top) live.translate(0f, host.top - live.bottom) else live
        else target = Rect.Zero
        from = from?.let { old -> old.copy(rect = old.spot.bounds()?.takeIf { it.overlaps(host) } ?: old.rect) }
        scope.launch {
            coroutineScope {
                if (visible) launch { flight.animateTo(0f, tween(400, easing = FlyBack)) }
                launch { fade.animateTo(0f, tween(if (visible) 300 else 240)) }
            }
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

    val flying by remember {
        derivedStateOf { entry.origin != null && picture != null && flight.value < 1f && !target.isEmpty && ready }
    }
    entry.origin?.let { origin ->
        DisposableEffect(flying) {
            if (flying) FlyOrigin.hidden.add(origin.spot)
            onDispose { FlyOrigin.hidden.remove(origin.spot) }
        }
    }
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
                live = rect
                /* only while opening: later scrolling must not move the landing spot */
                if (flight.value == 0f && !closing) target = rect
                picture = image
            }
            if (entry.card is MediaCard.Artist) ArtistScreen(vm, entry.card, ::close, report)
            else CollectionScreen(vm, entry.card, ::close, hideCover = { entry.origin != null && picture != null && flight.value < 1f }, report = report)
        }

        /* kept composed (just invisible) once landed, so flying back never waits for the picture */
        val origin = from
        if (origin != null && picture != null) {
            val artist = entry.card is MediaCard.Artist
            val endCorner = if (artist) 0f else 14f
            val tint = rememberTint(picture)
            Box(
                Modifier
                    .layout { measurable, constraints ->
                        val rect = lerp(origin.rect, if (target.isEmpty) origin.rect else target, flight.value)
                            .translate(-host.left, -host.top)
                        val placeable = measurable.measure(
                            Constraints.fixed(rect.width.roundToInt().coerceAtLeast(0), rect.height.roundToInt().coerceAtLeast(0))
                        )
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.place(rect.left.roundToInt(), rect.top.roundToInt())
                        }
                    }
                    .graphicsLayer {
                        val t = flight.value
                        /* the artist photo lands on an identical one and lets the name show through */
                        alpha = if (!flying) 0f else if (artist) ((1f - t) / .2f).coerceAtMost(1f) else 1f
                        shape = RoundedCornerShape(lerp(origin.corner, endCorner, t).dp)
                        clip = true
                    }
            ) {
                /* the header crops and zooms the photo: travel there. One picture, never two over each other */
                val at = if (artist) BiasAlignment(0f, HERO_BIAS * flight.value) else Alignment.Center
                val zoom = Modifier.fillMaxSize().graphicsLayer {
                    if (artist) {
                        val s = 1f + (HERO_ZOOM - 1f) * flight.value
                        scaleX = s; scaleY = s
                        transformOrigin = TransformOrigin(.5f, .3f)
                    }
                }
                AsyncImage(whole(entry.card.thumbnail), null, zoom, alignment = at, contentScale = ContentScale.Crop, onSuccess = { ready = true })
                AsyncImage(whole(picture), null, zoom, alignment = at, contentScale = ContentScale.Crop)
                if (artist) Box(Modifier.fillMaxSize().graphicsLayer { alpha = flight.value }.background(heroShade(tint)))
            }
        }
    }
}

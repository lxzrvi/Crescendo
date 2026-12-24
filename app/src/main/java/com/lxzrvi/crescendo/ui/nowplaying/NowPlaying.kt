package com.lxzrvi.crescendo.ui.nowplaying

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.provider.Settings
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.core.cri.artwork.CRIArtworkResolver
import com.lxzrvi.crescendo.core.cri.artwork.CRIArtworkSettings
import com.lxzrvi.crescendo.core.cri.artwork.EmbeddedArtwork
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.Favorites
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.data.YouTubeMusic
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class Sheet { None, Lyrics, Queue }

/** Composed only while the surface is open or moving; see [NowPlayingSheet]. */
@Composable
fun NowPlayingHost() {
    val scope = rememberCoroutineScope()
    val close: () -> Unit = remember(scope) { { scope.launch { NowPlayingSheet.collapse() }; Unit } }
    if (NowPlayingSheet.open) NowPlaying(close)
}

@Composable
fun NowPlaying(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val model = remember { NowPlayingModel().apply { s = CRIPlayerManager.state.value; tick() } }
    LaunchedEffect(Unit) { CRIPlayerManager.state.collect { model.s = it } }
    LaunchedEffect(Unit) { while (true) { withFrameNanos { }; model.tick() } }

    val track = model.current ?: Track(id = "", title = "Nothing playing", artist = "Pick a song to start")
    val art = rememberArt(track)

    /* lyrics follow the current song */
    LaunchedEffect(track.id) {
        if (track.id.isBlank() || model.lyricsFor == track.id) return@LaunchedEffect
        model.lyrics = null
        model.lyricsLoading = true
        model.lyrics = runCatching { YouTubeMusic.lyrics(track.id) }.getOrNull()
        model.lyricsLoading = false
        model.lyricsFor = track.id
    }

    val scope = rememberCoroutineScope()
    val p = remember { Animatable(0f) }
    val dragX = remember { Animatable(0f) }
    var mode by remember { mutableStateOf(Sheet.None) }
    var shown by remember { mutableStateOf(Sheet.Queue) }
    var hidden by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var customArt by remember { mutableStateOf(false) }
    var toast by remember { mutableStateOf<String?>(null) }
    var toastId by remember { mutableIntStateOf(0) }
    val spec = spring<Float>(dampingRatio = .93f, stiffness = 260f)
    fun say(s: String) { toast = s; toastId++ }
    fun open(s: Sheet) {
        mode = s; hidden = false
        if (s != Sheet.None) shown = s
        scope.launch { p.animateTo(if (s == Sheet.None) 0f else 1f, spec) }
    }
    var lastToast by remember { mutableStateOf("") }
    LaunchedEffect(toastId) {
        toast?.let { lastToast = it; delay(1400); toast = null }
    }

    /* cover slides in from the side after next / previous */
    val slide = remember { Animatable(0f) }
    var slideDir by remember { mutableIntStateOf(1) }
    fun skip(dir: Int) {
        slideDir = dir
        if (dir > 0) model.next() else model.prev()
        scope.launch { slide.snapTo(1f); slide.animateTo(0f, tween(380)) }
    }

    /* predictive back: a sheet peeks closed first; otherwise the player shrinks under the finger */
    val back = remember { Animatable(0f) }
    var backFromLeft by remember { mutableStateOf(true) }
    PredictiveBackHandler(NowPlayingSheet.target) { events ->
        try {
            events.collect { e ->
                backFromLeft = e.swipeEdge == BackEventCompat.EDGE_LEFT
                if (mode == Sheet.None) back.snapTo(e.progress) else p.snapTo(1f - .35f * e.progress)
            }
            if (mode != Sheet.None) open(Sheet.None) else {
                onClose()
                scope.launch { back.animateTo(0f, tween(320)) }
            }
        } catch (e: CancellationException) {
            if (mode == Sheet.None) scope.launch { back.animateTo(0f, spec) } else open(mode)
        }
    }

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .graphicsLayer {
                val e = NowPlayingSheet.progress.value.coerceIn(0f, 1f)
                val pill = NowPlayingSheet.pill.takeUnless { it.isEmpty } ?: Rect(0f, size.height, size.width, size.height * 2)
                val rect = lerp(pill, Rect(0f, 0f, size.width, size.height), e)
                val b = back.value
                val radius = max(lerp(pill.height / 2f, 0f, e), 32.dp.toPx() * (b * 3f).coerceAtMost(1f) * e)
                shape = RectShape(rect, radius)
                clip = e < 1f || b > 0f
                alpha = (e / .12f).coerceIn(0f, 1f)
                scaleX = 1f - .09f * b
                scaleY = scaleX
                translationX = (if (backFromLeft) 1 else -1) * b * 14.dp.toPx()
            }
            .background(Color(0xFF15121F))
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        val d = LocalDensity.current
        fun Dp.f() = with(d) { toPx() }
        fun Float.dp_() = with(d) { toDp() }
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val wide = w > h && maxHeight <= 560.dp
        val status = WindowInsets.statusBars.getTop(d).toFloat()
        val navBottom = WindowInsets.navigationBars.getBottom(d).toFloat()
        val cw = if (wide) w / 2 else w
        /* the reference is laid out for a 833dp tall phone; everything below scales with k */
        val k = (maxHeight.value / 833f).coerceIn(.7f, 1.05f)
        val sx = (cw / d.density / 390f).coerceIn(.8f, 1.1f)
        val navExtra = max(0f, navBottom - 24.dp.f())
        val ctrlH = (314 * k).dp.f() + navExtra
        val titleY = if (wide) max(status, h - ctrlH - 78.dp.f()) else h - navExtra - (337 * k + 24).dp.f()
        val side = min(h - 40.dp.f(), w / 2 - 40.dp.f())
        val bx = if (wide) (cw - side) / 2 else 0f
        val by = if (wide) (h - side) / 2 else 0f
        val bw = if (wide) side else w
        /* square at most: the cover is as tall as it is wide, never stretched (= no extra zoom) */
        val bh = if (wide) side else min(w, max(120.dp.f(), titleY - 8.dp.f()))
        val v = p.value
        val q = v.coerceIn(0f, 1f)
        fun at(x: Float, y: Float, wd: Float, ht: Float) =
            Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.size(wd.dp_(), ht.dp_())

        /* ambient backdrop derived from the artwork, cross-faded when the resolver finds a sharper cover */
        Crossfade(art.ambient, animationSpec = tween(500), label = "bg") { image ->
            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.High)
        }

        /* container transform: how far out of the pill we are, and how far the content still has to rise */
        val e = NowPlayingSheet.progress.value.coerceIn(0f, 1f)
        val pill = NowPlayingSheet.pill
        val pillTop = if (pill.isEmpty) h else pill.top
        val rise = lerp(pillTop, 0f, e)
        val content = Modifier.graphicsLayer {
            translationY = rise
            alpha = ((e - .15f) / .6f).coerceIn(0f, 1f)
        }

        /* gestures shared by cover and title – measured in root coordinates because both nodes move while dragged */
        @Composable
        fun Modifier.playerGestures(isCover: Boolean): Modifier {
            val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
            return this
                .onGloballyPositioned { coords[0] = it }
                .pointerInput(w, h) { detectTapGestures { if (mode != Sheet.None) open(Sheet.None) else if (isCover) open(Sheet.Lyrics) } }
                .pointerInput(w, h, pillTop) {
                    var start = Offset.Zero; var dx = 0f; var dy = 0f; var axis = 0
                    val tracker = VelocityTracker()
                    fun root(o: Offset) = coords[0]?.takeIf { it.isAttached }?.localToRoot(o) ?: o
                    fun end() {
                        val v = tracker.calculateVelocity()
                        if (axis == 2) {
                            if (mode == Sheet.None && dy > 0f) {
                                val away = -v.y / pillTop.coerceAtLeast(1f)
                                scope.launch {
                                    if (dy > 110.dp.toPx() || v.y > 900f) NowPlayingSheet.collapse(away) else NowPlayingSheet.expand(away)
                                }
                                scope.launch { p.animateTo(0f, spec) }
                                return
                            }
                            open(
                                if (mode == Sheet.None) { if (dy < -60.dp.toPx()) Sheet.Queue else Sheet.None }
                                else if (dy > 70.dp.toPx()) Sheet.None else mode
                            )
                        } else if (axis == 1 && mode == Sheet.None) scope.launch {
                            if (abs(dx) > 70.dp.toPx() && model.queue.size > 1) {
                                dragX.animateTo(if (dx < 0) -bw else bw, tween(220))
                                val before = model.current?.id
                                if (dx < 0) model.next() else model.prev()
                                withTimeoutOrNull(500) { snapshotFlow { model.current?.id }.first { it != before } }
                                dragX.snapTo(0f)
                            } else dragX.animateTo(0f, spec)
                        }
                    }
                    detectDragGestures(
                        onDragStart = { start = root(it); dx = 0f; dy = 0f; axis = 0; tracker.resetTracking() },
                        onDragEnd = { end() }, onDragCancel = { end() }
                    ) { change, _ ->
                        change.consume()
                        val now = root(change.position)
                        tracker.addPosition(change.uptimeMillis, now)
                        dx = now.x - start.x; dy = now.y - start.y
                        if (axis == 0) {
                            axis = if (abs(dx) > abs(dy)) 1 else 2
                            if (axis == 2 && mode == Sheet.None) shown = Sheet.Queue
                        }
                        if (axis == 1 && mode == Sheet.None) scope.launch { dragX.snapTo(dx) }
                        if (axis == 2) scope.launch {
                            val kk = dy / 320.dp.toPx()
                            p.snapTo(if (mode == Sheet.None) (-kk).coerceIn(0f, 1f) else 1f - kk.coerceIn(0f, 1f))
                            if (mode == Sheet.None) NowPlayingSheet.drag(1f - max(0f, dy) / pillTop.coerceAtLeast(1f))
                        }
                    }
                }
        }

        /* cover – flies out of the mini player thumbnail */
        val thumb = NowPlayingSheet.thumb.takeUnless { it.isEmpty } ?: Rect(20.dp.f(), h, 66.dp.f(), h + 46.dp.f())
        fun fly(from: Float, to: Float) = lerp(from, to, e)
        Box(
            at(
                fly(thumb.left, lerp(bx, 20.dp.f(), v)), fly(thumb.top, lerp(by, status + 16.dp.f(), v)),
                fly(thumb.width, lerp(bw, 60.dp.f(), v)), fly(thumb.height, lerp(bh, 60.dp.f(), v)),
            )
                .graphicsLayer {
                    val own = lerp(if (wide) 18.dp.toPx() else 0f, 10.dp.toPx(), q)
                    shape = RoundedCornerShape(lerp(thumb.width / 2f, own, e))
                    clip = true
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    val foot = lerp(1f, q, e)
                    if (!wide) drawRect(
                        Brush.verticalGradient(lerp(.7f, .999f, q) to Color.Black, 1f to Color.Black.copy(alpha = foot)),
                        blendMode = BlendMode.DstIn
                    )
                }
                .playerGestures(true)
        ) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    translationX = dragX.value + slide.value * slideDir * 40.dp.toPx()
                    alpha = 1f - slide.value
                }
            ) { key(track.id) { Cover(art.cover, Modifier.fillMaxSize()) } }
            if (dragX.value != 0f && model.queue.isNotEmpty()) {
                val left = dragX.value < 0
                val n = model.queue.size
                val other = model.queue[(model.index + if (left) 1 else n - 1) % n]
                Cover(rememberArt(other).cover, Modifier.fillMaxSize().graphicsLayer { translationX = dragX.value + if (left) size.width else -size.width })
            }
        }

        /* title, favourite star and three dots travel with the cover */
        val tx = if (wide) w / 2 + 24.dp.f() else 24.dp.f()
        Column(
            at(lerp(tx, 92.dp.f(), v), lerp(titleY, status + 21.dp.f(), v), lerp(cw - 150.dp.f(), w - 197.dp.f(), q), 56.dp.f())
                .then(content)
                .playerGestures(false)
        ) {
            Text(
                track.title, fontSize = lerp(20f, 16f, q).sp, lineHeight = lerp(26f, 21f, q).sp, fontWeight = FontWeight.Bold,
                color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(
                when {
                    model.error != null -> model.error!!
                    model.buffering -> "Loading…"
                    else -> track.artist
                },
                fontSize = lerp(16f, 13f, q).sp, lineHeight = lerp(22f, 18f, q).sp, color = Color.White.copy(.62f),
                maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        val dotsX = w - 52.dp.f()
        val dotsY = lerp(titleY + 10.dp.f(), status + 30.dp.f(), v)
        val fav = Favorites.has(track.id)
        val glass = Color.White.copy(.11f)
        Box(
            at(dotsX - 43.dp.f(), dotsY, 28.dp.f(), 28.dp.f()).then(content)
                .clip(CircleShape).background(glass)
                .clickable(enabled = track.id.isNotBlank()) { say(if (Favorites.toggle(track)) "Added to favourites" else "Removed from favourites") },
            Alignment.Center
        ) {
            Ico(if (fav) STAR_ON else STAR, Color.White, Modifier.size(18.dp))
        }
        Box(
            at(dotsX, dotsY, 28.dp.f(), 28.dp.f()).then(content)
                .clip(CircleShape).background(glass)
                .clickable { menu = true },
            Alignment.Center
        ) {
            Ico(DOTS, Color.White, Modifier.size(20.dp))
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Add similar songs") }, onClick = {
                    menu = false
                    model.addSimilar { n -> say(if (n > 0) "Added $n songs" else "Nothing more to add") }
                })
                DropdownMenuItem(text = { Text("Share") }, onClick = {
                    menu = false
                    if (track.id.isNotBlank()) ctx.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, "${track.title} – ${track.artist}\nhttps://music.youtube.com/watch?v=${track.id}"),
                            "Share song",
                        ),
                    )
                })
                if (CRIArtworkSettings.manualReplacement && track.id.isNotBlank()) {
                    DropdownMenuItem(text = { Text("Custom artwork…") }, onClick = { menu = false; customArt = true })
                }
                DropdownMenuItem(text = { Text("Close player") }, onClick = { menu = false; onClose() })
            }
        }
        if (customArt) CustomArtworkDialog(track, onDone = { customArt = false; if (it != null) say(it) })

        /* lyrics / queue */
        val sheetTop = status + 92.dp.f()
        val full = h - sheetTop
        val sheetH by animateFloatAsState(
            if (wide) full else if (hidden) full else max(80.dp.f(), h - ctrlH - sheetTop - 4.dp.f()), spring(stiffness = 300f), label = "sheet"
        )
        val scrollHide = remember {
            object : NestedScrollConnection {
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (source == NestedScrollSource.UserInput) {
                        if (consumed.y < -3f) hidden = true else if (consumed.y > 3f || available.y > 3f) hidden = false
                    }
                    return Offset.Zero
                }
            }
        }
        if (q > .01f) Box(
            at(0f, sheetTop, cw, sheetH).graphicsLayer {
                alpha = ((q - .25f) / .75f).coerceIn(0f, 1f) * e; translationY = (1 - q) * 70.dp.toPx() + rise
            }.nestedScroll(scrollHide)
        ) {
            if (shown == Sheet.Lyrics) Lyrics(model, sheetH.dp_()) else QueueList(model, ::say)
        }

        /* controls – absolute slots measured from the bottom, scaled by k */
        val hide by animateFloatAsState(if (hidden && !wide) 1f else 0f, tween(420), label = "hide")
        if (!(hidden && !wide && hide == 1f)) Box(
            Modifier.align(Alignment.BottomEnd).width(cw.dp_())
                .padding(bottom = navExtra.dp_())
                .height((314 * k).dp)
                .then(content)
                .graphicsLayer { translationY = hide * size.height * .55f; alpha = 1 - hide; scaleX = 1 - .06f * hide; scaleY = scaleX }
                .blur((14 * hide).dp, BlurredEdgeTreatment.Unbounded)
        ) { Controls(model, mode, k, sx, ::skip) { open(it) } }

        /* grab handle – tap to close */
        Box(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp).then(content)
                .size(33.dp, 4.dp).background(Color.White.copy(.55f), CircleShape)
                .clickable(null, null) { if (mode != Sheet.None) open(Sheet.None) else onClose() }
        )

        /* small in-player toast */
        AnimatedVisibility(toast != null, Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 20.dp), fadeIn(), fadeOut()) {
            Text(
                lastToast, color = Color.White, fontSize = 12.sp,
                modifier = Modifier.background(Color(0xCC111111), CircleShape).padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
    }
}

/** Paste-a-URL dialog for the "Custom artwork" menu item (manual replacement, verified by the resolver). */
@Composable
private fun CustomArtworkDialog(track: Track, onDone: (String?) -> Unit) {
    var url by remember { mutableStateOf(CRIArtworkResolver.cached(track.id)?.artworkUrl ?: "") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!busy) onDone(null) },
        title = { Text("Custom artwork") },
        text = {
            Column {
                Text("Image URL for “${track.title}”. It is checked before it replaces the cover.", fontSize = 13.sp)
                OutlinedTextField(url, { url = it }, Modifier.fillMaxWidth().padding(top = 10.dp), singleLine = true, placeholder = { Text("https://…/cover.jpg") })
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && url.isNotBlank(), onClick = {
                busy = true
                scope.launch {
                    val ok = CRIArtworkResolver.setManual(track, url)
                    if (ok) forgetArt(track.id)
                    busy = false
                    onDone(if (ok) "Artwork updated" else "That link is not an image")
                }
            }) { Text(if (busy) "Checking…" else "Use") }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = {
                CRIArtworkResolver.invalidate(track.id); forgetArt(track.id); onDone("Artwork reset")
            }) { Text("Reset") }
        },
    )
}

/** Real cover + the blurred "ambient" backdrop derived from it (reference pipeline, run on the artwork). */
class Art(val cover: ImageBitmap, val ambient: ImageBitmap)

private val artCache = object : LinkedHashMap<String, Art>(16, .75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Art>?): Boolean = size > 14
}
private var defaultArtCache: Art? = null
/** Bumped by [forgetArt] so visible covers reload. */
private var artVersion by mutableIntStateOf(0)

/** The default cover (no artwork found, or not loaded yet). */
private fun defaultArt(ctx: Context): Art = defaultArtCache ?: run {
    val b = ContextCompat.getDrawable(ctx, R.drawable.cover_default_dark)!!.toBitmap(800, 800)
    Art(b.asImageBitmap(), ambient(b)).also { defaultArtCache = it }
}

/** Drop the decoded art for a track (after a manual replacement / reset) so [rememberArt] reloads it. */
fun forgetArt(trackId: String) {
    val prefix = trackId.ifBlank { "none" } + "@"
    synchronized(artCache) { artCache.keys.removeAll { it.startsWith(prefix) } }
    artVersion++
}

/**
 * Artwork for the Now Playing surface: generated placeholder instantly, then the CRI artwork resolver
 * (embedded → YouTube → iTunes → MusicBrainz → Deezer → Last.fm) – the sharp cover and its ambient blur
 * replace the placeholder together, cross-faded by the callers.
 */
@Composable
fun rememberArt(track: Track): Art {
    val ctx = LocalContext.current
    val quality = CRIArtworkSettings.quality
    val key = track.id.ifBlank { "none" } + "@" + quality
    val fallback = remember { defaultArt(ctx) }
    val cachedNow = synchronized(artCache) { artCache[key] }
    var art by remember(key, artVersion) { mutableStateOf(cachedNow ?: fallback) }
    LaunchedEffect(key, artVersion, track.thumbnail, CRIArtworkSettings.automatic) {
        synchronized(artCache) { artCache[key] }?.let { art = it; return@LaunchedEffect }
        if (track.id.isBlank()) return@LaunchedEffect
        val resolved = runCatching { CRIArtworkResolver.resolve(track) }.getOrNull() ?: return@LaunchedEffect
        val url = EmbeddedArtwork.upscale(resolved.artwork.artworkUrl) ?: return@LaunchedEffect
        val edge = CRIArtworkSettings.decodePx
        val src: Bitmap = resolved.bitmap ?: withContext(Dispatchers.IO) {
            runCatching {
                val req = ImageRequest.Builder(ctx).data(url).allowHardware(false).size(edge).build()
                (SingletonImageLoader.get(ctx).execute(req) as? SuccessResult)?.image?.toBitmap()
            }.getOrNull()
        } ?: run { CRIArtworkResolver.invalidate(track.id); return@LaunchedEffect }
        val a = withContext(Dispatchers.Default) {
            val long = max(src.width, src.height)
            val bmp = if (long > edge) Bitmap.createScaledBitmap(
                src, (src.width * edge / long).coerceAtLeast(1), (src.height * edge / long).coerceAtLeast(1), true
            ) else src
            Art(bmp.asImageBitmap(), ambient(bmp))
        }
        synchronized(artCache) { artCache[key] = a }
        art = a
    }
    return art
}

/* bottom of the cover -> tiny -> soft upscale, then a dark wash */
private fun ambient(src: Bitmap): ImageBitmap {
    val top = (src.height * .45f).toInt().coerceIn(0, src.height - 2)
    var s = Bitmap.createBitmap(src, 0, top, src.width, src.height - top)
    while (s.width > 16) s = Bitmap.createScaledBitmap(s, max(1, s.width / 2), max(1, s.height / 2), true)
    val tiny = Bitmap.createScaledBitmap(s, 5, 6, true)
    val mid = Bitmap.createScaledBitmap(tiny, 40, 60, true)
    val out = Bitmap.createScaledBitmap(mid, 320, 480, true).copy(Bitmap.Config.ARGB_8888, true)
    android.graphics.Canvas(out).drawColor(0x55000000)
    return out.asImageBitmap()
}

/** Cover image, cross-faded (500 ms) whenever a sharper bitmap arrives. */
@Composable
fun Cover(image: ImageBitmap, modifier: Modifier) {
    Crossfade(image, modifier, animationSpec = tween(500), label = "cover") { img ->
        Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** Small list artwork: generated placeholder underneath, the best known cover on top (cached winner or embedded). */
@Composable
fun SmallCover(track: Track, modifier: Modifier) {
    val cached = CRIArtworkResolver.cached(track.id)
    var url by remember(track.id, cached?.artworkUrl) { mutableStateOf(cached?.artworkUrl ?: track.thumbnail) }
    if (url == null && track.id.isNotBlank() && CRIArtworkSettings.automatic) {
        LaunchedEffect(track.id) { url = runCatching { CRIArtworkResolver.resolve(track) }.getOrNull()?.artwork?.artworkUrl }
    }
    Box(modifier) {
        Image(painterResource(R.drawable.cover_default_dark), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        url?.let { AsyncImage(EmbeddedArtwork.upscale(it), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

/* ---------------------------------------------------------------- glyphs (24 x 24 grid, drawn by hand) */

class Glyph(val fill: String = "", val line: String = "", val w: Float = 2f)
private const val SPK = "M12 5.5L7.5 9.5H4V14.5H7.5L12 18.5Z"
private const val RPT = "M4 11V10C4 8 5.5 7 7.5 7H19M16.5 4L19.5 7L16.5 10M20 13V14C20 16 18.5 17 16.5 17H5M7.5 14L4.5 17L7.5 20"
private const val STAR_PATH = "M12 3.5L14.6 8.9L20.5 9.7L16.2 13.8L17.3 19.7L12 16.8L6.7 19.7L7.8 13.8L3.5 9.7L9.4 8.9Z"
val DOTS = Glyph(fill = "M3 12a2 2 0 1 0 4 0a2 2 0 1 0-4 0zM10 12a2 2 0 1 0 4 0a2 2 0 1 0-4 0zM17 12a2 2 0 1 0 4 0a2 2 0 1 0-4 0z")
val SHUFFLE = Glyph(line = "M3 17H6C10 17 13 7 17 7H20M3 7H6C10 7 13 17 17 17H20M18 4L21 7L18 10M18 14L21 17L18 20", w = 2.2f)
val REPEAT = Glyph(line = RPT, w = 2.2f)
val REPEAT_ONE = Glyph(line = RPT + "M11 10.500L12.500 9.500V14.500", w = 2f)
val ENDLESS = Glyph(line = "M12 12C10 9.500 8.500 8 6.500 8C4 8 2.500 10 2.500 12C2.500 14 4 16 6.500 16C8.500 16 10 14.500 12 12C14 9.500 15.500 8 17.500 8C20 8 21.500 10 21.500 12C21.500 14 20 16 17.500 16C15.500 16 14 14.500 12 12Z", w = 2.3f)
val ADD = Glyph(fill = "M2 12a10 10 0 1 0 20 0a10 10 0 1 0-20 0zM11 7h2v4h4v2h-4v4h-2v-4H7v-2h4z")
val DRAG = Glyph(line = "M5 9H19M5 15H19", w = 2.2f)
val QUOTE = Glyph(fill = "M6 3H18C20 3 22 5 22 7V14C22 16 20 18 18 18H12L7 22V18H6C4 18 2 16 2 14V7C2 5 4 3 6 3ZM7.500 7.500H11V11L9.500 13.500H8L9 11H7.500ZM13 7.500H16.500V11L15 13.500H13.500L14.500 11H13Z")
val LIST = Glyph(fill = "M2.500 6a1.700 1.700 0 1 0 3.400 0a1.700 1.700 0 1 0-3.400 0zM2.500 12a1.700 1.700 0 1 0 3.400 0a1.700 1.700 0 1 0-3.400 0zM2.500 18a1.700 1.700 0 1 0 3.400 0a1.700 1.700 0 1 0-3.400 0z", line = "M9.500 6H20.500M9.500 12H20.500M9.500 18H20.500", w = 2.3f)
val SPEAKER_LOW = Glyph(SPK, SPK + "M15.500 9Q17.800 12 15.500 15")
val SPEAKER_HIGH = Glyph(SPK, SPK + "M15.500 9Q17.800 12 15.500 15M18.500 6.500Q22.500 12 18.500 17.500")
val PLAY = Glyph("M7.500 5L19 12L7.500 19Z", "M7.500 5L19 12L7.500 19Z", 3.2f)
val PAUSE = Glyph(line = "M8 6V18M16 6V18", w = 4.6f)
val STAR = Glyph(line = STAR_PATH, w = 2f)
val STAR_ON = Glyph(fill = STAR_PATH, line = STAR_PATH, w = 1.6f)
val HEADPHONES = Glyph(
    fill = "M4 14H6.5C7.5 14 8 14.5 8 15.5V18.5C8 19.5 7.5 20 6.5 20C5 20 4 19 4 17.5ZM20 14H17.5C16.5 14 16 14.5 16 15.5V18.5C16 19.5 16.5 20 17.5 20C19 20 20 19 20 17.5Z",
    line = "M4 15V12C4 7.5 7.5 4 12 4C16.5 4 20 7.5 20 12V15", w = 2.2f,
)

@Composable
fun Ico(glyph: Glyph, tint: Color, modifier: Modifier = Modifier.size(24.dp)) {
    val fill = remember(glyph) { PathParser().parsePathString(glyph.fill).toPath().apply { fillType = PathFillType.EvenOdd } }
    val line = remember(glyph) { PathParser().parsePathString(glyph.line).toPath() }
    Canvas(modifier) {
        scale(size.minDimension / 24f, Offset.Zero) {
            if (glyph.fill.isNotEmpty()) drawPath(fill, tint)
            if (glyph.line.isNotEmpty()) drawPath(line, tint, style = Stroke(glyph.w, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun Lyrics(model: NowPlayingModel, height: Dp) {
    val lines = model.lines
    val state = rememberLazyListState()
    val line by remember { derivedStateOf { model.lineAt() } }
    val dragged by state.interactionSource.collectIsDraggedAsState()
    var free by remember { mutableStateOf(false) }
    LaunchedEffect(dragged) { if (dragged) free = true else if (free) { delay(2500); free = false } }
    LaunchedEffect(line, free, lines.size) { if (!free && lines.isNotEmpty()) state.animateScrollToItem(line.coerceIn(0, lines.lastIndex)) }

    LazyColumn(
        state = state, modifier = Modifier.fillMaxSize().fadingEdges(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = height * .22f, bottom = height * .7f)
    ) {
        itemsIndexed(lines) { i, item ->
            val on = i == line
            val blur by animateDpAsState(if (on || free) 0.dp else 2.6.dp, tween(400), label = "blur")
            val alpha by animateFloatAsState(if (on) 1f else if (free) .6f else .32f, tween(400), label = "alpha")
            val scale by animateFloatAsState(if (on) 1f else .95f, spring(.6f, 300f), label = "scale")
            Text(
                item.text, fontSize = 25.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold, color = Color.White,
                modifier = Modifier.fillMaxWidth()
                    .clickable(null, null) { free = false; model.seekLine(i) }
                    .padding(vertical = 11.dp)
                    .graphicsLayer { this.alpha = alpha; scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, .5f) }
                    .blur(blur, BlurredEdgeTreatment.Unbounded)
            )
        }
    }
}

/** Upcoming items keyed by "id#occurrence" so duplicates (radio) still get stable keys. */
private fun keyed(upcoming: List<Track>): List<Pair<String, Track>> {
    val seen = HashMap<String, Int>()
    return upcoming.map { t ->
        val n = (seen[t.id] ?: 0).also { seen[t.id] = it + 1 }
        "${t.id}#$n" to t
    }
}

/** Soft top (20dp) and bottom (15%) edges, like the reference mask. */
private fun Modifier.fadingEdges() = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val top = (20.dp.toPx() / size.height).coerceIn(0f, .5f)
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, top to Color.Black, .85f to Color.Black, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn
        )
    }

/**
 * Upcoming songs. Hold a row (or just touch its handle) to lift it. While it is held only a local copy
 * is reordered; the player gets a single move on release. The gesture lives on the list, which never
 * moves, so the finger position stays exact while rows swap underneath it.
 */
@Composable
fun QueueList(model: NowPlayingModel, say: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val state = rememberLazyListState()
    val local = remember { mutableStateListOf<Pair<String, Track>>() }
    var dragKey by remember { mutableStateOf<String?>(null) }
    var startIndex by remember { mutableIntStateOf(0) }
    var finger by remember { mutableFloatStateOf(0f) }   // y inside the list
    var grab by remember { mutableFloatStateOf(0f) }     // finger − row top
    var moved by remember { mutableStateOf(false) }
    var settling by remember { mutableStateOf(false) }
    var committing by remember { mutableStateOf(false) }

    val live = keyed(model.queue.drop(model.index + 1))
    val items = if (dragKey != null || committing) local else live

    /* keep showing the dropped order until the player reports it, so nothing snaps back */
    LaunchedEffect(committing) {
        if (!committing) return@LaunchedEffect
        val want = local.map { it.second.id }
        withTimeoutOrNull(800) { snapshotFlow { model.queue.drop(model.index + 1).map { it.id } }.first { it == want } }
        committing = false
    }

    fun reorder() {
        val key = dragKey ?: return
        val info = state.layoutInfo
        val top = finger - grab + info.viewportStartOffset
        val from = local.indexOfFirst { it.first == key }
        if (from < 0) return
        val rowHeight = info.visibleItemsInfo.firstOrNull()?.size ?: return
        val mid = top + rowHeight / 2f
        val target = info.visibleItemsInfo.firstOrNull { it.key != key && mid >= it.offset && mid < it.offset + it.size } ?: return
        val to = local.indexOfFirst { it.first == target.key }
        if (to < 0 || to != target.index) return          // layout not caught up with the last swap yet
        if (from == state.firstVisibleItemIndex || to == state.firstVisibleItemIndex)
            state.requestScrollToItem(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
        local.add(to, local.removeAt(from))
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun drop() {
        val key = dragKey ?: return
        settling = true
        scope.launch {
            val info = state.layoutInfo
            val row = info.visibleItemsInfo.firstOrNull { it.key == key }
            if (row != null) animate(finger - grab, (row.offset - info.viewportStartOffset).toFloat(), animationSpec = spring(.85f, 500f)) { y, _ ->
                finger = y + grab
            }
            val to = local.indexOfFirst { it.first == key }
            val id = local.getOrNull(to)?.second?.id
            val q = model.queue
            val base = model.index + 1
            val from = if (q.getOrNull(base + startIndex)?.id == id) base + startIndex else q.indexOfFirst { it.id == id }
            val dest = (base + to).coerceAtMost(q.lastIndex)
            if (to >= 0 && from >= base && dest >= base && from != dest) {
                model.move(from, dest)
                committing = true
            }
            dragKey = null
            settling = false
        }
    }

    /* scroll the list when the held row is near an edge */
    LaunchedEffect(dragKey, settling) {
        if (dragKey == null || settling) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val height = state.layoutInfo.viewportSize.height.toFloat()
            val edge = height * .16f
            val push = when {
                !moved -> 0f
                finger < edge -> -((edge - finger) / edge).coerceAtMost(1f)
                finger > height - edge -> ((finger - height + edge) / edge).coerceAtMost(1f)
                else -> 0f
            }
            if (push != 0f) {
                state.scrollBy(push * 14f * (height / 500f))
                reorder()
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), Arrangement.spacedBy(10.dp)) {
            Pill(SHUFFLE, model.shuffle) {
                val on = !model.shuffle
                model.toggleShuffle()
                say(if (on) "Shuffle on" else "Shuffle off")
            }
            Pill(if (model.repeat == 2) REPEAT_ONE else REPEAT, model.repeat > 0) {
                val next = (model.repeat + 1) % 3
                model.cycleRepeat()
                say(listOf("Repeat off", "Repeat all", "Repeat one")[next])
            }
            Pill(ENDLESS, model.endless) {
                val on = !model.endless
                model.toggleEndless()
                say(if (on) "Endless on" else "Endless off")
            }
            Pill(ADD, false) {
                say("Finding similar songs…")
                model.addSimilar { n -> say(if (n > 0) "Added $n songs" else "Nothing more to add") }
            }
        }
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), Alignment.TopCenter) {
                Text("Queue is empty – turn on Endless or add similar songs", color = Color.White.copy(.6f), fontSize = 13.sp)
            }
        }
        LazyColumn(
            state = state,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            modifier = Modifier.fillMaxSize().fadingEdges().pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (dragKey != null || committing) return@awaitEachGesture
                    val info = state.layoutInfo
                    val y = down.position.y + info.viewportStartOffset
                    val row = info.visibleItemsInfo.firstOrNull { y >= it.offset && y < it.offset + it.size } ?: return@awaitEachGesture
                    val key = row.key as? String ?: return@awaitEachGesture
                    if (down.position.x > size.width - 76.dp.toPx()) down.consume()   // the handle lifts at once
                    else {
                        val gaveUp = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                            while (true) {
                                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!c.pressed || c.isConsumed || (c.position - down.position).getDistance() > viewConfiguration.touchSlop) break
                            }
                            true
                        }
                        if (gaveUp != null) return@awaitEachGesture
                    }
                    local.clear(); local.addAll(keyed(model.queue.drop(model.index + 1)))
                    startIndex = local.indexOfFirst { it.first == key }
                    if (startIndex < 0) return@awaitEachGesture
                    grab = down.position.y - (row.offset - info.viewportStartOffset)
                    finger = down.position.y
                    moved = false
                    dragKey = key
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val c = event.changes.firstOrNull { it.id == down.id } ?: break
                            event.changes.forEach { it.consume() }
                            if (!c.pressed) break
                            if (abs(c.position.y - down.position.y) > viewConfiguration.touchSlop) moved = true
                            finger = c.position.y
                            reorder()
                        }
                    } finally {
                        drop()
                    }
                }
            }
        ) {
            itemsIndexed(items, key = { _, it -> it.first }) { i, (key, item) ->
                val drag = dragKey == key
                val lift by animateFloatAsState(if (drag && !settling) 1f else 0f, spring(.7f, 500f), label = "lift")
                val card = RoundedCornerShape(18.dp)
                Row(
                    (if (drag) Modifier.zIndex(1f) else Modifier.animateItem())
                        .fillMaxWidth().height(64.dp)
                        .graphicsLayer {
                            if (drag) {
                                val info = state.layoutInfo
                                val at = info.visibleItemsInfo.firstOrNull { it.key == key }
                                if (at != null) translationY = finger - grab - (at.offset - info.viewportStartOffset)
                            }
                            scaleX = 1f + .03f * lift; scaleY = scaleX
                        }
                        .clip(card)
                        /* see-through card: the song's own backdrop shows, so it always matches */
                        .background(Color.White.copy(.14f * lift))
                        .border(1.dp, Color.White.copy(.18f * lift), card)
                        .clickable { model.go(model.index + 1 + i) }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmallCover(item, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(item.title, color = Color.White, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.artist, color = Color.White.copy(.6f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Box(Modifier.size(42.dp), Alignment.Center) { Ico(DRAG, Color.White.copy(.55f), Modifier.size(22.dp)) }
                }
            }
        }
    }
}

/** Shrinks while pressed, like the reference buttons. */
@Composable
private fun Modifier.press(shape: Shape, to: Float = .9f, flash: Boolean = false, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (down) to else 1f, spring(.6f, 600f), label = "press")
    return this
        .graphicsLayer { scaleX = s; scaleY = s }
        .clip(shape)
        .background(Color.White.copy(if (flash && down) .12f else 0f))
        .clickable(source, indication = null, onClick = onClick)
}

@Composable
fun RowScope.Pill(icon: Glyph, on: Boolean, click: () -> Unit) {
    val bg by animateColorAsState(if (on) Color.White else Color.White.copy(.11f), label = "pill")
    Box(Modifier.weight(1f).height(40.dp).press(CircleShape, onClick = click).background(bg), Alignment.Center) {
        Ico(icon, if (on) Color(0xFF211C33) else Color.White, Modifier.size(22.dp))
    }
}

/**
 * Transport block. Every row sits in an absolute slot measured from the bottom of a (314·k)dp box –
 * centre distance / height from the reference – so the composition never shifts between devices;
 * [sx] scales the horizontal offsets with the width.
 */
@Composable
fun Controls(model: NowPlayingModel, mode: Sheet, k: Float, sx: Float, skip: (Int) -> Unit, open: (Sheet) -> Unit) {
    val ctx = LocalContext.current
    val line by remember { derivedStateOf { model.lines[model.lineAt()].text } }
    val lineAlpha by animateFloatAsState(if (mode == Sheet.Lyrics) 0f else .72f, label = "line")
    val dim = Color.White.copy(.55f)

    Box(Modifier.fillMaxSize()) {
        @Composable
        fun slot(centerFromBottom: Float, height: Float, x: Float = 0f, width: Dp? = null, content: @Composable BoxScope.() -> Unit) {
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .offset(x = (x * sx).dp, y = -(centerFromBottom * k - height / 2).dp)
                    .height(height.dp)
                    .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth().padding(horizontal = 24.dp)),
                Alignment.Center, content = content,
            )
        }

        slot(301f, 18f) {
            AnimatedContent(
                line, Modifier.fillMaxWidth().graphicsLayer { alpha = lineAlpha },
                transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith fadeOut() }, label = "lyric"
            ) {
                Text(it, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().clickable(null, null) { open(Sheet.Lyrics) })
            }
        }
        slot(282f, 24f) { Bar({ model.time / model.dur }, model::seek) }
        slot(261f, 16f) { Times(model) }
        slot(192f, 72f, x = -100f, width = 72.dp) { Skip(true) { skip(-1) } }
        slot(192f, 76f, width = 76.dp) { PlayPause(model.playing, model.buffering) { model.toggle() } }
        slot(192f, 72f, x = 100f, width = 72.dp) { Skip(false) { skip(1) } }
        slot(123f, 24f) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Ico(SPEAKER_LOW, dim, Modifier.size(18.dp))
                Box(Modifier.weight(1f).padding(horizontal = 10.dp)) { Bar({ model.volume }, model::vol) }
                Ico(SPEAKER_HIGH, dim, Modifier.size(18.dp))
            }
        }
        slot(65f, 36f, x = -96f, width = 40.dp) {
            Foot(mode == Sheet.Lyrics, { open(if (mode == Sheet.Lyrics) Sheet.None else Sheet.Lyrics) }) { tint ->
                Ico(QUOTE, tint, Modifier.size(25.dp))
            }
        }
        slot(65f, 36f, width = 40.dp) {
            Foot(false, { runCatching { ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) } }) { tint ->
                Ico(HEADPHONES, tint, Modifier.size(23.dp))
            }
        }
        slot(65f, 36f, x = 95f, width = 40.dp) {
            val badge = when {
                model.shuffle -> SHUFFLE
                model.repeat == 2 -> REPEAT_ONE
                model.repeat == 1 -> REPEAT
                model.endless -> ENDLESS
                else -> null
            }
            Foot(mode == Sheet.Queue, { open(if (mode == Sheet.Queue) Sheet.None else Sheet.Queue) }, badge) { tint ->
                Ico(LIST, tint, Modifier.size(25.dp))
            }
        }
        slot(37f, 16f) {
            Text(deviceName(), color = dim, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun Times(model: NowPlayingModel) {
    fun fmt(s: Float): String {
        val t = s.toInt().coerceAtLeast(0)
        return if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60) else "%d:%02d".format(t / 60, t % 60)
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(fmt(model.time), fontSize = 11.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(.5f))
        Text(fmt(model.dur), fontSize = 11.sp, fontWeight = FontWeight.Medium, color = Color.White.copy(.5f))
    }
}

/* thumbless bar: 5dp, grows to 14dp while held, rounded tips */
@Composable
fun Bar(value: () -> Float, set: (Float) -> Unit) {
    var active by remember { mutableStateOf(false) }
    val thick by animateDpAsState(if (active) 14.dp else 5.dp, spring(.55f, 500f), label = "bar")
    val fillAlpha by animateFloatAsState(if (active) .9f else .55f, tween(160), label = "barFill")
    Canvas(Modifier.fillMaxWidth().height(24.dp).pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            active = true
            set((down.position.x / size.width).coerceIn(0f, 1f))
            drag(down.id) { it.consume(); set((it.position.x / size.width).coerceIn(0f, 1f)) }
            active = false
        }
    }) {
        val t = thick.toPx()
        val y = center.y
        fun seg(end: Float, color: Color) =
            drawLine(color, Offset(t / 2, y), Offset(max(t / 2, end - t / 2), y), t, StrokeCap.Round)
        seg(size.width, Color.White.copy(.11f))
        val f = value().coerceIn(0f, 1f)
        if (f > 0f) seg(size.width * f, Color.White.copy(fillAlpha))
    }
}

/* rounded triangle on a 24 x 24 grid */
private fun DrawScope.triangle(x: Float, s: Float, alpha: Float = 1f) {
    val u = 32.dp.toPx() / 24
    val path = Path().apply { moveTo(6 * u, 5.5f * u); lineTo(18 * u, 12 * u); lineTo(6 * u, 18.5f * u); close() }
    translate(x - 5.6.dp.toPx(), (size.height - 24 * u) / 2) {
        scale(s, Offset(12 * u, 12 * u)) {
            drawPath(path, Color.White.copy(alpha))
            drawPath(path, Color.White.copy(alpha), style = Stroke(3.6f * u, join = StrokeJoin.Round, cap = StrokeCap.Round))
        }
    }
}

@Composable
fun Skip(back: Boolean, click: () -> Unit) {
    val a = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    Box(Modifier.size(72.dp).press(CircleShape, .86f, flash = true) {
        click()
        scope.launch { a.snapTo(0f); a.animateTo(1f, spring(.7f, 380f)) }
    }, Alignment.Center) {
        Canvas(Modifier.size(37.dp, 32.dp).graphicsLayer { scaleX = if (back) -1f else 1f }) {
            val step = 16.5.dp.toPx()
            val t = a.value
            val o = t.coerceIn(0f, 1f)
            triangle(0f, t, o)
            triangle(t * step, 1f)
            triangle(step + t * step / 2, 1 - o, 1 - o)
        }
    }
}

@Composable
fun PlayPause(playing: Boolean, buffering: Boolean = false, click: () -> Unit) {
    val t by animateFloatAsState(if (playing) 1f else 0f, spring(.6f, 350f), label = "pp")
    val pulse by animateFloatAsState(if (buffering) .55f else 1f, tween(500), label = "pulse")
    Box(Modifier.size(76.dp).press(CircleShape, .86f, flash = true, onClick = click), Alignment.Center) {
        listOf(false, true).forEach { pause ->
            val kk = (if (pause) t else 1 - t).coerceIn(0f, 1f)
            Ico(
                if (pause) PAUSE else PLAY, Color.White,
                modifier = Modifier.size(50.dp)
                    .graphicsLayer { alpha = kk * pulse; scaleX = .3f + .7f * kk; scaleY = scaleX }
                    .blur((8 * (1 - kk)).dp, BlurredEdgeTreatment.Unbounded)
            )
        }
    }
}

/** Bottom action; [badge] draws the queue mode (shuffle / repeat / endless) as a 19dp disc on the top-end corner. */
@Composable
fun Foot(on: Boolean, click: () -> Unit, badge: Glyph? = null, content: @Composable (Color) -> Unit) {
    val bg by animateColorAsState(if (on) Color.White.copy(.9f) else Color.Transparent, label = "foot")
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().press(RoundedCornerShape(10.dp), onClick = click).background(bg), Alignment.Center) {
            content(if (on) Color(0xFF211C33) else Color.White.copy(.6f))
        }
        AnimatedVisibility(badge != null, Modifier.align(Alignment.TopStart).offset(x = 25.dp, y = (-5).dp), enter = fadeIn(), exit = fadeOut()) {
            val lastBadge = remember { mutableStateOf(badge ?: SHUFFLE) }
            badge?.let { lastBadge.value = it }
            Box(Modifier.size(19.dp).background(Color.White.copy(.11f), CircleShape), Alignment.Center) {
                Ico(lastBadge.value, Color.White, Modifier.size(12.dp))
            }
        }
    }
}

@Composable
fun deviceName(): String {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf("This device") }
    DisposableEffect(Unit) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val external = listOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET
        )
        fun update() {
            val dev = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.type in external }
            name = dev?.productName?.toString() ?: "This device"
        }
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) = update()
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) = update()
        }
        am.registerAudioDeviceCallback(callback, null)
        update()
        onDispose { am.unregisterAudioDeviceCallback(callback) }
    }
    return name
}

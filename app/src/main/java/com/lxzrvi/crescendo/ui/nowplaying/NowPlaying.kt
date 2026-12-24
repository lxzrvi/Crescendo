package com.lxzrvi.crescendo.ui.nowplaying

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.data.YouTubeMusic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class Sheet { None, Lyrics, Queue }

/**
 * Draws the Now Playing surface as a morph of the mini player pill: at progress 0 it *is* the pill's
 * rectangle, at 1 it is the full window. Progress is finger-driven (mini swipe-up, NP swipe-down,
 * predictive back) and animated on release – see [NowPlayingSheet].
 */
@Composable
fun NowPlayingHost() {
    if (!NowPlayingSheet.open) return
    val scope = rememberCoroutineScope()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wPx = constraints.maxWidth
        val hPx = constraints.maxHeight
        val pr = NowPlayingSheet.progress.value
        val pillH = with(LocalDensity.current) { 56.dp.toPx() }
        val mini = NowPlayingSheet.miniRect.takeIf { it.width > 0f }
            ?: Rect(16f, hPx * .82f, wPx - 16f, hPx * .82f + pillH)
        val x = lerp(mini.left, 0f, pr)
        val y = lerp(mini.top, 0f, pr)
        val w = lerp(mini.width, wPx.toFloat(), pr)
        val h = lerp(mini.height, hPx.toFloat(), pr)
        val radius = with(LocalDensity.current) { lerp(28.dp.toPx(), 0f, pr) }
        Box(
            Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .graphicsLayer {
                    shape = RoundedCornerShape(radius)
                    clip = true
                    alpha = ((pr - .02f) / .22f).coerceIn(0f, 1f)
                }
                .background(Color(0xFF15121F))
                .layout { measurable, _ ->
                    val placeable = measurable.measure(Constraints.fixed(wPx, hPx))
                    layout(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)) { placeable.place(0, 0) }
                },
        ) {
            NowPlaying(onClose = { scope.launch { NowPlayingSheet.collapse() } })
        }
    }
}

@Composable
fun NowPlaying(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val model = remember { NowPlayingModel() }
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
    var ctrlH by remember { mutableIntStateOf(0) }
    var menu by remember { mutableStateOf(false) }
    val spec = spring<Float>(dampingRatio = .9f, stiffness = 260f)
    fun open(s: Sheet) {
        mode = s; hidden = false
        if (s != Sheet.None) shown = s
        scope.launch { p.animateTo(if (s == Sheet.None) 0f else 1f, spec) }
    }
    /* predictive back: the whole surface shrinks toward the mini player while the gesture is in flight */
    PredictiveBackHandler(true) { events ->
        try {
            events.collect { e -> NowPlayingSheet.drag(1f - .28f * e.progress) }
            if (mode != Sheet.None) { open(Sheet.None); scope.launch { NowPlayingSheet.expand() } } else onClose()
        } catch (e: CancellationException) {
            scope.launch { NowPlayingSheet.expand() }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color(0xFF15121F))) {
        val d = LocalDensity.current
        fun Dp.f() = with(d) { toPx() }
        fun Float.dp_() = with(d) { toDp() }
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val wide = w > h && maxHeight <= 560.dp
        val status = WindowInsets.statusBars.getTop(d).toFloat()
        val cw = if (wide) w / 2 else w
        val titleY = if (wide) max(status, h - ctrlH - 78.dp.f()) else h - ctrlH - 78.dp.f()
        val side = min(h - 40.dp.f(), w / 2 - 40.dp.f())
        val bx = if (wide) (cw - side) / 2 else 0f
        val by = if (wide) (h - side) / 2 else 0f
        val bw = if (wide) side else w
        val bh = if (wide) side else max(120.dp.f(), titleY + 30.dp.f())
        val v = p.value
        val q = v.coerceIn(0f, 1f)
        fun at(x: Float, y: Float, wd: Float, ht: Float) =
            Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.size(wd.dp_(), ht.dp_())

        Crossfade(art.ambient, animationSpec = tween(350), label = "bg") { image ->
            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.High)
        }

        /* gestures shared by cover and title */
        fun Modifier.playerGestures(isCover: Boolean) = this
            .pointerInput(w, h) { detectTapGestures { if (mode != Sheet.None) open(Sheet.None) else if (isCover) open(Sheet.Lyrics) } }
            .pointerInput(w, h) {
                var dx = 0f; var dy = 0f; var axis = 0
                fun end() {
                    if (axis == 2) {
                        if (mode == Sheet.None && dy > 0f) {
                            // finger-follow dismiss: far enough → collapse into the mini player, else spring back
                            scope.launch { if (dy > 110.dp.toPx()) NowPlayingSheet.collapse() else NowPlayingSheet.expand() }
                            return
                        }
                        open(
                            if (mode == Sheet.None) { if (dy < -60.dp.toPx()) Sheet.Queue else Sheet.None }
                            else if (dy > 70.dp.toPx()) Sheet.None else mode
                        )
                    } else if (axis == 1 && mode == Sheet.None) scope.launch {
                        if (abs(dx) > 70.dp.toPx()) {
                            dragX.animateTo(if (dx < 0) -bw else bw, tween(220))
                            if (dx < 0) model.next() else model.prev()
                            dragX.snapTo(0f)
                        } else dragX.animateTo(0f, spec)
                    }
                }
                detectDragGestures(
                    onDragStart = { dx = 0f; dy = 0f; axis = 0 },
                    onDragEnd = { end() }, onDragCancel = { end() }
                ) { change, amount ->
                    change.consume(); dx += amount.x; dy += amount.y
                    if (axis == 0) {
                        axis = if (abs(dx) > abs(dy)) 1 else 2
                        if (axis == 2 && mode == Sheet.None) shown = Sheet.Queue
                    }
                    if (axis == 1 && mode == Sheet.None) scope.launch { dragX.snapTo(dx) }
                    if (axis == 2) scope.launch {
                        val k = dy / 320.dp.toPx()
                        p.snapTo(if (mode == Sheet.None) (-k).coerceIn(0f, 1f) else 1f - k.coerceIn(0f, 1f))
                        if (mode == Sheet.None && dy > 0f) NowPlayingSheet.drag(1f - dy / (h * .85f))
                    }
                }
            }

        /* cover */
        Box(
            at(lerp(bx, 20.dp.f(), v), lerp(by, status + 16.dp.f(), v), lerp(bw, 60.dp.f(), v), lerp(bh, 60.dp.f(), v))
                .graphicsLayer {
                    shape = RoundedCornerShape(lerp(if (wide) 18.dp.toPx() else 0f, 10.dp.toPx(), q))
                    clip = true
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    if (!wide) drawRect(
                        Brush.verticalGradient(lerp(.55f, .999f, q) to Color.Black, 1f to Color.Black.copy(alpha = q)),
                        blendMode = BlendMode.DstIn
                    )
                }
                .playerGestures(true)
        ) {
            Cover(art.cover, Modifier.fillMaxSize().graphicsLayer { translationX = dragX.value })
            if (dragX.value != 0f && model.queue.isNotEmpty()) {
                val left = dragX.value < 0
                val n = model.queue.size
                val other = model.queue[(model.index + if (left) 1 else n - 1) % n]
                Cover(rememberArt(other).cover, Modifier.fillMaxSize().graphicsLayer { translationX = dragX.value + if (left) size.width else -size.width })
            }
        }

        /* title and three dots travel with the cover */
        val tx = if (wide) w / 2 + 28.dp.f() else 28.dp.f()
        Column(
            at(lerp(tx, 92.dp.f(), v), lerp(titleY, status + 21.dp.f(), v), lerp(cw - 100.dp.f(), w - 150.dp.f(), q), 56.dp.f())
                .playerGestures(false)
        ) {
            Text(track.title, fontSize = lerp(24f, 19f, q).sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                when {
                    model.error != null -> model.error!!
                    model.buffering -> "Loading…"
                    else -> track.artist
                },
                fontSize = lerp(17f, 14f, q).sp, color = Color.White.copy(.7f), maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            at(lerp(w - 60.dp.f(), w - 52.dp.f(), v), lerp(titleY + 10.dp.f(), status + 30.dp.f(), v), 32.dp.f(), 32.dp.f())
                .background(Color.White.copy(.15f), CircleShape)
                .clip(CircleShape)
                .clickable { menu = true },
            Alignment.Center
        ) {
            Ico(DOTS, Color.White, Modifier.size(20.dp))
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Add similar songs") }, onClick = {
                    menu = false
                    model.addSimilar { n -> Toast.makeText(ctx, if (n > 0) "Added $n songs" else "Nothing more to add", Toast.LENGTH_SHORT).show() }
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
                DropdownMenuItem(text = { Text("Close player") }, onClick = { menu = false; onClose() })
            }
        }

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
                alpha = ((q - .25f) / .75f).coerceIn(0f, 1f); translationY = (1 - q) * 70.dp.toPx()
            }.nestedScroll(scrollHide)
        ) {
            if (shown == Sheet.Lyrics) Lyrics(model, sheetH.dp_()) else QueueList(model)
        }

        /* controls */
        val hide by animateFloatAsState(if (hidden && !wide) 1f else 0f, tween(420), label = "hide")
        if (!(hidden && !wide && hide == 1f)) Box(
            Modifier.align(Alignment.BottomEnd).width(cw.dp_())
                .onSizeChanged { ctrlH = it.height }
                .graphicsLayer { translationY = hide * size.height * .55f; alpha = 1 - hide; scaleX = 1 - .06f * hide; scaleY = scaleX }
                .blur((14 * hide).dp, BlurredEdgeTreatment.Unbounded)
        ) { Controls(model, mode) { open(it) } }

        /* grab handle – tap to close */
        Box(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 6.dp)
                .size(38.dp, 4.dp).background(Color.White.copy(.55f), CircleShape)
                .clickable(null, null) { if (mode != Sheet.None) open(Sheet.None) else onClose() }
        )
    }
}

/** Real cover + the blurred "ambient" backdrop derived from it (reference pipeline, run on the artwork). */
class Art(val cover: ImageBitmap, val ambient: ImageBitmap)

private val artCache = object : LinkedHashMap<String, Art>(16, .75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Art>?): Boolean = size > 14
}
private val generated = HashMap<List<Color>, Art>()

private fun generatedArt(c: List<Color>): Art = synchronized(generated) {
    generated.getOrPut(c) { val b = coverBitmap(c); Art(b.asImageBitmap(), ambient(b)) }
}

@Composable
fun rememberArt(track: Track): Art {
    val ctx = LocalContext.current
    val key = track.id.ifBlank { "none" }
    val url = hiRes(track.thumbnail)
    val fallback = remember(key) { generatedArt(fallbackColors(track.id)) }
    val art by produceState(synchronized(artCache) { artCache[key] } ?: fallback, key, url) {
        synchronized(artCache) { artCache[key] }?.let { value = it; return@produceState }
        value = fallback
        if (url == null) return@produceState
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                val req = ImageRequest.Builder(ctx).data(url).allowHardware(false).size(640, 640).build()
                (SingletonImageLoader.get(ctx).execute(req) as? SuccessResult)?.image?.toBitmap()
            }.getOrNull()
        } ?: return@produceState
        val a = withContext(Dispatchers.Default) { Art(bmp.asImageBitmap(), ambient(bmp)) }
        synchronized(artCache) { artCache[key] = a }
        value = a
    }
    return art
}

/* generated cover for songs without artwork (and as the instant placeholder) */
private fun coverBitmap(c: List<Color>): Bitmap {
    val b = Bitmap.createBitmap(512, 512, Bitmap.Config.ARGB_8888)
    val cv = android.graphics.Canvas(b)
    cv.drawColor(c[0].toArgb())
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    listOf(Triple(80f, 440f, c[1]), Triple(430f, 420f, c[2]), Triple(370f, 100f, c[3])).forEach { (x, y, col) ->
        paint.shader = android.graphics.RadialGradient(
            x, y, 300f, intArrayOf(col.toArgb(), col.toArgb(), col.copy(0f).toArgb()),
            floatArrayOf(0f, 10f / 300f, 1f), android.graphics.Shader.TileMode.CLAMP,
        )
        cv.drawRect(0f, 0f, 512f, 512f, paint)
    }
    paint.shader = null
    paint.style = android.graphics.Paint.Style.STROKE
    paint.strokeWidth = 2f
    paint.color = 0x30FFFFFF
    cv.drawCircle(256f, 215f, 170f, paint)
    return b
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

@Composable
fun Cover(image: ImageBitmap, modifier: Modifier) {
    Image(image, null, modifier, contentScale = ContentScale.Crop)
}

/** Small list artwork: generated placeholder underneath, real thumbnail on top. */
@Composable
fun SmallCover(track: Track, modifier: Modifier) {
    Box(modifier) {
        Image(remember(track.id) { generatedArt(fallbackColors(track.id)).cover }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (track.thumbnail != null) AsyncImage(track.thumbnail, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/* ---------------------------------------------------------------- glyphs (24 x 24 grid, drawn by hand) */

class Glyph(val fill: String = "", val line: String = "", val w: Float = 2f)
private const val SPK = "M12 5.5L7.5 9.5H4V14.5H7.5L12 18.5Z"
private const val RPT = "M4 11V10C4 8 5.5 7 7.5 7H19M16.5 4L19.5 7L16.5 10M20 13V14C20 16 18.5 17 16.5 17H5M7.5 14L4.5 17L7.5 20"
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
        state = state, modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = height * .2f, bottom = height * .7f)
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

@Composable
fun QueueList(model: NowPlayingModel) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var dragKey by remember { mutableStateOf<String?>(null) }
    var dy by remember { mutableFloatStateOf(0f) }
    var base by remember { mutableIntStateOf(0) }
    val local = remember { mutableStateListOf<Pair<String, Track>>() }
    val rowPx = with(LocalDensity.current) { 64.dp.toPx() }
    fun say(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()

    val live = keyed(model.queue.drop(model.index + 1))
    val items = if (dragKey != null) local else live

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
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
            itemsIndexed(items, key = { _, it -> it.first }) { i, (key, item) ->
                val drag = dragKey == key
                Row(
                    (if (drag) Modifier.zIndex(1f) else Modifier.animateItem())
                        .fillMaxWidth().height(64.dp)
                        .graphicsLayer {
                            if (drag) { translationY = dy; scaleX = 1.02f; scaleY = 1.02f; shadowElevation = 24f; shape = RoundedCornerShape(18.dp) }
                        }
                        .background(if (drag) Color(0xFF4A4560) else Color.Transparent, RoundedCornerShape(18.dp))
                        .clickable { model.go(model.index + 1 + i) }
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmallCover(item, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(item.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.artist, color = Color.White.copy(.6f), fontSize = 12.sp, maxLines = 1)
                    }
                    Ico(
                        DRAG, Color.White.copy(.55f),
                        modifier = Modifier.size(40.dp).pointerInput(key) {
                            fun end() { scope.launch { animate(dy, 0f) { value, _ -> dy = value }; dragKey = null; local.clear() } }
                            detectDragGestures(
                                onDragStart = {
                                    local.clear(); local.addAll(keyed(model.queue.drop(model.index + 1)))
                                    base = model.index + 1
                                    dragKey = key; dy = 0f
                                },
                                onDragEnd = { end() }, onDragCancel = { end() }
                            ) { change, amount ->
                                change.consume(); dy += amount.y
                                val j = local.indexOfFirst { it.first == key }
                                val to = if (dy > rowPx / 2) j + 1 else if (dy < -rowPx / 2) j - 1 else j
                                if (j >= 0 && to != j && to in local.indices) {
                                    local.add(to, local.removeAt(j))
                                    model.move(base + j, base + to)
                                    dy -= (to - j) * rowPx
                                }
                            }
                        }.padding(9.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun RowScope.Pill(icon: Glyph, on: Boolean, click: () -> Unit) {
    val bg by animateColorAsState(if (on) Color.White else Color.White.copy(.13f), label = "pill")
    Box(Modifier.weight(1f).height(40.dp).clip(CircleShape).background(bg).clickable(onClick = click), Alignment.Center) {
        Ico(icon, if (on) Color(0xFF211C33) else Color.White, Modifier.size(22.dp))
    }
}

@Composable
fun Controls(model: NowPlayingModel, mode: Sheet, open: (Sheet) -> Unit) {
    val ctx = LocalContext.current
    val line by remember { derivedStateOf { model.lines[model.lineAt()].text } }
    val gap = if (LocalConfiguration.current.screenHeightDp < 700) .45f else 1f
    val lineAlpha by animateFloatAsState(if (mode == Sheet.Lyrics) 0f else .72f, label = "line")

    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 28.dp, end = 28.dp, bottom = (30 * gap).dp)) {
        AnimatedContent(
            line, Modifier.graphicsLayer { alpha = lineAlpha },
            transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith fadeOut() }, label = "lyric"
        ) {
            Text(it, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().clickable(null, null) { open(Sheet.Lyrics) })
        }
        Spacer(Modifier.height((14 * gap).dp))
        Bar({ model.time / model.dur }, model::seek)
        Times(model)
        Row(Modifier.fillMaxWidth().padding(vertical = (28 * gap).dp), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            Skip(true) { model.prev() }
            PlayPause(model.playing, model.buffering) { model.toggle() }
            Skip(false) { model.next() }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ico(SPEAKER_LOW, Color.White.copy(.7f), Modifier.size(18.dp))
            Box(Modifier.weight(1f).padding(horizontal = 10.dp)) { Bar({ model.volume }, model::vol) }
            Ico(SPEAKER_HIGH, Color.White.copy(.7f), Modifier.size(18.dp))
        }
        Spacer(Modifier.height((34 * gap).dp))
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
            Foot(mode == Sheet.Lyrics, { open(if (mode == Sheet.Lyrics) Sheet.None else Sheet.Lyrics) }) { tint ->
                Ico(QUOTE, tint, Modifier.size(25.dp))
            }
            Foot(false, { runCatching { ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) } }) { tint -> AirPlay(tint) }
            Foot(mode == Sheet.Queue, { open(if (mode == Sheet.Queue) Sheet.None else Sheet.Queue) }) { tint ->
                Ico(LIST, tint, Modifier.size(25.dp))
            }
        }
        Text(deviceName(), color = Color.White.copy(.6f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
fun Times(model: NowPlayingModel) {
    fun fmt(s: Float): String {
        val t = s.toInt().coerceAtLeast(0)
        return if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60) else "%d:%02d".format(t / 60, t % 60)
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Text(fmt(model.time), fontSize = 11.sp, color = Color.White.copy(.6f))
        Text(fmt(model.dur), fontSize = 11.sp, color = Color.White.copy(.6f))
    }
}

/* thumbless bar, grows while held, rounded tip */
@Composable
fun Bar(value: () -> Float, set: (Float) -> Unit) {
    var active by remember { mutableStateOf(false) }
    val thick by animateDpAsState(if (active) 14.dp else 6.dp, spring(.55f, 500f), label = "bar")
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
        seg(size.width, Color.White.copy(.22f))
        val f = value().coerceIn(0f, 1f)
        if (f > 0f) seg(size.width * f, Color.White)
    }
}

/* rounded triangle on a 24 x 24 grid */
private fun DrawScope.triangle(x: Float, s: Float, alpha: Float = 1f) {
    val u = 26.dp.toPx() / 24
    val path = Path().apply { moveTo(6 * u, 5.5f * u); lineTo(18 * u, 12 * u); lineTo(6 * u, 18.5f * u); close() }
    translate(x, (size.height - 24 * u) / 2) {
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
    Box(Modifier.size(72.dp).clip(CircleShape).clickable {
        click()
        scope.launch { a.snapTo(0f); a.animateTo(1f, spring(.7f, 380f)) }
    }, Alignment.Center) {
        Canvas(Modifier.size(42.dp, 32.dp).graphicsLayer { scaleX = if (back) -1f else 1f }) {
            val step = 17.dp.toPx()
            val t = a.value
            val o = t.coerceIn(0f, 1f)
            triangle(0f, t, o)
            triangle(t * step, 1f)
            triangle(step + t * step / 2, 1 - o, 1 - o)
        }
    }
}

@Composable
fun PlayPause(playing: Boolean, buffering: Boolean, click: () -> Unit) {
    val t by animateFloatAsState(if (playing) 1f else 0f, spring(.6f, 350f), label = "pp")
    val pulse by animateFloatAsState(if (buffering) .55f else 1f, tween(500), label = "pulse")
    Box(Modifier.size(76.dp).clip(CircleShape).clickable(onClick = click), Alignment.Center) {
        listOf(false, true).forEach { pause ->
            val k = (if (pause) t else 1 - t).coerceIn(0f, 1f)
            Ico(
                if (pause) PAUSE else PLAY, Color.White,
                modifier = Modifier.size(50.dp)
                    .graphicsLayer { alpha = k * pulse; scaleX = .3f + .7f * k; scaleY = scaleX }
                    .blur((8 * (1 - k)).dp, BlurredEdgeTreatment.Unbounded)
            )
        }
    }
}

@Composable
fun Foot(on: Boolean, click: () -> Unit, content: @Composable (Color) -> Unit) {
    val bg by animateColorAsState(if (on) Color.White else Color.Transparent, label = "foot")
    Box(Modifier.size(44.dp, 40.dp).clip(RoundedCornerShape(11.dp)).background(bg).clickable(onClick = click), Alignment.Center) {
        content(if (on) Color(0xFF211C33) else Color.White.copy(.8f))
    }
}

@Composable
fun AirPlay(tint: Color) {
    Canvas(Modifier.size(26.dp)) {
        val u = size.width / 24
        val c = Offset(12 * u, 11 * u)
        listOf(9f, 5.6f, 2.3f).forEach { r ->
            drawArc(tint, 135f, 270f, false, c - Offset(r * u, r * u),
                Size(2 * r * u, 2 * r * u), style = Stroke(1.8f * u, cap = StrokeCap.Round))
        }
        val tri = Path().apply { moveTo(12 * u, 14.5f * u); lineTo(17 * u, 21 * u); lineTo(7 * u, 21 * u); close() }
        drawPath(tri, tint)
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

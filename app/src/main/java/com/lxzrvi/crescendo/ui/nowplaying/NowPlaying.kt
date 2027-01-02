package com.lxzrvi.crescendo.ui.nowplaying

import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.HazeStyle
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.BiasAlignment
import com.lxzrvi.crescendo.ui.detail.rememberTint
import com.lxzrvi.crescendo.data.Options
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import com.lxzrvi.crescendo.ui.motion.MotionClip
import androidx.compose.foundation.layout.fillMaxHeight
import com.lxzrvi.crescendo.data.LyricsEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import com.lxzrvi.crescendo.data.PlaybackPrefs
import com.lxzrvi.crescendo.ui.settings.EqPanel
import com.lxzrvi.crescendo.ui.detail.PopMenu
import com.lxzrvi.crescendo.core.cri.CRI
import com.lxzrvi.crescendo.data.Downloads
import androidx.compose.foundation.layout.requiredSize
import com.lxzrvi.crescendo.data.UiPrefs
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.music.ExplicitMark
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.produceState
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.provider.Settings
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import com.styropyr0.prismal.effects.vibrancy
import com.styropyr0.prismal.effects.prismalLens
import com.styropyr0.prismal.effects.prismalBlur
import com.styropyr0.prismal.drawPrismalGlass
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.Job
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.material3.Icon
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Density
import androidx.compose.animation.core.VisibilityThreshold
import com.composables.icons.lucide.Lucide
import com.lxzrvi.crescendo.ui.detail.SongMenuPopover
import com.lxzrvi.crescendo.ui.detail.MenuExtra
import com.lxzrvi.crescendo.ui.music.MusicViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlin.math.sign
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.lerp as lerpColor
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
import com.lxzrvi.crescendo.data.LyricsHub
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.data.YouTubeMusic
import com.lxzrvi.crescendo.ui.SpinningLoader
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class Sheet { None, Lyrics, Queue }

/** The growing surface at [e]: from the mini player pill (round ends) to the full screen. */
private fun Density.container(e: Float, size: Size): Pair<Rect, Float> {
    val rest = NowPlayingSheet.pill.takeUnless { it.isEmpty } ?: Rect(0f, size.height, size.width, size.height * 2)
    /* exactly the pill as the finger sees it, swell and all */
    val pill = NowPlayingSheet.swollen(rest, 16.dp.toPx())
    val rect = lerp(pill, Rect(0f, 0f, size.width, size.height), e)
    val card = 36.dp.toPx()
    val radius = if (e < .85f) lerp(pill.height / 2f, card, e / .85f) else lerp(card, 0f, (e - .85f) / .15f)
    return rect to radius
}

/**
 * Stays composed while there is a song, so a swipe never waits for the screen to be built; it is only
 * placed (drawn and touchable) while the surface is open or moving; see [NowPlayingSheet].
 */
@Composable
fun NowPlayingHost() {
    val scope = rememberCoroutineScope()
    val close: () -> Unit = remember(scope) { { scope.launch { NowPlayingSheet.collapse() }; Unit } }
    ArtPreloader()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val showing by remember { derivedStateOf { NowPlayingSheet.target || NowPlayingSheet.progress.value > .02f } }
    LaunchedEffect(showing) { if (showing) { focus.clearFocus(); keyboard?.hide() } }
    val hasTrack by produceState(CRIPlayerManager.state.value.track != null) {
        CRIPlayerManager.state.collect { value = it.track != null }
    }
    if (hasTrack || NowPlayingSheet.open) Box(
        Modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) { if (NowPlayingSheet.open) placeable.place(0, 0) }
        }
    ) { NowPlaying(close) }
}

/** Decodes the covers around the current song ahead of time, so a change never shows the default cover. */
@Composable
private fun ArtPreloader() {
    val ctx = LocalContext.current
    LaunchedEffect(CRIArtworkSettings.quality) {
        CRIPlayerManager.state
            .map { st -> listOf(0, 1, -1, 2).mapNotNull { st.queue.getOrNull(st.index + it) } }
            .distinctUntilChanged()
            .collectLatest { near -> near.forEach { loadArt(ctx, it) } }
    }
}

@Composable
fun NowPlaying(onClose: () -> Unit) {
    val ctx = LocalContext.current
    val model = remember { NowPlayingModel().apply { s = CRIPlayerManager.state.value; tick() } }
    LaunchedEffect(Unit) { CRIPlayerManager.state.collect { model.s = it } }
    val visible = NowPlayingSheet.open
    LaunchedEffect(visible) { while (visible) { withFrameNanos { }; model.tick() } }
    val screen = LocalView.current
    val awake = visible && UiPrefs.keepAwake && model.playing
    DisposableEffect(awake) {
        screen.keepScreenOn = awake
        onDispose { screen.keepScreenOn = false }
    }

    val track = model.current ?: Track(id = "", title = "Nothing playing", artist = "Pick a song to start")
    val art = rememberArt(track)

    /* lyrics follow the current song */
    val provider = LyricsHub.provider
    val ownFiles = LyricsHub.customVersion
    LaunchedEffect(track.id, visible, provider, ownFiles) {
        val wanted = "${track.id}|${provider.name}|$ownFiles"
        if (!visible || track.id.isBlank() || model.lyricsFor == wanted) return@LaunchedEffect
        model.lyrics = null
        model.lyricsSource = null
        model.lyricsLoading = true
        val seconds = track.durationSeconds ?: (CRIPlayerManager.state.value.durationMs / 1000).toInt()
        val found = LyricsHub.find(track, seconds)
        model.lyrics = found?.lyrics
        model.lyricsSource = found?.source
        model.lyricsLoading = false
        model.lyricsFor = wanted
    }

    val scope = rememberCoroutineScope()
    val p = remember { Animatable(0f) }
    val dragX = remember { Animatable(0f) }
    var swipeTo by remember { mutableStateOf<Track?>(null) }
    var mode by remember { mutableStateOf(Sheet.None) }
    var shown by remember { mutableStateOf(Sheet.Queue) }
    var hidden by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf(false) }
    var customArt by remember { mutableStateOf(false) }
    val menuHaze = NowPlayingSheet.playerHaze
    val stage = rememberPrismalGlassLayer()
    val vm: MusicViewModel = viewModel()
    var toast by remember { mutableStateOf<String?>(null) }
    var toastId by remember { mutableIntStateOf(0) }
    val spec = spring<Float>(dampingRatio = .93f, stiffness = 260f)
    fun say(s: String) { toast = s; toastId++ }
    val travelling = remember { arrayOfNulls<Job>(1) }
    val pending = remember { intArrayOf(-1) }
    fun open(s: Sheet, fling: Float = 0f, released: Boolean = false) {
        mode = s; hidden = false
        if (s != Sheet.None) shown = s
        /* travel from wherever the finger left it, at a pace the eye can follow: a fling must not teleport the cover */
        val to = if (s == Sheet.None) 0f else 1f
        travelling[0]?.cancel()
        travelling[0] = scope.launch {
            val from = p.value
            val far = abs(to - from)
            val time = if (released) .34f + .24f * far else .17f + .15f * far
            /* the finger's speed is the curve's starting slope, never enough to overshoot */
            val way = if (to >= from) 1f else -1f
            val lead = (fling * way * time).coerceIn(0f, 2.6f * far) * way
            var s = 0f
            var last = withFrameNanos { it }
            while (s < 1f) {
                val now = withFrameNanos { it }
                /* a slow frame advances one ordinary step: the cover is seen all the way, never jumping ahead */
                s = (s + ((now - last) / 1e9f).coerceAtMost(.022f) / time).coerceAtMost(1f)
                last = now
                val s2 = s * s
                val s3 = s2 * s
                p.snapTo((from * (2 * s3 - 3 * s2 + 1) + lead * (s3 - 2 * s2 + s) + to * (3 * s2 - 2 * s3)).coerceIn(0f, 1f))
            }
        }
    }
    var lastToast by remember { mutableStateOf("") }
    LaunchedEffect(toastId) {
        toast?.let { lastToast = it; delay(1400); toast = null }
    }

    /* closed: the next opening starts fresh */
    LaunchedEffect(visible) {
        if (!visible) {
            mode = Sheet.None
            hidden = false
            menu = false
            customArt = false
            output = false
            p.snapTo(0f)
            dragX.snapTo(0f)
        }
    }

    /* cover slides in from the side after next / previous */
    val slide = remember { Animatable(0f) }
    var slideDir by remember { mutableIntStateOf(1) }
    fun skip(dir: Int) {
        slideDir = dir
        scope.launch {
            slide.snapTo(1f)
            if (dir > 0) model.next() else model.prev()
            slide.animateTo(0f, tween(380))
        }
    }

    /* predictive back: a sheet peeks closed first; otherwise the player sinks back towards the pill */
    var backing by remember { mutableStateOf(false) }
    var touching by remember { mutableStateOf(false) }
    /* registered anew at each opening, so it outranks pages opened while the player sat closed */
    if (visible) {
        PredictiveBackHandler(NowPlayingSheet.target) { events ->
            val from = mode
            backing = true
            try {
                events.collect { e ->
                    /* only a small, eased step towards closing is previewed; letting go completes it */
                    if (from == Sheet.None) scope.launch {
                        val step = 1f - (1f - e.progress) * (1f - e.progress)
                        NowPlayingSheet.progress.animateTo(1f - .1f * step, spring(1f, 700f))
                    }
                    else p.snapTo(1f - .35f * e.progress)
                }
                if (from != Sheet.None) open(Sheet.None)
                else onClose()
            } catch (e: CancellationException) {
                if (from == Sheet.None) scope.launch { NowPlayingSheet.expand() } else open(from)
            } finally {
                backing = false
            }
        }
    }

    /* whatever interrupts a gesture or an animation, the player never stays half open */
    LaunchedEffect(Unit) {
        snapshotFlow {
            val v = NowPlayingSheet.progress.value
            !NowPlayingSheet.progress.isRunning && !touching && !backing && !NowPlayingSheet.armed && v > .001f && v < .999f
        }.collectLatest { stuck ->
            if (stuck) {
                delay(160)
                scope.launch { if (NowPlayingSheet.target) NowPlayingSheet.expand() else NowPlayingSheet.collapse() }
            }
        }
    }

    /* the pill's live glass grows with it and thins out in step with the finger: no switch to a frosted sheet */
    val growing by remember { derivedStateOf { NowPlayingSheet.progress.value in .001f.. .995f } }
    val liquid = NowPlayingSheet.liquid
    /* the glass asks for its shape outside any density scope */
    val density = LocalDensity.current
    /* liquid effect off: the same growing shape, filled plainly */
    if (growing && !UiPrefs.liquid) Box(
        Modifier.fillMaxSize().drawBehind {
            val e = NowPlayingSheet.progress.value.coerceIn(0f, 1f)
            val (rect, round) = container(e, size)
            drawRoundRect(
                lerpColor(NowPlayingSheet.glass.copy(alpha = .96f), Color(0xFF15121F), e * e * (3f - 2f * e)),
                rect.topLeft, rect.size, CornerRadius(round.coerceAtLeast(0f)),
            )
        }
    )
    if (growing && liquid != null && UiPrefs.liquid) Box(
        Modifier.layout { measurable, constraints ->
            val full = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
            val (rect, _) = container(NowPlayingSheet.progress.value.coerceIn(0f, 1f), full)
            val placeable = measurable.measure(
                Constraints.fixed(rect.width.roundToInt().coerceAtLeast(1), rect.height.roundToInt().coerceAtLeast(1))
            )
            layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(rect.left.roundToInt(), rect.top.roundToInt()) }
        }.drawPrismalGlass(
            backdrop = liquid,
            shape = {
                val (_, round) = with(density) { container(NowPlayingSheet.progress.value.coerceIn(0f, 1f), Size(1f, 1f)) }
                RoundedCornerShape(round.coerceAtLeast(0f))
            },
            effects = {
                val left = 1f - NowPlayingSheet.progress.value.coerceIn(0f, 1f)
                vibrancy()
                prismalBlur(4.dp.toPx() * left)
                prismalLens(16.dp.toPx() * left, 28.dp.toPx() * left)
            },
            depthShadow = null,
            onDrawSurface = {
                val e = NowPlayingSheet.progress.value.coerceIn(0f, 1f)
                drawRect(lerpColor(NowPlayingSheet.glass, Color(0xFF15121F), e * e * (3f - 2f * e)))
            },
        )
    )

    BoxWithConstraints(
        Modifier.fillMaxSize()
            .graphicsLayer {
                val e = NowPlayingSheet.progress.value.coerceIn(0f, 1f)
                val (rect, round) = container(e, size)
                shape = RectShape(rect, round)
                clip = e < 1f
                alpha = if (e <= .001f) 0f else 1f
            }
            .drawWithContent {
                val e = NowPlayingSheet.progress.value.coerceIn(0f, 1f)
                /* fully open (or before the glass is ready) the screen stands on its own colour */
                if (e >= .995f || (e > 0f && NowPlayingSheet.liquid == null)) drawRect(Color(0xFF15121F))
                drawContent()
            }
            /* nothing reaches the pages underneath */
            .pointerInput(Unit) {}
            /* only watches whether a finger is down; consumes nothing */
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    touching = true
                    try {
                        do { val event = awaitPointerEvent(PointerEventPass.Initial) } while (event.changes.any { it.pressed })
                    } finally {
                        touching = false
                    }
                }
            }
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
        /* the Crescendo look: a floating cover card, centred names, glass controls */
        val cr = style() == 2 && !wide
        /* the cover as the whole background, or as a card */
        val full = cr && Options.int("cresCover", 1) == 1
        val titleY = when {
            wide -> max(status, h - ctrlH - 78.dp.f())
            cr -> h - navBottom - 170.dp.f()
            else -> h - navExtra - (373 * k + 24).dp.f()
        }
        val side = min(h - 40.dp.f(), w / 2 - 40.dp.f())
        /* Material style: a rounded square in the space above the song's name */
        val m3 = expressive() && !wide
        val square = max(120.dp.f(), min(w - 48.dp.f(), titleY - status - 56.dp.f()))
        /* covers that are whole rounded cards rather than melting into the page */
        val cards = m3 || cr
        val bx = when { wide -> (cw - side) / 2; full -> 0f; cr -> 10.dp.f(); m3 -> (w - square) / 2; else -> 0f }
        val by = when { wide -> (h - side) / 2; full -> 0f; cr -> status + 66.dp.f(); m3 -> status + 32.dp.f() + (titleY - status - 44.dp.f() - square) / 2; else -> 0f }
        val bw = when { wide -> side; full -> w; cr -> w - 20.dp.f(); m3 -> square; else -> w }
        /* the cover runs from the very top down to the song name; it is cropped from the sides, never the top */
        val bh = when {
            wide -> side
            full -> h
            cr -> max(160.dp.f(), h - status - 66.dp.f() - 204.dp.f() - navBottom)
            m3 -> square
            else -> max(120.dp.f(), titleY + 16.dp.f())
        }
        /* how far apart two covers travel: in Material style they come in from the edge of the screen */
        val apart = if (cards) w else bw
        /* how far the cover's foot moves when a sheet opens: the finger and the cover stay together */
        val travel = max(320.dp.f(), (if (full) h * .7f else bh) - status - 76.dp.f())
        val v = p.value
        val q = v.coerceIn(0f, 1f)
        fun at(x: Float, y: Float, wd: Float, ht: Float) =
            Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.size(wd.dp_(), ht.dp_())

        /* ambient backdrop from the artwork; follows the finger towards the next song's colours */
        val swipeDir by remember { derivedStateOf { dragX.value.sign.toInt() } }
        val other = if (swipeDir == 0) null else swipeTo ?: model.queue.getOrNull(model.index + if (swipeDir < 0) 1 else -1)
        val otherArt = other?.takeIf { it.id != track.id }?.let { rememberArt(it) }
        val dotsX = if (cr) w - 52.dp.f() else w - 56.dp.f()
        val dotsY = if (cr) status + 8.dp.f() else lerp(titleY + 6.dp.f(), status + 26.dp.f(), v)
        /* Material style can sit on one plain colour taken from the cover */
        val solid = expressive() && Options.int("m3bg") == 1
        val flat = rememberTint(track.thumbnail)

        /* container transform: how far out of the pill we are, and how far the content still has to rise */
        val e = NowPlayingSheet.progress.value.coerceIn(0f, 1f)
        val pill = NowPlayingSheet.pill
        val pillTop = if (pill.isEmpty) h else pill.top
        val rise = lerp(pillTop, 0f, e)
        val content = Modifier.graphicsLayer {
            translationY = rise
            alpha = ((e - .08f) / .5f).coerceIn(0f, 1f)
        }

        /* gestures shared by cover and title – measured in root coordinates because both nodes move while dragged */
        @Composable
        fun Modifier.playerGestures(isCover: Boolean): Modifier {
            val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
            return this
                .onGloballyPositioned { coords[0] = it }
                .pointerInput(w, h) { detectTapGestures { if (mode != Sheet.None) open(Sheet.None) else if (isCover) open(Sheet.Lyrics) } }
                .pointerInput(w, h, pillTop, travel, apart) {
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
                                if (mode == Sheet.None || dy > 70.dp.toPx()) Sheet.None else mode,
                                -v.y / travel.coerceAtLeast(1f),
                                released = true,
                            )
                        } else if (axis == 1 && mode == Sheet.None) scope.launch {
                            val to = model.index + if (dx < 0) 1 else -1
                            val next = model.queue.getOrNull(to)
                            if (next != null && (abs(dx) > bw * .25f || abs(v.x) > 900f)) {
                                swipeTo = next
                                pending[0] = to
                                dragX.animateTo(if (dx < 0) -apart else apart, spring(1f, 700f), v.x)
                                pending[0] = -1
                                model.go(to)
                                withTimeoutOrNull(600) { snapshotFlow { model.index }.first { it == to } }
                                dragX.snapTo(0f)
                                swipeTo = null
                            } else dragX.animateTo(0f, spec)
                        }
                    }
                    fun cancel() {
                        if (axis == 1) scope.launch { dragX.animateTo(0f, spec) }
                        if (axis == 2) {
                            open(mode)
                            if (mode == Sheet.None) scope.launch { NowPlayingSheet.expand() }
                        }
                    }
                    detectDragGestures(
                        onDragStart = {
                            travelling[0]?.cancel(); start = root(it); dx = 0f; dy = 0f; axis = 0; tracker.resetTracking()
                            /* still sliding to the last song: land on it now */
                            val landing = pending[0]
                            if (landing >= 0) {
                                pending[0] = -1
                                model.go(landing)
                                swipeTo = null
                                scope.launch { dragX.snapTo(0f) }
                            }
                        },
                        onDragEnd = { end() }, onDragCancel = { cancel() }
                    ) { change, amount ->
                        change.consume()
                        // the first call carries the movement past touch slop – start from before it, or every swipe reads as vertical
                        if (axis == 0) start = root(change.position - amount)
                        val now = root(change.position)
                        tracker.addPosition(change.uptimeMillis, now)
                        dx = now.x - start.x; dy = now.y - start.y
                        if (axis == 0) {
                            axis = if (abs(dx) > abs(dy)) 1 else 2
                            /* up and down is measured from where the drag was recognised, or the cover jumps by the slop */
                            if (axis == 2) { start = now; dx = 0f; dy = 0f }
                        }
                        if (axis == 1 && mode == Sheet.None) scope.launch {
                            val open = model.queue.getOrNull(model.index + if (dx < 0) 1 else -1) != null
                            dragX.snapTo(if (open) dx else dx * .25f)   // rubber band at the ends of the queue
                        }
                        if (axis == 2) scope.launch {
                            val kk = dy / travel
                            p.snapTo(if (mode == Sheet.None) 0f else 1f - kk.coerceIn(0f, .84f))
                            if (mode == Sheet.None) NowPlayingSheet.drag(1f - max(0f, dy) / pillTop.coerceAtLeast(1f))
                        }
                    }
                }
        }

        /* where the parts are on their way out of the mini player; the cover and the names both use it */
        val swellPx = 16.dp.f()
        val rest = NowPlayingSheet.swollen(pill, swellPx)
        val grown = with(d) { container(e, Size(w, h)) }.first
        /* The mini player itself rides up on the growing shape, spaced exactly as it was; its parts
           only begin to open out once the shape is well on its way. */
        val part = e * e * (3f - 2f * e)
        /* they keep their places from left and right and only rise with the shape's top edge */
        fun ride(r: Rect): Rect = if (pill.isEmpty) r else r.translate(0f, grown.top - rest.top)
        fun fly(from: Float, to: Float) = lerp(from, to, part)
        /* from the part's place in the pill to its place on the screen, both measured inside the shape */
        fun flyX(from: Float, to: Float) = grown.left + lerp(from - grown.left, to, part)
        fun flyY(from: Float, to: Float) = grown.top + lerp(from - grown.top, to, part)
        val thumb = ride(NowPlayingSheet.swollen(NowPlayingSheet.thumb, swellPx).takeUnless { it.isEmpty } ?: Rect(20.dp.f(), h, 66.dp.f(), h + 46.dp.f()))
        /* what the controls' blur sees: the cover, and the queue or lyrics passing under them */
        val under = remember { HazeState() }
        /* what the menu blurs: the whole player as seen, text and controls included */
        Box(Modifier.fillMaxSize().hazeSource(menuHaze)) {
        /* backdrop and cover: what the Crescendo controls' live glass looks through */
        Box(Modifier.fillMaxSize().then(if (cr) Modifier.hazeSource(under, 0f).prismalGlassLayer(stage) else Modifier)) {
        if (cr) Crossfade(art.soft, Modifier.fillMaxSize(), tween(600), label = "blurred") { soft ->
            CrescendoBackdrop(
                soft,
                open = { p.value.coerceIn(0f, 1f) },
                visible = { (NowPlayingSheet.progress.value / .55f).coerceIn(0f, 1f) },
            )
        } else         Backdrop(
            art.ambient,
            otherArt?.takeUnless { it.isDefault }?.ambient,
            amount = { (abs(dragX.value) / bw.coerceAtLeast(1f)).coerceIn(0f, 1f) },
            visible = { (NowPlayingSheet.progress.value / .55f).coerceIn(0f, 1f) },
        )
        /* behind the queue or lyrics the upper part is a spread of soft colour patches, not columns */
        if (!cr) Crossfade(art.mesh, Modifier.fillMaxSize().graphicsLayer {
            alpha = p.value.coerceIn(0f, 1f) * ((NowPlayingSheet.progress.value - .06f) / .9f).coerceIn(0f, 1f)
            compositingStrategy = CompositingStrategy.Offscreen
        }.drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(.45f to Color.Black, .8f to Color.Transparent), blendMode = BlendMode.DstIn)
        }, tween(500), label = "mesh") { mesh ->
            Image(mesh, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.High)
        }
        if (solid) Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = (NowPlayingSheet.progress.value / .55f).coerceIn(0f, 1f) }
                .background(lerpColor(flat.dominant, Color.Black, .55f))
        )

        /* cover – flies out of the mini player thumbnail */
        Box(
            at(
                flyX(thumb.left, lerp(bx, (if (cr) 18 else 20).dp.f(), v)),
                flyY(thumb.top, lerp(by, status + (if (cr) 69 else 16).dp.f(), v)),
                fly(thumb.width, lerp(bw, (if (cr) 68 else 60).dp.f(), v)),
                fly(thumb.height, lerp(bh, (if (cr) 68 else 60).dp.f(), v)),
            )
                .graphicsLayer {
                    /* resting in Material style, nothing clips the box: each cover carries its own corners */
                    if (cards && e > .999f && v < .001f) return@graphicsLayer
                    val open = if (wide) 18.dp.toPx() else if (full) 0f else if (cr) 20.dp.toPx() else if (m3) 28.dp.toPx() else 0f
                    val own = lerp(open, (if (cr) 14 else 10).dp.toPx(), q)
                    shape = RoundedCornerShape(lerp(thumb.width / 2f, own, part))
                    clip = true
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    if (!wide && !cards) meltBottom((1f - q) * e)
                }
                .playerGestures(true)
        ) {
            val card = if (!cards) Modifier else Modifier.graphicsLayer {
                shape = RoundedCornerShape(lerp((if (full) 0 else if (cr) 20 else 28).dp.toPx(), (if (cr) 14 else 10).dp.toPx(), q))
                clip = true
                if (cr && !full) shadowElevation = 18.dp.toPx() * e
            }.drawWithContent {
                drawContent()
                if (cr) {
                    val line = 1.dp.toPx()
                    drawRoundRect(
                        Color.White.copy(.14f * e * (if (full) q else 1f)), Offset(line / 2, line / 2), Size(size.width - line, size.height - line),
                        CornerRadius(lerp((if (full) 0 else 20).dp.toPx(), 14.dp.toPx(), q)), style = Stroke(line),
                    )
                }
            }
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val d = dragX.value
                    val nothing = d != 0f && model.queue.getOrNull(model.index + if (d < 0) 1 else -1) == null
                    if (nothing) {
                        scaleX = 1f + abs(d) / size.width * .5f
                        transformOrigin = TransformOrigin(if (d < 0) 1f else 0f, .5f)
                    }
                    translationX = (if (nothing) 0f else d) + slide.value * slideDir * 40.dp.toPx()
                    alpha = 1f - slide.value
                }.then(card)
            ) { key(track.id) { Cover(art, Modifier.fillMaxSize()) { if (wide || cards) 0f else (1f - q) * e } } }
            /* a moving cover, only while the player rests open on the picture itself */
            val resting by remember {
                derivedStateOf { NowPlayingSheet.target && NowPlayingSheet.progress.value > .995f && dragX.value == 0f }
            }
            if (resting && mode == Sheet.None) key(track.id) {
                MotionClip(track.title, track.artist, track.album, Modifier.fillMaxSize().then(card))
            }
            if (otherArt != null) {
                Cover(
                    otherArt,
                    Modifier.fillMaxSize().graphicsLayer {
                        val gap = if (cards) w else size.width
                        translationX = dragX.value + if (dragX.value < 0) gap else -gap
                    }.then(card)
                ) { if (wide || cards) 0f else (1f - q) * e }
            }
        }

        }

        /* the pill's buttons ride along with the shape for the first part of the way, then fade */
        if (e < .3f && !pill.isEmpty) {
            @Composable
            fun rider(r: Rect, glyph: @Composable () -> Unit) {
                if (r.isEmpty) return
                Box(
                    at(r.left, r.top, r.width, r.height).graphicsLayer {
                        val now = NowPlayingSheet.progress.value.coerceIn(0f, 1f)
                        val (rect, _) = container(now, Size(w, h))
                        translationY = rect.top - pill.top
                        alpha = if (now <= 0f) 0f else 1f - now / .3f
                    },
                    Alignment.Center
                ) { glyph() }
            }
            rider(NowPlayingSheet.swollen(NowPlayingSheet.playRect, swellPx)) { PlayGlyph(model.playing, NowPlayingSheet.titleColor) }
            rider(NowPlayingSheet.swollen(NowPlayingSheet.nextRect, swellPx)) { NextGlyph(NowPlayingSheet.titleColor) }
        }

        /* title and artist travel out of the mini player; star and three dots fade in beside them */
        val tx = if (wide) w / 2 + 24.dp.f() else 24.dp.f()
        val textX = lerp(if (cr) 72.dp.f() else tx, (if (cr) 100 else 92).dp.f(), v)
        val textY = lerp(titleY, status + (if (cr) 80 else 21).dp.f(), v)
        val textW = if (cr) lerp(w - 144.dp.f(), w - 178.dp.f(), q) else lerp(cw - (if (wide) 160 else 136).dp.f(), w - 204.dp.f(), q)
        /* centred while the Crescendo card rests, from the left in the pill and beside a sheet */
        val lean = if (cr) -1f + part * (1f - q) else -1f
        val miniTitle = ride(NowPlayingSheet.swollen(NowPlayingSheet.title, swellPx).takeUnless { it.isEmpty } ?: Rect(textX, pillTop, textX + textW, pillTop + 24.dp.f()))
        val miniArtist = NowPlayingSheet.swollen(NowPlayingSheet.artist, swellPx).takeUnless { it.isEmpty }?.let(::ride) ?: miniTitle.translate(0f, miniTitle.height)
        val titleLine = lerp(26f, 21f, q)
        Row(
            at(flyX(miniTitle.left, textX), flyY(miniTitle.top, textY), fly(miniTitle.width, textW), fly(miniTitle.height, titleLine.dp.f()))
                .zIndex(2f)
                .playerGestures(false),
            horizontalArrangement = Arrangement.spacedBy(0.dp, BiasAlignment.Horizontal(lean)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                track.title,
                fontSize = lerp(13f, lerp(if (cr) 18f else 20f, 16f, q), e).sp, lineHeight = lerp(24f, titleLine, e).sp,
                fontWeight = if (e < .5f) FontWeight.SemiBold else FontWeight.ExtraBold,
                color = lerpColor(NowPlayingSheet.titleColor, Color.White, (e / .4f).coerceAtMost(1f)), maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (track.explicit) ExplicitMark(Color.White.copy(.75f))
        }
        Box(
            at(
                flyX(miniArtist.left, textX), flyY(miniArtist.top, textY + titleLine.dp.f()),
                fly(miniArtist.width, textW), fly(miniArtist.height, lerp(22f, 18f, q).dp.f())
            ).zIndex(2f).playerGestures(false),
            contentAlignment = BiasAlignment(lean, -1f),
        ) {
            Text(
                when {
                    model.error != null -> model.error!!
                    model.buffering -> "Loading…"
                    else -> track.artist
                },
                fontSize = lerp(11f, lerp(if (cr) 13f else 16f, 13f, q), e).sp, lineHeight = lerp(24f, lerp(22f, 18f, q), e).sp,
                color = lerpColor(NowPlayingSheet.artistColor, Color.White.copy(.62f), (e / .4f).coerceAtMost(1f)),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        /* with the queue or lyrics open, the whole header (cover, name) pulls down to close */
        if (mode != Sheet.None) Box(
            at(0f, 0f, cw, status + (if (cr) 150 else 92).dp.f())
                .pointerInput(Unit) { detectTapGestures { open(Sheet.None) } }
                .pointerInput(Unit) {
                    var dy = 0f
                    val tracker = VelocityTracker()
                    detectVerticalDragGestures(
                        onDragStart = { travelling[0]?.cancel(); dy = 0f; tracker.resetTracking() },
                        onDragEnd = {
                            open(if (dy > 56.dp.toPx() || tracker.calculateVelocity().y > 700f) Sheet.None else mode)
                        },
                        onDragCancel = { open(mode) },
                    ) { change, amount ->
                        change.consume()
                        dy += amount
                        tracker.addPosition(change.uptimeMillis, change.position)
                        scope.launch { p.snapTo(1f - (dy / travel).coerceIn(0f, 1f)) }
                    }
                }
        )

        val fav = Favorites.has(track.id)
        val glass = Color.White.copy(.11f)
        if (cr) {
            /* top bar: close at the left; output and menu at the right */
            Box(at(12.dp.f(), status + 8.dp.f(), 40.dp.f(), 40.dp.f()).then(content)) {
                BlurRound(stage, { if (mode != Sheet.None) open(Sheet.None) else onClose() }) {
                    Icon(Ios.ChevronDown, "Close", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
            Box(at(w - 100.dp.f(), status + 8.dp.f(), 40.dp.f(), 40.dp.f()).then(content)) {
                val out = deviceName()
                BlurRound(stage, { output = true }) {
                    Ico(if (out == "This device") AIRPLAY else HEADPHONES, Color.White, Modifier.size(22.dp))
                }
            }
            Box(at(dotsX, dotsY, 40.dp.f(), 40.dp.f()).then(content)) {
                BlurRound(stage, { menu = true }) { Ico(DOTS, Color.White, Modifier.size(24.dp)) }
            }
            /* like, at the right of the name wherever the name goes */
            Box(at(lerp(w - 64.dp.f(), w - 62.dp.f(), q), lerp(titleY + 2.dp.f(), status + 81.dp.f(), v), 44.dp.f(), 44.dp.f()).then(content).zIndex(2f)) {
                GlassRound(if (fav) STAR_ON else STAR, 44, stage, blur = if (full) 22.dp else 6.dp) {
                    if (track.id.isNotBlank()) say(if (Favorites.toggle(track)) "Added to favourites" else "Removed from favourites")
                }
            }
        } else {
            Box(
                at(dotsX - 46.dp.f(), dotsY, 36.dp.f(), 36.dp.f()).then(content)
                    .clip(CircleShape).background(glass)
                    .clickable(enabled = track.id.isNotBlank()) { say(if (Favorites.toggle(track)) "Added to favourites" else "Removed from favourites") },
                Alignment.Center
            ) {
                Ico(if (fav) STAR_ON else STAR, Color.White, Modifier.size(23.dp))
            }
            Box(
                at(dotsX, dotsY, 36.dp.f(), 36.dp.f()).then(content)
                    .clip(CircleShape).background(glass)
                    .clickable { menu = true },
                Alignment.Center
            ) {
                Ico(DOTS, Color.White, Modifier.size(26.dp))
            }
        }
        /* lyrics / queue */
        val sheetTop = status + (if (cr) 146 else 92).dp.f()
        val whole = h - sheetTop
        val foot = ctrlH + 4.dp.f()
        /* Crescendo's lists run to the foot of the screen and show, blurred, behind its controls */
        val sheetH by animateFloatAsState(
            if (wide || cr || hidden && mode != Sheet.None) whole else max(80.dp.f(), h - foot - sheetTop), spring(stiffness = 300f), label = "sheet"
        )
        val tucked = hidden && mode != Sheet.None && !wide
        val hide by animateFloatAsState(if (tucked) 1f else 0f, tween(420), label = "hide")
        val beneath = if (cr) (132.dp.f() + navBottom).dp_() * (1f - hide) else 0.dp
        val scrollHide = remember {
            object : NestedScrollConnection {
                var run = 0f
                override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                    if (lyricsToolOpen) { run = 0f; hidden = false }
                    else if (source == NestedScrollSource.UserInput && mode != Sheet.None) {
                        /* only a real change of direction counts, or the controls flicker in and out */
                        val dy = if (consumed.y != 0f) consumed.y else available.y
                        run = if (dy * run < 0f) dy else run + dy
                        if (run < -48f) hidden = true else if (run > 48f) hidden = false
                    }
                    return Offset.Zero
                }
            }
        }
        if (m3 && q > .01f) {
            val tone = rememberTint(track.thumbnail)
            Box(
                at(0f, sheetTop - 6.dp.f(), cw, h - sheetTop + 6.dp.f())
                    .graphicsLayer { alpha = q * e; translationY = (1 - q) * 120.dp.toPx() + rise }
                    .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                    .background(lerpColor(tone.deep, Color.Black, .25f).copy(.55f))
            )
        }
        /* the list is built while the player rests, so the first swipe up never stalls on it */
        val ready = NowPlayingSheet.open && !growing
        Box(Modifier.fillMaxSize().then(if (cr) Modifier.hazeSource(under, 1f) else Modifier)) {
        listOf(Sheet.Lyrics, Sheet.Queue).forEach { sheet ->
            key(sheet) {
                val current = shown == sheet
                if (ready || (current && q > .01f)) Box(
                    at(0f, sheetTop, cw, sheetH).graphicsLayer {
                        alpha = ((q - .25f) / .75f).coerceIn(0f, 1f) * e
                        /* parked below the screen until it is wanted, so it takes no touches */
                        translationY = if (!current || q <= .01f || (mode == Sheet.None && !touching && q < .35f)) h * 2 else (1 - q) * 70.dp.toPx() + rise
                    }.nestedScroll(scrollHide)
                ) {
                    if (sheet == Sheet.Lyrics) Lyrics(model, sheetH.dp_(), current && q > .01f, beneath) else QueueList(model, ::say, beneath)
                }
            }
        }
        }

        /* the live blur under the controls: always there over a full cover, and behind the queue and lyrics */
        if (cr && (full || q > .01f)) {
            val top = lerp(titleY - 56.dp.f(), h - navBottom - 176.dp.f(), q)
            val tall = max(1f, h - top)
            val soften = (64.dp.f() / tall).coerceIn(0f, 1f)
            Box(
                at(0f, top, w, tall).zIndex(1f)
                    .graphicsLayer { alpha = ((e - .85f) / .15f).coerceIn(0f, 1f) * (if (full) 1f else q) * (1f - hide) }
                    .hazeEffect(
                        under,
                        HazeStyle(
                            backgroundColor = Color.Black,
                            tints = listOf(HazeTint(Color.Black.copy(if (UiPrefs.liquid) .34f else .74f))),
                            blurRadius = if (UiPrefs.liquid) 30.dp else 0.dp,
                            noiseFactor = 0f,
                            fallbackTint = HazeTint(Color.Black.copy(.72f)),
                        ),
                    ) { mask = Brush.verticalGradient(0f to Color.Transparent, soften to Color.Black) }
            )
        }

        /* controls – absolute slots measured from the bottom, scaled by k */
        if (cr) {
            if (!(tucked && hide == 1f)) Box(
                Modifier.align(Alignment.BottomCenter).zIndex(3f).navigationBarsPadding().then(content)
                    .graphicsLayer { translationY = hide * size.height * .6f; alpha = 1 - hide; scaleX = 1 - .08f * hide; scaleY = scaleX }
            ) { CrescendoDock(model, mode, stage, if (full) 22.dp else 6.dp, ::skip) { open(it) } }
        } else if (!(tucked && hide == 1f)) Box(
            Modifier.align(Alignment.BottomEnd).width(cw.dp_())
                .padding(bottom = navExtra.dp_())
                .height((350 * k).dp)
                .then(content)
                .graphicsLayer { translationY = hide * size.height * .55f; alpha = 1 - hide; scaleX = 1 - .06f * hide; scaleY = scaleX }
        ) { Controls(model, mode, k, sx, ::skip, { output = true }, { details = true }) { open(it) } }

        /* grab handle – tap to close */
        if (!cr) Box(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp).then(content)
                .size(33.dp, 4.dp).background(Color.White.copy(.55f), CircleShape)
                .clickable(null, null) { if (mode != Sheet.None) open(Sheet.None) else onClose() }
        )

        }

        /* menus and cards stand above the source, so they can blur it */
        if (menu && track.id.isNotBlank()) Box(Modifier.zIndex(20f).fillMaxSize()) {
            val side = 36.dp.f()
            SongMenuPopover(
                track = track, anchor = Rect(dotsX, dotsY, dotsX + side, dotsY + side), haze = menuHaze,
                onStartRadio = { model.addSimilar { n -> say(if (n > 0) "Added $n songs" else "Nothing more to add") } },
                onOpenArtist = { onClose(); vm.openArtist(it) },
                onLyricsOffset = { model.wantTiming = true; open(Sheet.Lyrics) },
                extras = listOfNotNull(
                    /* the Crescendo screen has no quality line of its own */
                    if (!cr) null else MenuExtra(Ios.Info, "Audio quality") { details = true },
                    MenuExtra(Ios.Speaker, "Equaliser") { EqPanel.open = true },
                    MenuExtra(Ios.ChevronDown, "Close player") { onClose() },
                ),
                onGone = { menu = false },
            )
        }
        if (output) Box(Modifier.zIndex(20f).fillMaxSize()) {
            val half = 128.dp.f()
            val footTop = if (style() == 2 && !wide) h - navBottom - 70.dp.f() else h - navExtra - (65 * k + 20).dp.f()
            OutputCard(model, menuHaze, Rect(w / 2 - half, footTop, w / 2 + half, h)) { output = false }
        }
        if (details) Box(Modifier.zIndex(20f).fillMaxSize()) {
            val rows = qualityOf(track.id).orEmpty()
            val at = h - navExtra - (268 * k + 8).dp.f()
            PopMenu(menuHaze, Rect(w / 2 - 128.dp.f(), at, w / 2 + 128.dp.f(), at + 16.dp.f()), onGone = { details = false }) { _ ->
                Text("Audio quality", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                rows.forEach { (name, value) ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                        Text(name, color = Color.White.copy(.6f), fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        if (customArt) CustomArtworkDialog(track, onDone = { customArt = false; if (it != null) say(it) })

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

/** Decoded cover, the backdrop made from its bottom edge, and a soft copy used to melt one into the other. */
class Art(val cover: ImageBitmap, val ambient: ImageBitmap, val soft: ImageBitmap, val mesh: ImageBitmap)

private val artCache = object : LinkedHashMap<String, Art>(16, .75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Art>?): Boolean = size > 8
}

private fun artKey(track: Track) = track.id.ifBlank { "none" } + "@" + CRIArtworkSettings.quality
private fun cachedArt(key: String): Art? = synchronized(artCache) { artCache[key] }

private var defaultArtCache: Art? = null
/** Bumped by [forgetArt] so visible covers reload. */
private var artVersion by mutableIntStateOf(0)

/** The default cover (no artwork found, or not loaded yet). */
private fun defaultArt(ctx: Context): Art = defaultArtCache ?: run {
    val b = ContextCompat.getDrawable(ctx, R.drawable.cover_default_dark)!!.toBitmap(800, 800)
    makeArt(b).also { defaultArtCache = it }
}

/** Drop the decoded art for a track (after a manual replacement / reset) so [rememberArt] reloads it. */
fun forgetArt(trackId: String) {
    val prefix = trackId.ifBlank { "none" } + "@"
    synchronized(artCache) { artCache.keys.removeAll { it.startsWith(prefix) } }
    artVersion++
}

val Art.isDefault: Boolean get() = this === defaultArtCache

private suspend fun decode(ctx: Context, url: String): Bitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val req = ImageRequest.Builder(ctx).data(url).allowHardware(false).size(CRIArtworkSettings.decodePx).build()
        (SingletonImageLoader.get(ctx).execute(req) as? SuccessResult)?.image?.toBitmap()
    }.getOrNull()
}

private suspend fun prepare(src: Bitmap): Art = withContext(Dispatchers.Default) {
    val edge = CRIArtworkSettings.decodePx
    val long = max(src.width, src.height)
    makeArt(
        if (long > edge) Bitmap.createScaledBitmap(
            src, (src.width * edge / long).coerceAtLeast(1), (src.height * edge / long).coerceAtLeast(1), true
        ) else src
    )
}

/**
 * Loads and caches the art of [track]; null when it has none. The list thumbnail is handed to [interim]
 * first, then the CRI resolver (embedded → YouTube → iTunes → …) delivers the sharp cover.
 */
private suspend fun loadArt(ctx: Context, track: Track, interim: (Art) -> Unit = {}): Art? {
    val key = artKey(track)
    cachedArt(key)?.let { return it }
    if (track.id.isBlank()) return null
    var quick: Art? = null
    /* songs on this phone: their own picture is the answer, and "no picture" is remembered too, so nothing flickers */
    val device = track.id.startsWith("device-")
    fun settled(a: Art) = a.also { synchronized(artCache) { artCache[key] = it } }
    if (device && CRIArtworkResolver.cached(track.id)?.artworkUrl == null) {
        track.thumbnail?.let { decode(ctx, it) }?.let { return settled(prepare(it)) }
    }
    if (CRIArtworkResolver.cached(track.id)?.artworkUrl == null) {
        EmbeddedArtwork.upscale(track.thumbnail)?.let { decode(ctx, it) }?.let { b -> quick = prepare(b).also(interim) }
    }
    fun none(): Art? = quick ?: if (device) settled(defaultArt(ctx)) else null
    val resolved = runCatching { CRIArtworkResolver.resolve(track) }.getOrNull() ?: return none()
    val url = EmbeddedArtwork.upscale(resolved.artwork.artworkUrl) ?: return none()
    val src = resolved.bitmap ?: decode(ctx, url) ?: run { CRIArtworkResolver.invalidate(track.id); return quick }
    return prepare(src).also { synchronized(artCache) { artCache[key] = it } }
}

/** Art for the UI. While a new song's cover is loading the previous one stays, never a flash of the default. */
@Composable
fun rememberArt(track: Track): Art {
    val ctx = LocalContext.current
    val fallback = remember { defaultArt(ctx) }
    val key = artKey(track)
    val version = artVersion
    var last by remember { mutableStateOf(fallback) }
    var loaded by remember(key, version) { mutableStateOf<Art?>(null) }
    LaunchedEffect(key, version, track.thumbnail, CRIArtworkSettings.automatic) {
        if (cachedArt(key) == null) loaded = loadArt(ctx, track) { loaded = it } ?: fallback
    }
    val art = cachedArt(key) ?: loaded ?: last
    SideEffect { last = art }
    return art
}

private fun shrink(src: Bitmap, width: Int): Bitmap {
    var s = src
    while (s.width > width * 2) s = Bitmap.createScaledBitmap(s, s.width / 2, max(1, s.height / 2), true)
    return s
}

private fun makeArt(src: Bitmap): Art {
    val (backdrop, mesh) = ambient(src)
    return Art(src.asImageBitmap(), backdrop, soften(src), mesh)
}

private fun soften(src: Bitmap): ImageBitmap {
    val small = Bitmap.createScaledBitmap(shrink(src, 24), 24, max(1, 24 * src.height / src.width), true)
    return Bitmap.createScaledBitmap(small, 192, max(1, 192 * src.height / src.width), true).asImageBitmap()
}

/*
 * Backdrop = the cover's colours: at its bottom edge they match it column by column, and just below
 * they open into round patches of the cover's main colours. Above the edge it is
 * the cover as shown, so nothing changes where the cover melts away. One bitmap per song.
 */
private const val SEAM = .545f   // where the cover ends, as a share of the screen height

/** A push of saturation, so the backdrop keeps the cover's life after blurring. */
private fun vivid(src: Bitmap): Bitmap {
    val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
    val paint = android.graphics.Paint().apply {
        colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix().apply { setSaturation(1.55f) })
    }
    android.graphics.Canvas(out).drawBitmap(src, 0f, 0f, paint)
    return out
}

/** Up to five clearly different colours of the cover, the ones it has most of and the lively ones first. */
private fun coverColours(pixels: IntArray): List<Int> {
    class Bucket(var n: Int = 0, var r: Int = 0, var g: Int = 0, var b: Int = 0)
    val buckets = HashMap<Int, Bucket>()
    for (i in pixels.indices step 3) {
        val c = pixels[i]
        val r = c shr 16 and 255
        val g = c shr 8 and 255
        val b = c and 255
        val bucket = buckets.getOrPut((r shr 5 shl 6) or (g shr 5 shl 3) or (b shr 5)) { Bucket() }
        bucket.n++; bucket.r += r; bucket.g += g; bucket.b += b
    }
    fun score(x: Bucket): Float {
        val r = x.r / x.n
        val g = x.g / x.n
        val b = x.b / x.n
        val hi = max(r, max(g, b))
        val saturation = if (hi == 0) 0f else (hi - min(r, min(g, b))) / hi.toFloat()
        return x.n * (.25f + saturation * (hi / 255f))
    }
    val out = ArrayList<Int>()
    buckets.values.sortedByDescending { score(it) }.forEach { x ->
        val c = android.graphics.Color.rgb(x.r / x.n, x.g / x.n, x.b / x.n)
        val apart = out.all {
            abs((it shr 16 and 255) - (c shr 16 and 255)) + abs((it shr 8 and 255) - (c shr 8 and 255)) +
                abs((it and 255) - (c and 255)) > 70
        }
        if (out.size < 5 && apart) out.add(c)
    }
    return out.ifEmpty { listOf(android.graphics.Color.DKGRAY) }
}

/** Those colours as overlapping round patches. */
private fun meshOf(colours: List<Int>, width: Int, height: Int): IntArray {
    val spots = arrayOf(.12f to .10f, .88f to .22f, .42f to .52f, .10f to .86f, .84f to .80f)
    return IntArray(width * height) { i ->
        val x = (i % width) / width.toFloat()
        val y = (i / width) / height.toFloat()
        var r = 0f
        var g = 0f
        var b = 0f
        var sum = 0f
        spots.forEachIndexed { n, (sx, sy) ->
            val c = colours[n % colours.size]
            val d = (x - sx) * (x - sx) + (y - sy) * (y - sy)
            val weight = kotlin.math.exp(-d / .09f) + .0001f
            r += (c shr 16 and 255) * weight; g += (c shr 8 and 255) * weight; b += (c and 255) * weight
            sum += weight
        }
        android.graphics.Color.rgb((r / sum).toInt(), (g / sum).toInt(), (b / sum).toInt())
    }
}

private fun ambient(src: Bitmap): Pair<ImageBitmap, ImageBitmap> {
    val w = 72
    val h = 156
    val seam = (h * SEAM).roundToInt()

    /* the part of the artwork the cover actually shows: top aligned, cropped from the sides */
    val aspect = w / seam.toFloat()
    val cw = min(src.width, max(1, (src.height * aspect).roundToInt()))
    val ch = min(src.height, max(1, (cw / aspect).roundToInt()))
    val cropped = Bitmap.createBitmap(src, (src.width - cw) / 2, 0, cw, ch)
    val top = IntArray(w * seam)
    Bitmap.createScaledBitmap(shrink(cropped, w), w, seam, true).getPixels(top, 0, w, 0, 0, w, seam)

    fun blurred(source: IntArray, width: Int, height: Int, rx: Int, ry: Int): IntArray {
        var a = source.copyOf()
        var b = IntArray(a.size)
        fun pass(horizontal: Boolean) {
            val radius = if (horizontal) rx else ry
            val lines = if (horizontal) height else width
            val length = if (horizontal) width else height
            for (line in 0 until lines) {
                fun index(i: Int) = i.coerceIn(0, length - 1).let { if (horizontal) line * width + it else it * width + line }
                var r = 0
                var g = 0
                var bl = 0
                for (o in -radius..radius) {
                    val c = a[index(o)]
                    r += c shr 16 and 255; g += c shr 8 and 255; bl += c and 255
                }
                val n = radius * 2 + 1
                for (i in 0 until length) {
                    b[index(i)] = android.graphics.Color.rgb(r / n, g / n, bl / n)
                    val add = a[index(i + radius + 1)]
                    val drop = a[index(i - radius)]
                    r += (add shr 16 and 255) - (drop shr 16 and 255)
                    g += (add shr 8 and 255) - (drop shr 8 and 255)
                    bl += (add and 255) - (drop and 255)
                }
            }
            val swap = a; a = b; b = swap
        }
        repeat(3) { if (rx > 0) pass(true); if (ry > 0) pass(false) }
        return a
    }

    /* one colour per column from the foot of the cover: what the cover dissolves into */
    val from = (seam * .8f).toInt()
    val foot = IntArray(w) { x ->
        var r = 0
        var g = 0
        var b = 0
        for (y in from until seam) {
            val c = top[y * w + x]
            r += c shr 16 and 255; g += c shr 8 and 255; b += c and 255
        }
        val n = seam - from
        android.graphics.Color.rgb(r / n, g / n, b / n)
    }
    val edge = blurred(foot, w, 1, 9, 0)

    /* further down: soft patches of the cover's own colours, not a reflection running downwards */
    val rows = h - seam
    val wash = meshOf(coverColours(top), w, rows)

    /* very pale covers only: keep the white text readable */
    var light = 0f
    for (c in wash) light += android.graphics.Color.luminance(c)
    light /= wash.size
    val dim = if (light > .22f) .22f / light else 1f

    val patches = blurred(top, w, seam, 11, 11)
    val spreadOut = IntArray(w * h) { i ->
        val c = patches[((i / w) * seam / h) * w + i % w]
        val shade = dim * (1f - .28f * (i / w) / h)
        fun part(shift: Int) = ((c shr shift and 255) * shade).roundToInt().coerceIn(0, 255)
        android.graphics.Color.rgb(part(16), part(8), part(0))
    }
    val out = IntArray(w * h) { i ->
        val x = i % w
        val y = i / w
        val t = ((y - seam) / rows.toFloat()).coerceIn(0f, 1f)
        /* upwards from the seam the columns open out into the mesh */
        val up = ((seam - y) / (seam * .75f)).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
        val spread = (t * 2.6f).coerceAtMost(1f).let { it * it * (3f - 2f * it) }
        val shade = (1f - .4f * t * t) * (1f - (1f - dim) * (t * 3f).coerceAtMost(1f))
        val far = wash[(y - seam).coerceIn(0, rows - 1) * w + x]
        fun mix(shift: Int): Int {
            val a = edge[x] shr shift and 255
            val b = far shr shift and 255
            val own = a + (b - a) * spread
            val patch = patches[y.coerceAtMost(seam - 1) * w + x] shr shift and 255
            return ((own + (patch * dim - own) * up) * shade).roundToInt().coerceIn(0, 255)
        }
        android.graphics.Color.rgb(mix(16), mix(8), mix(0))
    }
    val small = Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    val meshSmall = Bitmap.createBitmap(spreadOut, w, h, Bitmap.Config.ARGB_8888)
    return Bitmap.createScaledBitmap(vivid(small), w * 5, h * 5, true).asImageBitmap() to
        Bitmap.createScaledBitmap(vivid(meshSmall), w * 5, h * 5, true).asImageBitmap()
}

/**
 * The backdrop layers. A change of song cross-fades; while the cover is being swiped, [incoming] is
 * laid over at [amount] (how far the finger got), and if the swipe commits there is nothing left to fade.
 */
@Composable
private fun Backdrop(current: ImageBitmap, incoming: ImageBitmap?, amount: () -> Float, visible: () -> Float) {
    val last = remember { arrayOf(current) }
    val previewed = remember { arrayOfNulls<ImageBitmap>(1) }
    val layer = remember(current) {
        val from = last[0]
        last[0] = current
        Triple(from, current, Animatable(if (previewed[0] === current) 1f else 0f))
    }
    if (incoming != null) previewed[0] = incoming
    LaunchedEffect(layer) { layer.third.animateTo(1f, tween(500)) }

    @Composable
    fun sheet(image: ImageBitmap, own: () -> Float) = Image(
        image, null, Modifier.fillMaxSize().graphicsLayer { this.alpha = own() },
        contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.High,
    )
    Box(Modifier.fillMaxSize().graphicsLayer { this.alpha = visible(); compositingStrategy = CompositingStrategy.Offscreen }) {
        sheet(layer.first) { 1f }
        sheet(layer.second) { layer.third.value }
        if (incoming != null) sheet(incoming, amount)
    }
}

/**
 * Fades the lower part of the cover into the backdrop on a long eased curve, so there is no line where
 * one ends and the other begins. [m] = 0 leaves the cover whole.
 */
private fun DrawScope.meltBottom(m: Float) {
    if (m <= 0f) return
    fun keep(a: Float) = Color.Black.copy(alpha = (1f - m * (1f - a)).coerceIn(0f, 1f))
    drawRect(
        Brush.verticalGradient(
            .52f to Color.Black, .62f to keep(.93f), .71f to keep(.76f), .79f to keep(.53f),
            .87f to keep(.29f), .94f to keep(.1f), 1f to keep(0f)
        ),
        blendMode = BlendMode.DstIn
    )
}

/**
 * Cover, anchored to its top edge; cross-faded when a sharper bitmap arrives. [blend] 0..1 lays the soft
 * copy over the lower part, so the picture dissolves into its own colours before it fades out.
 */
@Composable
fun Cover(art: Art, modifier: Modifier, blend: () -> Float = { 0f }) {
    Crossfade(art, modifier, animationSpec = tween(350), label = "cover") { a ->
        Box(Modifier.fillMaxSize()) {
            Image(a.cover, null, Modifier.fillMaxSize(), alignment = Alignment.TopCenter, contentScale = ContentScale.Crop)
            Image(
                a.soft, null,
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = blend(); compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(.56f to Color.Transparent, .92f to Color.Black), blendMode = BlendMode.DstIn)
                    },
                alignment = Alignment.TopCenter, contentScale = ContentScale.Crop, filterQuality = FilterQuality.High
            )
        }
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
val QUOTE = Glyph(
    fill = "M8 8.300H11V11.100C11 12.600 10.200 13.600 8.700 14V12.800C9.400 12.500 9.700 12 9.800 11.300H8ZM13 8.300H16V11.100C16 12.600 15.200 13.600 13.700 14V12.800C14.400 12.500 14.700 12 14.800 11.300H13Z",
    line = "M7 3.800H17C19.500 3.800 21 5.300 21 7.800V14C21 16.500 19.500 18 17 18H12.500L8.200 21.200V18H7C4.500 18 3 16.500 3 14V7.800C3 5.300 4.500 3.800 7 3.800Z", w = 1.9f,
)
val LIST = Glyph(fill = "M2.500 6a1.700 1.700 0 1 0 3.400 0a1.700 1.700 0 1 0-3.400 0zM2.500 12a1.700 1.700 0 1 0 3.400 0a1.700 1.700 0 1 0-3.400 0zM2.500 18a1.700 1.700 0 1 0 3.400 0a1.700 1.700 0 1 0-3.400 0z", line = "M9.500 6H20.500M9.500 12H20.500M9.500 18H20.500", w = 2.3f)
val SPEAKER_LOW = Glyph(SPK, SPK, 2.4f)
val SPEAKER_HIGH = Glyph(SPK, SPK + "M15 9.500Q16.800 12 15 14.500M17.500 7.500Q21 12 17.500 16.500M20 5.500Q25 12 20 18.500", 1.8f)
/** Sound staying on the phone, drawn as iOS draws its audio output. */
val AIRPLAY = Glyph(
    fill = "M10.700 15.100Q12 13.600 13.300 15.100L16.400 18.800Q17.800 20.700 15.500 20.700H8.500Q6.200 20.700 7.600 18.800Z",
    line = "M7 17.800A9.200 9.200 0 1 1 17 17.800M8.900 14.900A5.600 5.600 0 1 1 15.100 14.900M9.900 10.400a2.100 2.100 0 1 0 4.200 0a2.100 2.100 0 1 0-4.200 0", w = 1.7f,
)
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

/** Upcoming items keyed by "id#occurrence" so duplicates (radio) still get stable keys. */
private fun keyed(upcoming: List<Track>): List<Pair<String, Track>> {
    val seen = HashMap<String, Int>()
    return upcoming.map { t ->
        val n = (seen[t.id] ?: 0).also { seen[t.id] = it + 1 }
        "${t.id}#$n" to t
    }
}

/** Soft top (20dp) and bottom (15%) edges, like the reference mask. */
private fun Modifier.fadingEdges(runOn: Boolean) = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val top = (20.dp.toPx() / size.height).coerceIn(0f, .5f)
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, top to Color.Black, (if (runOn) .96f else .85f) to Color.Black, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn
        )
    }

/**
 * Upcoming songs. Hold a row (or just touch its handle) to lift it. While it is held only a local copy
 * is reordered; the player gets a single move on release. The gesture lives on the list, which never
 * moves, so the finger position stays exact while rows swap underneath it.
 */
@Composable
fun QueueList(model: NowPlayingModel, say: (String) -> Unit, under: Dp = 0.dp) {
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
    val covered by rememberUpdatedState(with(LocalDensity.current) { under.toPx() })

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
            val height = state.layoutInfo.viewportSize.height - covered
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

    /* a reorder (shuffle) must not drag the scroll position along with the old first row */
    val order = items.map { it.first }
    remember(order) {
        Snapshot.withoutReadObservation {
            state.requestScrollToItem(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
        }
        order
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
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 8.dp + under),
            modifier = Modifier.fillMaxSize().fadingEdges(under > 0.dp).pointerInput(Unit) {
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
                    (if (drag) Modifier.zIndex(1f) else Modifier.animateItem(placementSpec = spring(.82f, 260f, IntOffset.VisibilityThreshold)))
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
internal fun Modifier.press(shape: Shape, to: Float = .9f, flash: Boolean = false, onClick: () -> Unit): Modifier {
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
fun Controls(model: NowPlayingModel, mode: Sheet, k: Float, sx: Float, skip: (Int) -> Unit, device: () -> Unit, quality: () -> Unit, open: (Sheet) -> Unit) {
    val ctx = LocalContext.current
    val at by remember { derivedStateOf { model.lineAt() } }
    val lineAlpha by animateFloatAsState(if (mode != Sheet.None) 0f else .72f, label = "line")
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

        slot(321f, 52f) {
            /* the single line moves the way the full lyrics do, as chosen in Lyrics settings */
            val motion = LyricsHub.effect
            AnimatedContent(
                model.lines.getOrNull(at), Modifier.fillMaxWidth().graphicsLayer { alpha = lineAlpha },
                transitionSpec = {
                    val soft = tween<Float>(420, delayMillis = 60, easing = FastOutSlowInEasing)
                    val move = tween<IntOffset>(520, easing = FastOutSlowInEasing)
                    val (arrive, leave) = when (motion) {
                        LyricsEffect.SLIDE -> (slideInVertically(move) { it } + fadeIn(soft)) to (slideOutVertically(move) { -it } + fadeOut(tween(240)))
                        LyricsEffect.SCALE -> (scaleIn(soft, initialScale = .7f) + fadeIn(soft)) to (scaleOut(tween(300), targetScale = 1.12f) + fadeOut(tween(260)))
                        LyricsEffect.BOUNCE -> (scaleIn(spring(.38f, 320f), initialScale = .72f) + fadeIn(tween(160))) to (scaleOut(tween(220), targetScale = .9f) + fadeOut(tween(200)))
                        LyricsEffect.FOCUS, LyricsEffect.FLIP -> fadeIn(soft) to fadeOut(tween(300))
                        else -> (slideInVertically(move) { it / 3 } + fadeIn(soft)) to (slideOutVertically(move) { -it / 3 } + fadeOut(tween(300)))
                    }
                    (arrive togetherWith leave) using SizeTransform(clip = false)
                }, label = "lyric"
            ) { item ->
                /* 1 while out of place, 0 once settled */
                val away by transition.animateFloat({ tween(520, easing = FastOutSlowInEasing) }, label = "away") { s ->
                    when (s) { EnterExitState.PreEnter -> 1f; EnterExitState.Visible -> 0f; EnterExitState.PostExit -> -1f }
                }
                val blur = if (motion == LyricsEffect.FOCUS) 14.dp else 6.dp
                val box = Modifier.fillMaxWidth()
                    .graphicsLayer {
                        if (motion == LyricsEffect.FLIP) { rotationX = -90f * away; cameraDistance = 14f * density }
                    }
                    .softBlur { abs(away) * blur.toPx() }
                    .padding(vertical = 4.dp)
                    .then(if (mode == Sheet.None) Modifier.clickable(null, null) { open(Sheet.Lyrics) } else Modifier)
                if (item != null && model.synced && (motion == LyricsEffect.WORDS || motion == LyricsEffect.SWEEP)) Box(box) {
                    val next = model.lines.getOrNull(model.lines.indexOf(item) + 1)?.startMs
                    Words(item, next, true, 16f, motion == LyricsEffect.SWEEP) { model.lyricTime() }
                } else {
                    val words = item?.text.orEmpty()
                    Text(
                        words, color = Color.White, fontSize = 15.sp, lineHeight = leading(words, 15f), style = unclipped(),
                        fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = box,
                    )
                }
            }
        }
        val m3 = expressive()
        val tint = rememberTint(model.current?.thumbnail)
        val accent = lerpColor(tint.dominant, Color.White, .62f)
        val onAccent = lerpColor(tint.deep, Color.Black, .35f)
        slot(282f, 24f) {
            if (m3) WavyBar({ model.time / model.dur }, model.playing, accent, model::seek)
            else Bar({ model.time / model.dur }, model::seek, atEnd = true)
        }
        slot(263f, 22f) { Times(model, quality) }
        if (m3) slot(192f, 80f) {
            ExpressiveTransport(model, accent, onAccent, skip)
        } else {
            slot(192f, 72f, x = -100f, width = 72.dp) { Skip(true, model.index > 0) { skip(-1) } }
            slot(192f, 76f, width = 76.dp) { PlayPause(model.playing, model.buffering) { model.toggle() } }
            slot(192f, 72f, x = 100f, width = 72.dp) { Skip(false, model.index < model.queue.lastIndex || model.repeat == 1) { skip(1) } }
        }
        slot(123f, 24f) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Ico(SPEAKER_LOW, dim, Modifier.size(18.dp))
                Box(Modifier.weight(1f).padding(horizontal = 10.dp)) { Bar({ model.volume }, model::vol) }
                Ico(SPEAKER_HIGH, dim, Modifier.size(18.dp))
            }
        }
        if (m3) slot(65f, 46f) {
            ExpressiveFoot(mode, accent, onAccent, deviceName(), open, device)
        } else {
            slot(65f, 36f, x = -96f, width = 40.dp) {
                Foot(mode == Sheet.Lyrics, { open(if (mode == Sheet.Lyrics) Sheet.None else Sheet.Lyrics) }) { tint ->
                    Ico(QUOTE, tint, Modifier.size(25.dp))
                }
            }
            slot(65f, 36f, width = 40.dp) {
                val out = deviceName()
                Foot(false, device) { tint ->
                    Ico(if (out == "This device") AIRPLAY else HEADPHONES, tint, Modifier.offset(y = if (out == "This device") 1.dp else 0.dp).size(24.dp))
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
        }
        if (!m3) slot(37f, 16f) {
            Text(deviceName(), color = dim, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** What is being heard: codec and bitrate of the running stream, or the downloaded file. */
private fun qualityOf(id: String): List<Pair<String, String>>? {
    if (id.isBlank()) return null
    Downloads.file(id)?.let { file ->
        return listOf("Quality" to "Downloaded", "Size" to "%.1f MB".format(file.length() / 1_048_576f), "Source" to "This phone")
    }
    val stream = CRI.resolver.cache.stream(id) ?: return null
    val codec = stream.codec?.takeIf { it.isNotBlank() }
        ?: stream.mimeType?.substringAfter("codecs=\"", "")?.substringBefore('"')?.takeIf { it.isNotBlank() }
        ?: stream.mimeType?.substringAfter('/')?.substringBefore(';')
    val name = when {
        codec == null -> "Audio"
        codec.startsWith("opus", true) -> "Opus"
        codec.startsWith("mp4a", true) -> "AAC"
        else -> codec.uppercase()
    }
    /* some sources count in bits, others in thousands of bits */
    val kbps = stream.bitrate?.takeIf { it > 0 }?.let { if (it > 4000) it / 1000 else it }
    return listOfNotNull(
        "Codec" to name,
        kbps?.let { "Bitrate" to "$it kbps" },
        stream.mimeType?.substringBefore(';')?.let { "Format" to it },
        stream.contentLength?.takeIf { it > 0 }?.let { "Size" to "%.1f MB".format(it / 1_048_576f) },
        "Source" to "YouTube (${stream.source})",
    )
}

@Composable
private fun rememberQuality(id: String): List<Pair<String, String>>? {
    var info by remember(id) { mutableStateOf(qualityOf(id)) }
    /* the stream is found a moment after the song starts */
    LaunchedEffect(id) {
        while (true) {
            info = qualityOf(id)
            delay(1500)
        }
    }
    return info
}

@Composable
fun Times(model: NowPlayingModel, quality: () -> Unit) {
    fun fmt(s: Float): String {
        val t = s.toInt().coerceAtLeast(0)
        return if (t >= 3600) "%d:%02d:%02d".format(t / 3600, t / 60 % 60, t % 60) else "%d:%02d".format(t / 60, t % 60)
    }
    val info = rememberQuality(model.queue.getOrNull(model.index)?.id.orEmpty())
    val label = info?.let { list -> list.take(2).joinToString(" · ") { it.second } }
    Box(Modifier.fillMaxWidth().fillMaxHeight()) {
        Text(fmt(model.time), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(.6f), modifier = Modifier.align(Alignment.CenterStart))
        if (PlaybackPrefs.fading) Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
            CrossfadeMark()
            Text("Crossfading…", fontSize = 12.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(.75f), modifier = Modifier.padding(start = 6.dp))
        } else if (label != null && UiPrefs.qualityLine) Text(
            label, fontSize = 12.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(.55f), maxLines = 1,
            modifier = Modifier.align(Alignment.Center).clickable(null, null, onClick = quality).padding(horizontal = 8.dp),
        )
        Text("-" + fmt(model.dur - model.time), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(.6f), modifier = Modifier.align(Alignment.CenterEnd))
    }
}

/** Two rings trading places: one song giving way to the next. */
@Composable
private fun CrossfadeMark() {
    val t by rememberInfiniteTransition(label = "cross").animateFloat(
        0f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "cross"
    )
    Canvas(Modifier.size(20.dp, 11.dp)) {
        val r = 4.5.dp.toPx()
        val travel = size.width - 2 * r
        val line = Stroke(1.5.dp.toPx())
        drawCircle(Color.White.copy(1f - .65f * t), r, Offset(r + travel * t, center.y), style = line)
        drawCircle(Color.White.copy(.35f + .65f * t), r, Offset(r + travel * (1f - t), center.y), style = line)
    }
}

/* thumbless bar: 5dp, grows to 14dp while held, rounded tips */
@Composable
fun Bar(value: () -> Float, set: (Float) -> Unit, atEnd: Boolean = false) {
    /* seeking: the song plays on under the finger and moves only when it lifts */
    var held by remember { mutableStateOf<Float?>(null) }
    val seek by rememberUpdatedState(set)
    var active by remember { mutableStateOf(false) }
    val thick by animateDpAsState(if (active) 16.dp else 8.dp, spring(.55f, 500f), label = "bar")
    val fillAlpha by animateFloatAsState(if (active) .66f else .46f, tween(160), label = "barFill")
    Canvas(Modifier.fillMaxWidth().height(24.dp).pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            active = true
            fun at(x: Float) {
                val f = (x / size.width).coerceIn(0f, 1f)
                if (atEnd) held = f else seek(f)
            }
            at(down.position.x)
            val lifted = drag(down.id) { it.consume(); at(it.position.x) }
            if (lifted) held?.let { seek(it) }
            held = null
            active = false
        }
    }) {
        val t = thick.toPx()
        val y = center.y
        fun seg(end: Float, color: Color) =
            drawLine(color, Offset(t / 2, y), Offset(max(t / 2, end - t / 2), y), t, StrokeCap.Round, blendMode = BlendMode.Plus)
        /* glass: the track lifts whatever colours are behind it, under a faint frost */
        seg(size.width, Color.White.copy(.14f))
        val f = (held ?: value()).coerceIn(0f, 1f)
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
fun Skip(back: Boolean, enabled: Boolean = true, click: () -> Unit) {
    val a = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val press = if (!enabled) Modifier else Modifier.press(CircleShape, .86f, flash = true) {
        click()
        scope.launch { a.snapTo(0f); a.animateTo(1f, spring(.7f, 380f)) }
    }
    val shade by animateFloatAsState(if (enabled) 1f else .3f, tween(200), label = "skip")
    Box(Modifier.size(72.dp).graphicsLayer { alpha = shade }.then(press), Alignment.Center) {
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
    Box(Modifier.size(76.dp).press(CircleShape, .86f, flash = true, onClick = click), Alignment.Center) {
        if (buffering) SpinningLoader(Color.White, Modifier.size(44.dp))
        else listOf(false, true).forEach { pause ->
            val kk = (if (pause) t else 1 - t).coerceIn(0f, 1f)
            Ico(
                if (pause) PAUSE else PLAY, Color.White,
                modifier = Modifier.size(50.dp)
                    .graphicsLayer { alpha = kk; scaleX = .3f + .7f * kk; scaleY = scaleX }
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
        Box(Modifier.align(Alignment.Center).requiredSize(40.dp).press(CircleShape, onClick = click).background(bg), Alignment.Center) {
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

// ------------------------------------------------------------------ the mini player's glyphs

private fun DrawScope.roundTriangle(left: Float, width: Float, height: Float, color: Color) {
    val top = (size.height - height) / 2
    val path = Path().apply {
        moveTo(left, top); lineTo(left + width, top + height / 2); lineTo(left, top + height); close()
    }
    drawPath(path, color)
    drawPath(path, color, style = Stroke(3.dp.toPx(), join = StrokeJoin.Round, cap = StrokeCap.Round))
}

/** The player's play / pause, at mini size. */
@Composable
fun PlayGlyph(playing: Boolean, color: Color) {
    Canvas(Modifier.size(22.dp)) {
        if (playing) {
            val w = 6.dp.toPx()
            val h = 18.dp.toPx()
            val corner = CornerRadius(2.dp.toPx())
            val top = (size.height - h) / 2
            drawRoundRect(color, Offset(size.width / 2 - w - 2.dp.toPx(), top), Size(w, h), corner)
            drawRoundRect(color, Offset(size.width / 2 + 2.dp.toPx(), top), Size(w, h), corner)
        } else roundTriangle(5.dp.toPx(), 13.dp.toPx(), 15.dp.toPx(), color)
    }
}

/** The player's "next", at mini size. */
@Composable
fun NextGlyph(color: Color) {
    Canvas(Modifier.size(26.dp, 22.dp)) {
        roundTriangle(2.dp.toPx(), 10.dp.toPx(), 13.dp.toPx(), color)
        roundTriangle(13.dp.toPx(), 10.dp.toPx(), 13.dp.toPx(), color)
    }
}

/** The other players' skip triangles, for a button of Crescendo's. */
@Composable
internal fun SkipMark(back: Boolean) {
    Canvas(Modifier.size(30.dp, 26.dp).graphicsLayer { scaleX = if (back) -.8f else .8f; scaleY = .8f }) {
        triangle(0f, 1f)
        triangle(13.dp.toPx(), 1f)
    }
}

// ------------------------------------------------------------------ Material 3 expressive style

/** The player's look, chosen in Settings: 0 is the iOS one, 1 is Material 3 expressive. */
private fun style() = Options.int("playerStyle", 2)
private fun expressive() = style() == 1

/** What has played runs as a wave while the music does; it lies flat when paused or held. */
@Composable
private fun WavyBar(value: () -> Float, playing: Boolean, tone: Color, set: (Float) -> Unit) {
    var held by remember { mutableStateOf<Float?>(null) }
    val seek by rememberUpdatedState(set)
    val wave by animateFloatAsState(if (playing && held == null) 1f else 0f, spring(.8f, 200f), label = "wave")
    val phase by rememberInfiniteTransition(label = "flow").animateFloat(
        0f, (2 * Math.PI).toFloat(), infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "flow",
    )
    val path = remember { Path() }
    Canvas(Modifier.fillMaxWidth().height(24.dp).pointerInput(Unit) {
        awaitEachGesture {
            val down = awaitFirstDown()
            fun at(x: Float) { held = (x / size.width).coerceIn(0f, 1f) }
            at(down.position.x)
            val lifted = drag(down.id) { it.consume(); at(it.position.x) }
            if (lifted) held?.let { seek(it) }
            held = null
        }
    }) {
        val thick = 5.dp.toPx()
        val tall = 3.5.dp.toPx() * wave
        val long = 34.dp.toPx()
        val f = (held ?: value()).coerceIn(0f, 1f)
        val end = (size.width * f).coerceIn(thick / 2, size.width - thick / 2)
        fun y(x: Float) = center.y + tall * kotlin.math.sin(x / long * 2 * Math.PI.toFloat() - phase)
        path.reset()
        path.moveTo(thick / 2, y(thick / 2))
        var x = thick / 2
        while (x < end) {
            x = min(end, x + 3.dp.toPx())
            path.lineTo(x, y(x))
        }
        val rest = end + 9.dp.toPx()
        if (rest < size.width - thick / 2) {
            drawLine(Color.White.copy(.2f), Offset(rest, center.y), Offset(size.width - thick / 2, center.y), thick, StrokeCap.Round)
        }
        drawPath(path, tone, style = Stroke(thick, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** Three shapes in a row: the one under the finger grows and its neighbours make room. */
@Composable
private fun ExpressiveTransport(model: NowPlayingModel, accent: Color, onAccent: Color, skip: (Int) -> Unit) {
    val sources = remember { List(3) { MutableInteractionSource() } }
    val pressed = sources.map { it.collectIsPressedAsState().value }
    val wide = listOf(.75f, 1.35f, .75f).mapIndexed { i, rest ->
        animateFloatAsState(
            rest * if (pressed[i]) 1.25f else if (pressed.any { it }) .9f else 1f, spring(.62f, 420f), label = "wide",
        ).value
    }
    val corner by animateDpAsState(if (model.playing) 24.dp else 38.dp, spring(.55f, 380f), label = "corner")
    Row(Modifier.fillMaxWidth().height(76.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        @Composable
        fun RowScope.key3(i: Int, shape: Shape, fill: Color, enabled: Boolean, click: () -> Unit, glyph: @Composable () -> Unit) {
            val shade by animateFloatAsState(if (enabled) 1f else .35f, tween(200), label = "enabled")
            Box(
                Modifier.weight(wide[i]).fillMaxHeight().graphicsLayer { alpha = shade }.clip(shape).background(fill)
                    .clickable(sources[i], indication = null, enabled = enabled, onClick = click),
                Alignment.Center,
            ) { glyph() }
        }
        val back = model.index > 0
        val next = model.index < model.queue.lastIndex || model.repeat == 1
        key3(0, CircleShape, Color.White.copy(.15f), back, { skip(-1) }) {
            Canvas(Modifier.size(30.dp, 26.dp).graphicsLayer { scaleX = -1f }) { triangle(0f, 1f); triangle(13.dp.toPx(), 1f) }
        }
        key3(1, RoundedCornerShape(corner), accent, true, { model.toggle() }) {
            if (model.buffering) SpinningLoader(onAccent, Modifier.size(38.dp))
            else Crossfade(model.playing, animationSpec = tween(180), label = "pp") { playing ->
                Ico(if (playing) PAUSE else PLAY, onAccent, Modifier.size(42.dp))
            }
        }
        key3(2, CircleShape, Color.White.copy(.15f), next, { skip(1) }) {
            Canvas(Modifier.size(30.dp, 26.dp)) { triangle(0f, 1f); triangle(13.dp.toPx(), 1f) }
        }
    }
}

/** Lyrics, output and queue as one joined group; the open one rounds out and fills. */
@Composable
private fun ExpressiveFoot(mode: Sheet, accent: Color, onAccent: Color, output: String, open: (Sheet) -> Unit, device: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 30.dp).height(46.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        @Composable
        fun RowScope.part(on: Boolean, first: Boolean, last: Boolean, weight: Float, click: () -> Unit, content: @Composable (Color) -> Unit) {
            val start by animateDpAsState(if (on || first) 23.dp else 8.dp, spring(.6f, 400f), label = "start")
            val end by animateDpAsState(if (on || last) 23.dp else 8.dp, spring(.6f, 400f), label = "end")
            val fill by animateColorAsState(if (on) accent else Color.White.copy(.13f), label = "fill")
            Box(
                Modifier.weight(weight).fillMaxHeight()
                    .clip(RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end))
                    .background(fill).clickable(onClick = click),
                Alignment.Center,
            ) { content(if (on) onAccent else Color.White.copy(.85f)) }
        }
        part(mode == Sheet.Lyrics, true, false, 1f, { open(if (mode == Sheet.Lyrics) Sheet.None else Sheet.Lyrics) }) {
            Ico(QUOTE, it, Modifier.size(23.dp))
        }
        part(false, false, false, 1f, device) { tone ->
            Ico(if (output == "This device") AIRPLAY else HEADPHONES, tone, Modifier.size(22.dp))
        }
        part(mode == Sheet.Queue, false, true, 1f, { open(if (mode == Sheet.Queue) Sheet.None else Sheet.Queue) }) {
            Ico(LIST, it, Modifier.size(23.dp))
        }
    }
}

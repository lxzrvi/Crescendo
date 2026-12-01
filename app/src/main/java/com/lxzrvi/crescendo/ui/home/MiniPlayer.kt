package com.lxzrvi.crescendo.ui.home

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.data.AlbumArtworkLoader
import com.lxzrvi.crescendo.data.Song
import com.lxzrvi.crescendo.ui.theme.AppText
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.PrismalGlass
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.effects.applyPrismalGlassEffects
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.styropyr0.prismal.sources.rememberPrismalCanvasSource
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import kotlin.math.roundToInt
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A slimmer live-glass player morphs into a circular artwork bubble while scrolling. */
@Composable
internal fun MiniPlayer(
    song: Song,
    previousSong: Song?,
    nextSong: Song?,
    artwork: AlbumArtworkLoader,
    playing: Boolean,
    loading: Boolean,
    error: String?,
    progress: State<Float>,
    compact: Float,
    barHeight: Dp,
    sheetProgress: Float,
    sheetTravelPx: Int,
    onToggle: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpen: () -> Unit,
    onSheetDragStart: () -> Unit,
    onSheetDrag: (Float) -> Unit,
    onSheetDragEnd: (Boolean) -> Unit,
    pageBackdrop: PrismalBackdrop,
    pageInput: HazeInput.Sources,
    liveBlur: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val density = LocalDensity.current
    val fraction = compact.coerceIn(0f, 1f)
    val radius = 22.dp + (barHeight / 2f - 22.dp) * fraction
    val shape = remember(radius) { PrismalRoundedRectangle(radius) }
    val solidColor = navigationSolidColor(dark)
    val solidDraw: DrawScope.() -> Unit = remember(solidColor) { { drawRect(solidColor) } }
    val solidBackdrop = rememberPrismalCanvasSource(solidDraw)
    val backdrop = if (liveBlur) pageBackdrop else solidBackdrop
    val tint = if (dark) Color(0xFF121212).copy(alpha = 0.40f) else Color(0xFFFAFAFA).copy(alpha = 0.40f)
    val borderBrush = remember(dark) {
        if (dark) Brush.linearGradient(listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.20f)))
        else Brush.linearGradient(listOf(Color.White.copy(alpha = 0.9f), Color.Black.copy(alpha = 0.16f), Color.White.copy(alpha = 0.75f)))
    }
    val legacyStyle = remember {
        HazeBlurStyle {
            blurEnabled(true)
            blurRadius(10.dp)
            backgroundColor(Color.Transparent)
            noiseFactor(0f)
            colorEffects(emptyList())
            fallbackColorEffect(HazeColorEffect.tint(Color.Transparent))
        }
    }
    val glass = if (liveBlur && !PrismalGlass.supportsBackdropBlur) {
        Modifier.clip(shape)
            .hazeBlur(input = pageInput, style = legacyStyle, performanceMode = HazePerformanceMode.Performance)
            .background(tint)
    } else {
        Modifier.drawPrismalGlass(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                applyPrismalGlassEffects(
                    density = density, adaptiveLuminance = false, luminance = 0.5f,
                    blurRadiusPx = with(density) { 4.dp.toPx() },
                    refractionHeightPx = with(density) { 16.dp.toPx() },
                    refractionAmountPx = with(density) { 28.dp.toPx() },
                )
            },
            onDrawSurface = { drawRect(tint) },
        ).clip(shape)
    }
    val rotation = remember(song.id) { Animatable(0f) }
    LaunchedEffect(playing, fraction > 0.1f, song.id) {
        if (playing && fraction > 0.1f) {
            while (true) {
                val remaining = (360f - rotation.value).coerceAtLeast(0f)
                rotation.animateTo(360f, tween((18_000f * remaining / 360f).roundToInt().coerceAtLeast(1), easing = LinearEasing))
                rotation.snapTo(0f)
            }
        }
    }

    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val scope = rememberCoroutineScope()
    val latestNext by rememberUpdatedState(onNext)
    val latestPrevious by rememberUpdatedState(onPrevious)
    val latestSheetStart by rememberUpdatedState(onSheetDragStart)
    val latestSheetDrag by rememberUpdatedState(onSheetDrag)
    val latestSheetEnd by rememberUpdatedState(onSheetDragEnd)
    val latestSheetProgress by rememberUpdatedState(sheetProgress)
    val hapticsEnabled = LocalMusicHaptics.current
    val view = LocalView.current
    val latestNextSong by rememberUpdatedState(nextSong)
    val latestPreviousSong by rememberUpdatedState(previousSong)
    val latestCompact by rememberUpdatedState(fraction)
    val previewSizePx = with(density) { 48.dp.roundToPx() }
    LaunchedEffect(previousSong?.id, nextSong?.id, artwork, previewSizePx) {
        // The adjacent real covers are ready before a swipe reveals them.
        listOfNotNull(previousSong, nextSong).distinctBy { it.id }.forEach { artwork.load(it, previewSizePx) }
    }
    var drag by remember { mutableFloatStateOf(0f) }
    var rawDrag by remember { mutableFloatStateOf(0f) }
    var upwardDrag by remember { mutableFloatStateOf(0f) }
    var trackWidth by remember { mutableIntStateOf(1) }
    var swipeJob by remember { mutableStateOf<Job?>(null) }
    val threshold = with(density) { 36.dp.toPx() }
    val openThreshold = with(density) { 54.dp.toPx() }
    val minimumTravel = with(density) { 100.dp.toPx() }
    val sheetMaxDrag = with(density) { 900.dp.toPx() }
    fun finishSwipe(commit: Boolean) {
        swipeJob?.cancel()
        val requested = if (commit) miniSwipeDirection(drag, threshold, rtl) else 0
        val direction = when {
            requested > 0 && (latestNextSong == null || latestNextSong?.id == song.id) -> 0
            requested < 0 && (latestPreviousSong == null || latestPreviousSong?.id == song.id) -> 0
            else -> requested
        }
        val start = drag
        swipeJob = scope.launch {
            val animation = Animatable(start)
            if (direction != 0) {
                val sign = if (start < 0f) -1f else 1f
                val compactSwipe = latestCompact > 0.56f
                // In the expanded player, finish exactly when the preview is
                // centered. Switching to the same real song at x=0 avoids the
                // old cover flashing back in from the opposite side.
                val travel = if (compactSwipe) threshold * 1.3f else trackWidth.toFloat().coerceAtLeast(1f)
                animation.animateTo(sign * travel, tween(155, easing = FastOutSlowInEasing)) { drag = value }
                if (direction > 0) latestNext() else latestPrevious()
                if (compactSwipe) {
                    animation.snapTo(-sign * threshold * 0.35f)
                    drag = animation.value
                    animation.animateTo(0f, spring(dampingRatio = 0.84f, stiffness = 280f)) { drag = value }
                } else drag = 0f
            } else {
                animation.animateTo(0f, spring(dampingRatio = 0.84f, stiffness = 300f)) { drag = value }
            }
        }
    }

    Box(
        modifier = modifier.fillMaxWidth().height(barHeight)
            // Keep gesture coordinates stationary while the visual layer follows the finger.
            .pointerInput(rtl, threshold, openThreshold, hapticsEnabled, song.id, sheetTravelPx) {
                var axis = SwipeAxis.Undecided
                var armedDirection = 0
                var openArmed = false
                var verticalStarted = false
                var appliedLimit = 0f
                fun tick() {
                    if (hapticsEnabled) view.performHapticFeedback(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
                        HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK)
                }
                fun settleUp(open: Boolean) {
                    if (verticalStarted) latestSheetEnd(open && upwardDrag >= openThreshold * 0.8f)
                    verticalStarted = false
                    upwardDrag = 0f
                }
                detectDragGestures(
                    onDragStart = {
                        swipeJob?.cancel()
                        axis = SwipeAxis.Undecided
                        armedDirection = 0
                        openArmed = false
                        verticalStarted = false
                        rawDrag = 0f
                        upwardDrag = 0f
                    },
                    onDrag = { change, amount ->
                        if (axis == SwipeAxis.Undecided) axis = swipeAxis(amount.x, amount.y)
                        when (axis) {
                            SwipeAxis.Horizontal -> {
                                val max = maxOf(trackWidth.toFloat(), minimumTravel)
                                rawDrag += amount.x
                                val physicalDirection = miniSwipeDirection(rawDrag, 0f, rtl)
                                val available = (physicalDirection > 0 && latestNextSong != null && latestNextSong?.id != song.id) ||
                                    (physicalDirection < 0 && latestPreviousSong != null && latestPreviousSong?.id != song.id)
                                drag = rubberBandDistance(rawDrag * if (available) 1f else 0.32f, threshold, max)
                                val requested = miniSwipeDirection(drag, threshold, rtl)
                                val armed = if (available) requested else 0
                                if (armed != 0 && armed != armedDirection) tick()
                                armedDirection = armed
                                change.consume()
                            }
                            SwipeAxis.Vertical -> {
                                if (!verticalStarted) {
                                    latestSheetStart()
                                    // Match Home's 55% drag range, including a sheet
                                    // that is partway through a previous settle.
                                    appliedLimit = miniSheetDragRange(sheetTravelPx) *
                                        (1f - latestSheetProgress.coerceIn(0f, 1f))
                                    verticalStarted = true
                                }
                                val previous = upwardDrag
                                upwardDrag = (upwardDrag - amount.y).coerceIn(0f, sheetMaxDrag)
                                // Discard overscroll beyond the sheet's actual travel,
                                // so reversing the finger doesn't make it jump.
                                latestSheetDrag(miniSheetAppliedDelta(previous, upwardDrag, appliedLimit))
                                val armed = upwardDrag >= openThreshold
                                if (armed && !openArmed) tick()
                                openArmed = armed
                                change.consume()
                            }
                            SwipeAxis.Undecided -> Unit
                        }
                    },
                    onDragEnd = {
                        if (axis == SwipeAxis.Horizontal) finishSwipe(true)
                        else if (axis == SwipeAxis.Vertical) settleUp(true)
                    },
                    onDragCancel = {
                        if (axis == SwipeAxis.Horizontal) finishSwipe(false)
                        else if (axis == SwipeAxis.Vertical) settleUp(false)
                    },
                )
            }
            .graphicsLayer {
                val stretch = (abs(drag) / minimumTravel).coerceIn(0f, 1f)
                // The same sheet progress keeps this fade stable on release/cancel.
                val opening = (sheetProgress * miniSheetDragRange(sheetTravelPx) / openThreshold).coerceIn(0f, 1f)
                scaleX = 1f + 0.035f * stretch - 0.02f * opening
                scaleY = 1f - 0.025f * stretch + 0.02f * opening
                alpha = 1f - opening * 0.6f
            }.blockTouchThrough().then(glass)
            .clickable(role = Role.Button, onClick = onOpen)
            .semantics {
                contentDescription = "Now playing ${song.title}. Tap or swipe up to open. Swipe sideways to change songs."
                customActions = buildList {
                    if (nextSong != null && nextSong.id != song.id)
                        add(CustomAccessibilityAction("Next song") { onNext(); true })
                    if (previousSong != null && previousSong.id != song.id)
                        add(CustomAccessibilityAction("Previous song") { onPrevious(); true })
                }
            }
            .border(0.8.dp, borderBrush, shape)
            .drawWithContent {
                drawContent()
                // Reading playback position in draw avoids recomposing the nav and pages.
                val trackProgress = progress.value.coerceIn(0f, 1f)
                // The playback progress hugs the upper edge of the expanded glass.
                if (fraction < 0.8f && trackProgress > 0f) {
                    val inset = radius.toPx()
                    val available = (size.width - inset * 2f).coerceAtLeast(0f)
                    drawLine(
                        color = colors.primary.copy(alpha = (1f - fraction).coerceIn(0f, 1f)),
                        start = Offset(inset, 2.dp.toPx()),
                        end = Offset(inset + available * trackProgress, 2.dp.toPx()),
                        strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round,
                    )
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val expandedAlpha = (1f - fraction * 1.8f).coerceIn(0f, 1f)
        if (expandedAlpha > 0.01f) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = expandedAlpha }
                .padding(start = 4.dp, end = 3.dp, top = 4.dp, bottom = 4.dp).clipToBounds()) {
                // Track content is clipped at the OUTER edge, not at the buttons.
                // It therefore passes underneath the stationary controls on a swipe.
                Box(Modifier.fillMaxSize().onSizeChanged {
                    trackWidth = (it.width - with(density) { 80.dp.roundToPx() }).coerceAtLeast(1)
                }) {
                    val width = trackWidth.toFloat().coerceAtLeast(1f)
                    val contentWidth = with(density) { trackWidth.toDp() }
                    val amount = (abs(drag) / width).coerceIn(0f, 1f)
                    val preview = if (miniSwipeDirection(drag, 0f, rtl) > 0) nextSong else previousSong
                    if (abs(drag) > 0.5f && preview != null && preview.id != song.id) {
                        MiniTrackContent(preview, artwork, null, radius,
                            Modifier.width(contentWidth).fillMaxHeight().graphicsLayer {
                                translationX = (if (drag < 0f) width else -width) + drag
                                alpha = (amount * 2f).coerceIn(0f, 1f)
                            })
                    }
                    MiniTrackContent(song, artwork, error, radius,
                        Modifier.width(contentWidth).fillMaxHeight().graphicsLayer {
                            translationX = drag
                            scaleX = 1f + 0.08f * amount
                            scaleY = 1f - 0.035f * amount
                            alpha = (1f - amount * 1.12f).coerceIn(0f, 1f)
                            val blurPx = with(density) { 6.dp.toPx() } * amount
                            renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx > 0.05f)
                                BlurEffect(blurPx, blurPx, TileMode.Decal) else null
                        })
                }
                Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onToggle)
                        .semantics { contentDescription = if (playing) "Pause" else "Play" }, contentAlignment = Alignment.Center) {
                        if (loading) CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = colors.primary)
                        else Icon(painterResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play),
                            contentDescription = null, tint = colors.primary, modifier = Modifier.size(23.dp))
                    }
                    Box(Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onNext)
                        .semantics { contentDescription = "Next song" }, contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_next), contentDescription = null,
                            tint = colors.onBackground, modifier = Modifier.size(23.dp))
                    }
                }
            }
        }
        val bubbleAlpha = ((fraction - 0.35f) / 0.65f).coerceIn(0f, 1f)
        if (bubbleAlpha > 0.01f) {
            BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer {
                alpha = bubbleAlpha
                translationX = drag * 0.18f
            }, contentAlignment = Alignment.Center) {
                val showLabel = maxWidth > 72.dp
                val labelAlpha = ((maxWidth.value - 72f) / 24f).coerceIn(0f, 1f)
                Row(Modifier.fillMaxSize().padding(horizontal = 2.dp),
                    horizontalArrangement = if (showLabel) androidx.compose.foundation.layout.Arrangement.Start
                        else androidx.compose.foundation.layout.Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                        SongArtwork(song, artwork, Modifier.size(42.dp)
                            .graphicsLayer { rotationZ = rotation.value }.clip(CircleShape), 42.dp)
                        Canvas(Modifier.fillMaxSize()) {
                            val trackProgress = progress.value.coerceIn(0f, 1f)
                            val stroke = 2.dp.toPx()
                            val inset = stroke / 2f + 1.dp.toPx()
                            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                            drawArc(colors.onBackground.copy(alpha = 0.14f), -90f, 360f, false,
                                topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
                            if (trackProgress > 0f) drawArc(colors.primary, -90f, trackProgress * 360f, false,
                                topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                        }
                    }
                    if (showLabel) Text(song.title, color = colors.onBackground,
                        fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 7.dp).graphicsLayer { alpha = labelAlpha })
                }
            }
        }
    }
}

@Composable
private fun MiniTrackContent(
    song: Song,
    artwork: AlbumArtworkLoader,
    error: String?,
    radius: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        SongArtwork(song, artwork, Modifier.size(48.dp).clip(RoundedCornerShape(radius - 4.dp)), 48.dp)
        Spacer(Modifier.width(5.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, color = colors.onBackground, style = AppText.miniTitle,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(error ?: song.artist, color = if (error != null) colors.primary else colors.onBackground.copy(alpha = 0.65f),
                style = AppText.miniArtist, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

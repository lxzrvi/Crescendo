@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.lxzrvi.crescendo.ui.home

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.view.HapticFeedbackConstants
import android.provider.Settings
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.data.AlbumArtworkLoader
import com.lxzrvi.crescendo.data.ForegroundPlayback
import com.lxzrvi.crescendo.data.LyricsRepository
import com.lxzrvi.crescendo.data.PlaybackRepeatMode
import com.lxzrvi.crescendo.data.Song
import com.lxzrvi.crescendo.ui.theme.AppText
import com.lxzrvi.crescendo.ui.theme.LocalUiStyle
import com.lxzrvi.crescendo.ui.theme.UiStyle
import com.lxzrvi.crescendo.ui.theme.styledCorner
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeSourceSelection
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private data class PlayerPosition(val elapsed: Long, val duration: Long)
private val TitleRowHeight = PLAYER_TITLE_HEIGHT_DP.dp
internal enum class PlayerMode { Player, Lyrics, Queue }

/** A single player surface: artwork and controls remain in the same sheet in every mode. */
@Composable
internal fun NowPlayingScreen(
    song: Song,
    artwork: AlbumArtworkLoader,
    playback: ForegroundPlayback,
    songs: List<Song>,
    lyrics: LyricsRepository,
    onlineLyrics: Boolean,
    liveBlur: Boolean,
    liked: Boolean,
    onLike: () -> Unit,
    mode: PlayerMode,
    onModeChange: (PlayerMode) -> Unit,
    sheetProgress: Float,
    sheetBackProgress: Float,
    detailBackProgress: Float,
    onSheetDragStart: () -> Unit,
    onSheetDrag: (Float) -> Unit,
    onSheetDragEnd: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lightApp = MaterialTheme.colorScheme.background.luminance() >= 0.5f
    val uiStyle = LocalUiStyle.current
    SideEffect {
        (context as? Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                // During a partially opened sheet the status bar still shows the page.
                isAppearanceLightStatusBars = lightApp && sheetProgress < 0.90f
                isAppearanceLightNavigationBars = lightApp && sheetProgress < 0.90f
            }
        }
    }
    DisposableEffect(view, lightApp) {
        onDispose {
            (context as? Activity)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = lightApp
                    isAppearanceLightNavigationBars = lightApp
                }
            }
        }
    }

    var position by remember(song.id) { mutableStateOf(PlayerPosition(0L, song.durationMs)) }
    LaunchedEffect(song.id, playback.isPlaying) {
        while (true) {
            position = PlayerPosition(playback.positionMs(), playback.durationMs())
            delay(if (playback.isPlaying) 250 else 650)
        }
    }
    var volume by remember(playback) { mutableFloatStateOf(playback.volumeFraction()) }
    LaunchedEffect(playback) {
        while (true) { volume = playback.volumeFraction(); delay(500) }
    }
    var scrub by remember(song.id) { mutableStateOf<Float?>(null) }
    var volumeDrag by remember { mutableStateOf<Float?>(null) }
    val elapsed = scrub?.let { (position.duration * it).toLong() } ?: position.elapsed
    val progress = scrub ?: if (position.duration > 0L)
        (position.elapsed.toDouble() / position.duration).toFloat().coerceIn(0f, 1f) else 0f
    val options = LocalSongOptions.current
    val moreAnchor = remember(song.id) { SongAnchor() }
    var controlsPx by remember { mutableIntStateOf(0) }
    val controlsScroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = LocalMusicHaptics.current
    val dismissThreshold = with(density) { 84.dp.toPx() }
    val queueThreshold = with(density) { 70.dp.toPx() }
    val trackThreshold = with(density) { 56.dp.toPx() }
    var trackDrag by remember { mutableFloatStateOf(0f) }
    var upwardDrag by remember { mutableFloatStateOf(0f) }
    var gestureJob by remember { mutableStateOf<Job?>(null) }
    var playerWidthPx by remember { mutableIntStateOf(1) }
    var swipeCommitSongId by remember { mutableStateOf<String?>(null) }
    val backdropCache = remember(artwork) { mutableStateMapOf<String, PlayerBackdrop>() }
    val latestSongs by rememberUpdatedState(songs)
    val latestStart by rememberUpdatedState(onSheetDragStart)
    val latestDrag by rememberUpdatedState(onSheetDrag)
    val latestEnd by rememberUpdatedState(onSheetDragEnd)
    val latestModeChange by rememberUpdatedState(onModeChange)

    fun animateTrack(direction: Int, released: Float, fromButton: Boolean = false) {
        val target = when {
            direction > 0 -> playback.peekNext(latestSongs)
            direction < 0 -> playback.peekPrevious(latestSongs)
            else -> null
        }
        val valid = direction != 0 && target != null && target.id != song.id
        gestureJob?.cancel()
        if (fromButton && mode != PlayerMode.Player && direction != 0) {
            if (direction > 0) playback.next(latestSongs) else playback.previous(latestSongs)
            return
        }
        if (!valid && fromButton && direction != 0) {
            if (direction > 0) playback.next(latestSongs) else playback.previous(latestSongs)
            return
        }
        gestureJob = scope.launch {
            val animation = Animatable(released)
            if (valid && target != null) {
                // Warm the destination before committing so a fast next/previous
                // cannot briefly replace a real cover with a placeholder.
                val px = playerWidthPx.coerceAtLeast(1)
                val key = playerBackdropKey(target, px)
                if (backdropCache[key] == null) backdropCache[key] = loadPlayerBackdrop(target, artwork, px)
                if (playback.currentSong?.id != song.id) { trackDrag = 0f; return@launch }
                val sign = if ((direction > 0) != rtl) -1f else 1f
                animation.animateTo(sign * playerWidthPx.coerceAtLeast(1),
                    tween(240, easing = FastOutSlowInEasing)) { trackDrag = value }
                // The preview has reached the center before the actual queue advances.
                val stillCurrent = playback.currentSong?.id == song.id
                val stillNext = if (direction > 0) playback.peekNext(latestSongs) else playback.peekPrevious(latestSongs)
                if (stillCurrent && stillNext?.id == target.id) {
                    swipeCommitSongId = target.id
                    if (direction > 0) playback.next(latestSongs) else playback.previous(latestSongs)
                }
                trackDrag = 0f
            } else {
                animation.animateTo(0f, spring(dampingRatio = 0.86f, stiffness = 300f)) { trackDrag = value }
            }
        }
    }
    fun settleTrack(commit: Boolean) {
        val released = trackDrag
        animateTrack(if (commit) miniSwipeDirection(released, trackThreshold, rtl) else 0, released)
    }
    fun settleUp(commit: Boolean) {
        val released = upwardDrag
        if (commit && released >= queueThreshold) latestModeChange(PlayerMode.Queue)
        gestureJob?.cancel()
        gestureJob = scope.launch {
            Animatable(released).animateTo(0f, spring(dampingRatio = 0.9f, stiffness = 310f)) { upwardDrag = value }
        }
    }

    val animatedDetail by animateFloatAsState(if (mode == PlayerMode.Player) 0f else 1f,
        spring(dampingRatio = 0.88f, stiffness = 300f), label = "playerDetailMorph")
    val detail = (animatedDetail * (1f - detailBackProgress.coerceIn(0f, 1f))).coerceIn(0f, 1f)
    var lastDetailMode by remember { mutableStateOf(PlayerMode.Lyrics) }
    SideEffect { if (mode != PlayerMode.Player) lastDetailMode = mode }
    val shownDetail = if (mode == PlayerMode.Player) lastDetailMode else mode
    val playerHaze = rememberHazeState()
    val playerInput = remember(playerHaze) {
        HazeInput.Sources(state = playerHaze,
            selection = HazeSourceSelection.All.where { it.key == "player-artwork" })
    }
    val closePillStyle = remember {
        HazeBlurStyle {
            blurEnabled(true)
            blurRadius(20.dp)
            backgroundColor(Color.Transparent)
            noiseFactor(0f)
            colorEffects(emptyList())
            fallbackColorEffect(HazeColorEffect.tint(Color.Black.copy(alpha = 0.34f)))
        }
    }
    LaunchedEffect(song.id) { delay(600); swipeCommitSongId = null }

    BoxWithConstraints(modifier.fillMaxSize().onSizeChanged { playerWidthPx = it.width.coerceAtLeast(1) }
        .pointerInput(mode, rtl, haptics, song.id) {
        var axis = SwipeAxis.Undecided
        var canSwipeTrack = false
        var canMoveSheet = false
        var armed = 0
        var vertical = 0f
        var sheetStarted = false
        fun tick() {
            if (haptics) view.performHapticFeedback(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
                HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK)
        }
        detectDragGestures(
            onDragStart = { start ->
                gestureJob?.cancel()
                axis = SwipeAxis.Undecided
                canSwipeTrack = mode == PlayerMode.Player && start.y < size.height * 0.68f
                // In detail mode, gestures in the list belong to lyrics/queue scrolling.
                canMoveSheet = mode == PlayerMode.Player || start.y < 100.dp.toPx()
                armed = 0; vertical = 0f; sheetStarted = false; upwardDrag = 0f
            },
            onDrag = { change, amount ->
                if (axis == SwipeAxis.Undecided) axis = swipeAxis(amount.x, amount.y)
                when (axis) {
                    SwipeAxis.Horizontal -> if (canSwipeTrack) {
                        val desired = trackDrag + amount.x
                        val requested = miniSwipeDirection(desired, 0f, rtl)
                        val next = playback.peekNext(latestSongs)
                        val previous = playback.peekPrevious(latestSongs)
                        val available = (requested > 0 && next != null && next.id != song.id) ||
                            (requested < 0 && previous != null && previous.id != song.id)
                        trackDrag = (trackDrag + amount.x * (if (available) 1f else 0.3f))
                            .coerceIn(-size.width.toFloat(), size.width.toFloat())
                        val direction = miniSwipeDirection(trackDrag, trackThreshold, rtl)
                        val nextArmed = if (available) direction else 0
                        if (nextArmed != 0 && nextArmed != armed) tick()
                        armed = nextArmed
                        change.consume()
                    } else Unit
                    SwipeAxis.Vertical -> if (canMoveSheet) {
                        vertical = (vertical + amount.y).coerceIn(-queueThreshold * 2f, size.height.toFloat())
                        upwardDrag = (-vertical).coerceAtLeast(0f)
                        if (!sheetStarted && vertical > 0f) {
                            latestStart()
                            sheetStarted = true
                            latestDrag(-vertical)
                        } else if (sheetStarted) latestDrag(-amount.y)
                        val nextArmed = when {
                            vertical >= dismissThreshold -> 1
                            mode == PlayerMode.Player && upwardDrag >= queueThreshold -> -1
                            else -> 0
                        }
                        if (nextArmed != 0 && nextArmed != armed) tick()
                        armed = nextArmed
                        change.consume()
                    } else Unit
                    SwipeAxis.Undecided -> Unit
                }
            },
            onDragEnd = {
                when (axis) {
                    SwipeAxis.Horizontal -> settleTrack(canSwipeTrack)
                    SwipeAxis.Vertical -> if (sheetStarted) latestEnd(vertical >= dismissThreshold)
                        else settleUp(mode == PlayerMode.Player)
                    SwipeAxis.Undecided -> Unit
                }
            },
            onDragCancel = {
                when (axis) {
                    SwipeAxis.Horizontal -> settleTrack(false)
                    SwipeAxis.Vertical -> if (sheetStarted) latestEnd(false) else settleUp(false)
                    SwipeAxis.Undecided -> Unit
                }
            },
        )
    }.graphicsLayer {
        // Pointer input stays in the stationary parent while this surface moves.
        val p = sheetProgress.coerceIn(0f, 1f)
        val back = sheetBackProgress.coerceIn(0f, 1f)
        translationY = size.height * (1f - p) + sheetBackOffsetDp(back).dp.toPx()
        val scale = sheetBackScale(back)
        scaleX = scale
        scaleY = scale
        alpha = (p * 2f).coerceIn(0f, 1f)
        val backCorner = sheetBackCornerDp(back).dp
        shape = RoundedCornerShape(topStart = 32.dp * (1f - p) + backCorner,
            topEnd = 32.dp * (1f - p) + backCorner,
            bottomStart = backCorner, bottomEnd = backCorner)
        clip = true
    }.background(Color(0xFF172126))) {
        val screenHeight = maxHeight
        val screenWidth = maxWidth
        val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val tight = screenHeight < 680.dp
        val horizontal = if (maxWidth < 340.dp) 22.dp else 32.dp
        val artMargin = when (uiStyle) {
            UiStyle.Crescendo -> 0.dp
            UiStyle.MaterialYou -> 24.dp
            UiStyle.Ios -> 20.dp
        }
        val artRestWidth = (maxWidth - artMargin * 2).coerceAtLeast(1.dp)
        val normalArtHeight = if (uiStyle == UiStyle.Crescendo) screenHeight * 0.64f
            else minOf(artRestWidth, screenHeight * 0.49f)
        val restArtY = if (uiStyle == UiStyle.Crescendo) 0.dp else statusInset + 48.dp
        val thumbnail = 62.dp.coerceAtMost(maxWidth)
        val artWidth = artRestWidth + (thumbnail - artRestWidth) * detail
        val artHeight = normalArtHeight + (thumbnail - normalArtHeight) * detail
        val artX = artMargin + (horizontal - artMargin) * detail
        val artY = restArtY + (statusInset + 54.dp - restArtY) * detail
        val bottomPadding = if (tight) 16.dp else 26.dp
        val controlsHeight = if (controlsPx > 0) with(density) { controlsPx.toDp() } else 235.dp
        val titleRestY = (screenHeight - navInset - bottomPadding - controlsHeight - TitleRowHeight - 12.dp)
            .coerceAtLeast(statusInset + 44.dp)
        val titleDetailY = statusInset + 55.dp
        val maxControlsHeight = playerControlsViewportLimitDp(screenHeight.value, statusInset.value,
            navInset.value, bottomPadding.value).dp

        val requestedPx = with(density) { screenWidth.roundToPx() }
        val previousTrack = playback.peekPrevious(songs)?.takeIf { it.id != song.id }
        val nextTrack = playback.peekNext(songs)?.takeIf { it.id != song.id }
        val backdropTracks = listOfNotNull(song, previousTrack, nextTrack).distinctBy { it.id }
        LaunchedEffect(backdropTracks.map { "${it.id}:${it.dateModified}" }, requestedPx) {
            coroutineScope {
                backdropTracks.map { track -> async {
                    val key = playerBackdropKey(track, requestedPx)
                    if (backdropCache[key] == null) backdropCache[key] = loadPlayerBackdrop(track, artwork, requestedPx)
                } }.awaitAll()
            }
            // Tiny thumbnails are retained briefly so a completed swipe never flashes
            // back to the old song while the composable changes ownership.
            val keep = backdropTracks.map { playerBackdropKey(it, requestedPx) }.toSet()
            val extra = (backdropCache.size - 12).coerceAtLeast(0)
            backdropCache.keys.toList().filterNot { it in keep }.take(extra).forEach { backdropCache.remove(it) }
        }
        val swipeDirection = miniSwipeDirection(trackDrag, 0f, rtl)
        val previewTrack = if (swipeDirection > 0) nextTrack else if (swipeDirection < 0) previousTrack else null
        val swipeFrame = playerSwipeFrame(trackDrag, playerWidthPx, previewTrack != null)
        val swipeAmount = swipeFrame.backdropBlend
        val incomingX = swipeFrame.incomingOffsetPx

        // The pill samples this dedicated artwork/backdrop source, never itself.
        Box(Modifier.fillMaxSize().then(if (liveBlur) Modifier.hazeSource(
            state = playerHaze, zIndex = 0f, key = "player-artwork") else Modifier)) {
            AnimatedContent(targetState = song,
                transitionSpec = {
                    if (targetState.id == swipeCommitSongId) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    else fadeIn(tween(500, easing = FastOutSlowInEasing)) togetherWith fadeOut(tween(500))
                },
                label = "playerBackdrop", modifier = Modifier.fillMaxSize()) { track ->
                SoftPlayerBackdrop(track, backdropCache[playerBackdropKey(track, requestedPx)],
                    normalArtHeight, Modifier.fillMaxSize())
            }
            if (previewTrack != null && swipeAmount > 0f) {
                SoftPlayerBackdrop(previewTrack, backdropCache[playerBackdropKey(previewTrack, requestedPx)],
                    normalArtHeight, Modifier.fillMaxSize().graphicsLayer { alpha = swipeAmount })
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.16f), 0.47f to Color.Black.copy(alpha = 0.28f),
                1f to Color.Black.copy(alpha = 0.64f))))

            // A stationary touch target contains two covers; their positions follow
            // the finger exactly while the background blends with the same progress.
            Box(Modifier.align(Alignment.TopStart).offset(x = artX, y = artY)
                .width(artWidth).height(artHeight).graphicsLayer { translationY = -upwardDrag * 0.08f }
                .clip(RoundedCornerShape(styledCorner(14.dp)))
                .clickable(role = Role.Button) {
                    onModeChange(if (mode == PlayerMode.Player) PlayerMode.Lyrics else PlayerMode.Player)
                }.semantics {
                    contentDescription = if (mode == PlayerMode.Player) "Artwork for ${song.title}. Tap for lyrics."
                        else "Return to now playing"
                }) {
                AnimatedContent(targetState = song,
                    transitionSpec = {
                        if (targetState.id == swipeCommitSongId) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        else fadeIn(tween(400)) togetherWith fadeOut(tween(400))
                    }, label = "playerArtwork", modifier = Modifier.fillMaxSize()) { track ->
                    SongArtwork(track, artwork, Modifier.fillMaxSize().graphicsLayer { translationX = trackDrag }
                        .playerArtworkFade(detail), screenWidth)
                }
                if (previewTrack != null && swipeAmount > 0f) {
                    SongArtwork(previewTrack, artwork, Modifier.fillMaxSize().graphicsLayer { translationX = incomingX }
                        .playerArtworkFade(detail), screenWidth)
                }
            }
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(statusInset + 50.dp)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.32f), Color.Transparent))))
        }

        if (detail > 0.001f) {
            val panelTop = statusInset + PLAYER_DETAIL_TOP_DP.dp
            // Stop above the controls' actual hit region, not their transparent
            // title spacer, so queue rows remain touchable during the transition.
            val bottomReserved = navInset + bottomPadding + controlsHeight + PLAYER_DETAIL_GAP_DP.dp
            val panelHeight = (screenHeight - panelTop - bottomReserved).coerceAtLeast(0.dp)
            if (panelHeight > 0.dp) {
                Box(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(start = horizontal, end = horizontal, top = panelTop)
                    .height(panelHeight).graphicsLayer { alpha = detail; compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(0f to Color.White, 0.88f to Color.White,
                            1f to Color.Transparent), blendMode = BlendMode.DstIn)
                    }) {
                    PlayerDetailsPanel(shownDetail, song, artwork, playback, songs, lyrics, onlineLyrics, elapsed,

                        onSelect = { index, selected ->
                            playback.selectFromQueue(index, selected, songs)
                            onModeChange(PlayerMode.Player)
                        })
                }
            }
        }

        // Transport and seek stay on screen while the upper area morphs to lyrics/queue.
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
            .padding(start = horizontal, end = horizontal, bottom = bottomPadding)
            .onSizeChanged { controlsPx = it.height }
            .heightIn(max = maxControlsHeight)
            .verticalScroll(controlsScroll)) {
            Spacer(Modifier.height(if (tight) 8.dp else 14.dp))
            ThinPlayerSlider(value = progress, description = "Playback position", enabled = position.duration > 0L,
                onChange = { scrub = it; playback.seekToFraction(it) }, onFinish = {
                    scrub?.let { position = PlayerPosition((position.duration * it).toLong(), position.duration) }
                    scrub = null
                }, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatPlayerTime(elapsed), color = Color.White.copy(alpha = 0.54f), fontSize = 12.sp)
                Text("−${formatPlayerTime((position.duration - elapsed).coerceAtLeast(0L))}",
                    color = Color.White.copy(alpha = 0.54f), fontSize = 12.sp)
            }
            Spacer(Modifier.height(if (tight) 4.dp else 8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                PlayerIconButton(R.drawable.ic_previous, "Previous song", size = 60.dp, iconSize = 32.dp) {
                    animateTrack(-1, 0f, fromButton = true)
                }
                val playInteraction = remember { MutableInteractionSource() }
                val pressed by playInteraction.collectIsPressedAsState()
                val playScale by animateFloatAsState(if (pressed) 0.90f else 1f,
                    spring(dampingRatio = 0.7f, stiffness = 450f), label = "playerPlayPress")
                Box(Modifier.size(74.dp).graphicsLayer { scaleX = playScale; scaleY = playScale }
                    .clip(CircleShape).clickable(interactionSource = playInteraction, indication = null,
                        role = Role.Button, onClick = playback::toggle)
                    .semantics { contentDescription = if (playback.isPlaying) "Pause" else "Play" },
                    contentAlignment = Alignment.Center) {
                    if (playback.isLoading) CircularProgressIndicator(Modifier.size(34.dp), color = Color.White, strokeWidth = 3.dp)
                    else Icon(painterResource(if (playback.isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription = null, tint = Color.White, modifier = Modifier.size(44.dp))
                }
                PlayerIconButton(R.drawable.ic_next, "Next song", size = 60.dp, iconSize = 32.dp) {
                    animateTrack(1, 0f, fromButton = true)
                }
            }
            Box(Modifier.fillMaxWidth().height(if (tight) 38.dp else 52.dp)
                .clipToBounds(), contentAlignment = Alignment.Center) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_volume_low), contentDescription = null,
                        tint = Color.White.copy(alpha = 0.58f), modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(12.dp))
                    ThinPlayerSlider(value = volumeDrag ?: volume, description = "Media volume",
                        onChange = { volumeDrag = it; playback.setVolumeFraction(it) },
                        onFinish = { volume = playback.volumeFraction(); volumeDrag = null }, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(12.dp))
                    Icon(painterResource(R.drawable.ic_volume_up), contentDescription = null,
                        tint = Color.White.copy(alpha = 0.58f), modifier = Modifier.size(21.dp))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                PlayerIconButton(R.drawable.ic_lyrics, "Lyrics", size = 44.dp, iconSize = 22.dp,
                    tint = Color.White.copy(alpha = if (mode == PlayerMode.Lyrics) 1f else 0.62f),
                    background = if (mode == PlayerMode.Lyrics) Color.White.copy(alpha = 0.16f) else Color.Transparent) {
                    onModeChange(if (mode == PlayerMode.Lyrics) PlayerMode.Player else PlayerMode.Lyrics)
                }
                PlayerIconButton(R.drawable.ic_audio_output, "Choose audio output", size = 44.dp, iconSize = 22.dp,
                    tint = Color.White.copy(alpha = 0.62f)) { openAudioOutput(context) }
                PlayerIconButton(R.drawable.ic_player_queue, "Show play queue", size = 44.dp, iconSize = 22.dp,
                    tint = Color.White.copy(alpha = if (mode == PlayerMode.Queue) 1f else 0.62f),
                    background = if (mode == PlayerMode.Queue) Color.White.copy(alpha = 0.16f) else Color.Transparent) {
                    onModeChange(if (mode == PlayerMode.Queue) PlayerMode.Player else PlayerMode.Queue)
                }
            }
        }

        // A single title/action row travels from the controls to the thumbnail.
        Row(Modifier.align(Alignment.TopStart)
            .offset(y = titleRestY + (titleDetailY - titleRestY) * detail).fillMaxWidth()
            .padding(start = horizontal, end = horizontal).height(TitleRowHeight)
            .padding(start = 76.dp * detail), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                AnimatedContent(targetState = song,
                    transitionSpec = { fadeIn(tween(280)) togetherWith fadeOut(tween(220)) },
                    label = "playerTitle") { track ->
                    Column {
                        Text(track.title, color = Color.White, style = AppText.playerTitle,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(playback.errorMessage ?: track.artist, color = Color.White.copy(alpha = 0.68f),
                            style = AppText.playerArtist, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            PlayerIconButton(if (liked) R.drawable.ic_star_filled else R.drawable.ic_star_outline,
                if (liked) "Remove from liked songs" else "Like song", size = 42.dp,
                background = Color.White.copy(alpha = 0.13f),
                tint = if (liked) Color(0xFFFFD786) else Color.White, onClick = onLike)
            Spacer(Modifier.width(10.dp))
            PlayerIconButton(R.drawable.ic_more_horizontal, "Song options", size = 42.dp,
                background = Color.White.copy(alpha = 0.13f), modifier = Modifier.songAnchor(moreAnchor),
                onClick = { options?.open(song, moreAnchor, PlayerMenuActions(
                    shuffleEnabled = playback.shuffleEnabled, repeatMode = playback.repeatMode,
                    onToggleShuffle = { playback.toggleShuffle(songs, startRandom = false) },
                    onCycleRepeat = playback::cycleRepeat,
                )) })
        }
        // Only the handle itself is glass. The larger hit target is invisible;
        // there is deliberately no second pill around it.
        Box(Modifier.align(Alignment.TopCenter).statusBarsPadding()
            .width(120.dp).height(44.dp)
            .clickable(role = Role.Button, onClick = onDismiss)
            .semantics { contentDescription = "Close now playing. Swipe down or tap." },
            contentAlignment = Alignment.Center) {
            Box(Modifier.width(62.dp).height(6.dp).clip(RoundedCornerShape(50))
                .then(if (liveBlur) Modifier.hazeBlur(input = playerInput, style = closePillStyle,
                    performanceMode = HazePerformanceMode.Balanced) else Modifier)
                .background(Color.White.copy(alpha = if (liveBlur) 0.64f else 0.82f)))
        }
    }
}

/** Lyrics and the real, occurrence-aware queue share one stable detail region. */
@Composable
private fun PlayerDetailsPanel(
    mode: PlayerMode,
    song: Song,
    artwork: AlbumArtworkLoader,
    playback: ForegroundPlayback,
    songs: List<Song>,
    lyrics: LyricsRepository,
    onlineLyrics: Boolean,
    elapsedMs: Long,
    onSelect: (Int, Song) -> Unit,
) {
    AnimatedContent(targetState = mode,
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(180)) },
        label = "playerDetailMode", modifier = Modifier.fillMaxSize()) { detail ->
        if (detail == PlayerMode.Queue) {
            Column(Modifier.fillMaxSize()) {
                Text("Up next", color = Color.White, style = AppText.sectionHeading)
                Spacer(Modifier.height(8.dp))
                val queue = playback.queue(songs)
                if (playback.repeatMode == PlaybackRepeatMode.One) Text("Repeating this song until repeat is changed.",
                    color = Color.White.copy(alpha = 0.68f), style = AppText.queueArtist, modifier = Modifier.padding(bottom = 8.dp))
                if (queue.isEmpty()) Text("No more songs in the queue.", color = Color.White.copy(alpha = 0.68f),
                    fontSize = 14.sp, modifier = Modifier.padding(vertical = 16.dp))
                else LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                    itemsIndexed(queue, key = { index, item -> "$index:${item.id}" }) { index, item ->
                        QueueSongRow(item, artwork) { onSelect(index, item) }
                    }
                }
            }
        } else {
            LyricsPanel(song, lyrics, onlineLyrics, elapsedMs) { time ->
                val duration = playback.durationMs()
                if (duration > 0L) playback.seekToFraction((time.toDouble() / duration).toFloat().coerceIn(0f, 1f))
            }
        }
    }
}

private data class PlayerBackdrop(val thumbnail: Bitmap?, val colors: List<Int>)

private fun playerBackdropKey(song: Song, requestedPx: Int) = "${song.id}:${song.dateModified}:$requestedPx"

private suspend fun loadPlayerBackdrop(song: Song, artwork: AlbumArtworkLoader, requestedPx: Int): PlayerBackdrop {
        val cover = artwork.load(song, requestedPx)
        val palette = cover?.let { artwork.edgePalette(song, it) }
        val sample = if (cover == null) null else withContext(Dispatchers.Default) {
            var software: Bitmap? = null
            var thumbnail: Bitmap? = null
            try {
                software = if (cover.config == Bitmap.Config.HARDWARE) cover.copy(Bitmap.Config.ARGB_8888, false) else cover
                val source = software
                if (source == null) null else {
                    val longest = maxOf(source.width, source.height).coerceAtLeast(1)
                    val w = (source.width * 24 / longest).coerceAtLeast(1)
                    val h = (source.height * 24 / longest).coerceAtLeast(1)
                    val tiny = Bitmap.createScaledBitmap(source, w, h, true)
                    thumbnail = tiny
                    val pixels = IntArray(w * h)
                    tiny.getPixels(pixels, 0, w, 0, 0, w, h)
                    tiny to playerCoverColors(pixels, 5)
                }
            } catch (_: Exception) { null }
            finally {
                if (software != null && software !== cover && software !== thumbnail) software.recycle()
            }
        }
        val edge = palette?.bottom ?: palette?.swatches?.firstOrNull()
        return PlayerBackdrop(sample?.first, sample?.second?.takeIf { it.isNotEmpty() } ?: listOfNotNull(edge))
}

/** A masked artwork layer removes the hard boundary with the controls. */
private fun Modifier.playerArtworkFade(detail: Float): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        drawRect(Brush.verticalGradient(0f to Color.White, 0.60f to Color.White,
            0.82f to Color.White.copy(alpha = 0.72f + 0.28f * detail),
            1f to Color.White.copy(alpha = detail)), blendMode = BlendMode.DstIn)
    }

@Composable
private fun SoftPlayerBackdrop(song: Song, visual: PlayerBackdrop?, artHeight: Dp, modifier: Modifier) {
    val colors = visual?.colors.orEmpty()
    val base = lerp(colors.firstOrNull()?.let { Color(it) } ?: Color(0xFF34454C), Color(0xFF0E1518), 0.62f)
    val blobs = remember(song.id, colors) { playerColorBlobs(song.id, colors) }
    Box(modifier.background(Brush.verticalGradient(0f to base, 1f to lerp(base, Color.Black, 0.5f)))) {
        visual?.thumbnail?.let { thumbnail ->
            ArtworkImage(thumbnail, Modifier.align(Alignment.TopCenter).fillMaxWidth().height(artHeight)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(Brush.verticalGradient(0f to Color.White, 0.6f to Color.White,
                        1f to Color.Transparent), blendMode = BlendMode.DstIn)
                }
                .blur(32.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle))
        }
        // The gradients are soft even on older Android versions where blur is unavailable.
        Canvas(Modifier.fillMaxSize().blur(56.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)) {
            blobs.forEach { blob ->
                val radius = size.width * blob.size
                val center = Offset(size.width * blob.x, size.height * blob.y)
                val color = Color(blob.color)
                withTransform({ rotate(blob.angle, center); scale(1f, blob.squash, center) }) {
                    drawCircle(Brush.radialGradient(
                        0f to color.copy(alpha = blob.alpha),
                        0.55f to color.copy(alpha = blob.alpha * 0.55f),
                        1f to Color.Transparent, center = center, radius = radius), radius = radius, center = center)
                }
            }
        }
    }
}

/** Prefer the system media-output panel; older/OEM devices fall back gracefully. */
private fun openAudioOutput(context: Context) {
    val candidates = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            add(Intent("com.android.settings.panel.action.MEDIA_OUTPUT")
                .putExtra("com.android.settings.panel.extra.PACKAGE_NAME", context.packageName))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) add(Intent(Settings.Panel.ACTION_VOLUME))
        add(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    }
    for (intent in candidates) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (_: Exception) { /* Try the next system-provided panel. */ }
    }
    Toast.makeText(context, "Open your device's audio settings to change output", Toast.LENGTH_SHORT).show()
}

@Composable
private fun PlayerIconButton(
    icon: Int,
    description: String,
    size: Dp = 48.dp,
    iconSize: Dp = 23.dp,
    tint: Color = Color.White,
    background: Color = Color.Transparent,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.90f else 1f,
        spring(dampingRatio = 0.7f, stiffness = 450f), label = "playerActionPress")
    Box(modifier.size(size).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape)
        .background(background).clickable(interactionSource = interaction, indication = null,
            role = Role.Button, onClick = onClick)
        .semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun QueueSongRow(song: Song, artwork: AlbumArtworkLoader, onClick: () -> Unit) {
    val options = LocalSongOptions.current
    val anchor = remember(song.id) { SongAnchor() }
    Row(Modifier.fillMaxWidth().height(64.dp).songAnchor(anchor).clip(RoundedCornerShape(styledCorner(12.dp)))
        .combinedClickable(role = Role.Button, onClick = onClick, onLongClickLabel = "Song options",
            onLongClick = if (options == null) null else { { options.open(song, anchor) } }),
        verticalAlignment = Alignment.CenterVertically) {
        SongArtwork(song, artwork, Modifier.size(50.dp).clip(RoundedCornerShape(styledCorner(8.dp))), 50.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, color = Color.White, style = AppText.queueTitle,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, color = Color.White.copy(alpha = 0.62f), style = AppText.queueArtist,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A thin accessible slider matching the reference, with a generous touch target. */
@Composable
private fun ThinPlayerSlider(
    value: Float,
    description: String,
    onChange: (Float) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val current = value.coerceIn(0f, 1f)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val latestChange by rememberUpdatedState(onChange)
    val latestFinish by rememberUpdatedState(onFinish)
    var pressed by remember { mutableStateOf(false) }
    val trackHeight by animateDpAsState(if (pressed) 9.dp else 5.dp,
        spring(dampingRatio = 0.82f, stiffness = 500f), label = "playerSliderThickness")
    Canvas(modifier.height(28.dp).semantics {
        contentDescription = description
        progressBarRangeInfo = ProgressBarRangeInfo(current, 0f..1f)
        stateDescription = "${(current * 100f).roundToInt()} percent"
        if (enabled) setProgress { requested ->
            latestChange(requested.coerceIn(0f, 1f)); latestFinish(); true
        }
    }.pointerInput(enabled, rtl) {
        if (enabled) awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            pressed = true
            fun update(x: Float) {
                val fraction = (x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                latestChange(if (rtl) 1f - fraction else fraction)
            }
            update(down.position.x)
            down.consume()
            try {
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    if (change.changedToUpIgnoreConsumed()) break
                    update(change.position.x)
                    change.consume()
                }
            } finally {
                pressed = false
                latestFinish()
            }
        }
    }) {
        val inset = 2.dp.toPx()
        val left = inset
        val right = (size.width - inset).coerceAtLeast(left)
        val y = size.height / 2f
        val stroke = trackHeight.toPx()
        drawLine(Color.White.copy(alpha = 0.26f), Offset(left, y), Offset(right, y), stroke, cap = StrokeCap.Round)
        val from = if (rtl) right else left
        val to = if (rtl) right - (right - left) * current else left + (right - left) * current
        if (current > 0f) drawLine(Color.White.copy(alpha = 0.84f), Offset(from, y), Offset(to, y), stroke, cap = StrokeCap.Round)
    }
}

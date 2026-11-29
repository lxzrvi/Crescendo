@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.lxzrvi.crescendo.ui.home

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.view.HapticFeedbackConstants
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.semantics.clearAndSetSemantics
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
import com.lxzrvi.crescendo.data.PlaybackRepeatMode
import com.lxzrvi.crescendo.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt
import kotlin.math.abs

private data class PlayerPosition(val elapsed: Long, val duration: Long)
private enum class PlayerMode { Player, Lyrics, Queue }

/** Full-bleed cover and real playback controls, with an artwork-colored lower field. */
@Composable
internal fun NowPlayingScreen(
    song: Song,
    artwork: AlbumArtworkLoader,
    playback: ForegroundPlayback,
    songs: List<Song>,
    liked: Boolean,
    onLike: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lightApp = MaterialTheme.colorScheme.background.luminance() >= 0.5f
    SideEffect {
        (context as? Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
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
    var mode by rememberSaveable { mutableStateOf(PlayerMode.Player) }
    BackHandler(enabled = mode != PlayerMode.Player) { mode = PlayerMode.Player }
    var position by remember(song.id) { mutableStateOf(PlayerPosition(0L, song.durationMs)) }
    LaunchedEffect(song.id, playback.isPlaying) {
        while (true) {
            position = PlayerPosition(playback.positionMs(), playback.durationMs())
            delay(if (playback.isPlaying) 250 else 650)
        }
    }
    var volume by remember(playback) { mutableFloatStateOf(playback.volumeFraction()) }
    LaunchedEffect(playback) {
        while (true) {
            volume = playback.volumeFraction()
            delay(500)
        }
    }
    var scrub by remember(song.id) { mutableStateOf<Float?>(null) }
    var volumeDrag by remember { mutableStateOf<Float?>(null) }
    val elapsed = scrub?.let { (position.duration * it).toLong() } ?: position.elapsed
    val progress = scrub ?: if (position.duration > 0L)
        (position.elapsed.toDouble() / position.duration).toFloat().coerceIn(0f, 1f) else 0f
    val options = LocalSongOptions.current
    val moreAnchor = remember(song.id) { SongAnchor() }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val dismissThreshold = with(density) { 84.dp.toPx() }
    val queueThreshold = with(density) { 70.dp.toPx() }
    val trackThreshold = with(density) { 56.dp.toPx() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val settleOffset = remember { Animatable(0f) }
    var dismissDrag by remember { mutableFloatStateOf(0f) }
    var upwardDrag by remember { mutableFloatStateOf(0f) }
    var trackDrag by remember { mutableFloatStateOf(0f) }
    var draggingDown by remember { mutableStateOf(false) }
    var gestureJob by remember { mutableStateOf<Job?>(null) }
    val dismissNow by rememberUpdatedState(onDismiss)
    val latestSongs by rememberUpdatedState(songs)
    fun finishDismissGesture(commit: Boolean) {
        val released = dismissDrag
        gestureJob?.cancel()
        gestureJob = scope.launch {
            settleOffset.snapTo(released)
            draggingDown = false
            if (commit && released >= dismissThreshold) {
                dismissNow()
                settleOffset.animateTo(released + dismissThreshold, tween(240, easing = FastOutSlowInEasing))
            } else settleOffset.animateTo(0f, spring(dampingRatio = 0.84f, stiffness = 350f))
            dismissDrag = 0f
        }
    }
    fun finishTrackGesture(commit: Boolean) {
        val released = trackDrag
        val direction = if (commit) miniSwipeDirection(released, trackThreshold, rtl) else 0
        if (direction > 0 && playback.peekNext(latestSongs) != null) playback.next(latestSongs)
        if (direction < 0 && playback.peekPrevious(latestSongs) != null) playback.previous(latestSongs)
        gestureJob?.cancel()
        gestureJob = scope.launch {
            Animatable(released).animateTo(0f, spring(dampingRatio = 0.84f, stiffness = 290f)) { trackDrag = value }
        }
    }
    fun finishQueueGesture(commit: Boolean) {
        val released = upwardDrag
        if (commit && released >= queueThreshold) mode = PlayerMode.Queue
        gestureJob?.cancel()
        gestureJob = scope.launch {
            Animatable(released).animateTo(0f, spring(dampingRatio = 0.84f, stiffness = 310f)) { upwardDrag = value }
        }
    }

    BoxWithConstraints(modifier.fillMaxSize().pointerInput(mode, rtl, dismissThreshold, queueThreshold, trackThreshold) {
        if (mode == PlayerMode.Player) {
            var axis = SwipeAxis.Undecided
            var canSwipeTrack = false
            var armed = 0
            fun tick() {
                view.performHapticFeedback(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
                    HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK)
            }
            detectDragGestures(
                onDragStart = { start ->
                    gestureJob?.cancel()
                    axis = SwipeAxis.Undecided
                    armed = 0
                    canSwipeTrack = start.y < size.height * 0.68f
                    dismissDrag = settleOffset.value.coerceAtLeast(0f)
                    upwardDrag = 0f
                    draggingDown = true
                },
                onDrag = { change, amount ->
                    if (axis == SwipeAxis.Undecided) axis = swipeAxis(amount.x, amount.y)
                    when (axis) {
                        SwipeAxis.Horizontal -> if (canSwipeTrack) {
                            trackDrag = (trackDrag + amount.x).coerceIn(-size.width * 0.7f, size.width * 0.7f)
                            val direction = miniSwipeDirection(trackDrag, trackThreshold, rtl)
                            val available = (direction > 0 && playback.peekNext(latestSongs) != null) ||
                                (direction < 0 && playback.peekPrevious(latestSongs) != null)
                            val nextArmed = if (available) direction else 0
                            if (nextArmed != 0 && nextArmed != armed) tick()
                            armed = nextArmed
                            change.consume()
                        } else Unit
                        SwipeAxis.Vertical -> {
                            val distance = (dismissDrag - upwardDrag + amount.y)
                                .coerceIn(-queueThreshold * 1.5f, size.height * 0.6f)
                            dismissDrag = distance.coerceAtLeast(0f)
                            upwardDrag = (-distance).coerceAtLeast(0f)
                            val nextArmed = when {
                                dismissDrag >= dismissThreshold -> 1
                                upwardDrag >= queueThreshold -> -1
                                else -> 0
                            }
                            if (nextArmed != 0 && nextArmed != armed) tick()
                            armed = nextArmed
                            change.consume()
                        }
                        SwipeAxis.Undecided -> Unit
                    }
                },
                onDragEnd = {
                    when (axis) {
                        SwipeAxis.Horizontal -> { draggingDown = false; finishTrackGesture(canSwipeTrack) }
                        SwipeAxis.Vertical -> if (dismissDrag > 0f) finishDismissGesture(true)
                            else { draggingDown = false; finishQueueGesture(true) }
                        SwipeAxis.Undecided -> { draggingDown = false; finishDismissGesture(false) }
                    }
                },
                onDragCancel = {
                    when (axis) {
                        SwipeAxis.Horizontal -> { draggingDown = false; finishTrackGesture(false) }
                        SwipeAxis.Vertical -> if (dismissDrag > 0f) finishDismissGesture(false)
                            else { draggingDown = false; finishQueueGesture(false) }
                        SwipeAxis.Undecided -> draggingDown = false
                    }
                },
            )
        }
    }.graphicsLayer {
        // Keep pointer coordinates in the stationary parent while the sheet follows the finger.
        translationY = if (draggingDown) dismissDrag else settleOffset.value
    }.background(Color(0xFF172126))) {
        val screenHeight = maxHeight
        val artHeight = screenHeight * 0.64f
        val tight = screenHeight < 680.dp
        val horizontal = if (maxWidth < 340.dp) 22.dp else 32.dp
        // A tiny bilinearly scaled bitmap gives older Android a soft color field;
        // on newer releases a clamped render blur softens it further.
        AnimatedContent(
            targetState = song,
            transitionSpec = { fadeIn(tween(500, easing = FastOutSlowInEasing)) togetherWith fadeOut(tween(500)) },
            label = "playerBackdrop",
            modifier = Modifier.fillMaxSize(),
        ) { track ->
            SoftPlayerBackdrop(track, artwork, maxWidth, artHeight, Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.08f),
            0.47f to Color.Black.copy(alpha = 0.18f),
            1f to Color.Black.copy(alpha = 0.56f),
        )))
        AnimatedContent(
            targetState = song,
            transitionSpec = { fadeIn(tween(500, easing = FastOutSlowInEasing)) togetherWith fadeOut(tween(500)) },
            label = "playerArtwork",
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(artHeight)
                .graphicsLayer {
                    val stretch = (abs(trackDrag) / trackThreshold).coerceIn(0f, 1f)
                    val lift = (upwardDrag / queueThreshold).coerceIn(0f, 1f)
                    translationX = trackDrag * 0.24f
                    translationY = -upwardDrag * 0.08f
                    scaleX = 1f + 0.025f * stretch - 0.018f * lift
                    scaleY = 1f - 0.022f * stretch - 0.018f * lift
                }
                .clip(RoundedCornerShape(14.dp))
                .then(if (mode != PlayerMode.Player) Modifier.clearAndSetSemantics { } else Modifier)
                .clickable(enabled = mode == PlayerMode.Player, role = Role.Button) { mode = PlayerMode.Lyrics }
                .semantics { contentDescription = "Artwork for ${song.title}. Tap for lyrics; swipe sideways to change song." },
        ) { track ->
            SongArtwork(track, artwork,
                Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(0f to Color.White, 0.62f to Color.White,
                            0.83f to Color.White.copy(alpha = 0.75f), 1f to Color.Transparent),
                            blendMode = BlendMode.DstIn)
                    }, maxWidth)
        }
        // A continuous full-height shade protects white labels without creating
        // the old dark horizontal line where the artwork layer ended.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to Color.Transparent, 0.45f to Color.Transparent,
            0.68f to Color.Black.copy(alpha = 0.16f), 1f to Color.Black.copy(alpha = 0.12f),
        )))
        // White status icons and readable labels over even the brightest cover.
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(110.dp)
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent))))

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                .then(if (mode != PlayerMode.Player) Modifier.clearAndSetSemantics { } else Modifier)
                .padding(start = horizontal, end = horizontal, bottom = if (tight) 8.dp else 14.dp)
                .heightIn(max = (maxHeight - 76.dp).coerceAtLeast(120.dp))
                .verticalScroll(rememberScrollState()),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 10.dp)) {
                    AnimatedContent(targetState = song, transitionSpec = {
                        fadeIn(tween(280)) togetherWith fadeOut(tween(220))
                    }, label = "playerTitle") { track ->
                        Column {
                            Text(track.title, color = Color.White, fontSize = 21.sp, lineHeight = 25.sp,
                                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, color = Color.White.copy(alpha = 0.66f), fontSize = 17.sp,
                                lineHeight = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                PlayerIconButton(
                    icon = if (liked) R.drawable.ic_star_filled else R.drawable.ic_star_outline,
                    description = if (liked) "Remove from liked songs" else "Like song",
                    size = 42.dp, background = Color.White.copy(alpha = 0.13f),
                    tint = if (liked) Color(0xFFFFD786) else Color.White,
                    onClick = onLike,
                )
                Spacer(Modifier.width(10.dp))
                PlayerIconButton(
                    icon = R.drawable.ic_more_horizontal, description = "Song options", size = 42.dp,
                    background = Color.White.copy(alpha = 0.13f),
                    modifier = Modifier.songAnchor(moreAnchor),
                    onClick = { options?.open(song, moreAnchor) },
                )
            }
            Spacer(Modifier.height(if (tight) 10.dp else 17.dp))
            ThinPlayerSlider(
                value = progress, description = "Playback position", enabled = position.duration > 0L,
                onChange = { scrub = it; playback.seekToFraction(it) },
                onFinish = {
                    scrub?.let { position = PlayerPosition((position.duration * it).toLong(), position.duration) }
                    scrub = null
                }, modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatPlayerTime(elapsed), color = Color.White.copy(alpha = 0.54f), fontSize = 12.sp)
                Text("−${formatPlayerTime((position.duration - elapsed).coerceAtLeast(0L))}",
                    color = Color.White.copy(alpha = 0.54f), fontSize = 12.sp)
            }
            Spacer(Modifier.height(if (tight) 7.dp else 15.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                PlayerIconButton(R.drawable.ic_previous, "Previous song", size = 64.dp, iconSize = 34.dp) {
                    playback.previous(songs)
                }
                val playInteraction = remember { MutableInteractionSource() }
                val playPressed by playInteraction.collectIsPressedAsState()
                val playScale by animateFloatAsState(if (playPressed) 0.90f else 1f,
                    spring(dampingRatio = 0.7f, stiffness = 450f), label = "playerPlayPress")
                Box(Modifier.size(74.dp).graphicsLayer { scaleX = playScale; scaleY = playScale }.clip(CircleShape)
                    .clickable(interactionSource = playInteraction, indication = null,
                        role = Role.Button, onClick = playback::toggle)
                    .semantics { contentDescription = if (playback.isPlaying) "Pause" else "Play" },
                    contentAlignment = Alignment.Center) {
                    if (playback.isLoading) CircularProgressIndicator(Modifier.size(34.dp), color = Color.White, strokeWidth = 3.dp)
                    else Icon(painterResource(if (playback.isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                        contentDescription = null, tint = Color.White, modifier = Modifier.size(45.dp))
                }
                PlayerIconButton(R.drawable.ic_next, "Next song", size = 64.dp, iconSize = 34.dp) {
                    playback.next(songs)
                }
            }
            Spacer(Modifier.height(if (tight) 8.dp else 28.dp))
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
            Spacer(Modifier.height(if (tight) 5.dp else 20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                PlayerIconButton(R.drawable.ic_lyrics, "Lyrics", iconSize = 24.dp,
                    tint = Color.White.copy(alpha = 0.62f)) { mode = PlayerMode.Lyrics }
                PlayerIconButton(R.drawable.ic_audio_output, "Choose audio output", iconSize = 24.dp,
                    tint = Color.White.copy(alpha = 0.62f)) { openAudioOutput(context) }
                PlayerIconButton(R.drawable.ic_player_queue, "Show play queue", iconSize = 24.dp,
                    tint = Color.White.copy(alpha = 0.62f)) { mode = PlayerMode.Queue }
            }
        }

        var lastDetailMode by remember { mutableStateOf(PlayerMode.Lyrics) }
        SideEffect { if (mode != PlayerMode.Player) lastDetailMode = mode }
        AnimatedVisibility(
            visible = mode != PlayerMode.Player,
            enter = fadeIn(tween(250)) + slideInVertically(tween(380, easing = FastOutSlowInEasing)) { it / 14 },
            exit = fadeOut(tween(220)) + slideOutVertically(tween(300, easing = FastOutSlowInEasing)) { it / 18 },
        ) {
            PlayerDetails(
                mode = if (mode == PlayerMode.Player) lastDetailMode else mode,
                song = song, artwork = artwork, playback = playback, songs = songs,
                onClose = { mode = PlayerMode.Player },
                onSelect = { item -> playback.select(item); mode = PlayerMode.Player },
                modifier = Modifier.fillMaxSize().blockTouchThrough(),
            )
        }
        Box(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 4.dp)
            .width(72.dp).height(40.dp).clip(RoundedCornerShape(50))
            .pointerInput(mode, dismissThreshold) {
                if (mode != PlayerMode.Player) {
                    var down = 0f
                    detectVerticalDragGestures(onDragStart = { down = 0f },
                        onVerticalDrag = { change, amount -> down = (down + amount).coerceAtLeast(0f); change.consume() },
                        onDragEnd = { if (down >= dismissThreshold) dismissNow() })
                }
            }
            .clickable(role = Role.Button, onClick = onDismiss)
            .semantics { contentDescription = "Close now playing. Swipe down or tap." },
            contentAlignment = Alignment.Center) {
            Box(Modifier.width(38.dp).height(5.dp).clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.82f)))
        }
    }

}

/** Compact real-track header shared by the lyrics and queue modes. */
@Composable
private fun PlayerDetails(
    mode: PlayerMode,
    song: Song,
    artwork: AlbumArtworkLoader,
    playback: ForegroundPlayback,
    songs: List<Song>,
    onClose: () -> Unit,
    onSelect: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier) {
        // An independent artwork backdrop keeps the enlarged cover from simply
        // showing through the panel; no screenshot, demo data or timed lyrics.
        SoftPlayerBackdrop(song, artwork, maxWidth, maxHeight, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.58f)))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 52.dp, bottom = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                SongArtwork(song, artwork, Modifier.size(62.dp).clip(RoundedCornerShape(12.dp)), 62.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(song.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(song.artist, color = Color.White.copy(alpha = 0.65f), fontSize = 14.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                PlayerIconButton(R.drawable.ic_close, "Back to now playing", size = 44.dp,
                    background = Color.White.copy(alpha = 0.12f), onClick = onClose)
            }
            Spacer(Modifier.height(26.dp))
            AnimatedContent(
                targetState = mode,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                label = "playerDetailMode",
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) { detail ->
                if (detail == PlayerMode.Queue) {
                    Column(Modifier.fillMaxSize()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Up next", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            PlayerIconButton(R.drawable.ic_shuffle,
                                if (playback.shuffleEnabled) "Turn shuffle off" else "Turn shuffle on", size = 42.dp,
                                tint = if (playback.shuffleEnabled) Color.White else Color.White.copy(alpha = 0.55f)) {
                                playback.toggleShuffle(songs, startRandom = false)
                            }
                            Box(contentAlignment = Alignment.Center) {
                                PlayerIconButton(R.drawable.ic_repeat, "Repeat: ${playback.repeatMode.name}", size = 42.dp,
                                    tint = if (playback.repeatMode != PlaybackRepeatMode.Off) Color.White
                                        else Color.White.copy(alpha = 0.55f)) { playback.cycleRepeat() }
                                if (playback.repeatMode == PlaybackRepeatMode.One) Text("1", color = Color.White,
                                    fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        val queue = playback.queue(songs)
                        if (queue.isEmpty()) Text("No more songs in the queue.", color = Color.White.copy(alpha = 0.68f),
                            fontSize = 14.sp, modifier = Modifier.padding(vertical = 20.dp))
                        else LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                            items(queue, key = { it.id }) { item -> QueueSongRow(item, artwork) { onSelect(item) } }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxWidth()) {
                        Text("Lyrics", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(18.dp))
                        Text("Lyrics aren't available for this local song yet.", color = Color.White.copy(alpha = 0.70f),
                            fontSize = 15.sp, lineHeight = 22.sp)
                    }
                }
            }
        }
    }
}

private data class PlayerBackdrop(val thumbnail: Bitmap?, val bottomColor: Int?)

@Composable
private fun SoftPlayerBackdrop(song: Song, artwork: AlbumArtworkLoader, requestedSize: Dp, artHeight: Dp, modifier: Modifier) {
    val requestedPx = with(LocalDensity.current) { requestedSize.roundToPx() }
    val visual by produceState<PlayerBackdrop?>(null, song.id, song.dateModified, requestedPx, artwork) {
        val cover = artwork.load(song, requestedPx)
        val palette = cover?.let { artwork.edgePalette(song, it) }
        val thumbnail = if (cover == null) null else withContext(Dispatchers.Default) {
            try {
                val software = if (cover.config == Bitmap.Config.HARDWARE) cover.copy(Bitmap.Config.ARGB_8888, false) else cover
                if (software == null) null else {
                    val longest = maxOf(software.width, software.height).coerceAtLeast(1)
                    val w = (software.width * 24 / longest).coerceAtLeast(1)
                    val h = (software.height * 24 / longest).coerceAtLeast(1)
                    val result = Bitmap.createScaledBitmap(software, w, h, true)
                    if (software !== cover && software !== result) software.recycle()
                    result
                }
            } catch (_: Exception) { null }
        }
        value = PlayerBackdrop(thumbnail, palette?.bottom ?: palette?.swatches?.firstOrNull())
    }
    val edge = visual?.bottomColor?.let { Color(it) } ?: Color(0xFF34454C)
    val lower = lerp(edge, Color(0xFF172126), 0.55f)
    val bottom = lerp(lower, Color(0xFF10191D), 0.62f)
    Box(modifier.background(Brush.verticalGradient(
        0f to lower, 0.55f to lower, 1f to bottom,
    ))) {
        visual?.thumbnail?.let { thumbnail ->
            // The blurred copy has the same crop/position as the sharp cover.
            // Its bottom fades into the sampled edge color, with no hard seam.
            ArtworkImage(thumbnail, Modifier.align(Alignment.TopCenter).fillMaxWidth().height(artHeight)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(Brush.verticalGradient(0f to Color.White, 0.72f to Color.White,
                        1f to Color.Transparent), blendMode = BlendMode.DstIn)
                }
                .blur(32.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle))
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
    Row(Modifier.fillMaxWidth().height(64.dp).songAnchor(anchor).clip(RoundedCornerShape(12.dp))
        .combinedClickable(role = Role.Button, onClick = onClick, onLongClickLabel = "Song options",
            onLongClick = if (options == null) null else { { options.open(song, anchor) } }),
        verticalAlignment = Alignment.CenterVertically) {
        SongArtwork(song, artwork, Modifier.size(50.dp).clip(RoundedCornerShape(8.dp)), 50.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(song.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.artist, color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp,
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

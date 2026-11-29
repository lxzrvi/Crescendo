@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.lxzrvi.crescendo.ui.home

import android.app.Activity
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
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
import com.lxzrvi.crescendo.data.PlaybackRepeatMode
import com.lxzrvi.crescendo.data.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private data class PlayerPosition(val elapsed: Long, val duration: Long)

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
    var showQueue by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = showQueue) { showQueue = false }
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

    BoxWithConstraints(modifier.fillMaxSize().background(Color(0xFF172126))) {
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
            SoftPlayerBackdrop(track, artwork, maxWidth, Modifier.fillMaxSize())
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
            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(artHeight),
        ) { track ->
            SongArtwork(track, artwork,
                Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(Brush.verticalGradient(0f to Color.White, 0.70f to Color.White,
                            1f to Color.Transparent), blendMode = BlendMode.DstIn)
                    }, maxWidth)
        }
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(artHeight)
            .background(Brush.verticalGradient(0f to Color.Transparent, 0.58f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.26f))))
        // White status icons and readable labels over even the brightest cover.
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(110.dp)
            .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.28f), Color.Transparent))))
        PlayerIconButton(
            icon = R.drawable.ic_chevron_down, description = "Close now playing", size = 44.dp,
            background = Color.Black.copy(alpha = 0.18f), onClick = onDismiss,
            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 16.dp, top = 6.dp),
        )

        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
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
                    onClick = { options?.open(song, moreAnchor.bounds) },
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
                Box(Modifier.size(74.dp).clip(CircleShape).clickable(role = Role.Button, onClick = playback::toggle)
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
            Spacer(Modifier.height(if (tight) 8.dp else 20.dp))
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
            Spacer(Modifier.height(if (tight) 5.dp else 13.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                PlayerIconButton(R.drawable.ic_shuffle,
                    if (playback.shuffleEnabled) "Turn shuffle off" else "Turn shuffle on",
                    tint = if (playback.shuffleEnabled) Color.White else Color.White.copy(alpha = 0.58f)) {
                    playback.toggleShuffle(songs, startRandom = false)
                }
                Box(contentAlignment = Alignment.Center) {
                    PlayerIconButton(R.drawable.ic_repeat, "Repeat: ${playback.repeatMode.name}",
                        tint = if (playback.repeatMode != PlaybackRepeatMode.Off) Color.White else Color.White.copy(alpha = 0.58f)) {
                        playback.cycleRepeat()
                    }
                    if (playback.repeatMode == PlaybackRepeatMode.One) Text("1", color = Color.White,
                        fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
                }
                PlayerIconButton(R.drawable.ic_queue, "Show play queue", tint = Color.White.copy(alpha = 0.58f)) {
                    showQueue = true
                }
            }
        }

        if (showQueue) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.58f))
                .clickable(role = Role.Button) { showQueue = false }
                .semantics { contentDescription = "Close queue" })
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(Color(0xFF202A30)).blockTouchThrough().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Up next", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f))
                    PlayerIconButton(R.drawable.ic_close, "Close queue", size = 42.dp) { showQueue = false }
                }
                val queue = playback.queue(songs)
                if (queue.isEmpty()) Text("No more songs in the queue.", color = Color.White.copy(alpha = 0.65f),
                    fontSize = 14.sp, modifier = Modifier.padding(vertical = 20.dp))
                else LazyColumn(Modifier.fillMaxWidth().heightIn(max = screenHeight * 0.45f)) {
                    items(queue, key = { it.id }) { item ->
                        QueueSongRow(item, artwork, onClick = { playback.select(item); showQueue = false })
                    }
                }
            }
        }
    }
}

@Composable
private fun SoftPlayerBackdrop(song: Song, artwork: AlbumArtworkLoader, requestedSize: Dp, modifier: Modifier) {
    val requestedPx = with(androidx.compose.ui.platform.LocalDensity.current) { requestedSize.roundToPx() }
    val bitmap by produceState<Bitmap?>(null, song.id, song.dateModified, artwork) {
        val cover = artwork.load(song, requestedPx)
        value = if (cover == null) null else withContext(Dispatchers.Default) {
            try {
                val software = if (cover.config == Bitmap.Config.HARDWARE) cover.copy(Bitmap.Config.ARGB_8888, false) else cover
                if (software == null) null else {
                    val result = Bitmap.createScaledBitmap(software, 16, 16, true)
                    if (software !== cover && software !== result) software.recycle()
                    result
                }
            } catch (_: Exception) { null }
        }
    }
    ArtworkImage(bitmap, modifier.blur(38.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle))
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
    Box(modifier.size(size).clip(CircleShape).background(background).clickable(role = Role.Button, onClick = onClick)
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
            onLongClick = if (options == null) null else { { options.open(song, anchor.bounds) } }),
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
            } finally { latestFinish() }
        }
    }) {
        val inset = 2.dp.toPx()
        val left = inset
        val right = (size.width - inset).coerceAtLeast(left)
        val y = size.height / 2f
        val stroke = 5.dp.toPx()
        drawLine(Color.White.copy(alpha = 0.26f), Offset(left, y), Offset(right, y), stroke, cap = StrokeCap.Round)
        val from = if (rtl) right else left
        val to = if (rtl) right - (right - left) * current else left + (right - left) * current
        if (current > 0f) drawLine(Color.White.copy(alpha = 0.84f), Offset(from, y), Offset(to, y), stroke, cap = StrokeCap.Round)
    }
}

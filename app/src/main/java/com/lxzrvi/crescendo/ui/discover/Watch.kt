package com.lxzrvi.crescendo.ui.discover

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import coil3.compose.AsyncImage
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.Follows
import com.lxzrvi.crescendo.data.Mark
import com.lxzrvi.crescendo.data.Marks
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.music.MusicColors
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** The video being watched, and the others offered under it. */
object Watch {
    var video by mutableStateOf<Mark?>(null)
        private set
    internal var others: List<Mark> = emptyList()
        private set
    internal var colors: MusicColors? = null
        private set
    internal var full by mutableStateOf(false)

    fun open(mark: Mark, related: List<Mark>, theme: MusicColors, fullscreen: Boolean = false) {
        CRIPlayerManager.pause()
        Discover.playing = null
        others = related
        colors = theme
        full = fullscreen
        video = mark
    }

    internal fun change(mark: Mark) { video = mark }
    fun close() { video = null; full = false }
}

private fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

@Composable
internal fun WatchHost() {
    val video = Watch.video ?: return
    val colors = Watch.colors ?: return
    val context = LocalContext.current
    val activity = remember(context) { context.activity() }
    BackHandler { if (Watch.full) Watch.full = false else Watch.close() }

    /* whatever the gestures and buttons changed is put back on the way out */
    DisposableEffect(Unit) {
        onDispose {
            val window = activity?.window ?: return@onDispose
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            WindowCompat.getInsetsController(window, window.decorView).show(WindowInsetsCompat.Type.systemBars())
            window.attributes = window.attributes.apply { screenBrightness = -1f }
        }
    }
    LaunchedEffect(Watch.full) {
        val window = activity?.window ?: return@LaunchedEffect
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (Watch.full) bars.hide(WindowInsetsCompat.Type.systemBars()) else {
            bars.show(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    Column(Modifier.fillMaxSize().background(if (Watch.full) Color.Black else colors.bg).pointerInput(Unit) {}) {
        key(video.videoId) {
            val clip = rememberClip(video.videoId)
            Stage(
                clip, video, activity,
                if (Watch.full) Modifier.fillMaxSize() else Modifier.fillMaxWidth().background(Color.Black).statusBarsPadding().aspectRatio(16f / 9f),
            )
            if (!Watch.full) Details(clip, video, colors)
        }
    }
}

@Composable
private fun Stage(clip: Clip, video: Mark, activity: Activity?, modifier: Modifier) {
    val context = LocalContext.current
    var controls by remember { mutableStateOf(true) }
    var hint by remember { mutableStateOf<String?>(null) }
    var stamp by remember { mutableStateOf(0) }
    fun say(text: String) { hint = text; stamp++ }
    LaunchedEffect(stamp) { delay(700); hint = null }
    LaunchedEffect(controls, clip.playing) { if (controls && clip.playing) { delay(3500); controls = false } }
    fun rotate() {
        val owner = activity ?: return
        val sideways = owner.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        Watch.full = !sideways
        owner.requestedOrientation = if (sideways) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    Box(modifier.background(Color.Black)) {
        Screen(clip, video.picture, Modifier.fillMaxSize())
        /* double tap jumps ten seconds; sideways seeks; up and down is volume on the left, brightness on the right */
        Box(
            Modifier.fillMaxSize()
                .pointerInput(clip) {
                    detectTapGestures(
                        onTap = { controls = !controls },
                        onDoubleTap = {
                            val back = it.x < size.width * .45f
                            clip.seek(clip.position + if (back) -10_000 else 10_000)
                            say(if (back) "« 10s" else "10s »")
                        },
                    )
                }
                .pointerInput(clip) {
                    val audio = context.getSystemService(AudioManager::class.java)
                    var mode = 0
                    var dx = 0f
                    var dy = 0f
                    var from = 0L
                    var level = 0f
                    var left = true
                    detectDragGestures(
                        onDragStart = { mode = 0; dx = 0f; dy = 0f; from = clip.position; left = it.x < size.width / 2 },
                    ) { change, amount ->
                        change.consume()
                        dx += amount.x
                        dy += amount.y
                        if (mode == 0) {
                            mode = if (abs(dx) > abs(dy)) 1 else if (left) 2 else 3
                            val top = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).toFloat()
                            level = if (mode == 2) audio.getStreamVolume(AudioManager.STREAM_MUSIC) / top
                            else activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: .5f
                        }
                        if (mode == 1) {
                            val to = (from + (dx / size.width * minOf(clip.length, 90_000L)).toLong()).coerceIn(0L, clip.length)
                            clip.seek(to)
                            say("${clock(to)} / ${clock(clip.length)}")
                        } else {
                            val now = (level - dy / size.height).coerceIn(.01f, 1f)
                            if (mode == 2) {
                                val top = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                                audio.setStreamVolume(AudioManager.STREAM_MUSIC, (now * top).roundToInt(), 0)
                                clip.mute(false)
                                say("Volume ${(now * 100).roundToInt()}%")
                            } else {
                                activity?.window?.let { w -> w.attributes = w.attributes.apply { screenBrightness = now } }
                                say("Brightness ${(now * 100).roundToInt()}%")
                            }
                        }
                    }
                }
        )
        hint?.let {
            Text(
                it, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center).clip(CircleShape).background(Color.Black.copy(.75f)).padding(horizontal = 16.dp, vertical = 9.dp),
            )
        }
        if (controls || !clip.playing || clip.ended) {
            Row(
                Modifier.align(Alignment.TopStart).fillMaxWidth().background(Color.Black.copy(.35f)).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Key(Ios.ChevronDown, "Close") { Watch.close() }
                Text(video.title, color = Color.White, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
                Key(Ios.Rotate, "Rotate") { rotate() }
            }
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color.Black.copy(.45f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Seek(clip, Modifier.fillMaxWidth().height(24.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Key(if (clip.playing && !clip.ended) Ios.Pause else Ios.Play, "Play or pause") { clip.toggle() }
                    Key(if (clip.muted) Ios.Muted else Ios.Speaker, "Sound") { clip.mute(!clip.muted) }
                    Text("${clock(clip.position)} / ${clock(clip.length)}", color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f).padding(start = 6.dp))
                    Key(if (Watch.full) Ios.Minimize else Ios.Maximize, "Full screen") {
                        if (!Watch.full && clip.ratio > 1f) rotate() else Watch.full = !Watch.full
                    }
                }
            }
        }
    }
}

@Composable
private fun Key(icon: ImageVector, label: String, click: () -> Unit) {
    Box(Modifier.size(36.dp).clip(CircleShape).clickable(onClick = click), Alignment.Center) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(19.dp))
    }
}

@Composable
private fun Details(clip: Clip, video: Mark, colors: MusicColors) {
    val context = LocalContext.current
    val liked = Marks.isLiked(video.key)
    val saved = Marks.isSaved(video.key)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text(video.title, color = colors.fg, fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
            val counts = listOfNotNull(
                clip.views.takeIf { it >= 0 }?.let { "${count(it)} views" },
                clip.likes.takeIf { it >= 0 }?.let { "${count(it)} likes" },
            ).joinToString(" • ")
            if (counts.isNotEmpty()) Text(counts, color = colors.muted, fontSize = 12.sp)
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(video.face, null, Modifier.size(36.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                Spacer(Modifier.width(10.dp))
                Text(video.artist, color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                FollowPill(MediaCard.Artist(video.artistId, video.artist, "", video.face), colors)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(if (liked) Ios.Heart else Ios.HeartLine, "Like", if (liked) Red else colors.fg, colors, Modifier.weight(1f)) { Marks.like(video) }
                Pill(Ios.Share, "Share", colors.fg, colors, Modifier.weight(1f)) { send(context, video.title, video.videoId) }
                Pill(if (saved) Ios.BookmarkFill else Ios.Bookmark, "Save", colors.fg, colors, Modifier.weight(1f)) { Marks.save(video) }
            }
        }
        val rest = Watch.others.filter { it.key != video.key }
        if (rest.isNotEmpty()) item { Text("MORE VIDEOS", color = colors.muted, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) }
        items(rest, key = { it.key }) { other ->
            Row(Modifier.fillMaxWidth().clickable { Watch.change(other) }, verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(other.picture, null, Modifier.width(142.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(other.title, color = colors.fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(other.artist, color = colors.muted, fontSize = 11.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun Pill(icon: ImageVector, label: String, tone: Color, colors: MusicColors, modifier: Modifier, click: () -> Unit) {
    Row(
        modifier.clip(CircleShape).background(colors.fill).clickable(onClick = click).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tone, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = tone, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/** Follow, or "Following" once done. */
@Composable
internal fun FollowPill(artist: MediaCard.Artist, colors: MusicColors) {
    val on = Follows.has(artist.id)
    Text(
        if (on) "Following" else "Follow", color = if (on) colors.fg else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(CircleShape).background(if (on) colors.fill else Color(0xFF2563EB))
            .clickable { Follows.toggle(artist) }.padding(horizontal = 14.dp, vertical = 6.dp),
    )
}

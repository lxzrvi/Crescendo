package com.lxzrvi.crescendo.ui.discover

import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import coil3.compose.AsyncImage
import com.lxzrvi.crescendo.core.cri.extractor.NewPipeAdapter
import com.lxzrvi.crescendo.ui.SpinningLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo

/** Where a video plays from, with YouTube's own counts (below zero when unknown). */
internal class Feed(val url: String, val views: Long, val likes: Long)

private val streams = HashMap<String, Feed>()

/* one stream that carries picture and sound together */
internal suspend fun stream(id: String): Feed? = streams[id] ?: withContext(Dispatchers.IO) {
    runCatching {
        NewPipeAdapter.ensureInit(NewPipeAdapter.defaultClient())
        val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$id")
        val url = info.videoStreams
            .filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.height <= 720 }
            .maxByOrNull { it.height }?.content
            ?: info.hlsUrl?.takeIf { it.isNotBlank() }
        url?.let { Feed(it, info.viewCount, info.likeCount) }
    }.getOrNull()
}.also { if (it != null) streams[id] = it }

/** One video and everything a set of controls needs to know about it. */
internal class Clip(val player: ExoPlayer) {
    var ready by mutableStateOf(false)
    var failed by mutableStateOf(false)
    var playing by mutableStateOf(true)
    var ended by mutableStateOf(false)
    var muted by mutableStateOf(false)
    var position by mutableLongStateOf(0L)
    var length by mutableLongStateOf(0L)
    var ratio by mutableFloatStateOf(16f / 9f)
    var views by mutableLongStateOf(-1L)
    var likes by mutableLongStateOf(-1L)

    val fraction get() = if (length > 0) (position / length.toFloat()).coerceIn(0f, 1f) else 0f

    fun toggle() {
        if (ended) player.seekTo(0)
        playing = if (ended) true else !player.playWhenReady
        ended = false
        player.playWhenReady = playing
    }

    fun mute(on: Boolean) {
        muted = on
        player.volume = if (on) 0f else 1f
    }

    fun seek(to: Long) {
        position = to.coerceIn(0L, length.coerceAtLeast(0L))
        ended = false
        player.seekTo(position)
    }
}

@Composable
internal fun rememberClip(id: String, muted: Boolean = false, loop: Boolean = false): Clip {
    val context = LocalContext.current
    val clip = remember(id) {
        Clip(ExoPlayer.Builder(context).build().apply { repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF })
            .apply { mute(muted) }
    }
    DisposableEffect(clip) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() { clip.ready = true }
            override fun onPlaybackStateChanged(playbackState: Int) { if (playbackState == Player.STATE_ENDED) clip.ended = true }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.height > 0) clip.ratio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
            }
            override fun onPlayerError(error: PlaybackException) { clip.failed = true }
        }
        clip.player.addListener(listener)
        onDispose { clip.player.removeListener(listener); clip.player.release() }
    }
    LaunchedEffect(clip) {
        val feed = stream(id)
        if (feed == null) clip.failed = true
        else {
            clip.views = feed.views
            clip.likes = feed.likes
            clip.player.setMediaItem(MediaItem.fromUri(Uri.parse(feed.url)))
            clip.player.prepare()
            clip.player.playWhenReady = clip.playing
        }
    }
    LifecycleStartEffect(clip) { onStopOrDispose { clip.playing = false; clip.player.playWhenReady = false } }
    LaunchedEffect(clip) {
        while (true) {
            clip.length = clip.player.duration.coerceAtLeast(0L)
            clip.position = clip.player.currentPosition
            delay(100)
        }
    }
    return clip
}

/** The picture itself, fitted inside; the still shows until the first frame arrives. */
@Composable
internal fun Screen(clip: Clip, still: String?, modifier: Modifier) {
    Box(modifier, Alignment.Center) {
        AndroidView(
            factory = { TextureView(it) },
            modifier = Modifier.aspectRatio(clip.ratio),
            update = { clip.player.setVideoTextureView(it) },
        )
        if (!clip.ready) AsyncImage(still, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        if (clip.failed) Text("This video cannot be played", color = Color.White, fontSize = 13.sp)
        else if (!clip.ready) SpinningLoader(Color.White, Modifier.size(30.dp))
    }
}

/** The red seek line. */
@Composable
internal fun Seek(clip: Clip, modifier: Modifier) {
    Slider(
        clip.fraction, { clip.seek((it * clip.length).toLong()) }, modifier,
        colors = SliderDefaults.colors(thumbColor = Red, activeTrackColor = Red, inactiveTrackColor = Color.White.copy(.35f)),
    )
}

internal val Red = Color(0xFFEF4444)

internal fun clock(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

internal fun count(n: Long): String = when {
    n >= 1_000_000 -> "%.1fM".format(n / 1_000_000f)
    n >= 1_000 -> "%.1fK".format(n / 1_000f)
    else -> n.toString()
}

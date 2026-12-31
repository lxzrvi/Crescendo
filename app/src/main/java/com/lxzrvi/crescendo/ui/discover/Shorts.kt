package com.lxzrvi.crescendo.ui.discover

import android.net.Uri
import android.view.TextureView
import androidx.compose.foundation.layout.aspectRatio
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.common.VideoSize
import coil3.compose.AsyncImage
import com.lxzrvi.crescendo.core.cri.extractor.NewPipeAdapter
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.SpinningLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo

/** Full-screen videos, one under another. */
object Shorts {
    var videos by mutableStateOf<List<Track>>(emptyList())
        private set
    var start = 0
        private set

    fun play(list: List<Track>, from: Int = 0) {
        if (list.isEmpty()) return
        CRIPlayerManager.pause()
        start = from.coerceIn(0, list.lastIndex)
        videos = list
    }

    fun close() { videos = emptyList() }

    /** An artist's newest short videos, newest first. */
    suspend fun latest(artist: String): List<Track> = withContext(Dispatchers.IO) {
        val found = listOf("$artist shorts", "$artist new video").flatMap { query ->
            runCatching {
                NewPipeAdapter.ensureInit(NewPipeAdapter.defaultClient())
                val handler = ServiceList.YouTube.searchQHFactory.fromQuery(query, listOf("videos"), "")
                SearchInfo.getInfo(ServiceList.YouTube, handler).relatedItems.filterIsInstance<StreamInfoItem>()
            }.getOrDefault(emptyList())
        }
        val own = found.filter {
            it.name.contains(artist, true) || it.uploaderName.orEmpty().contains(artist, true)
        }.filter { it.duration in 1..360 }
        /* real shorts lead; each group runs from the newest */
        own.sortedWith(
            compareByDescending<StreamInfoItem> { it.isShortFormContent || it.duration <= 90 }
                .thenByDescending { it.uploadDate?.instant?.epochSecond ?: 0L }
        ).map {
            val id = if ("v=" in it.url) it.url.substringAfter("v=").substringBefore('&') else it.url.substringAfterLast('/').substringBefore('?')
            Track(id = id, title = it.name, artist = it.uploaderName.orEmpty().ifBlank { artist }, thumbnail = it.thumbnails.lastOrNull()?.url)
        }.distinctBy { it.id }.take(20)
    }

    /* one stream that carries picture and sound together */
    internal suspend fun link(id: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            NewPipeAdapter.ensureInit(NewPipeAdapter.defaultClient())
            val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$id")
            info.videoStreams
                .filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.height <= 720 }
                .maxByOrNull { it.height }?.content
                ?: info.hlsUrl?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}

@Composable
fun ShortsHost() {
    val list = Shorts.videos
    if (list.isEmpty()) return
    BackHandler { Shorts.close() }
    val pager = rememberPagerState(Shorts.start) { list.size }
    VerticalPager(pager, Modifier.fillMaxSize().background(Color.Black), key = { list[it].id }) { page ->
        Box(Modifier.fillMaxSize()) {
            val track = list[page]
            if (page == pager.settledPage) Video(track) else AsyncImage(track.thumbnail, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            Column(Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(start = 18.dp, end = 18.dp, bottom = 52.dp)) {
                Text(track.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                Text(track.artist, color = Color.White.copy(.7f), fontSize = 13.sp, maxLines = 1)
            }
        }
    }
    Box(Modifier.fillMaxSize().statusBarsPadding().padding(14.dp)) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(.16f)).clickable { Shorts.close() },
            Alignment.Center,
        ) { Icon(Ios.Close, "Close", tint = Color.White, modifier = Modifier.size(20.dp)) }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun Video(track: Track) {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(true) }
    var ready by remember { mutableStateOf(false) }
    var at by remember { mutableFloatStateOf(0f) }
    var ratio by remember { mutableFloatStateOf(16f / 9f) }
    val player = remember {
        ExoPlayer.Builder(context).build().apply { repeatMode = Player.REPEAT_MODE_ONE }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() { ready = true }
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = player.playWhenReady }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.height > 0) ratio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
            }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) { failed = true }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }
    LaunchedEffect(track.id) {
        val link = Shorts.link(track.id)
        if (link == null) failed = true
        else {
            player.setMediaItem(MediaItem.fromUri(Uri.parse(link)))
            player.prepare()
            player.play()
        }
    }
    LifecycleStartEffect(player) { onStopOrDispose { player.pause(); playing = false } }
    LaunchedEffect(player) {
        while (true) {
            if (player.duration > 0) at = player.currentPosition / player.duration.toFloat()
            delay(200)
        }
    }
    Box(
        Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) {
            if (player.playWhenReady) player.pause() else player.play()
            playing = player.playWhenReady
        },
        Alignment.Center,
    ) {
        AndroidView(
            factory = { TextureView(it).also { view -> player.setVideoTextureView(view) } },
            modifier = Modifier.aspectRatio(ratio),
        )
        if (!ready) AsyncImage(track.thumbnail, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        when {
            failed -> Text("This video cannot be played", color = Color.White, fontSize = 14.sp)
            !ready -> SpinningLoader(Color.White, Modifier.size(34.dp))
            !playing -> Box(Modifier.size(70.dp).clip(CircleShape).background(Color.Black.copy(.5f)), Alignment.Center) {
                Icon(Ios.Play, "Play", tint = Color.White, modifier = Modifier.size(30.dp))
            }
        }
        Slider(
            at, { at = it; if (player.duration > 0) player.seekTo((it * player.duration).toLong()) },
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().fillMaxWidth().padding(horizontal = 14.dp).height(34.dp),
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(.25f)),
        )
    }
}

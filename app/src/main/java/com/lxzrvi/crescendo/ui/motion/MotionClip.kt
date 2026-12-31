package com.lxzrvi.crescendo.ui.motion

import com.lxzrvi.crescendo.data.Options
import android.graphics.Matrix
import android.view.TextureView
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.lxzrvi.crescendo.data.MotionClips
import kotlin.math.max

/**
 * A muted loop, cropped to fill. It stays invisible until its first frame is on screen,
 * so the still picture underneath is what shows whenever there is no clip.
 */
@Composable
fun MotionClip(title: String, artist: String, album: String?, modifier: Modifier) {
    var link by remember(title, artist, album) { mutableStateOf<String?>(null) }
    /* switching it off takes the video away at once */
    val on = Options.flag("motion", true)
    LaunchedEffect(title, artist, album, on) {
        link = if (!on) null else MotionClips.find(title, artist, album)?.let { it.tall ?: it.square }
    }
    if (on) link?.let { Loop(it, modifier) }
}

@OptIn(UnstableApi::class)
@Composable
private fun Loop(link: String, modifier: Modifier) {
    val context = LocalContext.current
    var shown by remember(link) { mutableStateOf(false) }
    var frame by remember(link) { mutableStateOf<VideoSize?>(null) }
    val player = remember(link) {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            /* the cover never fills more than a phone's width, so the very large renditions are skipped */
            trackSelectionParameters = trackSelectionParameters.buildUpon().setMaxVideoSize(1100, 1500).build()
            setMediaSource(
                HlsMediaSource.Factory(MotionClips.source(context))
                    .createMediaSource(MediaItem.Builder().setUri(link).setMimeType(MimeTypes.APPLICATION_M3U8).build())
            )
            prepare()
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() { shown = true }
            override fun onVideoSizeChanged(videoSize: VideoSize) { frame = videoSize }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) { shown = false }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }
    LifecycleStartEffect(player) {
        player.play()
        onStopOrDispose { player.pause() }
    }
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(500), label = "motion")
    AndroidView(
        factory = { TextureView(it) },
        modifier = modifier.graphicsLayer { this.alpha = alpha },
        update = { view ->
            player.setVideoTextureView(view)
            fun crop() {
                val video = frame ?: return
                if (view.width == 0 || view.height == 0 || video.width == 0 || video.height == 0) return
                /* the view stretches the picture to its own shape; undo that and fill */
                val scale = max(view.width / video.width.toFloat(), view.height / video.height.toFloat())
                view.setTransform(Matrix().apply {
                    setScale(video.width * scale / view.width, video.height * scale / view.height, view.width / 2f, view.height / 2f)
                })
            }
            crop()
            view.post { crop() }
        },
    )
}

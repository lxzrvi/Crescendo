package com.lxzrvi.crescendo.ui.motion

import android.graphics.Matrix
import android.net.Uri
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
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.lxzrvi.crescendo.data.MotionClips
import java.io.File
import kotlin.math.max

/**
 * A muted twelve-second loop, cropped to fill. It stays invisible until its first frame is on screen,
 * so the still picture underneath is what shows whenever there is no clip.
 */
@Composable
fun MotionClip(key: String, name: String, artist: String, modifier: Modifier) {
    val context = LocalContext.current
    var file by remember(key) { mutableStateOf<File?>(null) }
    LaunchedEffect(key) { file = MotionClips.file(context, key, name, artist) }
    file?.let { Loop(it, modifier) }
}

@OptIn(UnstableApi::class)
@Composable
private fun Loop(file: File, modifier: Modifier) {
    val context = LocalContext.current
    var shown by remember(file) { mutableStateOf(false) }
    var frame by remember(file) { mutableStateOf<VideoSize?>(null) }
    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            setMediaItem(
                MediaItem.Builder().setUri(Uri.fromFile(file)).setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder().setStartPositionMs(10_000).setEndPositionMs(22_000).build()
                ).build()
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

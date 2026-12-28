package com.lxzrvi.crescendo.core.cri.player

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.lxzrvi.crescendo.data.PlaybackPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * A real overlap: shortly before the end, a second player takes over the last seconds of the song that
 * is finishing while the main player moves on to the next one, and the two cross on equal-power curves.
 */
@UnstableApi
class CRICrossfader(
    private val main: ExoPlayer,
    private val scope: CoroutineScope,
    private val makeTail: () -> ExoPlayer,
) {
    private var tail: ExoPlayer? = null
    private var readyFor: String? = null
    private var fade: Job? = null
    private var userVolume = 1f
    private var ownSkip = false

    private val watcher = scope.launch {
        while (isActive) {
            tick()
            delay(200)
        }
    }

    private val listener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            /* the user chose another song: drop the overlap */
            if (ownSkip) ownSkip = false else stop()
        }
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady) stop()
        }
    }

    init { main.addListener(listener) }

    private fun tick() {
        val seconds = PlaybackPrefs.crossfade
        if (seconds == 0 || fade != null || !main.isPlaying || !main.hasNextMediaItem() || main.repeatMode == Player.REPEAT_MODE_ONE) return
        val length = main.duration
        if (length <= seconds * 3000L) return
        val left = length - main.currentPosition
        val item = main.currentMediaItem ?: return
        val span = seconds * 1000L
        if (left <= span + 7000 && readyFor != item.mediaId) {
            /* have the last seconds loaded before they are needed */
            val other = tail ?: makeTail().also { tail = it }
            runCatching { other.setAudioSessionId(main.audioSessionId) }
            other.volume = 0f
            other.playWhenReady = false
            other.setMediaItem(item, length - span)
            other.prepare()
            readyFor = item.mediaId
        }
        val other = tail ?: return
        if (readyFor != item.mediaId || other.playbackState != Player.STATE_READY) return
        /* roll the second player, silent, a moment early: no seek and no gap at the cross */
        if (left <= span + 1500 && !other.playWhenReady) {
            other.seekTo(main.currentPosition)
            other.playbackParameters = main.playbackParameters
            other.play()
        }
        if (left > span + 2500 && other.playWhenReady) { other.pause(); return }   // the listener sought back
        if (left <= span && other.playWhenReady) cross(other, left)
    }

    private fun cross(other: ExoPlayer, span: Long) {
        userVolume = main.volume
        PlaybackPrefs.fading = true
        fade = scope.launch {
            /* hand the old song over in small steps */
            for (step in 1..6) {
                other.volume = userVolume * step / 6f
                main.volume = userVolume * (6 - step) / 6f
                delay(15)
            }
            ownSkip = true
            main.seekToNextMediaItem()
            var gone = 0L
            var last = android.os.SystemClock.elapsedRealtime()
            while (gone < span) {
                delay(20)
                val now = android.os.SystemClock.elapsedRealtime()
                /* the new song may still be loading: the old one keeps its place until it sounds */
                if (main.isPlaying) gone += now - last
                last = now
                val t = (gone.toFloat() / span).coerceIn(0f, 1f) * (PI.toFloat() / 2)
                /* a little headroom in the middle, where two loud songs would clip */
                val room = 1f - .14f * sin(2f * t)
                main.volume = userVolume * sin(t) * room
                other.volume = userVolume * cos(t) * room
                if (other.playbackState == Player.STATE_ENDED && main.isPlaying) break
            }
            fade = null
            stop()
        }
    }

    private fun stop() {
        fade?.cancel()
        fade = null
        readyFor = null
        tail?.run { this.stop(); clearMediaItems() }
        if (PlaybackPrefs.fading) {
            main.volume = userVolume
            PlaybackPrefs.fading = false
        }
    }

    fun release() {
        stop()
        watcher.cancel()
        main.removeListener(listener)
        tail?.release()
        tail = null
    }
}

package com.lxzrvi.crescendo.core.cri.player

import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.lxzrvi.crescendo.data.PlaybackPrefs
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * A real overlap with two equal players. The next song is loaded from its start on the idle one; when the
 * time comes that player starts and *becomes* the player, while the old one simply plays out its ending.
 * Nothing is sought or copied over mid-song, so nothing can repeat, skip or stutter.
 */
@UnstableApi
class CRICrossfader(
    private val scope: CoroutineScope,
    private val active: () -> ExoPlayer,
    private val spare: () -> ExoPlayer,
    /** Make [next] the player everything talks to; [old] keeps sounding until the fade is over. */
    private val swap: (old: ExoPlayer, next: ExoPlayer) -> Unit,
) {
    private class Fading(val old: ExoPlayer, val next: ExoPlayer, val volume: Float, val job: Job)

    private var fade: Fading? = null
    private var readyFor: String? = null
    private var loaded: ExoPlayer? = null

    private val watcher = scope.launch {
        while (isActive) {
            tick()
            delay(100)
        }
    }

    private fun ids(p: Player) = List(p.mediaItemCount) { p.getMediaItemAt(it).mediaId }

    private fun tick() {
        val seconds = PlaybackPrefs.crossfade
        if (fade != null) return
        val main = active()
        if (seconds == 0 || !main.isPlaying || !main.hasNextMediaItem() || main.repeatMode == Player.REPEAT_MODE_ONE) return
        val length = main.duration
        val span = seconds * 1000L
        if (length <= span * 3) return
        val left = length - main.currentPosition
        if (left > span + 10_000) return
        val next = main.nextMediaItemIndex
        val key = main.currentMediaItem?.mediaId + ">" + main.getMediaItemAt(next).mediaId
        val other = spare()
        /* load it again if the queue was edited in the meantime */
        if (readyFor != key || loaded !== other || other.currentMediaItemIndex != next || ids(other) != ids(main)) {
            other.playWhenReady = false
            other.volume = 0f
            other.setMediaItems(List(main.mediaItemCount) { main.getMediaItemAt(it) }, next, 0L)
            other.prepare()
            readyFor = key
            loaded = other
            return
        }
        if (left <= span && left > 400 && other.playbackState == Player.STATE_READY) cross(main, other, left)
    }

    private fun cross(old: ExoPlayer, next: ExoPlayer, length: Long) {
        val volume = old.volume
        PlaybackPrefs.fading = true
        next.volume = 0f
        next.repeatMode = old.repeatMode
        next.playbackParameters = old.playbackParameters
        old.pauseAtEndOfMediaItems = true     // it must not move on by itself
        next.play()
        swap(old, next)
        val job = scope.launch {
            var gone = 0L
            var last = SystemClock.elapsedRealtime()
            while (gone < length) {
                delay(16)
                val now = SystemClock.elapsedRealtime()
                /* while the new song is not sounding yet the old one stays at full level */
                if (next.isPlaying) gone += now - last
                last = now
                val t = (gone.toFloat() / length).coerceIn(0f, 1f) * (PI.toFloat() / 2)
                next.volume = volume * sin(t)
                old.volume = volume * cos(t)
                if (old.playbackState == Player.STATE_ENDED && next.isPlaying && gone > length / 2) break
            }
            finish()
        }
        fade = Fading(old, next, volume, job)
    }

    /** Ends an overlap at once: the new song at full level, the old one gone. */
    fun finish() {
        val f = fade ?: return
        fade = null
        readyFor = null
        loaded = null
        f.job.cancel()
        f.old.stop()
        f.old.clearMediaItems()
        f.old.pauseAtEndOfMediaItems = false
        f.old.volume = f.volume
        f.next.volume = f.volume
        PlaybackPrefs.fading = false
    }

    /** The listener paused, sought or chose another song while two were sounding. */
    val listener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady) finish()
        }
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) finish()
        }
        override fun onPositionDiscontinuity(oldPosition: Player.PositionInfo, newPosition: Player.PositionInfo, reason: Int) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK) finish()
        }
    }

    fun release() {
        finish()
        watcher.cancel()
    }
}

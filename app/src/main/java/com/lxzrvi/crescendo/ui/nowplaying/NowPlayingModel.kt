package com.lxzrvi.crescendo.ui.nowplaying

import android.os.SystemClock
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import com.lxzrvi.crescendo.core.cri.artwork.CRIArtworkFallback
import com.lxzrvi.crescendo.core.cri.artwork.EmbeddedArtwork
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.LyricLine
import com.lxzrvi.crescendo.data.Lyrics
import com.lxzrvi.crescendo.data.Track

/**
 * Shared open/expand state for the Now Playing surface – one seekable transition, `false` = the mini player
 * pill, `true` = full screen. The mini player drives it while you drag up, the Now Playing screen drives it
 * while you swipe down / predictive-back, and [NowPlayingTransitionLayout] turns it into the shared-element
 * morph. [progress] is the visual expansion 0..1 regardless of direction.
 */
object NowPlayingSheet {
    val state = SeekableTransitionState(false)

    /** True whenever the Now Playing surface is composed (fully open or mid-transition). */
    val open: Boolean get() = state.currentState || state.targetState

    /** 0 = pill, 1 = full screen, in whichever direction the transition is running. */
    val progress: Float
        get() = when {
            state.currentState == state.targetState -> if (state.currentState) 1f else 0f
            state.targetState -> state.fraction
            else -> 1f - state.fraction
        }

    /** Begin a finger-driven expand from the mini player. */
    fun beginDrag() {}

    /** Finger-follow: move the surface to expansion [p] (0 = pill, 1 = full screen). */
    suspend fun drag(p: Float) {
        val v = p.coerceIn(0f, 1f)
        if (state.currentState) state.seekTo(1f - v, false) else state.seekTo(v, true)
    }

    suspend fun expand() = state.animateTo(true, spring(dampingRatio = .92f, stiffness = 320f))

    suspend fun collapse() = state.animateTo(false, tween(300, easing = FastOutSlowInEasing))

    /** Release after a drag: finish whichever way is closer (with a little bias from velocity). */
    suspend fun settle(velocityPxPerSec: Float = 0f) {
        val target = when {
            velocityPxPerSec < -900f -> 1f
            velocityPxPerSec > 900f -> 0f
            else -> if (progress > .5f) 1f else 0f
        }
        if (target == 1f) expand() else collapse()
    }
}

/**
 * Thin Compose-state facade over [CRIPlayerManager] with the same vocabulary the Now Playing UI speaks
 * (`time`, `dur`, `queue`, `index`, `playing`, `shuffle`, `repeat`, `endless`, `volume`).
 * It never touches extractors or ExoPlayer – everything goes through the player manager.
 */
class NowPlayingModel {
    var s by mutableStateOf(CRIPlayerManager.UiState())
        internal set

    /** Smoothly interpolated playback position in seconds (updated every frame while playing). */
    var time by mutableFloatStateOf(0f)
        internal set

    var lyrics by mutableStateOf<Lyrics?>(null)
    var lyricsLoading by mutableStateOf(false)
    var lyricsFor by mutableStateOf<String?>(null)

    val queue: List<Track> get() = s.queue
    val index: Int get() = s.index.coerceAtLeast(0)
    val current: Track? get() = s.track ?: s.queue.getOrNull(index)
    val dur: Float
        get() = (s.durationMs.takeIf { it > 0 }?.div(1000f))
            ?: current?.durationSeconds?.toFloat()?.takeIf { it > 0 } ?: 1f
    val playing get() = s.playing
    val buffering get() = s.buffering
    val error get() = s.error
    val shuffle get() = s.shuffle
    val repeat get() = s.repeat
    val endless get() = s.endless
    val volume get() = s.volume

    /** Lines to show: real lyrics, or a single placeholder. */
    val lines: List<LyricLine>
        get() = lyrics?.lines?.takeIf { it.isNotEmpty() }
            ?: listOf(LyricLine(if (lyricsLoading) "Loading lyrics…" else "No lyrics for this song"))

    val synced: Boolean get() = lyrics?.synced == true

    /** Index of the lyric line that matches [time]. */
    fun lineAt(t: Float = time): Int {
        val l = lines
        if (l.size <= 1) return 0
        return if (synced) {
            val ms = (t * 1000).toLong()
            val i = l.indexOfLast { (it.startMs ?: 0L) <= ms }
            i.coerceIn(0, l.lastIndex)
        } else (t / dur * l.size).toInt().coerceIn(0, l.lastIndex)
    }

    fun tick() {
        val st = s
        val base = st.positionMs / 1000f
        time = if (st.playing && st.sampledAt > 0) {
            base + (SystemClock.elapsedRealtime() - st.sampledAt) / 1000f
        } else base
        time = time.coerceIn(0f, dur)
    }

    // ------------------------------------------------------------------ commands

    fun go(i: Int) = CRIPlayerManager.playIndex(i)
    fun next() = CRIPlayerManager.next()
    fun prev() = CRIPlayerManager.previous()
    fun toggle() = CRIPlayerManager.toggle()
    fun seek(f: Float) {
        time = f.coerceIn(0f, 1f) * dur
        CRIPlayerManager.seekTo(f)
    }
    fun seekLine(i: Int) {
        val l = lines
        val startMs = l.getOrNull(i)?.startMs
        if (synced && startMs != null) {
            time = startMs / 1000f
            CRIPlayerManager.seekToMs(startMs)
        } else seek(i / l.size.toFloat() + .001f)
    }
    fun vol(v: Float) = CRIPlayerManager.setVolume(v)
    fun move(from: Int, to: Int) = CRIPlayerManager.moveItem(from, to)
    fun toggleShuffle() = CRIPlayerManager.toggleShuffle()
    fun cycleRepeat() = CRIPlayerManager.cycleRepeat()
    fun toggleEndless() = CRIPlayerManager.toggleEndless()
    fun addSimilar(onDone: (Int) -> Unit) = CRIPlayerManager.addSimilar(onDone)
}

/** Stable, pretty fallback palettes keyed by track id (shared with the CRI artwork fallback). */
internal fun fallbackColors(id: String): List<Color> = CRIArtworkFallback.colors(id)

/** Ask Google's image CDN for a large square instead of the 60px list thumbnail. */
internal fun hiRes(url: String?): String? = EmbeddedArtwork.upscale(url)

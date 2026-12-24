package com.lxzrvi.crescendo.ui.nowplaying

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.LyricLine
import com.lxzrvi.crescendo.data.Lyrics
import com.lxzrvi.crescendo.data.Track
import kotlin.math.abs

/**
 * Shared open/expand state for the Now Playing surface.
 * [progress] 0 = the mini player pill, 1 = full screen. The mini player drives it while you drag,
 * the Now Playing screen drives it while you swipe down / predictive-back, and the host draws the morph.
 */
object NowPlayingSheet {
    var open by mutableStateOf(false)
        private set
    val progress = Animatable(0f)
    /** Mini player bounds in root coordinates (px) – the morph starts/ends here. */
    var miniRect by mutableStateOf(Rect.Zero)

    /** Begin a finger-driven expand from the mini player. */
    fun beginDrag() { open = true }

    suspend fun drag(p: Float) {
        open = true
        progress.snapTo(p.coerceIn(0f, 1f))
    }

    suspend fun expand() {
        open = true
        progress.animateTo(1f, spring(dampingRatio = .92f, stiffness = 320f))
    }

    suspend fun collapse() {
        progress.animateTo(0f, tween(280, easing = FastOutSlowInEasing))
        open = false
    }

    /** Release after a drag: finish whichever way is closer (with a little bias from velocity). */
    suspend fun settle(velocityPxPerSec: Float = 0f) {
        val target = when {
            velocityPxPerSec < -900f -> 1f
            velocityPxPerSec > 900f -> 0f
            else -> if (progress.value > .5f) 1f else 0f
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

/** Stable, pretty fallback palettes keyed by track id (used until the artwork palette is ready). */
internal val FALLBACK_PALETTES = listOf(
    listOf(0xFF1A0B38, 0xFF06B6D4, 0xFFF43F5E, 0xFFF59E0B),
    listOf(0xFF052E3A, 0xFF3B82F6, 0xFF34D399, 0xFFA855F7),
    listOf(0xFF3B0724, 0xFFE11D48, 0xFFFDE047, 0xFFA21CAF),
    listOf(0xFF052E16, 0xFF14B8A6, 0xFFEAB308, 0xFF0EA5E9),
).map { set -> set.map { Color(it) } }

internal fun fallbackColors(id: String): List<Color> = FALLBACK_PALETTES[abs(id.hashCode()) % FALLBACK_PALETTES.size]

/** Ask Google's image CDN for a large square instead of the 60px list thumbnail. */
internal fun hiRes(url: String?): String? {
    if (url == null) return null
    return if ("googleusercontent.com" in url || "ggpht.com" in url) {
        url.replace(Regex("=w\\d+-h\\d+[^&]*"), "=w1000-h1000-l90-rj")
    } else url
}

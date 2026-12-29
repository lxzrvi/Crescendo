package com.lxzrvi.crescendo.core.cri.player

import com.lxzrvi.crescendo.data.Options
import com.lxzrvi.crescendo.data.tracks
import com.lxzrvi.crescendo.data.toJsonArray
import org.json.JSONArray
import com.lxzrvi.crescendo.data.PlaybackPrefs
import com.lxzrvi.crescendo.data.Reque
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.lxzrvi.crescendo.core.cri.CRI
import com.lxzrvi.crescendo.core.cri.fallback.CRIFallback
import com.lxzrvi.crescendo.core.cri.health.CRIHealth
import com.lxzrvi.crescendo.data.LocalStore
import com.lxzrvi.crescendo.data.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.lxzrvi.crescendo.data.YouTubeMusic

/**
 * App-side playback facade (play / pause / seek / next / previous / queue) over a Media3
 * [MediaController] bound to [CRIMediaSessionService]. UI observes [state] and calls commands;
 * it never touches extractors or ExoPlayer directly. Safe to call before the controller is
 * connected (commands are queued).
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
object CRIPlayerManager {

    data class UiState(
        val track: Track? = null,
        val playing: Boolean = false,
        val buffering: Boolean = false,
        val positionMs: Long = 0L,
        val durationMs: Long = 0L,
        val hasNext: Boolean = false,
        val hasPrevious: Boolean = false,
        val queueSize: Int = 0,
        val error: String? = null,
        /** True after an error: the play button becomes "retry". */
        val canRetry: Boolean = false,
        /** Full queue in playback order and the index of the current item. */
        val queue: List<Track> = emptyList(),
        val index: Int = -1,
        val shuffle: Boolean = false,
        /** 0 = off, 1 = repeat all, 2 = repeat one. */
        val repeat: Int = 0,
        val volume: Float = 1f,
        /** Keep the queue topped up with radio when it runs low. */
        val endless: Boolean = false,
        /** SystemClock.elapsedRealtime() when [positionMs] was sampled – lets the UI interpolate between ticks. */
        val sampledAt: Long = 0L,
    ) {
        val progress: Float get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
        val active: Boolean get() = track != null
    }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var future: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var ticker: Job? = null
    private val pending = ArrayDeque<(MediaController) -> Unit>()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            sync(
                player,
                queueChanged = events.containsAny(
                    Player.EVENT_TIMELINE_CHANGED, Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_REPEAT_MODE_CHANGED,
                ),
            )
            if (events.containsAny(Player.EVENT_MEDIA_ITEM_TRANSITION, Player.EVENT_TIMELINE_CHANGED)) refillIfNeeded()
        }
        override fun onPlayerError(error: PlaybackException) {
            val msg = CRI.lastError.value
                ?: error.cause?.let { CRIFallback(CRIHealth()).userMessage(it) }
                ?: when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT -> "You're offline"
                    else -> error.message ?: "Playback error"
                }
            _state.value = _state.value.copy(error = msg, buffering = false, playing = false, canRetry = true)
        }
    }

    fun connect(context: Context) {
        if (future != null) return
        val token = SessionToken(context.applicationContext, ComponentName(context.applicationContext, CRIMediaSessionService::class.java))
        val f = MediaController.Builder(context.applicationContext, token).buildAsync()
        future = f
        f.addListener({
            val c = runCatching { f.get() }.getOrNull() ?: run { future = null; return@addListener }
            controller = c
            c.addListener(listener)
            sync(c, queueChanged = true)
            startTicker()
            if (Options.flag("autoplay") && !_state.value.endless) toggleEndless()
            if (pending.isEmpty() && c.mediaItemCount == 0) restore(context.applicationContext, c)
            app = context.applicationContext
            while (pending.isNotEmpty()) pending.removeFirst().invoke(c)
        }, MoreExecutors.directExecutor())
    }

    fun disconnect() {
        ticker?.cancel()
        controller?.removeListener(listener)
        future?.let { MediaController.releaseFuture(it) }
        future = null
        controller = null
    }

    private fun withController(block: (MediaController) -> Unit) {
        val c = controller
        if (c != null) block(c) else pending.addLast(block)
    }

    // ------------------------------------------------------------------ commands

    fun play(all: List<Track>, start: Int = 0) {
        /* with the explicit filter on, such songs are left out unless one was picked by hand */
        val picked = all.getOrNull(start)
        val tracks = if (Options.flag("clean")) all.filter { !it.explicit || it === picked } else all
        val startIndex = if (picked == null) start else tracks.indexOfFirst { it === picked }.coerceAtLeast(0)
        if (tracks.isEmpty()) return
        _state.value = _state.value.copy(track = tracks[startIndex.coerceIn(tracks.indices)], buffering = true, error = null, canRetry = false)
        withController { c ->
            c.setMediaItems(tracks.map { it.toMediaItem() }, startIndex.coerceIn(tracks.indices), 0L)
            c.prepare()
            c.play()
        }
    }

    fun enqueue(tracks: List<Track>) {
        if (tracks.isEmpty()) return
        withController { c -> c.addMediaItems(tracks.map { it.toMediaItem() }) }
    }

    /** Stops and forgets the queue: the mini player leaves with it. */
    fun close() {
        _state.value = _state.value.copy(
            track = null, queue = emptyList(), index = 0, playing = false, buffering = false,
            error = null, canRetry = false, positionMs = 0L, durationMs = 0L,
        )
        withController { c -> c.stop(); c.clearMediaItems() }
    }

    fun playNext(track: Track) = withController { c ->
        c.addMediaItem((c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount), track.toMediaItem())
    }

    private var app: Context? = null
    private var softening: Job? = null
    private var keptAt = 0L

    private fun soften(c: MediaController) {
        if (!Options.flag("fade") || !Options.flag("fadeStop", true)) { c.pause(); return }
        if (softening?.isActive == true) return
        softening = scope.launch {
            val own = c.volume
            PlaybackPrefs.fading = true
            try {
                for (i in 9 downTo 0) { c.volume = own * i / 10f; delay(45) }
                c.pause()
                delay(60)
            } finally {
                c.volume = own
                PlaybackPrefs.fading = false
            }
        }
    }

    /** The queue and place of last time, ready but not playing. */
    private fun restore(context: Context, c: MediaController) {
        if (!Options.flag("remember", true)) return
        val store = context.getSharedPreferences("last", Context.MODE_PRIVATE)
        val tracks = runCatching { JSONArray(store.getString("queue", "[]")).tracks() }.getOrDefault(emptyList())
        if (tracks.isEmpty()) return
        c.setMediaItems(tracks.map { it.toMediaItem() }, store.getInt("index", 0).coerceIn(tracks.indices), store.getLong("at", 0L))
    }

    private fun keep() {
        val context = app ?: return
        val s = _state.value
        if (s.queue.isEmpty() || !Options.flag("remember", true)) return
        /* while playing the place is noted every few seconds, not on every tick */
        val now = android.os.SystemClock.elapsedRealtime()
        if (s.playing && now - keptAt < 5000) return
        keptAt = now
        context.getSharedPreferences("last", Context.MODE_PRIVATE).edit()
            .putString("queue", s.queue.take(200).toJsonArray().toString())
            .putInt("index", s.index.coerceAtLeast(0))
            .putLong("at", s.positionMs)
            .apply()
    }

    fun toggle() = withController { c ->
        if (_state.value.canRetry || c.playerError != null) { retry(); return@withController }
        if (c.isPlaying) soften(c) else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            if (c.playbackState == Player.STATE_ENDED) c.seekTo(0)
            c.play()
        }
    }

    /** Re-prepare the current item after a failure (fresh resolve, same position in the queue). */
    fun retry() = withController { c ->
        _state.value = _state.value.copy(error = null, canRetry = false, buffering = true)
        CRI.clearError()
        _state.value.track?.id?.let { CRI.resolver.forget(it) }
        c.prepare()
        c.play()
    }

    fun pause() = withController { soften(it) }
    fun play() = withController { c -> if (c.playerError != null) retry() else { if (c.playbackState == Player.STATE_IDLE) c.prepare(); c.play() } }
    fun seekToMs(positionMs: Long) = withController { it.seekTo(positionMs.coerceAtLeast(0)) }

    fun next() = withController { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }
    fun previous() = withController { it.seekToPrevious() }
    /** Always the song before, never a restart, when there is one. */
    fun previousSong() = withController { if (it.hasPreviousMediaItem()) it.seekToPreviousMediaItem() else it.seekTo(0L) }
    fun seekTo(fraction: Float) = withController { c ->
        val d = c.duration
        if (d > 0) c.seekTo((d * fraction.coerceIn(0f, 1f)).toLong())
    }

    // ------------------------------------------------------------------ queue / modes (Now Playing)

    /** Jump to a queue position and start playing. */
    fun playIndex(index: Int) = withController { c ->
        if (index !in 0 until c.mediaItemCount) return@withController
        /* named at once, so a second swipe already knows its neighbours */
        _state.value = _state.value.copy(
            error = null, canRetry = false, buffering = true,
            index = index, track = _state.value.queue.getOrNull(index) ?: _state.value.track, positionMs = 0L,
        )
        c.seekTo(index, 0L)
        if (c.playbackState == Player.STATE_IDLE || c.playerError != null) c.prepare()
        c.play()
    }

    fun moveItem(from: Int, to: Int) = withController { c ->
        if (from == to || from !in 0 until c.mediaItemCount || to !in 0 until c.mediaItemCount) return@withController
        c.moveMediaItem(from, to)
    }

    fun removeAt(index: Int) = withController { c ->
        if (index in 0 until c.mediaItemCount && index != c.currentMediaItemIndex) c.removeMediaItem(index)
    }

    /** Toggle shuffle. Turning it on reshuffles the *upcoming* part of the queue (what you see is what plays). */
    fun toggleShuffle() = withController { c ->
        val on = !_state.value.shuffle
        _state.value = _state.value.copy(shuffle = on)
        if (on) {
            val start = c.currentMediaItemIndex + 1
            val count = c.mediaItemCount - start
            if (count > 1) {
                val rest = List(count) { c.getMediaItemAt(start + it) }.shuffled()
                c.replaceMediaItems(start, c.mediaItemCount, rest)
            }
        }
    }

    /** Off → all → one → off. */
    fun cycleRepeat() = withController { c ->
        val next = (_state.value.repeat + 1) % 3
        c.repeatMode = when (next) {
            1 -> Player.REPEAT_MODE_ALL
            2 -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        _state.value = _state.value.copy(repeat = next)
    }

    fun setVolume(volume: Float) = withController { c ->
        val v = volume.coerceIn(0f, 1f)
        c.volume = v
        _state.value = _state.value.copy(volume = v)
    }

    fun toggleEndless() {
        _state.value = _state.value.copy(endless = !_state.value.endless)
        Options.set("autoplay", _state.value.endless)
        if (_state.value.endless) refillIfNeeded()
    }

    /** Append radio for the current song (used by the queue "+" pill). */
    fun addSimilar(onDone: (Int) -> Unit = {}) {
        val id = _state.value.track?.id ?: return
        scope.launch {
            val have = _state.value.queue.map { it.id }.toSet()
            val more = runCatching { withContext(Dispatchers.IO) { YouTubeMusic.radio(id) } }
                .getOrDefault(emptyList()).filter { it.id !in have }
                .let { Reque.forQueue(it) }
            enqueue(more)
            onDone(more.size)
        }
    }

    @Volatile private var refilling = false

    private fun refillIfNeeded() {
        val s = _state.value
        if (!s.endless || refilling || s.queue.isEmpty()) return
        if (s.queue.size - s.index > 4) return
        refilling = true
        val seed = s.queue.last().id
        scope.launch {
            try {
                val have = s.queue.map { it.id }.toSet()
                val more = runCatching { withContext(Dispatchers.IO) { YouTubeMusic.radio(seed) } }
                    .getOrDefault(emptyList()).filter { it.id !in have }
                    .let { Reque.forQueue(it) }.filter { !Options.flag("clean") || !it.explicit }.take(20)
                if (more.isNotEmpty()) enqueue(more)
            } finally {
                refilling = false
            }
        }
    }

    // ------------------------------------------------------------------ state

    private fun sync(p: Player, queueChanged: Boolean = false) {
        val item = p.currentMediaItem
        val prev = _state.value
        if (p.isPlaying) item?.let { LocalStore.played(it.toTrack()) }
        val queue = if (queueChanged || prev.queue.size != p.mediaItemCount) List(p.mediaItemCount) { p.getMediaItemAt(it).toTrack() } else prev.queue
        _state.value = _state.value.copy(
            queue = queue,
            index = p.currentMediaItemIndex,
            repeat = when (p.repeatMode) { Player.REPEAT_MODE_ALL -> 1; Player.REPEAT_MODE_ONE -> 2; else -> 0 },
            volume = if (PlaybackPrefs.fading) _state.value.volume else p.volume,
            sampledAt = android.os.SystemClock.elapsedRealtime(),
            track = item?.toTrack() ?: _state.value.track.takeIf { p.mediaItemCount > 0 },
            playing = p.isPlaying,
            buffering = p.playbackState == Player.STATE_BUFFERING,
            positionMs = p.currentPosition.coerceAtLeast(0),
            durationMs = p.duration.takeIf { it > 0 } ?: 0L,
            hasNext = p.hasNextMediaItem(),
            hasPrevious = p.hasPreviousMediaItem(),
            queueSize = p.mediaItemCount,
            error = if (p.playerError == null) null else _state.value.error,
            canRetry = p.playerError != null && _state.value.canRetry,
        )
        keep()
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                controller?.let { c ->
                    if (c.isPlaying) {
                        keep()
                        _state.value = _state.value.copy(
                            positionMs = c.currentPosition.coerceAtLeast(0),
                            durationMs = c.duration.takeIf { it > 0 } ?: _state.value.durationMs,
                            sampledAt = android.os.SystemClock.elapsedRealtime(),
                        )
                    }
                }
                delay(500)
            }
        }
    }

    // ------------------------------------------------------------------ mapping

    private const val X_DURATION = "duration_s"
    private const val X_EXPLICIT = "explicit"

    fun Track.toMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setUri(CRIDataSource.uriFor(id))
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(thumbnail?.let(Uri::parse))
                .setExtras(Bundle().apply {
                    durationSeconds?.let { putInt(X_DURATION, it) }
                    putBoolean(X_EXPLICIT, explicit)
                })
                .build(),
        )
        .build()

    private fun MediaItem.toTrack(): Track {
        val m = mediaMetadata
        return Track(
            id = mediaId,
            title = m.title?.toString() ?: "Unknown",
            artist = m.artist?.toString() ?: "",
            album = m.albumTitle?.toString(),
            thumbnail = m.artworkUri?.toString(),
            durationSeconds = m.extras?.getInt(X_DURATION)?.takeIf { it > 0 },
            explicit = m.extras?.getBoolean(X_EXPLICIT) ?: false,
        )
    }
}

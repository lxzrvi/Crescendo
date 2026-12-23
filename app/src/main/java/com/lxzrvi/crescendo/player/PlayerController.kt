package com.lxzrvi.crescendo.player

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

/**
 * App-side handle on the [PlaybackService]. Exposes a tiny state flow for the mini player
 * and a few commands. Safe to call before the controller is connected (commands are queued).
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
object PlayerController {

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
        override fun onEvents(player: Player, events: Player.Events) = sync(player)
        override fun onPlayerError(error: PlaybackException) {
            _state.value = _state.value.copy(error = error.message ?: "Playback error", buffering = false)
        }
    }

    fun connect(context: Context) {
        if (future != null) return
        val token = SessionToken(context.applicationContext, ComponentName(context.applicationContext, PlaybackService::class.java))
        val f = MediaController.Builder(context.applicationContext, token).buildAsync()
        future = f
        f.addListener({
            val c = runCatching { f.get() }.getOrNull() ?: run { future = null; return@addListener }
            controller = c
            c.addListener(listener)
            sync(c)
            startTicker()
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

    fun play(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        _state.value = _state.value.copy(track = tracks[startIndex.coerceIn(tracks.indices)], buffering = true, error = null)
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

    fun playNext(track: Track) = withController { c ->
        c.addMediaItem((c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount), track.toMediaItem())
    }

    fun toggle() = withController { c ->
        if (c.isPlaying) c.pause() else {
            if (c.playbackState == Player.STATE_IDLE) c.prepare()
            if (c.playbackState == Player.STATE_ENDED) c.seekTo(0)
            c.play()
        }
    }

    fun next() = withController { if (it.hasNextMediaItem()) it.seekToNextMediaItem() }
    fun previous() = withController { it.seekToPrevious() }
    fun seekTo(fraction: Float) = withController { c ->
        val d = c.duration
        if (d > 0) c.seekTo((d * fraction.coerceIn(0f, 1f)).toLong())
    }

    // ------------------------------------------------------------------ state

    private fun sync(p: Player) {
        val item = p.currentMediaItem
        _state.value = _state.value.copy(
            track = item?.toTrack() ?: _state.value.track.takeIf { p.mediaItemCount > 0 },
            playing = p.isPlaying,
            buffering = p.playbackState == Player.STATE_BUFFERING,
            positionMs = p.currentPosition.coerceAtLeast(0),
            durationMs = p.duration.takeIf { it > 0 } ?: 0L,
            hasNext = p.hasNextMediaItem(),
            hasPrevious = p.hasPreviousMediaItem(),
            queueSize = p.mediaItemCount,
            error = if (p.playerError == null) null else _state.value.error,
        )
    }

    private fun startTicker() {
        ticker?.cancel()
        ticker = scope.launch {
            while (isActive) {
                controller?.let { c ->
                    if (c.isPlaying) {
                        _state.value = _state.value.copy(
                            positionMs = c.currentPosition.coerceAtLeast(0),
                            durationMs = c.duration.takeIf { it > 0 } ?: _state.value.durationMs,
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
        .setUri(ResolvingChunkedDataSource.uriFor(id))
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

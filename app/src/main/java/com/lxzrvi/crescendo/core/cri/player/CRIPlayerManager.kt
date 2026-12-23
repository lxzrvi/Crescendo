package com.lxzrvi.crescendo.core.cri.player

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

    fun playNext(track: Track) = withController { c ->
        c.addMediaItem((c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount), track.toMediaItem())
    }

    fun toggle() = withController { c ->
        if (_state.value.canRetry || c.playerError != null) { retry(); return@withController }
        if (c.isPlaying) c.pause() else {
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

    fun pause() = withController { it.pause() }
    fun play() = withController { c -> if (c.playerError != null) retry() else { if (c.playbackState == Player.STATE_IDLE) c.prepare(); c.play() } }
    fun seekToMs(positionMs: Long) = withController { it.seekTo(positionMs.coerceAtLeast(0)) }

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
            canRetry = p.playerError != null && _state.value.canRetry,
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

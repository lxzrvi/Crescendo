package com.lxzrvi.crescendo.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.media.AudioManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.roundToInt

/** Service-owned playback and occurrence-aware queue. All calls run on the main thread. */
internal class ForegroundPlayback(
    context: Context,
    private val onPlayStarted: (Song) -> Unit,
) {
    private val audio = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    internal val player = ExoPlayer.Builder(context.applicationContext)
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
            true,
        )
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_LOCAL)
        .build()

    var currentSong by mutableStateOf<Song?>(null)
        private set
    var isPlaying by mutableStateOf(false)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var shuffleEnabled by mutableStateOf(false)
        private set
    var repeatMode by mutableStateOf(PlaybackRepeatMode.Off)
        private set
    var nextUp by mutableStateOf<List<Song>>(emptyList())
        private set
    var historyRevision by mutableIntStateOf(0)
        private set
    private var shuffledIds: List<String> = emptyList()
    private var librarySongs: List<Song> = emptyList()
    // Null means the whole library; a playlist keeps its own saved play order.
    private var playlistOrder: List<String>? = null
    private val backStack = ArrayDeque<Song>()
    private val forwardStack = ArrayDeque<Song>()
    private var pendingCountId: String? = null
    private val timerHandler = Handler(Looper.getMainLooper())
    private val timerStore = MusicPreferencesStore(context)
    var sleepDeadlineMs by mutableLongStateOf(0L)
        private set
    private val sleepCheck = object : Runnable {
        override fun run() {
            val remaining = sleepDeadlineMs - System.currentTimeMillis()
            if (sleepDeadlineMs <= 0L) return
            if (remaining <= 0L) {
                pause()
                setSleepDeadline(0L)
            } else timerHandler.postDelayed(this, minOf(remaining, 30_000L))
        }
    }

    /** Also used by notification controls while the activity is absent. */
    fun nextFromSession() { if (currentSong != null) next(librarySongs) }
    fun previousFromSession() { if (currentSong != null) previous(librarySongs) }
    fun canNextFromSession() = currentSong != null && peekNext(librarySongs) != null
    fun canPreviousFromSession() = currentSong != null && peekPrevious(librarySongs) != null

    fun setSleepDeadline(deadlineMs: Long) {
        sleepDeadlineMs = deadlineMs.coerceAtLeast(0L)
        timerStore.setSleepDeadline(sleepDeadlineMs)
        timerHandler.removeCallbacks(sleepCheck)
        if (sleepDeadlineMs > 0L) timerHandler.post(sleepCheck)
    }

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
            val song = currentSong
            if (playing && song != null && pendingCountId == song.id) {
                pendingCountId = null
                onPlayStarted(song)
                historyRevision++
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            isLoading = playbackState == Player.STATE_BUFFERING
            if (playbackState == Player.STATE_ENDED) advanceAfterEnd()
        }

        override fun onPlayerError(error: PlaybackException) {
            pendingCountId = null
            isLoading = false
            errorMessage = "Can't play this file on this device."
        }
    }

    init {
        player.addListener(listener)
        setSleepDeadline(timerStore.sleepDeadline())
    }

    /** Apply the switches to the actual ExoPlayer, including while a song is playing. */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun applyPreferences(preferences: MusicPreferences) {
        player.setSkipSilenceEnabled(preferences.skipSilence)
        player.setHandleAudioBecomingNoisy(preferences.pauseOnUnplug)
    }

    fun pause() { player.pause() }

    /** Start a playlist in its own saved order, rather than silently switching to the whole library. */
    fun playPlaylist(songs: List<Song>, selected: Song) {
        if (songs.none { it.id == selected.id }) return
        playlistOrder = songs.map { it.id }.distinct()
        nextUp = emptyList()
        forwardStack.clear()
        if (shuffleEnabled) reshuffle(songs.distinctBy { it.id })
        if (currentSong?.id == selected.id) {
            if (!isPlaying) toggle()
        } else startSong(selected, rememberCurrent = true, clearForward = true)
    }

    /** Keep previews, auto-advance and queued entries in sync with MediaStore changes. */
    fun updateLibrary(songs: List<Song>) {
        librarySongs = songs
        val ids = songs.mapTo(HashSet()) { it.id }
        nextUp = nextUp.filter { it.id in ids }
        backStack.removeAll { it.id !in ids }
        forwardStack.removeAll { it.id !in ids }
        playlistOrder = playlistOrder?.filter { it in ids }
        val active = playlistOrder?.let { order ->
            val byId = songs.associateBy { it.id }
            order.mapNotNull(byId::get)
        } ?: songs
        val activeIds = active.mapTo(HashSet()) { it.id }
        if (shuffleEnabled && (shuffledIds.size != activeIds.size || shuffledIds.toSet() != activeIds)) reshuffle(active)
    }

    /** Selecting the playing song continues the existing tap-to-toggle behavior. */
    fun select(song: Song) {
        if (currentSong?.id == song.id) {
            toggle()
        } else {
            playlistOrder = null
            if (shuffleEnabled) reshuffle(librarySongs)
            startSong(song, rememberCurrent = true, clearForward = true)
        }
    }

    /** Shared by the in-app and system controls, including replay and error retry. */
    fun play() {
        val song = currentSong ?: return
        errorMessage = null
        when (playStartAction(player.playbackState)) {
            PlayStartAction.Restart -> { pendingCountId = song.id; player.seekTo(0) }
            PlayStartAction.Prepare -> prepare()
            PlayStartAction.Resume -> Unit
        }
        player.play()
    }

    /** A controller may prepare before issuing Play, so retain the count/retry state. */
    fun prepare() {
        val song = currentSong ?: return
        if (player.playbackState == Player.STATE_IDLE) {
            pendingCountId = song.id
            errorMessage = null
        }
        player.prepare()
    }

    /** Media3's play-button helper seeks before play when an item has ended. */
    fun seekToDefaultPosition() {
        val song = currentSong ?: return
        if (player.playbackState == Player.STATE_ENDED) pendingCountId = song.id
        player.seekToDefaultPosition()
    }

    fun toggle() {
        if (currentSong == null) return
        if (player.isPlaying || (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING)) pause()
        else play()
    }

    /** Hero shuffle retains its random-start behavior; the player toggle keeps the current song. */
    fun toggleShuffle(songs: List<Song>, startRandom: Boolean = true) {
        if (songs.isEmpty()) return
        librarySongs = songs
        if (startRandom) playlistOrder = null
        shuffleEnabled = !shuffleEnabled
        forwardStack.clear()
        if (shuffleEnabled) {
            val byId = songs.associateBy { it.id }
            val active = playlistOrder?.mapNotNull(byId::get) ?: songs
            reshuffle(active)
            if (startRandom) active.firstOrNull { it.id == shuffledIds.firstOrNull() }?.let { startOrRestart(it) }
        } else shuffledIds = emptyList()
    }

    fun cycleRepeat() { repeatMode = nextRepeatMode(repeatMode) }

    /** Queue a real local file once, ahead of the normal library/shuffle order. */
    fun playNext(song: Song) {
        nextUp = listOf(song) + nextUp.filterNot { it.id == song.id }
    }

    fun peekNext(songs: List<Song>): Song? = nextUp.firstOrNull()
        ?: forwardStack.lastOrNull()
        ?: adjacent(songs, 1)

    fun peekPrevious(songs: List<Song>): Song? = backStack.lastOrNull() ?: adjacent(songs, -1)

    fun next(songs: List<Song>, reason: TrackChangeReason = TrackChangeReason.ManualSkip) {
        if (songs.isEmpty() && nextUp.isEmpty() && forwardStack.isEmpty()) return
        librarySongs = songs
        val target = when {
            nextUp.isNotEmpty() -> nextUp.first().also { nextUp = nextUp.drop(1); forwardStack.clear() }
            forwardStack.isNotEmpty() -> forwardStack.removeLast()
            else -> adjacent(songs, 1)
        } ?: return
        // playWhenReady, rather than isPlaying, also preserves a buffering user's intent.
        startOrRestart(target, clearForward = false, autoplay = playAfterTrackChange(reason, player.playWhenReady))
    }

    fun previous(songs: List<Song>) {
        librarySongs = songs
        val target = if (backStack.isNotEmpty()) backStack.removeLast() else adjacent(songs, -1)
        if (target == null) return
        currentSong?.let { if (it.id != target.id) pushCapped(forwardStack, it) }
        val autoplay = playAfterTrackChange(TrackChangeReason.ManualSkip, player.playWhenReady)
        if (target.id == currentSong?.id) startOrRestart(target, clearForward = false, autoplay = autoplay)
        else startSong(target, rememberCurrent = false, clearForward = false, autoplay = autoplay)
    }

    /** The queue screen previews the real automatic order, including an explicit next-up list. */
    fun queue(songs: List<Song>): List<Song> {
        val forward = forwardStack.toList().asReversed()
        val byId = (songs + nextUp + forward + listOfNotNull(currentSong)).associateBy { it.id }
        return upcomingPlaybackIds(orderedIds(songs), currentSong?.id, nextUp.map { it.id },
            forward.map { it.id }, repeatMode).mapNotNull(byId::get)
    }

    /** Consume the tapped occurrence, not the first matching song ID in a repeating queue. */
    fun selectFromQueue(index: Int, song: Song, songs: List<Song>) {
        val forward = forwardStack.toList().asReversed().map { it.id }
        val selection = queueSelectionAt(orderedIds(songs), currentSong?.id, nextUp.map { it.id },
            forward, repeatMode, index) ?: return
        // Ignore a stale tap if playback changed between drawing and clicking the row.
        if (selection.songId != song.id) return
        nextUp = nextUp.drop(selection.queuedToConsume)
        repeat(selection.forwardToConsume) { forwardStack.removeLast() }
        startOrRestart(song, clearForward = false)
    }

    fun positionMs(): Long = player.currentPosition.coerceAtLeast(0L)

    fun durationMs(): Long = player.duration.takeIf { it > 0 && it != C.TIME_UNSET }
        ?: currentSong?.durationMs?.takeIf { it > 0 } ?: 0L

    fun progressFraction(): Float {
        val duration = durationMs()
        return if (duration <= 0) 0f else (positionMs().toDouble() / duration).toFloat().coerceIn(0f, 1f)
    }

    fun seekToFraction(fraction: Float) {
        val duration = durationMs()
        if (duration > 0) player.seekTo((duration * fraction.coerceIn(0f, 1f)).toLong())
    }

    /** Controls Android's actual media stream, so hardware volume buttons remain in sync. */
    fun volumeFraction(): Float = try {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
    } catch (_: RuntimeException) { 0f }

    fun setVolumeFraction(fraction: Float) {
        try {
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (fraction.coerceIn(0f, 1f) * max).roundToInt(), 0)
        } catch (_: RuntimeException) {
            errorMessage = "This device couldn't change media volume."
        }
    }

    fun removeDeletedSong(id: String) {
        nextUp = nextUp.filterNot { it.id == id }
        backStack.removeAll { it.id == id }
        forwardStack.removeAll { it.id == id }
        if (currentSong?.id == id) close()
    }

    private fun orderedIds(songs: List<Song>): List<String> {
        val available = songs.mapTo(HashSet()) { it.id }
        val ids = playlistOrder?.filter { it in available } ?: songs.map { it.id }
        return if (shuffleEnabled && shuffledIds.size == ids.size && shuffledIds.toSet() == ids.toSet()) shuffledIds else ids
    }

    private fun adjacent(songs: List<Song>, direction: Int): Song? {
        val id = adjacentPlaybackId(orderedIds(songs), currentSong?.id, direction) ?: return null
        return songs.firstOrNull { it.id == id }
    }

    private fun reshuffle(songs: List<Song>) {
        val ids = songs.shuffled().map { it.id }.toMutableList()
        if (ids.size > 1 && ids.first() == currentSong?.id) ids.add(ids.removeAt(0))
        shuffledIds = ids
    }

    private fun advanceAfterEnd() {
        val song = currentSong ?: return
        if (repeatMode == PlaybackRepeatMode.One) {
            startOrRestart(song)
            return
        }
        val ids = orderedIds(librarySongs)
        val index = ids.indexOf(song.id)
        val canAdvance = nextUp.isNotEmpty() || forwardStack.isNotEmpty() ||
            (ids.isNotEmpty() && (index < 0 ||
                (ids.size > 1 && (repeatMode == PlaybackRepeatMode.All || index < ids.lastIndex))))
        if (canAdvance) next(librarySongs, TrackChangeReason.AutomaticAdvance)
        else if (repeatMode == PlaybackRepeatMode.All && ids.size == 1) startOrRestart(song)
    }

    private fun pushCapped(stack: ArrayDeque<Song>, song: Song) {
        if (stack.size >= 200) stack.removeFirst()
        stack.addLast(song)
    }

    private fun startSong(song: Song, rememberCurrent: Boolean, clearForward: Boolean, autoplay: Boolean = true) {
        if (rememberCurrent) currentSong?.let { if (it.id != song.id) pushCapped(backStack, it) }
        if (clearForward) forwardStack.clear()
        pendingCountId = null
        player.stop()
        player.clearMediaItems()
        currentSong = song
        errorMessage = null
        pendingCountId = song.id
        player.setMediaItem(
            MediaItem.Builder().setMediaId(song.id).setUri(song.uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(song.title).setArtist(song.artist)
                    .setAlbumTitle(song.album).apply {
                        if (song.albumId >= 0) setArtworkUri(ContentUris.withAppendedId(
                            Uri.parse("content://media/${song.volumeName}/audio/albumart"), song.albumId))
                    }.build()).build(),
        )
        player.prepare()
        if (autoplay) player.play() else player.pause()
    }

    private fun startOrRestart(song: Song, clearForward: Boolean = true, autoplay: Boolean = true) {
        if (currentSong?.id != song.id) {
            startSong(song, rememberCurrent = true, clearForward = clearForward, autoplay = autoplay)
        } else {
            if (clearForward) forwardStack.clear()
            errorMessage = null
            player.pause()
            pendingCountId = song.id
            player.seekTo(0)
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            if (autoplay) player.play()
        }
    }

    fun close() {
        pendingCountId = null
        // Command listeners observe the no-song state when the timeline clears.
        currentSong = null
        player.stop()
        player.clearMediaItems()
        isPlaying = false
        isLoading = false
        errorMessage = null
        nextUp = emptyList()
        playlistOrder = null
        backStack.clear()
        forwardStack.clear()
    }

    fun release() {
        timerHandler.removeCallbacks(sleepCheck)
        player.removeListener(listener)
        player.release()
    }
}

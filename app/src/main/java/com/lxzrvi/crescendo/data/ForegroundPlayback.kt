package com.lxzrvi.crescendo.data

import android.content.Context
import android.media.AudioManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlin.math.roundToInt

/** Foreground-only local playback. The player pauses when the activity stops. */
internal class ForegroundPlayback(
    context: Context,
    private val onPlayStarted: (Song) -> Unit,
) {
    private val audio = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val player = ExoPlayer.Builder(context.applicationContext)
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
            true,
        )
        .setHandleAudioBecomingNoisy(true)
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
    private var shuffledIds: List<String> = emptyList()
    private var librarySongs: List<Song> = emptyList()
    private val backStack = ArrayDeque<Song>()
    private val forwardStack = ArrayDeque<Song>()
    private var pendingCountId: String? = null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
            val song = currentSong
            if (playing && song != null && pendingCountId == song.id) {
                pendingCountId = null
                onPlayStarted(song)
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

    init { player.addListener(listener) }

    /** Keep previews, auto-advance and queued entries in sync with MediaStore changes. */
    fun updateLibrary(songs: List<Song>) {
        librarySongs = songs
        val ids = songs.mapTo(HashSet()) { it.id }
        nextUp = nextUp.filter { it.id in ids }
        backStack.removeAll { it.id !in ids }
        forwardStack.removeAll { it.id !in ids }
        if (shuffleEnabled && (shuffledIds.size != ids.size || shuffledIds.toSet() != ids)) reshuffle(songs)
    }

    /** Selecting the playing song continues the existing tap-to-toggle behavior. */
    fun select(song: Song) {
        if (currentSong?.id == song.id) {
            toggle()
        } else {
            startSong(song, rememberCurrent = true, clearForward = true)
        }
    }

    fun toggle() {
        val song = currentSong ?: return
        errorMessage = null
        when {
            player.isPlaying || (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING) -> player.pause()
            player.playbackState == Player.STATE_ENDED -> {
                pendingCountId = song.id
                player.seekTo(0)
                player.play()
            }
            player.playbackState == Player.STATE_IDLE -> {
                pendingCountId = song.id
                player.prepare()
                player.play()
            }
            else -> player.play()
        }
    }

    /** Hero shuffle retains its random-start behavior; the player toggle keeps the current song. */
    fun toggleShuffle(songs: List<Song>, startRandom: Boolean = true) {
        if (songs.isEmpty()) return
        librarySongs = songs
        shuffleEnabled = !shuffleEnabled
        forwardStack.clear()
        if (shuffleEnabled) {
            reshuffle(songs)
            if (startRandom) songs.firstOrNull { it.id == shuffledIds.firstOrNull() }?.let { startOrRestart(it) }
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

    fun next(songs: List<Song>) {
        if (songs.isEmpty() && nextUp.isEmpty() && forwardStack.isEmpty()) return
        librarySongs = songs
        val target = when {
            nextUp.isNotEmpty() -> nextUp.first().also { nextUp = nextUp.drop(1); forwardStack.clear() }
            forwardStack.isNotEmpty() -> forwardStack.removeLast()
            else -> adjacent(songs, 1)
        } ?: return
        startOrRestart(target, clearForward = false)
    }

    fun previous(songs: List<Song>) {
        librarySongs = songs
        val target = if (backStack.isNotEmpty()) backStack.removeLast() else adjacent(songs, -1)
        if (target == null) return
        currentSong?.let { if (it.id != target.id) pushCapped(forwardStack, it) }
        if (target.id == currentSong?.id) startOrRestart(target, clearForward = false)
        else startSong(target, rememberCurrent = false, clearForward = false)
    }

    /** The queue screen previews exactly the pending songs, then the current play order. */
    fun queue(songs: List<Song>): List<Song> {
        val ordered = orderedIds(songs)
        val start = ordered.indexOf(currentSong?.id)
        val afterCurrent = if (start >= 0) ordered.drop(start + 1) + ordered.take(start) else ordered
        val byId = songs.associateBy { it.id }
        return (nextUp + forwardStack.toList().asReversed() + afterCurrent.mapNotNull(byId::get))
            .distinctBy { it.id }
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
        val ids = songs.map { it.id }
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
        val canAdvance = nextUp.isNotEmpty() || forwardStack.isNotEmpty() ||
            (ids.size > 1 && (repeatMode == PlaybackRepeatMode.All || ids.indexOf(song.id) < ids.lastIndex))
        if (canAdvance) next(librarySongs)
        else if (repeatMode == PlaybackRepeatMode.All && ids.size == 1) startOrRestart(song)
    }

    private fun pushCapped(stack: ArrayDeque<Song>, song: Song) {
        if (stack.size >= 200) stack.removeFirst()
        stack.addLast(song)
    }

    private fun startSong(song: Song, rememberCurrent: Boolean, clearForward: Boolean) {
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
                    .setAlbumTitle(song.album).build()).build(),
        )
        player.prepare()
        player.play()
    }

    private fun startOrRestart(song: Song, clearForward: Boolean = true) {
        if (currentSong?.id != song.id) {
            startSong(song, rememberCurrent = true, clearForward = clearForward)
        } else {
            if (clearForward) forwardStack.clear()
            errorMessage = null
            player.pause()
            pendingCountId = song.id
            player.seekTo(0)
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
        }
    }

    fun pauseForBackground() { player.pause() }

    fun close() {
        pendingCountId = null
        player.stop()
        player.clearMediaItems()
        currentSong = null
        isPlaying = false
        isLoading = false
        errorMessage = null
        nextUp = emptyList()
        backStack.clear()
        forwardStack.clear()
    }

    fun release() {
        player.removeListener(listener)
        player.release()
    }
}

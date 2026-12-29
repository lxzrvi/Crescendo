package com.lxzrvi.crescendo.core.cri.player

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.lxzrvi.crescendo.data.Options
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.lxzrvi.crescendo.data.DeviceSongs
import androidx.media3.common.PlaybackParameters
import com.lxzrvi.crescendo.data.PlaybackPrefs
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.lxzrvi.crescendo.MainActivity
import com.lxzrvi.crescendo.core.cri.CRI
import com.lxzrvi.crescendo.data.Downloads
import com.lxzrvi.crescendo.data.YouTubeMusic
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/**
 * Foreground playback via Media3: media notification, lock-screen controls, headset buttons,
 * audio focus and "becoming noisy" handling all come from [MediaSessionService] + ExoPlayer.
 * Streams are fetched through [CRIDataSource] → [CRI.resolver]; nothing here talks to an extractor directly.
 */
@UnstableApi
class CRIMediaSessionService : MediaSessionService() {

    private var session: MediaSession? = null
    private val scope = MainScope()
    private val effects = CRIEffects()
    private var crossfader: CRICrossfader? = null
    private var applied: (() -> Unit)? = null
    private var devices: AudioDeviceCallback? = null
    private var fading: Job? = null
    /** The listener's own volume while a fade has lowered it. */
    private var full = 1f

    private fun fadeIn(player: ExoPlayer) {
        if (fading?.isActive != true) full = player.volume.takeIf { it > .05f } ?: full
        fading?.cancel()
        fading = scope.launch {
            val steps = (Options.float("fadeIn", 2f) * 25).toInt().coerceAtLeast(1)
            for (i in 0..steps) {
                player.volume = full * i / steps
                delay(40)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        YouTubeMusic.init(this)
        Downloads.init(this)
        PlaybackPrefs.init(this)
        Options.init(this)
        DeviceSongs.init(this)

        val okHttp = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        val upstream = OkHttpDataSource.Factory(okHttp)
        val dataSourceFactory = DataSource.Factory { CRIDataSource(upstream) }

        val music = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioOutputPlaybackParams: Boolean): AudioSink =
                DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
                    .setAudioProcessors(arrayOf(CRIStereo()))
                    .build()
        }
        fun build(focus: Boolean) = ExoPlayer.Builder(this, renderers)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(this)
                    .setDataSourceFactory(dataSourceFactory)
                    // Each failed load already ran the whole extractor chain – don't hammer it.
                    .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(/* minimumLoadableRetryCount = */ 2)),
            )
            .setAudioAttributes(music, /* handleAudioFocus = */ focus)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        val player = build(PlaybackPrefs.pauseForOthers)

        val fader = CRICrossfader(player, scope) { build(false) }
        crossfader = fader
        val apply = {
            player.skipSilenceEnabled = PlaybackPrefs.skipSilence
            player.playbackParameters = PlaybackParameters(PlaybackPrefs.speed, PlaybackPrefs.pitch)
            player.setHandleAudioBecomingNoisy(PlaybackPrefs.pauseOnUnplug)
            player.setAudioAttributes(music, PlaybackPrefs.pauseForOthers)
            effects.apply(player)
        }
        applied = apply
        PlaybackPrefs.watch(apply)
        apply()
        player.addListener(object : Player.Listener {
            /* the audio session appears once something plays */
            override fun onIsPlayingChanged(isPlaying: Boolean) { if (isPlaying) effects.apply(player) }
        })

        /* fades: in when playback starts or a song begins, out over the last seconds of a song */
        player.addListener(object : Player.Listener {
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (playWhenReady && Options.flag("fade") && Options.flag("fadeStart", true)) fadeIn(player)
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (player.playWhenReady && Options.flag("fade") && PlaybackPrefs.crossfade == 0) fadeIn(player)
            }
        })
        scope.launch {
            var lowered = false
            while (true) {
                delay(100)
                val out = Options.float("fadeOut", 3f) * 1000f
                val left = player.duration - player.currentPosition
                val near = Options.flag("fade") && Options.flag("fadeStop", true) && PlaybackPrefs.crossfade == 0 &&
                    player.isPlaying && player.duration > out * 2 && left < out
                if (near) {
                    if (!lowered) full = player.volume
                    lowered = true
                    player.volume = full * (left / out).coerceIn(0f, 1f)
                } else if (lowered) {
                    lowered = false
                    player.volume = full
                }
            }
        }

        /* starts again when a Bluetooth speaker or headset connects, if asked to */
        val watcher = object : AudioDeviceCallback() {
            private var first = true
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
                if (first) { first = false; return }   // the devices already there
                if (Options.flag("btPlay") && player.mediaItemCount > 0 && added.any { it.isSink && it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }) {
                    player.prepare()
                    player.play()
                }
            }
        }
        devices = watcher
        getSystemService(AudioManager::class.java).registerAudioDeviceCallback(watcher, null)

        // Warm the resolver cache for the upcoming song so skips feel instant.
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = prefetchNext(player)
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) = prefetchNext(player)
        })

        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        session = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            .setCallback(object : MediaSession.Callback {
                // Items coming from a MediaController lose their URI – rebuild it from the media id.
                override fun onAddMediaItems(
                    mediaSession: MediaSession,
                    controller: MediaSession.ControllerInfo,
                    mediaItems: MutableList<MediaItem>,
                ): ListenableFuture<MutableList<MediaItem>> =
                    Futures.immediateFuture(
                        mediaItems.map { item ->
                            if (item.localConfiguration != null) item
                            else item.buildUpon().setUri(CRIDataSource.uriFor(item.mediaId)).build()
                        }.toMutableList(),
                    )
            })
            .build()
    }

    private fun prefetchNext(player: Player) {
        if (!player.hasNextMediaItem()) return
        val next = player.getMediaItemAt(player.nextMediaItemIndex).mediaId
        if (next.isNotBlank() && !DeviceSongs.owns(next)) CRI.resolver.prefetch(next)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (PlaybackPrefs.stopOnClose) { player?.pause(); stopSelf(); return }
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        applied?.let { PlaybackPrefs.unwatch(it) }
        devices?.let { getSystemService(AudioManager::class.java).unregisterAudioDeviceCallback(it) }
        crossfader?.release()
        effects.release()
        scope.cancel()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}

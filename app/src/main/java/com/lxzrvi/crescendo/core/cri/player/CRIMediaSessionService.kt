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
    /** The player in charge; the crossfade changes which one it is. */
    private var current: ExoPlayer? = null
    private var others: () -> List<ExoPlayer> = { emptyList() }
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
        effects.context = applicationContext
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

        /* two equal players: the crossfade takes turns with them, sharing one audio session */
        val audio = getSystemService(AudioManager::class.java)
        val shared = audio.generateAudioSessionId()
        var spare: ExoPlayer? = null
        lateinit var fader: CRICrossfader

        fun tune(p: ExoPlayer, leads: Boolean) {
            p.skipSilenceEnabled = PlaybackPrefs.skipSilence
            p.playbackParameters = PlaybackParameters(PlaybackPrefs.speed, PlaybackPrefs.pitch)
            p.setHandleAudioBecomingNoisy(leads && PlaybackPrefs.pauseOnUnplug)
            p.setAudioAttributes(music, leads && PlaybackPrefs.pauseForOthers)
            effects.apply(p)
        }

        fun make(leads: Boolean): ExoPlayer {
            val p = build(leads && PlaybackPrefs.pauseForOthers)
            runCatching { p.setAudioSessionId(shared) }
            tune(p, leads)
            p.addListener(object : Player.Listener {
                private val leading get() = p === current
                /* the audio session appears once something plays */
                override fun onIsPlayingChanged(isPlaying: Boolean) { if (leading && isPlaying) effects.apply(p) }
                /* fades: in when playback starts or a song begins */
                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    if (leading && playWhenReady && PlaybackPrefs.crossfade == 0 && Options.flag("fade") && Options.flag("fadeStart", true)) fadeIn(p)
                }
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    if (!leading) return
                    if (p.playWhenReady && Options.flag("fade") && PlaybackPrefs.crossfade == 0) fadeIn(p)
                    prefetchNext(p)   // so that skips feel instant
                }
                override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                    if (leading) prefetchNext(p)
                }
            })
            return p
        }

        val first = make(true)
        current = first
        fader = CRICrossfader(
            scope,
            active = { current ?: first },
            spare = { spare ?: make(false).also { spare = it } },
            swap = { old, next ->
                /* focus and headset handling move to the new one before anyone is told about it */
                old.removeListener(fader.listener)
                tune(old, false)
                current = next
                spare = old
                tune(next, true)
                next.addListener(fader.listener)
                session?.player = next
                prefetchNext(next)
            },
        )
        first.addListener(fader.listener)
        crossfader = fader

        val apply = {
            current?.let { tune(it, true) }
            spare?.let { tune(it, false) }
            Unit
        }
        applied = apply
        PlaybackPrefs.watch(apply)

        /* fades: out over the last seconds of a song */
        scope.launch {
            var lowered: ExoPlayer? = null
            while (true) {
                delay(100)
                val player = current ?: continue
                val out = Options.float("fadeOut", 3f) * 1000f
                val left = player.duration - player.currentPosition
                val near = Options.flag("fade") && Options.flag("fadeStop", true) && PlaybackPrefs.crossfade == 0 &&
                    player.isPlaying && player.duration > out * 2 && left < out
                if (near) {
                    if (lowered == null) full = player.volume
                    lowered = player
                    player.volume = full * (left / out).coerceIn(0f, 1f)
                } else if (lowered != null) {
                    lowered?.volume = full
                    lowered = null
                }
            }
        }

        /* starts again when a Bluetooth speaker or headset connects, if asked to */
        val watcher = object : AudioDeviceCallback() {
            private var initial = true
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
                if (initial) { initial = false; return }   // the devices already there
                val player = current ?: return
                if (Options.flag("btPlay") && player.mediaItemCount > 0 && added.any { it.isSink && it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }) {
                    player.prepare()
                    player.play()
                }
            }
        }
        devices = watcher
        audio.registerAudioDeviceCallback(watcher, null)
        /* the status bar shows the Crescendo mark rather than the stock note */
        setMediaNotificationProvider(
            androidx.media3.session.DefaultMediaNotificationProvider.Builder(this).build()
                .apply { setSmallIcon(
                    if (com.lxzrvi.crescendo.data.AppIcon.classic) com.lxzrvi.crescendo.R.drawable.ic_stat_mark_old
                    else com.lxzrvi.crescendo.R.drawable.ic_stat_mark
                ) }
        )
        others = { listOfNotNull(spare) }

        val openApp = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        session = MediaSession.Builder(this, first)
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
        runCatching { com.lxzrvi.crescendo.widget.WidgetHub.stopped(this) }
        scope.cancel()
        others().forEach { it.release() }
        others = { emptyList() }
        session?.run {
            player.release()
            release()
        }
        current = null
        session = null
        super.onDestroy()
    }
}

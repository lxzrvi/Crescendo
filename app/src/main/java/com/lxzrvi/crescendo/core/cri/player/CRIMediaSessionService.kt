package com.lxzrvi.crescendo.core.cri.player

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

    override fun onCreate() {
        super.onCreate()
        YouTubeMusic.init(this)
        Downloads.init(this)
        PlaybackPrefs.init(this)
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
        fun build(focus: Boolean) = ExoPlayer.Builder(this)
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

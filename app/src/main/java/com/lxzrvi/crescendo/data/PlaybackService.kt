package com.lxzrvi.crescendo.data

import android.app.PendingIntent
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.lxzrvi.crescendo.MainActivity
import java.util.IdentityHashMap

/**
 * Owns the single playback engine and queue independently of the activity.
 * Media3 supplies the media notification and foreground-service lifecycle.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    internal lateinit var playback: ForegroundPlayback
        private set
    private lateinit var session: MediaSession
    private val localBinder = LocalBinder()

    internal inner class LocalBinder : Binder() {
        val service: PlaybackService get() = this@PlaybackService
    }

    override fun onCreate() {
        super.onCreate()
        val history = ListeningHistory(applicationContext)
        playback = ForegroundPlayback(applicationContext) { song -> history.record(song) }
        playback.applyPreferences(MusicPreferencesStore(applicationContext).load())

        // ExoPlayer holds one current item; the app's queue also knows about
        // next-up entries, shuffle and history. Route system skip commands to
        // that same queue rather than presenting a second, inconsistent queue.
        val sessionPlayer = object : ForwardingPlayer(playback.player) {
            private val forwardedListeners = IdentityHashMap<Player.Listener, Player.Listener>()
            override fun addListener(listener: Player.Listener) {
                if (forwardedListeners.containsKey(listener)) return
                val wrapped = SessionListenerProxy(listener) { getAvailableCommands() }
                forwardedListeners[listener] = wrapped
                super.addListener(wrapped)
            }
            override fun removeListener(listener: Player.Listener) {
                forwardedListeners.remove(listener)?.let { super.removeListener(it) }
            }
            override fun getAvailableCommands(): Player.Commands {
                // Queue transport is supported throughout the session, even
                // while no item is loaded. This stable capability avoids
                // unsignalled command changes when our private queue changes;
                // the operations themselves are harmless with no current song.
                return super.getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_SEEK_TO_NEXT).add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS).add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()
            }

            override fun isCommandAvailable(command: Int): Boolean = when (command) {
                Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM ->
                    true
                else -> super.isCommandAvailable(command)
            }
            override fun play() = playback.play()
            override fun pause() = playback.pause()
            override fun prepare() = playback.prepare()
            override fun seekToDefaultPosition() = playback.seekToDefaultPosition()
            override fun setPlayWhenReady(playWhenReady: Boolean) {
                if (playWhenReady) playback.play() else playback.pause()
            }
            override fun hasNextMediaItem(): Boolean = playback.canNextFromSession()
            override fun hasPreviousMediaItem(): Boolean = playback.canPreviousFromSession()
            override fun seekToNext() = playback.nextFromSession()
            override fun seekToNextMediaItem() = playback.nextFromSession()
            override fun seekToPrevious() = playback.previousFromSession()
            override fun seekToPreviousMediaItem() = playback.previousFromSession()
        }
        val activity = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val callback = object : MediaSession.Callback {
            @Suppress("DEPRECATION")
            override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
                // System surfaces can play, pause, seek and skip, but cannot
                // replace our private local queue with arbitrary media items.
                // The UID of a legacy platform controller is unavailable on
                // Android 8/8.1. Media3 documents this compatibility case; all
                // accepted controllers still receive transport-only commands.
                val legacyWithoutUid = Build.VERSION.SDK_INT < Build.VERSION_CODES.P &&
                    controller.controllerVersion == MediaSession.ControllerInfo.LEGACY_CONTROLLER_VERSION && controller.uid < 0
                if (!controller.isTrusted && !session.isMediaNotificationController(controller) && !legacyWithoutUid) {
                    return MediaSession.ConnectionResult.reject()
                }
                val allowed = Player.Commands.Builder().addAllReadOnlyCommands()
                    .add(Player.COMMAND_PLAY_PAUSE).add(Player.COMMAND_PREPARE).add(Player.COMMAND_STOP)
                    .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM).add(Player.COMMAND_SEEK_TO_DEFAULT_POSITION)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS).add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_NEXT).add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_BACK).add(Player.COMMAND_SEEK_FORWARD)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session, controller)
                    .setAvailablePlayerCommands(allowed).build()
            }
        }
        session = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(activity).setCallback(callback).build()
        // The in-process UI binds to the service directly. Registering the
        // session also enables Media3's notification without a UI controller.
        addSession(session)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession = session

    override fun onBind(intent: Intent?): IBinder? {
        val systemBinder = super.onBind(intent)
        return if (intent?.action == ACTION_LOCAL_BIND) localBinder else systemBinder
    }

    override fun onDestroy() {
        session.release()
        playback.release()
        super.onDestroy()
    }

    internal companion object {
        const val ACTION_LOCAL_BIND = "com.lxzrvi.crescendo.LOCAL_PLAYBACK"
    }
}

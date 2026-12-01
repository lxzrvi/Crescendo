package com.lxzrvi.crescendo.data

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionListenerProxyTest {
    @Test fun forwardsJavaDefaultCallbacksNeededByTheMediaSession() {
        val seen = mutableListOf<String>()
        val target = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) { seen += "state:$playbackState" }
            override fun onIsPlayingChanged(isPlaying: Boolean) { seen += "playing:$isPlaying" }
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) { seen += "ready:$playWhenReady" }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) { seen += "item:$reason" }
        }
        // These callbacks do not need to construct Android-backed command objects.
        val proxy = SessionListenerProxy(target) { error("Commands not requested") }
        proxy.onPlaybackStateChanged(Player.STATE_READY)
        proxy.onIsPlayingChanged(true)
        proxy.onPlayWhenReadyChanged(true, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
        proxy.onMediaItemTransition(null, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
        assertEquals(4, seen.size)
        assertTrue(seen.contains("state:${Player.STATE_READY}"))
        assertTrue(seen.contains("playing:true"))
        assertTrue(seen.contains("ready:true"))
        assertTrue(seen.contains("item:${Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED}"))
    }
}

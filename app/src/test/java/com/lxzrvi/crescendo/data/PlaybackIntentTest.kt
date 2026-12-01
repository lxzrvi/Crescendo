package com.lxzrvi.crescendo.data

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackIntentTest {
    @Test fun systemPlayRetriesIdleAndRestartsEndedTracks() {
        assertEquals(PlayStartAction.Prepare, playStartAction(Player.STATE_IDLE))
        assertEquals(PlayStartAction.Restart, playStartAction(Player.STATE_ENDED))
        assertEquals(PlayStartAction.Resume, playStartAction(Player.STATE_READY))
        assertEquals(PlayStartAction.Resume, playStartAction(Player.STATE_BUFFERING))
    }

    @Test fun manualSkipPreservesPausedAndPlayingIntent() {
        assertFalse(playAfterTrackChange(TrackChangeReason.ManualSkip, false))
        assertTrue(playAfterTrackChange(TrackChangeReason.ManualSkip, true))
    }

    @Test fun aNaturalEndContinuesEvenIfThePlayerReportsAStoppedState() {
        assertTrue(playAfterTrackChange(TrackChangeReason.AutomaticAdvance, false))
        assertTrue(playAfterTrackChange(TrackChangeReason.AutomaticAdvance, true))
    }
}

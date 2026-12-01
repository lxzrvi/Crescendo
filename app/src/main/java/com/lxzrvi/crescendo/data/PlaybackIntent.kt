package com.lxzrvi.crescendo.data

import androidx.media3.common.Player

/** Manual transport preserves the user's play intent; automatic transitions continue playback. */
internal enum class TrackChangeReason { ManualSkip, AutomaticAdvance }

internal fun playAfterTrackChange(reason: TrackChangeReason, playWhenReady: Boolean): Boolean = when (reason) {
    TrackChangeReason.ManualSkip -> playWhenReady
    TrackChangeReason.AutomaticAdvance -> true
}

/** The system Play button needs the same retry/replay behavior as the in-app button. */
internal enum class PlayStartAction { Resume, Restart, Prepare }

internal fun playStartAction(playbackState: Int): PlayStartAction = when (playbackState) {
    Player.STATE_ENDED -> PlayStartAction.Restart
    Player.STATE_IDLE -> PlayStartAction.Prepare
    else -> PlayStartAction.Resume
}

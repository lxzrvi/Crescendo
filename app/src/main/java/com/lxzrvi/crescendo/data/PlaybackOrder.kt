package com.lxzrvi.crescendo.data

/** Adjacent IDs wrap for an explicit next/previous gesture, including missing current IDs. */
internal fun adjacentPlaybackId(ids: List<String>, current: String?, direction: Int): String? {
    if (ids.isEmpty() || direction == 0) return null
    val index = ids.indexOf(current)
    if (index < 0) return if (direction > 0) ids.first() else ids.last()
    return ids[(index + (if (direction > 0) 1 else -1) + ids.size) % ids.size]
}

internal enum class PlaybackRepeatMode { Off, All, One }

internal fun nextRepeatMode(mode: PlaybackRepeatMode): PlaybackRepeatMode = when (mode) {
    PlaybackRepeatMode.Off -> PlaybackRepeatMode.All
    PlaybackRepeatMode.All -> PlaybackRepeatMode.One
    PlaybackRepeatMode.One -> PlaybackRepeatMode.Off
}

package com.lxzrvi.crescendo.data

/** Adjacent IDs wrap for an explicit next/previous gesture, including missing current IDs. */
internal fun adjacentPlaybackId(ids: List<String>, current: String?, direction: Int): String? {
    if (ids.isEmpty() || direction == 0) return null
    val index = ids.indexOf(current)
    if (index < 0) return if (direction > 0) ids.first() else ids.last()
    return ids[(index + (if (direction > 0) 1 else -1) + ids.size) % ids.size]
}

internal enum class PlaybackRepeatMode { Off, All, One }

/** Preview the actual automatic sequence, bounded to one cycle in repeat-all mode. */
internal fun upcomingPlaybackIds(
    order: List<String>, current: String?, queued: List<String>, forward: List<String>, repeat: PlaybackRepeatMode,
): List<String> {
    if (repeat == PlaybackRepeatMode.One) return listOfNotNull(current)
    // Consuming a queued item clears forward history in ForegroundPlayback.next().
    val pending = if (queued.isNotEmpty()) queued else forward
    val base = pending.lastOrNull() ?: current
    val index = order.indexOf(base)
    val tail = if (index < 0) order else order.drop(index + 1)
    val wrap = if (repeat == PlaybackRepeatMode.All && index >= 0) order.take(index + 1) else emptyList()
    return pending + tail + wrap
}

/** Which pending entries a tapped occurrence consumes, even when IDs repeat later. */
internal data class QueueSelection(
    val songId: String,
    val queuedToConsume: Int,
    val forwardToConsume: Int,
)

internal fun queueSelectionAt(
    order: List<String>, current: String?, queued: List<String>, forward: List<String>,
    repeat: PlaybackRepeatMode, index: Int,
): QueueSelection? {
    val selected = upcomingPlaybackIds(order, current, queued, forward, repeat).getOrNull(index) ?: return null
    if (repeat == PlaybackRepeatMode.One) return QueueSelection(selected, 0, 0)
    return if (queued.isNotEmpty()) {
        // Playing any explicit next-up item discards forward history.
        QueueSelection(selected, minOf(index + 1, queued.size), forward.size)
    } else {
        QueueSelection(selected, 0, minOf(index + 1, forward.size))
    }
}

internal fun nextRepeatMode(mode: PlaybackRepeatMode): PlaybackRepeatMode = when (mode) {
    PlaybackRepeatMode.Off -> PlaybackRepeatMode.All
    PlaybackRepeatMode.All -> PlaybackRepeatMode.One
    PlaybackRepeatMode.One -> PlaybackRepeatMode.Off
}

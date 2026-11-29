package com.lxzrvi.crescendo.ui.home

internal fun formatPlayerTime(milliseconds: Long): String {
    val seconds = milliseconds.coerceAtLeast(0L) / 1000
    val hours = seconds / 3600
    val minutes = (seconds / 60) % 60
    val remainder = (seconds % 60).toString().padStart(2, '0')
    return if (hours > 0) "$hours:${minutes.toString().padStart(2, '0')}:$remainder"
    else "${seconds / 60}:$remainder"
}

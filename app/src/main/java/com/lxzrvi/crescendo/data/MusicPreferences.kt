package com.lxzrvi.crescendo.data

import android.content.Context

/** Playback preferences are local to this device; they never modify the audio files. */
internal data class MusicPreferences(
    val skipSilence: Boolean = false,
    val pauseOnUnplug: Boolean = true,
    val hideShortSongs: Boolean = false,
    val haptics: Boolean = true,
    val onlineLyrics: Boolean = true,
)

internal class MusicPreferencesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("music_preferences", Context.MODE_PRIVATE)

    fun load(): MusicPreferences = MusicPreferences(
        skipSilence = prefs.getBoolean("skip_silence", false),
        pauseOnUnplug = prefs.getBoolean("pause_on_unplug", true),
        hideShortSongs = prefs.getBoolean("hide_short_songs", false),
        haptics = prefs.getBoolean("haptics", true),
        onlineLyrics = prefs.getBoolean("online_lyrics", true),
    )

    fun save(value: MusicPreferences) {
        prefs.edit().putBoolean("skip_silence", value.skipSilence)
            .putBoolean("pause_on_unplug", value.pauseOnUnplug)
            .putBoolean("hide_short_songs", value.hideShortSongs)
            .putBoolean("haptics", value.haptics)
            .putBoolean("online_lyrics", value.onlineLyrics).apply()
    }

    /** The playback service honors this absolute deadline while playing in the background. */
    fun sleepDeadline(): Long = prefs.getLong("sleep_deadline", 0L).coerceAtLeast(0L)
    fun setSleepDeadline(deadlineMs: Long) {
        prefs.edit().putLong("sleep_deadline", deadlineMs.coerceAtLeast(0L)).apply()
    }
}

/** Unknown duration must stay visible: providers don't always know it yet. */
internal fun isVisibleSongDuration(durationMs: Long, hideShortSongs: Boolean): Boolean =
    !hideShortSongs || durationMs <= 0L || durationMs >= 30_000L

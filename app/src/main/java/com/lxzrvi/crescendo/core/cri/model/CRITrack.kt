package com.lxzrvi.crescendo.core.cri.model

import com.lxzrvi.crescendo.data.Track

/** What the player needs to know about a song. [id] is the YouTube video id. */
data class CRITrack(
    val id: String,
    val title: String,
    val artist: String,
    val artworkUrl: String? = null,
    val album: String? = null,
    val durationSeconds: Int? = null,
    val explicit: Boolean = false,
)

fun Track.toCRI() = CRITrack(
    id = id,
    title = title,
    artist = artist,
    artworkUrl = thumbnail,
    album = album,
    durationSeconds = durationSeconds,
    explicit = explicit,
)

fun CRITrack.toTrack() = Track(
    id = id,
    title = title,
    artist = artist,
    album = album,
    thumbnail = artworkUrl,
    durationSeconds = durationSeconds,
    explicit = explicit,
)

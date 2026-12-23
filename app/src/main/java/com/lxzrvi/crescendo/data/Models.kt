package com.lxzrvi.crescendo.data

/** A playable song (YouTube video id). */
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val thumbnail: String? = null,
    val durationSeconds: Int? = null,
    val explicit: Boolean = false,
)

/** Anything shown as a card / row in the UI. */
sealed interface MediaCard {
    val id: String
    val title: String
    val subtitle: String
    val thumbnail: String?

    data class Song(val track: Track) : MediaCard {
        override val id get() = track.id
        override val title get() = track.title
        override val subtitle get() = track.artist
        override val thumbnail get() = track.thumbnail
    }

    data class Album(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        override val thumbnail: String?,
        val playlistId: String?,
    ) : MediaCard

    data class Playlist(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        override val thumbnail: String?,
    ) : MediaCard

    data class Artist(
        override val id: String,
        override val title: String,
        override val subtitle: String,
        override val thumbnail: String?,
    ) : MediaCard
}

/** A titled horizontal shelf ("Quick picks", "Listen again", ...). */
data class Shelf(
    val title: String,
    val items: List<MediaCard>,
)

/** Signed-in YouTube account (from the cookie session, not Firebase). */
data class YtAccount(
    val name: String,
    val email: String?,
    val handle: String?,
    val photoUrl: String?,
)

/** A resolved, directly playable audio stream. */
data class ResolvedStream(
    val url: String,
    val headers: Map<String, String>,
    val mimeType: String?,
    val expiresAtMillis: Long?,
    val contentLength: Long?,
    val chunked: Boolean,
    val chunkSize: Long,
)

/** Abstraction over the music backend so the UI never talks to InnerTube directly. */
interface MusicSource {
    suspend fun home(): List<Shelf>
    suspend fun search(query: String): List<MediaCard>
    suspend fun likedSongs(): List<Track>
    suspend fun history(): List<Track>
    suspend fun libraryPlaylists(): List<MediaCard>
    suspend fun playlistTracks(playlistId: String): List<Track>
    suspend fun albumTracks(browseId: String): List<Track>
    suspend fun radio(videoId: String): List<Track>
    suspend fun resolveStream(videoId: String): ResolvedStream
}

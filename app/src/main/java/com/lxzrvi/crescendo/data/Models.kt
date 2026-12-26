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

/** One page of the home feed; [next] is an opaque continuation token (null = no more). */
data class HomeFeed(
    val shelves: List<Shelf>,
    val next: Any? = null,
)

/** Everything the artist page shows. Anything YouTube does not send stays null / empty and is hidden. */
data class ArtistDetail(
    val name: String,
    val thumbnail: String?,
    val audience: String?,
    val bio: String?,
    val songs: List<Track>,
    /** Playlist holding all songs, behind the "All" button. */
    val allSongsId: String?,
    val latest: MediaCard.Album?,
    val albums: List<MediaCard>,
    val playlists: List<MediaCard>,
)

/** An album or playlist page. */
data class CollectionDetail(
    val title: String,
    val thumbnail: String?,
    val by: String,
    val meta: String,
    val about: String?,
    val tracks: List<Track>,
)

/** Abstraction over the music backend so the UI never talks to InnerTube directly. */
interface MusicSource {
    suspend fun home(): HomeFeed
    suspend fun moreHome(next: Any): HomeFeed
    /** Extra non-personal shelves (charts, trending) appended under the home feed. */
    suspend fun charts(): List<Shelf>
    /** Grouped results: Top results / Songs / Albums / Artists / Playlists. */
    suspend fun search(query: String): List<Shelf>
    suspend fun likedSongs(): List<Track>
    suspend fun history(): List<Track>
    suspend fun libraryPlaylists(): List<MediaCard>
    suspend fun libraryAlbums(): List<MediaCard>
    suspend fun libraryArtists(): List<MediaCard>
    suspend fun playlistTracks(playlistId: String): List<Track>
    suspend fun albumTracks(browseId: String): List<Track>
    suspend fun artist(browseId: String): ArtistDetail?
    suspend fun album(browseId: String): CollectionDetail?
    suspend fun playlist(playlistId: String): CollectionDetail?
    suspend fun radio(videoId: String): List<Track>
    suspend fun resolveStream(videoId: String): ResolvedStream
    /** Lyrics for a song (timed when YouTube has them). Null when none exist. */
    suspend fun lyrics(videoId: String): Lyrics?
}

data class LyricLine(val text: String, val startMs: Long? = null, val endMs: Long? = null, val words: List<LyricWord> = emptyList())
data class LyricWord(val text: String, val startMs: Long, val endMs: Long)

data class Lyrics(val lines: List<LyricLine>, val synced: Boolean)

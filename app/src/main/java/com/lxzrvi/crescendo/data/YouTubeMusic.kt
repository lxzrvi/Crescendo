package com.lxzrvi.crescendo.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.bodyAsTextLimited
import com.metrolist.innertubex.cipher.PlayerConfigRepository
import com.metrolist.innertubex.cipher.RemotePlayerConfigStore
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.ExtractedStream
import com.metrolist.innertubex.extraction.InnerTubeExtractor
import com.metrolist.innertubex.extraction.YtConfigParserImpl
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.innertubex.models.YouTubeLocale
import com.metrolist.innertubex.models.response.AccountMenuResponse
import com.metrolist.innertubex.pages.AlbumItem
import com.metrolist.innertubex.pages.ArtistItem
import com.metrolist.innertubex.pages.PlaylistItem
import com.metrolist.innertubex.pages.SearchFilter
import com.metrolist.innertubex.pages.SongItem
import com.metrolist.innertubex.pages.YTItem
import com.metrolist.innertubex.pages.PageContinuation
import com.metrolist.innertubex.pages.lyricsForVideo
import com.metrolist.innertubex.pages.moreQueue
import com.metrolist.innertubex.pages.syncedLyricsForVideo
import com.metrolist.innertubex.pages.Section
import com.metrolist.innertubex.pages.albumPage
import com.metrolist.innertubex.pages.artistPage
import com.metrolist.innertubex.pages.PlaylistPage
import com.metrolist.innertubex.pages.browsePage
import com.metrolist.innertubex.pages.charts
import com.metrolist.innertubex.pages.home
import com.metrolist.innertubex.pages.moreItems
import com.metrolist.innertubex.pages.moreSections
import com.metrolist.innertubex.pages.playlistPage
import com.metrolist.innertubex.pages.searchPage
import com.metrolist.innertubex.pages.watchQueue
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.Locale

/**
 * The single YouTube Music backend of the app (unofficial InnerTube API via innertubex – free).
 *
 * Two independent "logins" exist in Crescendo:
 *  • Firebase (Google / email) – the Crescendo account (profile, settings sync).
 *  • YouTube cookie session   – optional; captured by [com.lxzrvi.crescendo.auth.YouTubeConnectActivity].
 *    When present, home/library/liked songs/history are the user's *own* YouTube Music data.
 *
 * Google Sign-In through Firebase can NOT access YouTube data (no YouTube scope, and the YouTube Music
 * API is not public), which is why the cookie session is a separate "Connect YouTube Music" step.
 */
object YouTubeMusic : MusicSource {

    private const val TAG = "YouTubeMusic"
    private const val PREFS = "yt_session"
    private const val K_COOKIE = "cookie"
    private const val K_VISITOR = "visitor_data"
    private const val K_DATASYNC = "datasync_id"
    private const val K_NAME = "acc_name"
    private const val K_EMAIL = "acc_email"
    private const val K_HANDLE = "acc_handle"
    private const val K_PHOTO = "acc_photo"

    private lateinit var prefs: SharedPreferences
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /* innertubex sends signed-in requests through this client as it is, so it must know how to write JSON */
    val httpClient: HttpClient by lazy {
        HttpClient(OkHttp) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
    }

    val innerTube: InnerTube by lazy {
        InnerTube(httpClient = httpClient).also { tube ->
            val loc = Locale.getDefault()
            tube.locale = YouTubeLocale(
                gl = loc.country.ifBlank { "IN" },
                hl = loc.language.ifBlank { "en" },
            )
        }
    }

    private val extractor: InnerTubeExtractor by lazy {
        val configStore = RemotePlayerConfigStore(httpClient, PlayerConfigRepository.disabled())
        val cipher = YouTubeCipherService(httpClient, configStore)
        InnerTubeExtractor(
            configParser = YtConfigParserImpl(httpClient, innerTube, configStore, cipherService = cipher),
            cipherService = cipher,
            innerTube = innerTube,
        )
    }

    private val _account = MutableStateFlow<YtAccount?>(null)
    /** Non-null when a YouTube cookie session is connected. */
    val account: StateFlow<YtAccount?> = _account.asStateFlow()

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    val isConnected: Boolean get() = _connected.value

    /** Call once from Application / MainActivity. Restores a saved session. */
    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cookie = prefs.getString(K_COOKIE, null)
        if (!cookie.isNullOrBlank()) {
            applySession(cookie, prefs.getString(K_VISITOR, null), prefs.getString(K_DATASYNC, null))
            val name = prefs.getString(K_NAME, null)
            if (name != null) {
                _account.value = YtAccount(
                    name = name,
                    email = prefs.getString(K_EMAIL, null),
                    handle = prefs.getString(K_HANDLE, null),
                    photoUrl = prefs.getString(K_PHOTO, null),
                )
            }
            // Refresh the account card in the background.
            scope.launch { runCatching { refreshAccount() } }
        }
    }

    private fun applySession(cookie: String?, visitorData: String?, dataSyncId: String?) {
        /* brand accounts arrive as "pageId||gaiaId" and must also name the page in a header */
        val pageId = dataSyncId?.takeIf { it.contains("||") && !it.endsWith("||") }?.substringBefore("||")
        innerTube.replaceSession(
            cookie = cookie,
            visitorData = visitorData?.takeIf { it.isNotBlank() } ?: innerTube.visitorData,
            dataSyncId = cleanDataSyncId(dataSyncId),
            authUser = "0",
            useLoginForBrowse = !cookie.isNullOrBlank(),
            delegatedSessionId = pageId,
        )
        _connected.value = !cookie.isNullOrBlank() && innerTube.hasSapCookieAuth()
    }

    /**
     * The page config gives DATASYNC_ID as "gaiaId||" (personal) or "pageId||gaiaId" (brand account).
     * The API only accepts one id; sending the raw value makes every signed-in request come back empty.
     */
    private fun cleanDataSyncId(raw: String?): String? {
        val id = raw?.takeIf { it.isNotBlank() && it != "null" } ?: return null
        if (!id.contains("||")) return id
        return if (id.endsWith("||")) id.substringBefore("||") else id.substringAfter("||")
    }

    /** Store + activate a cookie session captured from the WebView login. Returns the account, or null if invalid. */
    suspend fun connect(cookie: String, visitorData: String?, dataSyncId: String?): YtAccount? {
        applySession(cookie, visitorData, dataSyncId)
        if (!_connected.value) {
            Log.w(TAG, "connect(): cookie has no SAPISID – not a signed-in session")
            disconnect()
            return null
        }
        prefs.edit()
            .putString(K_COOKIE, cookie)
            .putString(K_VISITOR, visitorData)
            .putString(K_DATASYNC, dataSyncId)
            .apply()
        return runCatching { refreshAccount() }.onFailure { Log.w(TAG, "account lookup failed", it) }.getOrNull()
    }

    fun disconnect() {
        innerTube.replaceSession(null, innerTube.visitorData, null, "0", false)
        _connected.value = false
        _account.value = null
        if (::prefs.isInitialized) prefs.edit().clear().apply()
    }

    private suspend fun refreshAccount(): YtAccount? = withContext(Dispatchers.IO) {
        val response = innerTube.accountMenu(YouTubeClient.WEB_REMIX)
        val body = response.bodyAsTextLimited(4 * 1024 * 1024)
        val parsed = json.decodeFromString(AccountMenuResponse.serializer(), body)
        val header = parsed.actions.firstNotNullOfOrNull { action ->
            val popup = action.openPopupAction?.popup
            popup?.multiPageMenuRenderer?.header?.activeAccountHeaderRenderer
                ?: popup?.popupContent?.multiPageMenuRenderer?.header?.activeAccountHeaderRenderer
        }
        val info = header?.toAccountInfo() ?: return@withContext null
        val acc = YtAccount(info.name, info.email, info.channelHandle, info.thumbnailUrl)
        _account.value = acc
        prefs.edit()
            .putString(K_NAME, acc.name)
            .putString(K_EMAIL, acc.email)
            .putString(K_HANDLE, acc.handle)
            .putString(K_PHOTO, acc.photoUrl)
            .apply()
        acc
    }

    // ------------------------------------------------------------------ MusicSource

    private fun List<Section>.toShelves(fallbackTitle: String = "For you"): List<Shelf> = mapNotNull { section ->
        val items = section.items.mapNotNull { it.toCard() }.distinctBy { it::class.simpleName + it.id }
        if (items.isEmpty()) null else Shelf(section.title ?: fallbackTitle, items)
    }

    override suspend fun home(): HomeFeed = withContext(Dispatchers.IO) {
        val page = innerTube.home()
        HomeFeed(page.sections.toShelves(), page.continuation)
    }

    override suspend fun moreHome(next: Any): HomeFeed = withContext(Dispatchers.IO) {
        val cont = next as? PageContinuation ?: return@withContext HomeFeed(emptyList())
        val page = innerTube.moreSections(cont, setLogin = isConnected)
        HomeFeed(page.sections.toShelves(), page.continuation)
    }

    override suspend fun charts(): List<Shelf> = withContext(Dispatchers.IO) {
        innerTube.charts().sections.toShelves("Charts").map { shelf ->
            if (shelf.title.startsWith("Top") || shelf.title.startsWith("Trending")) shelf
            else shelf.copy(title = "Charts • ${shelf.title}")
        }
    }

    override suspend fun search(query: String): List<Shelf> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        coroutineScope {
            /* what the words were probably meant to be: it catches spellings the song search misses */
            val guess = async {
                runCatching { completions(query) }.getOrDefault(emptyList())
                    .firstOrNull { SearchRank.clean(it) != SearchRank.clean(query) }
            }
            val again = async {
                val other = guess.await() ?: return@async emptyList<MediaCard>()
                listOf(SearchFilter.SONGS, SearchFilter.ARTISTS)
                    .map { filter -> async { find(other, filter) } }.awaitAll().flatten()
            }
            val filtered = listOf(
                "Songs" to SearchFilter.SONGS,
                "Artists" to SearchFilter.ARTISTS,
                "Albums" to SearchFilter.ALBUMS,
                "Playlists" to SearchFilter.COMMUNITY_PLAYLISTS,
                "Videos" to SearchFilter.VIDEOS,
            ).map { (title, filter) -> async { title to find(query, filter) } }.awaitAll()
            val extra = again.await()
            filtered.mapNotNull { (title, items) ->
                var all = items
                if (title == "Songs") {
                    val kept = (LocalStore.liked + LocalStore.history + Downloads.tracks + DeviceSongs.tracks)
                        .filter { SearchRank.score(query, it.title, it.artist) >= 2f }.distinctBy { it.id }.take(8)
                        .map { MediaCard.Song(it) }
                    all = kept + all + extra.filterIsInstance<MediaCard.Song>()
                }
                if (title == "Artists") all = all + extra.filterIsInstance<MediaCard.Artist>()
                val cleaned = SearchRank.sort(query, all.distinctBy { it.id }, { it.title }, { it.subtitle }).take(if (title == "Songs") 50 else 24)
                if (cleaned.isEmpty()) null else Shelf(title, cleaned)
            }
        }
    }

    private suspend fun find(query: String, filter: SearchFilter): List<MediaCard> =
        runCatching { innerTube.searchPage(query, filter).items.mapNotNull { it.toCard() } }.getOrDefault(emptyList())

    /** Music videos for these words, for the moving covers. */
    suspend fun videos(query: String): List<Track> =
        find(query, SearchFilter.VIDEOS).filterIsInstance<MediaCard.Song>().map { it.track }

    /** Just the artist behind a name. */
    suspend fun findArtist(name: String): MediaCard.Artist? = withContext(Dispatchers.IO) {
        runCatching {
            innerTube.searchPage(name, SearchFilter.ARTISTS).items.mapNotNull { it.toCard() }.filterIsInstance<MediaCard.Artist>().firstOrNull()
        }.getOrNull()
    }

    override suspend fun likedSongs(): List<Track> {
        val browsed = runCatching { libraryTracks("FEmusic_liked_videos") }
        browsed.getOrNull()?.takeIf { it.isNotEmpty() }?.let { return it }
        // "LM" is the Liked Music playlist – a second way in when the library tab comes back empty.
        val liked = if (isConnected) runCatching { playlistTracks("LM") }.getOrDefault(emptyList()) else emptyList()
        return liked.ifEmpty { browsed.getOrThrow() }
    }

    override suspend fun history(): List<Track> = libraryTracks("FEmusic_history", pages = 2)

    override suspend fun libraryPlaylists(): List<MediaCard> = libraryCards("FEmusic_liked_playlists")

    override suspend fun libraryAlbums(): List<MediaCard> = libraryCards("FEmusic_liked_albums")

    override suspend fun libraryArtists(): List<MediaCard> = libraryCards("FEmusic_library_corpus_track_artists")

    private suspend fun libraryCards(browseId: String): List<MediaCard> = withContext(Dispatchers.IO) {
        if (!isConnected) return@withContext emptyList()
        innerTube.browsePage(browseId, setLogin = true).sections
            .flatMap { it.items }
            .mapNotNull { it.toCard() }
            .filter { it !is MediaCard.Song }
            .distinctBy { it::class.simpleName + it.id }
    }

    /** Library song lists, following continuations so the whole list (up to [pages]) is available. */
    private suspend fun libraryTracks(browseId: String, pages: Int = 4): List<Track> = withContext(Dispatchers.IO) {
        if (!isConnected) return@withContext emptyList()
        val page = innerTube.browsePage(browseId, setLogin = true)
        val out = ArrayList<Track>()
        page.sections.forEach { sec -> sec.items.filterIsInstance<SongItem>().mapTo(out) { it.toTrack() } }
        var cont = page.sections.firstNotNullOfOrNull { it.continuation } ?: page.continuation
        var n = 1
        while (n < pages) {
            val c = cont ?: break
            val more = runCatching { innerTube.moreItems(c, setLogin = true) }.getOrNull() ?: break
            more.items.filterIsInstance<SongItem>().mapTo(out) { it.toTrack() }
            cont = more.continuation
            n++
        }
        out.distinctBy { it.id }
    }

    override suspend fun playlistTracks(playlistId: String): List<Track> = withContext(Dispatchers.IO) {
        val page = innerTube.playlistPage(playlistId, setLogin = isConnected) ?: return@withContext emptyList()
        allTracks(page)
    }

    private suspend fun allTracks(page: PlaylistPage): List<Track> {
        val out = ArrayList<Track>()
        page.items.items.filterIsInstance<SongItem>().mapTo(out) { it.toTrack() }
        var cont = page.items.continuation
        var n = 1
        while (n < 4) {
            val c = cont ?: break
            val more = runCatching { innerTube.moreItems(c, setLogin = isConnected) }.getOrNull() ?: break
            more.items.filterIsInstance<SongItem>().mapTo(out) { it.toTrack() }
            cont = more.continuation
            n++
        }
        return out.distinctBy { it.id }
    }

    override suspend fun artist(browseId: String): ArtistDetail? = withContext(Dispatchers.IO) {
        val page = innerTube.artistPage(browseId) ?: return@withContext null
        val songs = page.sections.firstOrNull { s -> s.items.any { it is SongItem } }
        val items = page.sections.flatMap { it.items }
        val releases = items.filterIsInstance<AlbumItem>().distinctBy { it.id }
        ArtistDetail(
            name = page.artist.title,
            thumbnail = page.artist.thumbnail,
            audience = page.subscriberCountText,
            bio = page.description,
            songs = songs?.items.orEmpty().filterIsInstance<SongItem>().map { it.toTrack() }.distinctBy { it.id },
            allSongsId = songs?.more?.id,
            latest = releases.filter { it.year != null }.maxByOrNull { it.year ?: 0 }?.toCard() as? MediaCard.Album,
            albums = releases.mapNotNull { it.toCard() },
            playlists = items.filterIsInstance<PlaylistItem>().distinctBy { it.id }.mapNotNull { it.toCard() },
        )
    }

    override suspend fun album(browseId: String): CollectionDetail? = withContext(Dispatchers.IO) {
        val page = innerTube.albumPage(browseId) ?: return@withContext null
        val cover = page.album.thumbnail
        CollectionDetail(
            title = page.album.title,
            thumbnail = cover,
            by = page.album.artists.joinToString(", ") { it.name },
            meta = listOfNotNull(page.type, page.album.year?.toString()).joinToString(" • "),
            about = page.description,
            tracks = page.songs.map { s -> s.toTrack().let { if (it.thumbnail == null) it.copy(thumbnail = cover) else it } }.distinctBy { it.id },
        )
    }

    override suspend fun playlist(playlistId: String): CollectionDetail? = withContext(Dispatchers.IO) {
        val page = innerTube.playlistPage(playlistId, setLogin = isConnected) ?: return@withContext null
        CollectionDetail(
            title = page.playlist.title,
            thumbnail = page.playlist.thumbnail,
            by = page.playlist.author?.name.orEmpty(),
            meta = page.countText ?: page.playlist.subtitle.orEmpty(),
            about = page.description,
            tracks = allTracks(page),
        )
    }

    override suspend fun albumTracks(browseId: String): List<Track> = withContext(Dispatchers.IO) {
        val page = innerTube.albumPage(browseId) ?: return@withContext emptyList()
        val cover = page.album.thumbnail
        page.songs.map { s -> s.toTrack().let { if (it.thumbnail == null) it.copy(thumbnail = cover) else it } }
    }

    /**
     * Radio for a song. YouTube only returns a real queue when asked for the song's auto-generated
     * radio playlist (`RDAMVM<videoId>`); with just a videoId the "next" panel holds the song alone.
     */
    override suspend fun radio(videoId: String): List<Track> = withContext(Dispatchers.IO) {
        val radioId = "RDAMVM$videoId"
        val queue = runCatching { innerTube.watchQueue(videoId = videoId, playlistId = radioId) }
            .recoverCatching { innerTube.watchQueue(videoId = videoId) }
            .getOrThrow()
        val tracks = ArrayList(queue.items.items.map { it.toTrack() })
        var next = queue.items.continuation
        var pages = 0
        while (tracks.size < 25 && next != null && pages < 2) {
            val more = runCatching { innerTube.moreQueue(next, playlistId = radioId) }.getOrNull() ?: break
            tracks += more.items.map { it.toTrack() }
            next = more.continuation
            pages++
        }
        tracks.distinctBy { it.id }
    }

    override suspend fun lyrics(videoId: String): Lyrics? = withContext(Dispatchers.IO) {
        val synced = runCatching { innerTube.syncedLyricsForVideo(videoId) }.getOrNull()
        val timed = synced?.lines.orEmpty().filter { it.text.isNotBlank() }
        if (timed.isNotEmpty()) {
            return@withContext Lyrics(timed.map { LyricLine(it.text.trim(), it.startMillis, it.endMillis) }, synced = true)
        }
        val plain = runCatching { innerTube.lyricsForVideo(videoId) }.getOrNull()?.text ?: return@withContext null
        val lines = plain.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) null else Lyrics(lines.map { LyricLine(it) }, synced = false)
    }

    // ------------------------------------------------------------------ streams

    private val streamCache = HashMap<String, ExtractedStream>()
    private val streamMutex = Mutex()

    override suspend fun resolveStream(videoId: String): ResolvedStream = withContext(Dispatchers.IO) {
        streamMutex.withLock {
            val now = System.currentTimeMillis()
            streamCache[videoId]?.let { cached ->
                val exp = cached.expiresAt?.toEpochMilliseconds()
                if (exp == null || exp - 60_000 > now) return@withLock cached.toResolved()
            }
            val hints = ContentHints(wantVideo = false).withStreamCapabilities(
                allowHls = false,          // ExoPlayer progressive source only
                allowSabr = false,         // SABR needs a custom transport – not wired yet
                allowBoundedRange = true,  // handled by RangeChunkingDataSource
                allowProgressive = true,
            )
            val stream = extractor.extract(videoId, hints = hints, audioQuality = AudioQuality.HIGH)
                ?: throw IllegalStateException("No playable stream for $videoId")
            streamCache[videoId] = stream
            stream.toResolved()
        }
    }

    private fun ExtractedStream.toResolved() = ResolvedStream(
        url = audioUrl,
        headers = headers,
        mimeType = mimeType,
        expiresAtMillis = expiresAt?.toEpochMilliseconds(),
        contentLength = contentLengthBytes,
        chunked = requireBoundedRange || useRangeChunks,
        chunkSize = rangeChunkSizeBytes.takeIf { it > 0 } ?: (10L * 1024 * 1024),
    )

    // ------------------------------------------------------------------ mapping

    private fun SongItem.toTrack() = Track(
        id = id,
        title = title,
        artist = artists.joinToString(", ") { it.name }.ifBlank { "Unknown artist" },
        album = album?.name,
        thumbnail = thumbnail,
        durationSeconds = durationSeconds,
        explicit = explicit,
    )

    private fun YTItem.toCard(): MediaCard? = when (this) {
        is SongItem -> MediaCard.Song(toTrack())
        is AlbumItem -> MediaCard.Album(
            id = id,
            title = title,
            subtitle = listOfNotNull(artists.joinToString(", ") { it.name }.ifBlank { null }, year?.toString())
                .joinToString(" • ").ifBlank { "Album" },
            thumbnail = thumbnail,
            playlistId = playlistId,
        )
        is PlaylistItem -> MediaCard.Playlist(
            id = id,
            title = title,
            subtitle = author?.name ?: subtitle ?: "Playlist",
            thumbnail = thumbnail,
        )
        is ArtistItem -> MediaCard.Artist(
            id = id,
            title = title,
            subtitle = subtitle ?: "Artist",
            thumbnail = thumbnail,
        )
        else -> null
    }
}

package com.lxzrvi.crescendo.ui.music

import com.lxzrvi.crescendo.data.DeviceSongs
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lxzrvi.crescendo.data.ArtistDetail
import com.lxzrvi.crescendo.data.CollectionDetail
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.ui.detail.DetailEntry
import com.lxzrvi.crescendo.ui.detail.FlyOrigin
import com.lxzrvi.crescendo.data.MusicSource
import com.lxzrvi.crescendo.data.Shelf
import com.lxzrvi.crescendo.data.Favorites
import com.lxzrvi.crescendo.data.Downloads
import com.lxzrvi.crescendo.data.LocalStore
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.data.YouTubeMusic
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager as PlayerController
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

class MusicViewModel(
    private val source: MusicSource = YouTubeMusic,
) : ViewModel() {

    data class HomeState(
        val loading: Boolean = true,
        /** True while continuation pages / charts are still being appended. */
        val loadingMore: Boolean = false,
        val shelves: List<Shelf> = emptyList(),
        val error: String? = null,
    )

    data class LibraryState(
        val loading: Boolean = false,
        val liked: List<Track> = emptyList(),
        val history: List<Track> = emptyList(),
        val playlists: List<MediaCard> = emptyList(),
        val albums: List<MediaCard> = emptyList(),
        val artists: List<MediaCard> = emptyList(),
        val error: String? = null,
    ) {
        val isEmpty: Boolean
            get() = liked.isEmpty() && history.isEmpty() && playlists.isEmpty() && albums.isEmpty() && artists.isEmpty()
    }

    data class SearchState(
        val query: String = "",
        val loading: Boolean = false,
        val groups: List<Shelf> = emptyList(),
        val error: String? = null,
    ) {
        val resultCount: Int get() = groups.sumOf { it.items.size }
    }

    private val _home = MutableStateFlow(HomeState())
    val home: StateFlow<HomeState> = _home.asStateFlow()

    private val _library = MutableStateFlow(LibraryState())
    val library: StateFlow<LibraryState> = _library.asStateFlow()

    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

    /** Open artist / album / playlist pages, oldest first. */
    private val _pages = MutableStateFlow<List<DetailEntry>>(emptyList())
    val pages: StateFlow<List<DetailEntry>> = _pages.asStateFlow()
    private var pageKey = 0

    val account = YouTubeMusic.account
    val connected = YouTubeMusic.connected
    val player = PlayerController.state

    private val queryFlow = MutableStateFlow("")
    private var searchJob: Job? = null
    private var libraryLoadedFor: Boolean? = null

    init {
        refreshHome()
        viewModelScope.launch {
            // Re-load personalised content whenever the YouTube session connects / disconnects.
            YouTubeMusic.connected.drop(1).distinctUntilChanged().collect {
                refreshHome()
                refreshLibrary(force = true)
            }
        }
        @OptIn(FlowPreview::class)
        viewModelScope.launch {
            queryFlow.debounce(350).distinctUntilChanged().collectLatest { q -> runSearch(q) }
        }
    }

    private var homeJob: Job? = null

    /** First page paints immediately; continuation pages + charts stream in underneath (up to ~25 shelves). */
    fun refreshHome() {
        homeJob?.cancel()
        homeJob = viewModelScope.launch {
            _home.value = _home.value.copy(loading = true, error = null)
            val first = runCatching { source.home() }.getOrElse {
                _home.value = _home.value.copy(loading = false, error = com.lxzrvi.crescendo.data.plain(it, "Couldn't load"))
                return@launch
            }
            val shelves = ArrayList(first.shelves)
            _home.value = HomeState(loading = false, loadingMore = true, shelves = shelves.toList())

            var next = first.next
            var pages = 1
            while (pages < MAX_HOME_PAGES) {
                val token = next ?: break
                val more = runCatching { source.moreHome(token) }.getOrNull() ?: break
                shelves += more.shelves.filter { m -> shelves.none { it.title == m.title } }
                _home.value = _home.value.copy(shelves = shelves.toList())
                next = more.next
                pages++
            }
            runCatching { source.charts() }.onSuccess { charts ->
                shelves += charts.filter { c -> shelves.none { it.title == c.title } }
                _home.value = _home.value.copy(shelves = shelves.toList())
            }
            _home.value = _home.value.copy(loadingMore = false)
        }
    }

    fun refreshLibrary(force: Boolean = false) {
        val isConnected = YouTubeMusic.isConnected
        if (!force && libraryLoadedFor == isConnected && !_library.value.loading) return
        libraryLoadedFor = isConnected
        if (!isConnected) {
            _library.value = LibraryState()
            return
        }
        viewModelScope.launch {
            _library.value = _library.value.copy(loading = true, error = null)
            val liked = async { runCatching { source.likedSongs() } }
            val history = async { runCatching { source.history() } }
            val playlists = async { runCatching { source.libraryPlaylists() } }
            val albums = async { runCatching { source.libraryAlbums() } }
            val artists = async { runCatching { source.libraryArtists() } }
            val results = listOf(liked, history, playlists, albums, artists).awaitAll()
            val firstError = results.firstNotNullOfOrNull { it.exceptionOrNull() }
            _library.value = LibraryState(
                loading = false,
                liked = liked.await().getOrDefault(emptyList()),
                history = history.await().getOrDefault(emptyList()),
                playlists = playlists.await().getOrDefault(emptyList()),
                albums = albums.await().getOrDefault(emptyList()),
                artists = artists.await().getOrDefault(emptyList()),
                error = firstError?.message,
            )
            Favorites.syncRemote(_library.value.liked)
        }
    }

    fun onQuery(q: String) {
        _search.value = _search.value.copy(query = q)
        queryFlow.value = q.trim()
    }

    private suspend fun runSearch(q: String) {
        if (q.isBlank()) {
            _search.value = _search.value.copy(loading = false, groups = emptyList(), error = null)
            return
        }
        _search.value = _search.value.copy(loading = true, error = null)
        runCatching { source.search(q) }
            .onSuccess { _search.value = _search.value.copy(loading = false, groups = it) }
            .onFailure { _search.value = _search.value.copy(loading = false, error = com.lxzrvi.crescendo.data.plain(it, "Search failed")) }
    }

    /** Tap on any card: songs start radio, everything else opens its page (growing out of the tapped cover). */
    fun open(card: MediaCard) {
        if (card is MediaCard.Song) {
            playSong(card.track)
            return
        }
        val top = _pages.value.lastOrNull()
        if (top != null && top.card.id == card.id) return
        _pages.value = (_pages.value + DetailEntry(pageKey++, card, FlyOrigin.take())).takeLast(MAX_PAGES)
    }

    fun closePage(key: Int) {
        _pages.value = _pages.value.filterNot { it.key == key }
    }

    fun closePages() {
        _pages.value = emptyList()
    }

    suspend fun artistDetail(card: MediaCard): ArtistDetail? = source.artist(card.id)

    suspend fun collectionDetail(card: MediaCard): CollectionDetail? = when {
        card.id.startsWith("local:") -> localDetail(card)
        card is MediaCard.Album -> source.album(card.id)
        else -> source.playlist(card.id)
    }

    /** Lists kept on this phone; liked and history also carry the account's. */
    private fun localDetail(card: MediaCard): CollectionDetail {
        val tracks = when (card.id) {
            LocalStore.LIKED -> (LocalStore.liked + library.value.liked).distinctBy { it.id }
            LocalStore.HISTORY -> (LocalStore.history + library.value.history).distinctBy { it.id }
            LocalStore.DOWNLOADS -> Downloads.tracks
            "local:device" -> DeviceSongs.tracks
            else -> LocalStore.playlist(card.id)?.tracks.orEmpty()
        }
        val name = LocalStore.playlist(card.id)?.name ?: card.title
        return CollectionDetail(name, tracks.firstOrNull()?.thumbnail, "", "", null, tracks)
    }

    fun openArtist(name: String) {
        viewModelScope.launch {
            val found = runCatching { source.search(name) }.getOrNull()
                ?.flatMap { it.items }?.filterIsInstance<MediaCard.Artist>().orEmpty()
            /* the one with exactly this name, not merely the first that came back */
            val artist = found.firstOrNull { it.title.equals(name, ignoreCase = true) } ?: found.firstOrNull()
            if (artist == null) _toast.value = "Couldn't find $name"
            else {
                FlyOrigin.set(null)
                open(artist)
            }
        }
    }

    suspend fun songsOf(playlistId: String): List<Track> = source.playlistTracks(playlistId)

    suspend fun searchSongs(query: String): List<Track> =
        source.search(query).flatMap { it.items }.filterIsInstance<MediaCard.Song>().map { it.track }.distinctBy { it.id }

    fun playSong(track: Track, context: List<Track> = emptyList()) {
        val idx = context.indexOfFirst { it.id == track.id }
        if (idx >= 0) {
            PlayerController.play(context, idx)
            return
        }
        PlayerController.play(listOf(track), 0)
        viewModelScope.launch {
            var more = runCatching { source.radio(track.id) }.getOrElse { emptyList() }.filter { it.id != track.id }
            if (more.isEmpty()) {
                // Radio unavailable – fall back to more songs by the same artist so Next always works.
                more = runCatching { source.search(track.artist.ifBlank { track.title }) }.getOrElse { emptyList() }
                    .flatMap { it.items }.filterIsInstance<MediaCard.Song>().map { it.track }
                    .filter { it.id != track.id }.distinctBy { it.id }
            }
            if (more.isEmpty()) _toast.value = "Couldn't build a queue for this song"
            else PlayerController.enqueue(more)
        }
    }

    fun playAll(tracks: List<Track>, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        PlayerController.play(if (shuffle) tracks.shuffled() else tracks, 0)
    }

    fun disconnectYouTube() {
        YouTubeMusic.disconnect()
        _toast.value = "YouTube Music disconnected"
    }

    fun consumeToast() {
        _toast.value = null
    }

    private companion object {
        const val MAX_HOME_PAGES = 6
        const val MAX_PAGES = 6
    }
}

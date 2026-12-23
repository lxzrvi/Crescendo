package com.lxzrvi.crescendo.ui.music

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.data.MusicSource
import com.lxzrvi.crescendo.data.Shelf
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.data.YouTubeMusic
import com.lxzrvi.crescendo.player.PlayerController
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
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
        val shelves: List<Shelf> = emptyList(),
        val error: String? = null,
    )

    data class LibraryState(
        val loading: Boolean = false,
        val liked: List<Track> = emptyList(),
        val history: List<Track> = emptyList(),
        val playlists: List<MediaCard> = emptyList(),
        val error: String? = null,
    )

    data class SearchState(
        val query: String = "",
        val loading: Boolean = false,
        val results: List<MediaCard> = emptyList(),
        val error: String? = null,
    )

    private val _home = MutableStateFlow(HomeState())
    val home: StateFlow<HomeState> = _home.asStateFlow()

    private val _library = MutableStateFlow(LibraryState())
    val library: StateFlow<LibraryState> = _library.asStateFlow()

    private val _search = MutableStateFlow(SearchState())
    val search: StateFlow<SearchState> = _search.asStateFlow()

    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()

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

    fun refreshHome() {
        viewModelScope.launch {
            _home.value = _home.value.copy(loading = true, error = null)
            runCatching { source.home() }
                .onSuccess { _home.value = HomeState(loading = false, shelves = it) }
                .onFailure { _home.value = _home.value.copy(loading = false, error = it.message ?: "Couldn't load") }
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
            val liked = runCatching { source.likedSongs() }
            val history = runCatching { source.history() }
            val playlists = runCatching { source.libraryPlaylists() }
            val firstError = listOf(liked, history, playlists).firstNotNullOfOrNull { it.exceptionOrNull() }
            _library.value = LibraryState(
                loading = false,
                liked = liked.getOrDefault(emptyList()),
                history = history.getOrDefault(emptyList()),
                playlists = playlists.getOrDefault(emptyList()),
                error = firstError?.message,
            )
        }
    }

    fun onQuery(q: String) {
        _search.value = _search.value.copy(query = q)
        queryFlow.value = q.trim()
    }

    private suspend fun runSearch(q: String) {
        if (q.isBlank()) {
            _search.value = _search.value.copy(loading = false, results = emptyList(), error = null)
            return
        }
        _search.value = _search.value.copy(loading = true, error = null)
        runCatching { source.search(q) }
            .onSuccess { _search.value = _search.value.copy(loading = false, results = it) }
            .onFailure { _search.value = _search.value.copy(loading = false, error = it.message ?: "Search failed") }
    }

    /** Tap on any card: songs start radio, collections play from the top. */
    fun open(card: MediaCard) {
        when (card) {
            is MediaCard.Song -> playSong(card.track)
            is MediaCard.Album -> playCollection("Album") { source.albumTracks(card.id) }
            is MediaCard.Playlist -> playCollection("Playlist") { source.playlistTracks(card.id) }
            is MediaCard.Artist -> playCollection(card.title) {
                source.search(card.title).filterIsInstance<MediaCard.Song>().map { it.track }
            }
        }
    }

    fun playSong(track: Track, context: List<Track> = emptyList()) {
        val idx = context.indexOfFirst { it.id == track.id }
        if (idx >= 0) {
            PlayerController.play(context, idx)
            return
        }
        PlayerController.play(listOf(track), 0)
        viewModelScope.launch {
            runCatching { source.radio(track.id) }
                .onSuccess { radio -> PlayerController.enqueue(radio.filter { it.id != track.id }) }
        }
    }

    fun playAll(tracks: List<Track>, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        PlayerController.play(if (shuffle) tracks.shuffled() else tracks, 0)
    }

    private fun playCollection(label: String, load: suspend () -> List<Track>) {
        viewModelScope.launch {
            runCatching { load() }
                .onSuccess { tracks ->
                    if (tracks.isEmpty()) _toast.value = "$label has no playable songs"
                    else PlayerController.play(tracks, 0)
                }
                .onFailure { _toast.value = it.message ?: "Couldn't open $label" }
        }
    }

    fun disconnectYouTube() {
        YouTubeMusic.disconnect()
        _toast.value = "YouTube Music disconnected"
    }

    fun consumeToast() {
        _toast.value = null
    }
}

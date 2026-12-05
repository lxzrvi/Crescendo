@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
)

package com.lxzrvi.crescendo.ui.home

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.data.AlbumArtworkLoader
import com.lxzrvi.crescendo.data.ForegroundPlayback
import com.lxzrvi.crescendo.data.ListeningHistory
import com.lxzrvi.crescendo.data.LyricsRepository
import com.lxzrvi.crescendo.data.MusicLibraryState
import com.lxzrvi.crescendo.data.MusicPreferencesStore
import com.lxzrvi.crescendo.data.PlaybackService
import com.lxzrvi.crescendo.data.PlaylistController
import com.lxzrvi.crescendo.data.PlaylistStore
import com.lxzrvi.crescendo.data.Song
import com.lxzrvi.crescendo.data.isVisibleSongDuration
import com.lxzrvi.crescendo.data.rememberMusicLibrary
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeSourceSelection
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.random.Random

internal const val PAGE_SOURCE_KEY = "page"
private const val PLAYER_SOURCE_KEY = "now-playing"

/** A fresh order per process, stable across lifecycle resumes and activity recreations. */
private object HomeRecommendationSession {
    val seed: Long = Random.nextLong()
}

internal enum class Destination(val label: String, @param:DrawableRes val icon: Int) {
    Home("Home", R.drawable.ic_nav_home),
    Liked("Liked", R.drawable.ic_heart_filled),
    Playlist("Playlist", R.drawable.ic_nav_playlist),
    Library("Library", R.drawable.ic_nav_library),
    Settings("Settings", R.drawable.ic_nav_settings),
    Search("Search", R.drawable.ic_nav_search),
}

/** The activity supplies the same live design theme used during setup. */
@Composable
internal fun HomeScreen(
    appearance: NavigationAppearance,
    onAppearanceChange: (NavigationAppearance) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val light = MaterialTheme.colorScheme.background.luminance() >= 0.5f
    SideEffect {
        (context as? Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = light
                isAppearanceLightNavigationBars = light
            }
        }
    }
    val connection = rememberServicePlayback()
    val playback = connection.playback
    when {
        playback != null -> HomeScreenContent(appearance, onAppearanceChange, playback, modifier)
        connection.failed -> PlaybackConnectionError(connection.retry)
        else -> StartupLoadingScreen()
    }
}

/** Local-library pages beneath the fixed swipe tabs and above the independent player dock. */
@Composable
private fun HomeScreenContent(
    appearance: NavigationAppearance,
    onAppearanceChange: (NavigationAppearance) -> Unit,
    playback: ForegroundPlayback,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val imeVisible = WindowInsets.isImeVisible
    var destination by rememberSaveable { mutableStateOf(Destination.Home) }
    var previousTab by rememberSaveable { mutableStateOf(Destination.Home) }
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Search used to be a separate destination. Restore it as an inline
        // filter on the last valid tab instead of reopening a standalone page.
        if (destination == Destination.Search) {
            destination = previousTab.takeIf { it in appTabDestinations } ?: Destination.Home
            searching = true
        }
        if (destination !in appTabDestinations && destination != Destination.Settings) destination = Destination.Home
        if (previousTab !in appTabDestinations) previousTab = Destination.Home
    }
    var libraryCategory by rememberSaveable { mutableStateOf<CollectionKind?>(null) }
    var playlistId by rememberSaveable { mutableStateOf<String?>(null) }
    var showProfile by rememberSaveable { mutableStateOf(false) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var playerMode by rememberSaveable { mutableStateOf(PlayerMode.Player) }
    var allSongsMenu by remember { mutableStateOf<AllSongsMenu?>(null) }
    val songOptions = remember { SongOptionsController() }
    val songActions = remember { SongActionsController() }
    val profilePrefs = remember(context) { context.getSharedPreferences("profile", android.content.Context.MODE_PRIVATE) }
    var profileName by remember(profilePrefs) {
        mutableStateOf(profilePrefs.getString("name", "Listener")?.trim().orEmpty().ifBlank { "Listener" })
    }
    var profilePhotoVersion by remember(profilePrefs) {
        mutableLongStateOf(profilePrefs.getLong("photo_version", 0L))
    }
    fun updateProfileName(name: String) {
        profileName = name.trim().take(28).ifBlank { "Listener" }
        profilePrefs.edit().putString("name", profileName).apply()
    }
    val musicStore = remember(context) { MusicPreferencesStore(context) }
    var musicPreferences by remember(musicStore) { mutableStateOf(musicStore.load()) }
    val playlistController = remember(context) { PlaylistController(PlaylistStore(context)) }
    val playlistDialogs = remember { PlaylistDialogsState() }
    val libraryScan = rememberMusicLibrary()
    val rawLibrary = libraryScan.state
    val library = remember(rawLibrary, musicPreferences.hideShortSongs) {
        if (rawLibrary is MusicLibraryState.Ready) MusicLibraryState.Ready(rawLibrary.songs.filter {
            isVisibleSongDuration(it.durationMs, musicPreferences.hideShortSongs)
        }) else rawLibrary
    }
    val artwork = remember(context) { AlbumArtworkLoader(context) }
    val lyrics = remember(context) { LyricsRepository(context) }
    val history = remember(context) { ListeningHistory(context) }
    var playCounts by remember(history) { mutableStateOf(history.counts()) }
    var recentTimes by remember(history) { mutableStateOf(history.recentTimes()) }
    var liked by remember(history) { mutableStateOf(history.liked()) }
    LaunchedEffect(playback, playback.historyRevision) {
        playCounts = history.counts()
        recentTimes = history.recentTimes()
    }
    val currentSong = playback.currentSong
    val sheetScope = rememberCoroutineScope()
    var sheetProgress by remember { mutableFloatStateOf(if (showNowPlaying) 1f else 0f) }
    var sheetBackProgress by remember { mutableFloatStateOf(0f) }
    var detailBackProgress by remember { mutableFloatStateOf(0f) }
    var sheetHeightPx by remember { mutableIntStateOf(1) }
    var sheetJob by remember { mutableStateOf<Job?>(null) }
    var sheetBackJob by remember { mutableStateOf<Job?>(null) }
    var detailBackJob by remember { mutableStateOf<Job?>(null) }

    fun beginSheetDrag() {
        sheetJob?.cancel()
        sheetBackJob?.cancel()
        sheetBackProgress = 0f
    }
    fun dragSheetBy(upwardPixels: Float) {
        sheetProgress = sheetProgressAfterDrag(sheetProgress, upwardPixels, sheetHeightPx)
    }
    fun dragSheetFromMini(upwardPixels: Float) {
        sheetProgress = sheetProgressAfterDrag(sheetProgress, upwardPixels, miniSheetDragRange(sheetHeightPx))
    }
    fun restoreSheetBackPreview() {
        sheetBackJob?.cancel()
        sheetBackJob = sheetScope.launch {
            Animatable(sheetBackProgress).animateTo(0f, spring(dampingRatio = 1f, stiffness = 350f)) {
                sheetBackProgress = value.coerceIn(0f, 1f)
            }
        }
    }
    fun settleSheet(open: Boolean) {
        val targetOpen = open && currentSong != null
        showNowPlaying = targetOpen
        sheetJob?.cancel()
        sheetJob = sheetScope.launch {
            Animatable(sheetProgress).animateTo(if (targetOpen) 1f else 0f,
                spring(dampingRatio = 0.92f, stiffness = 300f)) { sheetProgress = value.coerceIn(0f, 1f) }
            if (!targetOpen) { playerMode = PlayerMode.Player; detailBackProgress = 0f }
        }
    }
    val playerSurfaceVisible = currentSong != null && (showNowPlaying || sheetProgress > 0.001f)

    LaunchedEffect(playback, musicPreferences.skipSilence, musicPreferences.pauseOnUnplug) {
        playback.applyPreferences(musicPreferences)
    }
    // Keep fast playback ticks out of the page and navigation composition;
    // only the mini-player's progress drawing reads this state.
    val progress = produceState(0f, currentSong?.id, playback.isPlaying) {
        if (currentSong == null) value = 0f else while (true) {
            value = playback.progressFraction()
            delay(if (playback.isPlaying) 350 else 1_000)
        }
    }

    // The branded loader is a one-time introduction, not a resume screen.
    // Persist completion across cold starts and retain it through activity recreation.
    val startupPrefs = remember(context) { context.getSharedPreferences("startup", android.content.Context.MODE_PRIVATE) }
    val startedAt = rememberSaveable { SystemClock.elapsedRealtime() }
    var startupCycle by remember { mutableIntStateOf(0) }
    var startupReady by rememberSaveable { mutableStateOf(startupPrefs.getBoolean("animation_shown", false)) }
    fun finishStartup() {
        startupReady = true
        startupPrefs.edit().putBoolean("animation_shown", true).apply()
    }
    LaunchedEffect(Unit) {
        if (!startupReady) startupPrefs.edit().putBoolean("animation_shown", true).apply()
    }
    // Refresh the greeting on foreground resumes; seed recommendations once per process.
    val sessionSeed = remember(startupCycle) { Random.nextLong() }
    val recommendationSeed = HomeRecommendationSession.seed
    val sessionSongs = (library as? MusicLibraryState.Ready)?.songs.orEmpty()
    LaunchedEffect(library) {
        if (library is MusicLibraryState.Ready) playback.updateLibrary(library.songs)
    }
    LaunchedEffect(currentSong?.id) {
        if (currentSong == null && (showNowPlaying || sheetProgress > 0f)) settleSheet(false)
    }
    LaunchedEffect(destination) {
        if (destination != Destination.Home) allSongsMenu = null
    }
    val recommendationOrders by produceState(
        emptyList<Song>() to emptyList<Song>(),
        sessionSongs,
        recommendationSeed,
    ) {
        value = withContext(Dispatchers.Default) {
            stableRecommendationOrder(sessionSongs, recommendationSeed, 0x2A31L) { it.id }.take(HERO_MAX_CARDS) to
                stableRecommendationOrder(sessionSongs, recommendationSeed, 0x5DEECE66DL) { it.id }
        }
    }
    val featuredSongs = recommendationOrders.first
    val quickSongs = recommendationOrders.second
    // Avoid leaving the branded screen up forever if a device's media provider hangs.
    LaunchedEffect(startupCycle) {
        if (!startupReady) {
            delay(5_000)
            finishStartup()
        }
    }
    LaunchedEffect(library, startupCycle) {
        if (!startupReady && library !is MusicLibraryState.Loading) {
            if (library is MusicLibraryState.Ready) {
                val firstCovers = featuredSongs.take(6)
                withTimeoutOrNull(2_500) {
                    coroutineScope {
                        firstCovers.map { song -> async {
                            artwork.load(song, 512)?.let { artwork.edgePalette(song, it) }
                        } }.awaitAll()
                    }
                }
            }
            val remaining = 1_800L - (SystemClock.elapsedRealtime() - startedAt)
            if (remaining > 0) delay(remaining)
            finishStartup()
        }
    }

    // A resumed activity refreshes the greeting/hero session without changing
    // the process-scoped recommendation order or pausing playback.
    DisposableEffect(lifecycle) {
        var wasStopped = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    wasStopped = true
                }
                Lifecycle.Event.ON_RESUME -> if (wasStopped) {
                    // Refresh the greeting without replaying the loader or reshuffling picks.
                    startupCycle++
                    wasStopped = false
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val hazeState = rememberHazeState()
    val pageInput = remember(hazeState) {
        HazeInput.Sources(state = hazeState, selection = HazeSourceSelection.All.where { it.key == PAGE_SOURCE_KEY })
    }
    val optionsInput = remember(hazeState, playerSurfaceVisible) {
        val key = if (playerSurfaceVisible) PLAYER_SOURCE_KEY else PAGE_SOURCE_KEY
        HazeInput.Sources(state = hazeState, selection = HazeSourceSelection.All.where { it.key == key })
    }
    val wallpaperHaze = rememberHazeState()
    val wallpaperInput = remember(wallpaperHaze) {
        HazeInput.Sources(state = wallpaperHaze, selection = HazeSourceSelection.All.where { it.key == "wallpaper" })
    }
    val pageBackdrop = rememberPrismalGlassLayer()
    val wallpaperBackdrop = rememberPrismalGlassLayer()
    val settingsBackdrop = rememberPrismalGlassLayer()
    val homeState = rememberLazyListState()
    val restoredTab = if (destination == Destination.Search) previousTab else destination
    val mainPagerState = rememberPagerState(
        initialPage = appTabDestinations.indexOf(restoredTab).coerceAtLeast(0),
        pageCount = { appTabDestinations.size },
    )
    val quickState = rememberPagerState(pageCount = { QUICK_PICK_PAGES })
    val likedState = rememberLazyListState()
    val playlistState = rememberLazyListState()
    val playlistDetailState = rememberLazyListState()
    val libraryState = rememberLazyListState()
    val libraryDetailState = rememberLazyListState()
    val settingsState = rememberLazyListState()
    val searchState = rememberLazyListState()
    val homeSearchState = rememberLazyListState()
    val likedSearchState = rememberLazyListState()
    val playlistSearchState = rememberLazyListState()
    val librarySearchState = rememberLazyListState()
    fun stateFor(page: Destination): LazyListState = when (page) {
        Destination.Home -> homeState
        Destination.Liked -> likedState
        Destination.Playlist -> if (playlistId == null) playlistState else playlistDetailState
        Destination.Library -> if (libraryCategory == null) libraryState else libraryDetailState
        Destination.Settings -> settingsState
        Destination.Search -> searchState
    }
    fun stateForTab(page: Destination): LazyListState = when (page) {
        Destination.Home -> homeState
        Destination.Liked -> likedState
        Destination.Playlist -> if (playlistId == null) playlistState else playlistDetailState
        Destination.Library -> if (libraryCategory == null) libraryState else libraryDetailState
        Destination.Settings, Destination.Search -> searchState
    }
    fun searchResultsStateFor(page: Destination): LazyListState = when (page) {
        Destination.Home -> homeSearchState
        Destination.Liked -> likedSearchState
        Destination.Playlist -> playlistSearchState
        Destination.Library -> librarySearchState
        Destination.Settings, Destination.Search -> searchState
    }
    LaunchedEffect(mainPagerState) {
        snapshotFlow { mainPagerState.settledPage }.distinctUntilChanged().collect { index ->
            val tab = appTabDestinations.getOrNull(index) ?: return@collect
            if (destination != Destination.Settings) {
                if (tab != destination) stateForTab(tab).scrollToItem(0)
                destination = tab
                previousTab = tab
            }
        }
    }
    LaunchedEffect(query, destination, playlistId) {
        if (destination in appTabDestinations) searchResultsStateFor(destination).scrollToItem(0)
        else searchState.scrollToItem(0)
    }
    val density = LocalDensity.current
    val statusStrength = remember(destination, homeState) {
        derivedStateOf {
            statusScrollStrength(destination == Destination.Home, homeState.firstVisibleItemIndex,
                homeState.firstVisibleItemScrollOffset)
        }
    }
    val headerTravelPx = with(density) { 64.dp.toPx() }
    val headerScrollState = stateFor(destination)
    val headerCollapseAnimation = remember { Animatable(0f) }
    fun currentHeaderCollapseTarget(): Float {
        if (searching || destination == Destination.Settings) return 0f
        val scrollPx = if (headerScrollState.firstVisibleItemIndex > 0) headerTravelPx
            else headerScrollState.firstVisibleItemScrollOffset.toFloat()
        return scrollPx.coerceIn(0f, headerTravelPx)
    }
    // Keep the tabs at their current viewport position during a destination change,
    // then ease to the new page's saved scroll position instead of snapping.
    LaunchedEffect(destination, headerScrollState, headerTravelPx) {
        headerCollapseAnimation.animateTo(
            currentHeaderCollapseTarget(),
            animationSpec = tween(240, easing = FastOutSlowInEasing),
        )
    }
    // While the active page is being dragged, follow its scroll directly rather than
    // easing behind the finger. Reading the value in graphicsLayer avoids whole-screen
    // recomposition for every scroll frame.
    LaunchedEffect(destination, headerScrollState, headerTravelPx) {
        snapshotFlow { headerScrollState.isScrollInProgress to currentHeaderCollapseTarget() }
            .distinctUntilChanged()
            .collect { (scrolling, target) ->
                if (scrolling && !searching) headerCollapseAnimation.snapTo(target)
            }
    }
    LaunchedEffect(destination, headerScrollState) {
        snapshotFlow { headerScrollState.isScrollInProgress }
            .distinctUntilChanged().collect { if (it) showProfile = false }
    }
    val homeReveal by animateFloatAsState(
        targetValue = if (startupReady) 1f else 0f,
        animationSpec = tween(if (startupReady) 720 else 240, easing = FastOutSlowInEasing),
        label = "startupHomeReveal",
    )

    fun selectTab(tab: Destination) {
        val index = appTabDestinations.indexOf(tab)
        if (index < 0) return
        if (imeVisible) { keyboard?.hide(); focusManager.clearFocus(force = true) }
        searching = false
        query = ""
        showProfile = false
        sheetScope.launch {
            // Each tab begins at its own top so the shared header can ease back
            // down consistently instead of restoring a half-collapsed position.
            stateForTab(tab).scrollToItem(0)
            previousTab = tab
            destination = tab
            mainPagerState.animateScrollToPage(index)
        }
    }
    fun openSettings() {
        if (imeVisible) { keyboard?.hide(); focusManager.clearFocus(force = true) }
        if (destination in appTabDestinations) previousTab = destination
        searching = false
        query = ""
        showProfile = false
        destination = Destination.Settings
    }
    fun openSearch() {
        if (searching) return
        if (destination == Destination.Settings) {
            val tab = previousTab.takeIf { it in appTabDestinations } ?: Destination.Home
            val index = appTabDestinations.indexOf(tab)
            destination = tab
            sheetScope.launch {
                stateForTab(tab).scrollToItem(0)
                mainPagerState.animateScrollToPage(index)
            }
        }
        showProfile = false
        searching = true
        sheetScope.launch {
            headerCollapseAnimation.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
        }
    }
    fun closeSearch() {
        keyboard?.hide()
        focusManager.clearFocus(force = true)
        searching = false
        query = ""
        sheetScope.launch {
            headerCollapseAnimation.animateTo(currentHeaderCollapseTarget(),
                tween(240, easing = FastOutSlowInEasing))
        }
    }
    fun preparePlayerOpen() {
        if (searching && imeVisible) { keyboard?.hide(); focusManager.clearFocus(force = true) }
        allSongsMenu = null
        showProfile = false
    }
    BackHandler(enabled = searching || destination != Destination.Home) {
        when {
            searching && imeVisible -> keyboard?.hide()
            searching -> closeSearch()
            destination == Destination.Settings -> selectTab(previousTab)
            destination == Destination.Library && libraryCategory != null -> libraryCategory = null
            destination == Destination.Playlist && playlistId != null -> playlistId = null
            else -> selectTab(Destination.Home)
        }
    }

    PredictiveBackHandler(enabled = playerSurfaceVisible && !songOptions.visible && !showProfile) { events ->
        if (playerMode != PlayerMode.Player) {
            detailBackJob?.cancel()
            try {
                events.collect { detailBackProgress = it.progress.coerceIn(0f, 1f) }
                detailBackProgress = 1f
                playerMode = PlayerMode.Player
                // Let the normal detail morph finish underneath the back preview.
                detailBackJob = sheetScope.launch { delay(600); detailBackProgress = 0f }
            } catch (cancelled: CancellationException) {
                val released = detailBackProgress
                detailBackJob = sheetScope.launch {
                    Animatable(released).animateTo(0f, spring(dampingRatio = 1f, stiffness = 350f)) {
                        detailBackProgress = value.coerceIn(0f, 1f)
                    }
                }
                throw cancelled
            }
        } else {
            beginSheetDrag()
            try {
                events.collect { sheetBackProgress = it.progress.coerceIn(0f, 1f) }
                settleSheet(false)
                restoreSheetBackPreview()
            } catch (cancelled: CancellationException) {
                settleSheet(true)
                restoreSheetBackPreview()
                throw cancelled
            }
        }
    }
    val backgroundBlur by animateDpAsState(
        targetValue = when {
            showProfile || allSongsMenu != null -> 3.dp
            else -> 0.dp
        }, animationSpec = tween(240), label = "menuBackgroundBlur",
    )
    val allSongsScrim by animateFloatAsState(
        targetValue = if (allSongsMenu != null) 0.24f else 0f,
        animationSpec = tween(220), label = "allSongsScrim",
    )

    val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val contentTopInset by animateDpAsState(
        targetValue = statusInset + 64.dp + if (destination == Destination.Settings) 0.dp else 46.dp,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "topChromeContentInset",
    )
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeInset = if (searching) WindowInsets.ime.asPaddingValues().calculateBottomPadding() else 0.dp
    val pageBottomPadding = maxOf(bottomInset, imeInset) + when {
        searching && imeVisible -> 92.dp
        currentSong != null -> 100.dp
        else -> 28.dp
    }

    CompositionLocalProvider(LocalSongOptions provides songOptions, LocalMusicHaptics provides musicPreferences.haptics) {
    Box(modifier = modifier.fillMaxSize().onSizeChanged { sheetHeightPx = it.height.coerceAtLeast(1) }
        .background(colors.background)) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            alpha = homeReveal
            translationY = (1f - homeReveal) * 8.dp.toPx()
        }) {
            Box(Modifier.fillMaxSize()
                .then(if (backgroundBlur > 0.dp) Modifier.blur(backgroundBlur) else Modifier)
                .then(if (showProfile || allSongsMenu != null || songOptions.visible || playerSurfaceVisible)
                    Modifier.clearAndSetSemantics { } else Modifier)) {
                Box(
                    modifier = Modifier.fillMaxSize()
                        .then(if (appearance.liveBlur) Modifier.hazeSource(state = hazeState, zIndex = 0f, key = PAGE_SOURCE_KEY) else Modifier)
                        .then(if (appearance.liveBlur) Modifier.prismalGlassLayer(pageBackdrop) else Modifier)
                        .background(colors.background),
                ) {
                    AnimatedContent(
                        targetState = destination.takeIf { it == Destination.Settings },
                        modifier = Modifier.fillMaxSize().clipToBounds(),
                        transitionSpec = {
                            val incoming = slideInHorizontally(
                                animationSpec = tween(340, easing = FastOutSlowInEasing),
                                initialOffsetX = { width -> if (targetState != null) width / 12 else -width / 12 },
                            ) + fadeIn(tween(240))
                            val outgoing = slideOutHorizontally(
                                animationSpec = tween(260, easing = FastOutSlowInEasing),
                                targetOffsetX = { width -> if (targetState != null) -width / 12 else width / 12 },
                            ) + fadeOut(tween(180))
                            incoming togetherWith outgoing
                        },
                        label = "auxiliaryPageTransition",
                    ) { auxiliaryPage ->
                        if (auxiliaryPage == Destination.Settings) {
                            Box(Modifier.fillMaxSize()) {
                                Box(Modifier.fillMaxSize()
                                    .prismalGlassLayer(settingsBackdrop)
                                    .background(colors.background)) {}
                                MusicListPage(
                                    destination = Destination.Settings, library = library, query = query,
                                    artwork = artwork, currentSong = currentSong, isPlaying = playback.isPlaying,
                                    onSongClick = playback::select,
                                    appearance = appearance, onAppearanceChange = onAppearanceChange,
                                    musicPreferences = musicPreferences, onMusicPreferencesChange = { updated ->
                                        musicPreferences = updated; musicStore.save(updated)
                                    },
                                    profileName = profileName, onProfileNameChange = ::updateProfileName,
                                    sleepDeadlineMs = playback.sleepDeadlineMs, onSleepTimer = { minutes ->
                                        val deadline = if (minutes <= 0) 0L else System.currentTimeMillis() + minutes * 60_000L
                                        playback.setSleepDeadline(deadline)
                                    },
                                    settingsBackdrop = settingsBackdrop, listState = settingsState,
                                    contentTopInset = contentTopInset, bottomPadding = pageBottomPadding,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        } else {
                            HorizontalPager(
                                state = mainPagerState,
                                modifier = Modifier.fillMaxSize().clipToBounds(),
                            ) { pageIndex ->
                                Box(Modifier.fillMaxSize().clipToBounds()) {
                                    val page = appTabDestinations[pageIndex]
                                    if (searching && query.isNotBlank()) {
                                        val playlistSnapshot = playlistController.playlists
                                        val candidates = remember(page, sessionSongs, liked, playlistSnapshot, playlistId) {
                                            when (page) {
                                                Destination.Liked -> sessionSongs.filter { it.historyKey in liked }
                                                Destination.Playlist -> {
                                                    val selectedIds = playlistSnapshot.firstOrNull { it.id == playlistId }?.songIds
                                                        ?: playlistSnapshot.flatMap { it.songIds }
                                                    val playlistSongIds = selectedIds.toSet()
                                                    sessionSongs.filter { it.id in playlistSongIds }
                                                }
                                                Destination.Home, Destination.Library -> sessionSongs
                                                Destination.Settings, Destination.Search -> emptyList()
                                            }
                                        }
                                        MusicSearchResultsPage(
                                            query = query, candidates = candidates, library = library, artwork = artwork,
                                            currentSong = currentSong, isPlaying = playback.isPlaying,
                                            onSongClick = playback::select, listState = searchResultsStateFor(page),
                                            contentTopInset = contentTopInset, bottomPadding = pageBottomPadding,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else when (page) {
                                        Destination.Home -> Box(Modifier.fillMaxSize()) {
                                            // The personal photo is Home's page background, not a shared tab wallpaper.
                                            Box(Modifier.fillMaxSize()
                                                .then(if (appearance.liveBlur) Modifier.hazeSource(
                                                    state = wallpaperHaze, zIndex = 0f, key = "wallpaper") else Modifier)
                                                .prismalGlassLayer(wallpaperBackdrop)
                                                .background(colors.background)) {
                                                AppPhotoBackground(appearance)
                                            }
                                            HomeMusicPage(
                                                library = library, featuredSongs = featuredSongs, quickSongs = quickSongs,
                                                profileName = profileName, greetingSeed = sessionSeed, artwork = artwork,
                                                currentSong = currentSong, isPlaying = playback.isPlaying,
                                                shuffleEnabled = playback.shuffleEnabled, animateHero = appearance.animateHero,
                                                liveBlur = appearance.liveBlur, pageInput = pageInput, wallpaperInput = wallpaperInput,
                                                openAllSongsMenu = allSongsMenu, onAllSongsMenuChange = { allSongsMenu = it },
                                                onSongClick = playback::select,
                                                onShuffle = { playback.toggleShuffle((library as? MusicLibraryState.Ready)?.songs.orEmpty()) },
                                                refreshing = libraryScan.isRefreshing, onRefresh = libraryScan.refresh,
                                                listState = homeState, quickState = quickState,
                                                contentTopInset = contentTopInset, bottomPadding = pageBottomPadding,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                        Destination.Liked -> LikedSongsPage(
                                            library = library, liked = liked, artwork = artwork,
                                            currentSong = currentSong, isPlaying = playback.isPlaying,
                                            onSongClick = playback::select,
                                            onLike = { liked = history.toggleLiked(it) },
                                            listState = likedState, contentTopInset = contentTopInset,
                                            bottomPadding = pageBottomPadding, modifier = Modifier.fillMaxSize(),
                                        )
                                        Destination.Library -> LibraryCollectionsPage(
                                            library = library, playCounts = playCounts, recentTimes = recentTimes, liked = liked,
                                            artwork = artwork, currentSong = currentSong, isPlaying = playback.isPlaying,
                                            onSongClick = playback::select, onLike = { liked = history.toggleLiked(it) },
                                            category = libraryCategory, onCategoryChange = { libraryCategory = it },
                                            overviewState = libraryState, detailState = libraryDetailState,
                                            contentTopInset = contentTopInset, bottomPadding = pageBottomPadding,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        Destination.Playlist -> PlaylistsPage(
                                            library = library, controller = playlistController, dialogs = playlistDialogs,
                                            selectedId = playlistId, onSelectedIdChange = { playlistId = it }, artwork = artwork,
                                            currentSong = currentSong, isPlaying = playback.isPlaying,
                                            onPlay = { songs, selected -> playback.playPlaylist(songs, selected) },
                                            overviewState = playlistState, detailState = playlistDetailState,
                                            contentTopInset = contentTopInset, bottomPadding = pageBottomPadding,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        Destination.Settings -> Unit
                                        Destination.Search -> Unit
                                    }
                                }
                            }
                        }
                    }
                }
                // Keep sampling surfaces outside their source. Haze rejects an effect
                // that tries to consume the hazeSource enclosing that same effect.
                StatusBarBackdrop(input = pageInput, liveBlur = appearance.liveBlur, strength = { statusStrength.value })
                Box(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth()
                        .padding(top = statusInset).height(64.dp).clipToBounds(),
                ) {
                    CrescendoTopBar(
                        profileName = profileName, profilePhotoVersion = profilePhotoVersion,
                        profileExpanded = showProfile, searching = searching, query = query,
                        onQueryChange = { query = it.take(120) },
                        onProfileClick = {
                            if (imeVisible) { keyboard?.hide(); focusManager.clearFocus(force = true) }
                            showProfile = !showProfile
                        },
                        onOpenSearch = ::openSearch, onCloseSearch = ::closeSearch,
                        onSearchDone = { keyboard?.hide(); focusManager.clearFocus(force = true) },
                        pageBackdrop = pageBackdrop, pageInput = pageInput, liveBlur = appearance.liveBlur,
                        modifier = Modifier.fillMaxWidth().graphicsLayer {
                            val collapse = headerCollapseAnimation.value.coerceIn(0f, headerTravelPx)
                            translationY = -collapse
                            alpha = 1f - collapse / headerTravelPx.coerceAtLeast(1f)
                        },
                    )
                }
                Box(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth()
                        .padding(top = statusInset).height(110.dp).clipToBounds(),
                ) {
                    AnimatedVisibility(
                        visible = destination != Destination.Settings,
                        modifier = Modifier.align(Alignment.TopStart).graphicsLayer {
                            translationY = headerTravelPx - headerCollapseAnimation.value.coerceIn(0f, headerTravelPx)
                        },
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(140)),
                    ) {
                        SmoothSwipeTabRow(pagerState = mainPagerState, onTabSelected = ::selectTab)
                    }
                }
                MiniPlayerDock(
                    searching = searching, imeVisible = imeVisible,
                    miniSong = currentSong, miniPreviousSong = playback.peekPrevious(sessionSongs),
                    miniNextSong = playback.peekNext(sessionSongs), artwork = artwork,
                    miniPlaying = playback.isPlaying, miniLoading = playback.isLoading,
                    miniError = playback.errorMessage, miniProgress = progress,
                    miniSheetProgress = sheetProgress,
                    sheetTravelPx = sheetHeightPx, onMiniToggle = playback::toggle,
                    onMiniPrevious = { playback.previous(sessionSongs) },
                    onMiniNext = { playback.next(sessionSongs) },
                    onMiniOpen = { preparePlayerOpen(); settleSheet(true) },
                    onMiniSheetDragStart = { preparePlayerOpen(); beginSheetDrag() },
                    onMiniSheetDrag = ::dragSheetFromMini,
                    onMiniSheetDragEnd = { commit -> settleSheet(commit) },
                    pageBackdrop = pageBackdrop, pageInput = pageInput, liveBlur = appearance.liveBlur,
                )
            if (allSongsScrim > 0.001f) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = allSongsScrim))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                        enabled = allSongsMenu != null) { allSongsMenu = null })
            }
        }
        // Keep the menu overlay outside the page blur; its card samples the live backdrop while text stays legible.
        Box(Modifier.fillMaxSize().then(if (playerSurfaceVisible || songOptions.visible)
            Modifier.clearAndSetSemantics { } else Modifier)) {
            ProfileMenu(
                profileName = profileName, onNameChange = ::updateProfileName,
                expanded = showProfile, onExpandedChange = {
                    if (it && imeVisible) { keyboard?.hide(); focusManager.clearFocus(force = true) }
                    showProfile = it
                },
                onSettings = ::openSettings,
                onPhotoVersionChange = { profilePhotoVersion = it },
                pageBackdrop = pageBackdrop, pageInput = pageInput, liveBlur = appearance.liveBlur,
            )
        }
        if (playerSurfaceVisible) currentSong?.let { song ->
            NowPlayingScreen(
                song = song, artwork = artwork, playback = playback, songs = sessionSongs,
                lyrics = lyrics, onlineLyrics = musicPreferences.onlineLyrics, liveBlur = appearance.liveBlur,
                liked = song.historyKey in liked, onLike = { liked = history.toggleLiked(song) },
                mode = playerMode, onModeChange = { newMode ->
                    detailBackJob?.cancel(); detailBackProgress = 0f; playerMode = newMode
                }, sheetProgress = sheetProgress, sheetBackProgress = sheetBackProgress,
                detailBackProgress = detailBackProgress,
                onSheetDragStart = ::beginSheetDrag, onSheetDrag = ::dragSheetBy,
                onSheetDragEnd = { close -> settleSheet(!close) }, onDismiss = { settleSheet(false) },
                modifier = Modifier.fillMaxSize()
                    .then(if (appearance.liveBlur) Modifier.hazeSource(state = hazeState, zIndex = 1f,
                        key = PLAYER_SOURCE_KEY) else Modifier)
                    .then(if (songOptions.visible) Modifier.clearAndSetSemantics { } else Modifier),
            )
        }
        SongOptionsHost(
            controller = songOptions, liked = liked, input = optionsInput, liveBlur = appearance.liveBlur,
            darkSurface = playerSurfaceVisible || colors.background.luminance() < 0.5f,
            onLike = { liked = history.toggleLiked(it) },
            onShare = { song -> songActions.shareCandidate = song },
            onDelete = { songActions.deleteCandidate = it },
            onPlayNext = { song ->
                playback.playNext(song)
                Toast.makeText(context, "${song.title} will play next", Toast.LENGTH_SHORT).show()
            },
            onAddToPlaylist = { song -> playlistDialogs.addSong = song },
            onDetails = { songActions.detailsSong = it },
            onFindArtist = { song ->
                settleSheet(false)
                keyboard?.hide(); focusManager.clearFocus(force = true)
                query = song.artist.take(120)
                openSearch()
            },
        )
        PlaylistDialogs(controller = playlistController, state = playlistDialogs, onDeleteSelected = { id ->
            if (playlistId == id) playlistId = null
        })
        songActions.shareCandidate?.let { shareSong ->
            ShareSongDialog(song = shareSong, artwork = artwork,
                onDismiss = { songActions.shareCandidate = null },
                onError = { songActions.error = it })
        }
        SongActionDialogs(controller = songActions, onDeleted = { song ->
            playback.removeDeletedSong(song.id)
            playlistController.removeDeletedSong(song.id)
        })
        AnimatedVisibility(visible = !startupReady,
            enter = fadeIn(tween(220)), exit = fadeOut(tween(650, easing = FastOutSlowInEasing))) {
            StartupLoadingScreen()
        }
    }
    }
}
}

private data class PlaybackConnection(
    val playback: ForegroundPlayback?,
    val failed: Boolean,
    val retry: () -> Unit,
)

/** Bind for the UI lifetime; playing media keeps its own service alive. */
@Composable
private fun rememberServicePlayback(): PlaybackConnection {
    val app = LocalContext.current.applicationContext
    var playback by remember(app) { mutableStateOf<ForegroundPlayback?>(null) }
    var failed by remember(app) { mutableStateOf(false) }
    var attempt by remember(app) { mutableIntStateOf(0) }
    DisposableEffect(app, attempt) {
        failed = false
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                playback = (binder as? PlaybackService.LocalBinder)?.service?.playback
                failed = playback == null
            }
            override fun onServiceDisconnected(name: ComponentName?) { playback = null; failed = true }
            override fun onBindingDied(name: ComponentName?) { playback = null; failed = true }
            override fun onNullBinding(name: ComponentName?) { playback = null; failed = true }
        }
        val intent = Intent(app, PlaybackService::class.java).setAction(PlaybackService.ACTION_LOCAL_BIND)
        val bound = try { app.bindService(intent, connection, Context.BIND_AUTO_CREATE) }
            catch (_: RuntimeException) { false }
        if (!bound) failed = true
        onDispose {
            if (bound) app.unbindService(connection)
            playback = null
        }
    }
    LaunchedEffect(app, attempt, playback, failed) {
        if (playback == null && !failed) {
            delay(8_000)
            failed = true
        }
    }
    return PlaybackConnection(playback, failed) { attempt++ }
}

@Composable
private fun PlaybackConnectionError(onRetry: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(colors.background).padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Couldn't start playback", color = colors.onBackground, style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center)
            Text("Please try connecting to the player again.", color = colors.onBackground.copy(alpha = 0.7f),
                textAlign = TextAlign.Center)
            TextButton(onClick = onRetry) { Text("Try again") }
        }
    }
}

@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.lxzrvi.crescendo.ui.home

import android.app.Activity
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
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
import com.lxzrvi.crescendo.data.MusicLibraryState
import com.lxzrvi.crescendo.data.Song
import com.lxzrvi.crescendo.data.rememberMusicLibrary
import com.lxzrvi.crescendo.ui.theme.CrescendoTheme
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeSourceSelection
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt
import kotlin.random.Random

internal const val PAGE_SOURCE_KEY = "page"
private const val PLAYER_SOURCE_KEY = "now-playing"

// Scroll deltas are transient gesture bookkeeping, not UI state.
private class HomeScrollDistance(var down: Float = 0f, var up: Float = 0f)

internal enum class Destination(val label: String, @param:DrawableRes val icon: Int) {
    Home("Home", R.drawable.ic_nav_home),
    Playlist("Playlist", R.drawable.ic_nav_playlist),
    Library("Library", R.drawable.ic_nav_library),
    Settings("Settings", R.drawable.ic_nav_settings),
    Search("Search", R.drawable.ic_nav_search),
}

/** User preferences apply to every tab without changing the onboarding theme. */
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val view = LocalView.current
    val prefs = remember(context) { NavigationAppearancePrefs(context) }
    var appearance by remember(prefs) { mutableStateOf(prefs.load()) }
    val darkTheme = when (appearance.themeMode) {
        AppThemeMode.System -> isSystemInDarkTheme()
        AppThemeMode.Dark -> true
        AppThemeMode.Light -> false
    }
    LaunchedEffect(appearance) { prefs.save(appearance) }
    SideEffect {
        (context as? Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    CrescendoTheme(
        darkTheme = darkTheme,
        accent = if (appearance.accent == AccentChoice.Crescendo) null else appearance.accent.color,
    ) {
        HomeScreenContent(appearance, onAppearanceChange = { appearance = it }, modifier = modifier)
    }
}

/** Real local-library pages, captured beneath both the status blur and floating navigation. */
@Composable
private fun HomeScreenContent(
    appearance: NavigationAppearance,
    onAppearanceChange: (NavigationAppearance) -> Unit,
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
    var libraryCategory by rememberSaveable { mutableStateOf<CollectionKind?>(null) }
    var showProfile by rememberSaveable { mutableStateOf(false) }
    var showNowPlaying by rememberSaveable { mutableStateOf(false) }
    var allSongsMenu by remember { mutableStateOf<AllSongsMenu?>(null) }
    val songSelectionLayer = rememberGraphicsLayer()
    val songOptions = remember(songSelectionLayer) { SongOptionsController(songSelectionLayer) }
    val songActions = remember { SongActionsController() }
    val profilePrefs = remember(context) { context.getSharedPreferences("profile", android.content.Context.MODE_PRIVATE) }
    var profileName by remember(profilePrefs) {
        mutableStateOf(profilePrefs.getString("name", "Alex")?.trim().orEmpty().ifBlank { "Alex" })
    }
    val recommendationPrefs = remember(context) { context.getSharedPreferences("home_recommendations", android.content.Context.MODE_PRIVATE) }
    val library = rememberMusicLibrary()
    val artwork = remember(context) { AlbumArtworkLoader(context) }
    val history = remember(context) { ListeningHistory(context) }
    var playCounts by remember(history) { mutableStateOf(history.counts()) }
    var recentTimes by remember(history) { mutableStateOf(history.recentTimes()) }
    var liked by remember(history) { mutableStateOf(history.liked()) }
    val playback = remember(context, history) {
        ForegroundPlayback(context) { song ->
            playCounts = history.record(song)
            recentTimes = history.recentTimes()
        }
    }
    val currentSong = playback.currentSong
    // Keep fast playback ticks out of the page and navigation composition;
    // only the mini-player's progress drawing reads this state.
    val progress = produceState(0f, currentSong?.id, playback.isPlaying) {
        if (currentSong == null) value = 0f else while (true) {
            value = playback.progressFraction()
            delay(if (playback.isPlaying) 350 else 1_000)
        }
    }

    // Show the branded startup while the real library and first covers warm in the background.
    var startedAt by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var startupCycle by remember { mutableIntStateOf(0) }
    var startupReady by remember { mutableStateOf(false) }
    // New recommendations and greeting on every fresh launch or foreground reopen.
    val sessionSeed = remember(startupCycle) { Random.nextLong() }
    val previousFirst = remember(sessionSeed) {
        recommendationPrefs.getString("featured_first", null) to recommendationPrefs.getString("quick_first", null)
    }
    val sessionSongs = (library as? MusicLibraryState.Ready)?.songs.orEmpty()
    LaunchedEffect(library) {
        if (library is MusicLibraryState.Ready) playback.updateLibrary(library.songs)
    }
    LaunchedEffect(currentSong?.id) {
        if (currentSong == null) showNowPlaying = false
    }
    LaunchedEffect(destination) {
        if (destination != Destination.Home) allSongsMenu = null
    }
    val featuredSongs = remember(sessionSongs, sessionSeed, previousFirst.first) {
        shuffleForSession(sessionSongs, sessionSeed, previousFirst.first) { it.id }.take(HERO_MAX_CARDS)
    }
    val quickSongs = remember(sessionSongs, sessionSeed, previousFirst.second) {
        shuffleForSession(sessionSongs, sessionSeed xor 0x5DEECE66DL, previousFirst.second) { it.id }
    }
    LaunchedEffect(sessionSeed, featuredSongs.firstOrNull()?.id, quickSongs.firstOrNull()?.id) {
        if (featuredSongs.isNotEmpty() && quickSongs.isNotEmpty()) {
            recommendationPrefs.edit().putString("featured_first", featuredSongs.first().id)
                .putString("quick_first", quickSongs.first().id).apply()
        }
    }
    // Avoid leaving the branded screen up forever if a device's media provider hangs.
    LaunchedEffect(startupCycle) {
        delay(5_000)
        startupReady = true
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
            startupReady = true
        }
    }

    // A foreground player has no persistent media notification or service yet.
    DisposableEffect(lifecycle, playback) {
        var wasStopped = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    playback.pauseForBackground()
                    wasStopped = true
                }
                Lifecycle.Event.ON_RESUME -> if (wasStopped) {
                    // Reopening also preloads underneath the same smooth transition.
                    startedAt = SystemClock.elapsedRealtime()
                    startupReady = false
                    startupCycle++
                    wasStopped = false
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    DisposableEffect(playback) { onDispose { playback.release() } }

    val hazeState = rememberHazeState()
    val pageInput = remember(hazeState) {
        HazeInput.Sources(state = hazeState, selection = HazeSourceSelection.All.where { it.key == PAGE_SOURCE_KEY })
    }
    val optionsInput = remember(hazeState, showNowPlaying) {
        val key = if (showNowPlaying) PLAYER_SOURCE_KEY else PAGE_SOURCE_KEY
        HazeInput.Sources(state = hazeState, selection = HazeSourceSelection.All.where { it.key == key })
    }
    val pageBackdrop = rememberPrismalGlassLayer()
    val wallpaperBackdrop = rememberPrismalGlassLayer()
    val homeState = rememberLazyListState()
    val quickState = rememberPagerState(pageCount = { QUICK_PICK_PAGES })
    val playlistState = rememberLazyListState()
    val libraryState = rememberLazyListState()
    val libraryDetailState = rememberLazyListState()
    val settingsState = rememberLazyListState()
    val searchState = rememberLazyListState()
    fun stateFor(page: Destination): LazyListState = when (page) {
        Destination.Home -> homeState
        Destination.Playlist -> playlistState
        Destination.Library -> if (libraryCategory == null) libraryState else libraryDetailState
        Destination.Settings -> settingsState
        Destination.Search -> searchState
    }
    LaunchedEffect(query) { searchState.scrollToItem(0) }
    LaunchedEffect(sessionSeed) { quickState.scrollToPage(0) }
    // Match the reference's persistent dock: enough downward Home scroll collapses;
    // upward movement, reaching the top, tapping the disc, or leaving Home expands it.
    val density = LocalDensity.current
    val downThreshold = with(density) { 70.dp.toPx() }
    val deepThreshold = with(density) { 120.dp.toPx() }
    val topThreshold = with(density) { 80.dp.toPx() }
    val upwardThreshold = with(density) { 4.dp.toPx() }
    val scrollDistance = remember { HomeScrollDistance() }
    var miniDocked by remember { mutableStateOf(false) }
    LaunchedEffect(destination, currentSong?.id) {
        if (destination != Destination.Home || currentSong == null) {
            miniDocked = false
            scrollDistance.down = 0f
            scrollDistance.up = 0f
        }
    }
    fun onHomeScroll(consumedY: Float) {
        if (destination != Destination.Home || currentSong == null) return
        val firstItem = homeState.firstVisibleItemIndex == 0
        val offset = homeState.firstVisibleItemScrollOffset.toFloat()
        when {
            firstItem && offset < topThreshold -> { miniDocked = false; scrollDistance.down = 0f; scrollDistance.up = 0f }
            consumedY > 0f -> {
                // Accumulate small high-refresh deltas too, so a gentle upward scroll expands.
                scrollDistance.up += consumedY
                if (scrollDistance.up > upwardThreshold) { miniDocked = false; scrollDistance.down = 0f }
            }
            consumedY < 0f -> {
                scrollDistance.up = 0f
                scrollDistance.down = (scrollDistance.down - consumedY).coerceAtMost(deepThreshold * 2f)
                if (scrollDistance.down > downThreshold && (!firstItem || offset > deepThreshold)) miniDocked = true
            }
        }
    }
    val miniCollapsed = destination == Destination.Home && miniDocked
    val homeReveal by animateFloatAsState(
        targetValue = if (startupReady) 1f else 0f,
        animationSpec = tween(if (startupReady) 720 else 240, easing = FastOutSlowInEasing),
        label = "startupHomeReveal",
    )

    fun closeSearch() {
        keyboard?.hide()
        focusManager.clearFocus(force = true)
        destination = previousTab
    }
    BackHandler(enabled = destination != Destination.Home) {
        when {
            destination == Destination.Search && imeVisible -> keyboard?.hide()
            destination == Destination.Search -> closeSearch()
            destination == Destination.Library && libraryCategory != null -> libraryCategory = null
            else -> { destination = Destination.Home; previousTab = Destination.Home }
        }
    }

    BackHandler(enabled = showNowPlaying) { showNowPlaying = false }
    val backgroundBlur by animateDpAsState(
        targetValue = if (showProfile || allSongsMenu != null || (songOptions.visible && !showNowPlaying)) 3.dp else 0.dp,
        animationSpec = tween(220), label = "menuBackgroundBlur",
    )
    val playerBlur by animateDpAsState(
        targetValue = if (songOptions.visible && showNowPlaying) 3.dp else 0.dp,
        animationSpec = tween(220), label = "playerMenuBackgroundBlur",
    )
    val allSongsScrim by animateFloatAsState(
        targetValue = if (allSongsMenu != null) 0.24f else 0f,
        animationSpec = tween(220), label = "allSongsScrim",
    )

    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val imeInset = if (destination == Destination.Search) WindowInsets.ime.asPaddingValues().calculateBottomPadding() else 0.dp
    val pageBottomPadding = maxOf(bottomInset, imeInset) + when {
        destination == Destination.Search && imeVisible -> 92.dp
        currentSong != null -> 184.dp
        else -> 108.dp
    }

    CompositionLocalProvider(LocalSongOptions provides songOptions) {
    Box(modifier = modifier.fillMaxSize().background(colors.background)) {
        Box(Modifier.fillMaxSize().graphicsLayer {
            alpha = homeReveal
            translationY = (1f - homeReveal) * 8.dp.toPx()
        }) {
            Box(Modifier.fillMaxSize()
                .then(if (backgroundBlur > 0.dp) Modifier.blur(backgroundBlur) else Modifier)
                .then(if (showProfile || allSongsMenu != null || songOptions.visible || showNowPlaying)
                    Modifier.clearAndSetSemantics { } else Modifier)) {
                Box(
                    modifier = Modifier.fillMaxSize()
                        .then(if (appearance.liveBlur) Modifier.hazeSource(state = hazeState, zIndex = 0f, key = PAGE_SOURCE_KEY) else Modifier)
                        .then(if (appearance.liveBlur) Modifier.prismalGlassLayer(pageBackdrop) else Modifier)
                        .background(colors.background),
                ) {
                    // A separate source for in-page glass avoids sampling the page into itself.
                    Box(Modifier.fillMaxSize().prismalGlassLayer(wallpaperBackdrop).background(colors.background)) {
                        AppPhotoBackground(appearance)
                    }
                    AnimatedContent(
                        targetState = destination,
                        modifier = Modifier.fillMaxSize(),
                        transitionSpec = {
                            val direction = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                            (fadeIn(tween(380, easing = FastOutSlowInEasing)) +
                                slideInHorizontally(tween(420, easing = FastOutSlowInEasing)) { width ->
                                    (width * 0.025f * direction).roundToInt()
                                }) togetherWith
                                (fadeOut(tween(300, easing = FastOutSlowInEasing)) +
                                    slideOutHorizontally(tween(380, easing = FastOutSlowInEasing)) { width ->
                                        (-width * 0.018f * direction).roundToInt()
                                    })
                        },
                        label = "pageTransition",
                    ) { page ->
                        val fade = Modifier
                        when (page) {
                            Destination.Home -> HomeMusicPage(
                                library = library, featuredSongs = featuredSongs, quickSongs = quickSongs,
                                profileName = profileName, greetingSeed = sessionSeed, artwork = artwork,
                                currentSong = currentSong, isPlaying = playback.isPlaying,
                                shuffleEnabled = playback.shuffleEnabled, animateHero = appearance.animateHero, liveBlur = appearance.liveBlur,
                                pageInput = pageInput, openAllSongsMenu = allSongsMenu,
                                onAllSongsMenuChange = { allSongsMenu = it }, onSongClick = playback::select,
                                onShuffle = { playback.toggleShuffle((library as? MusicLibraryState.Ready)?.songs.orEmpty()) },
                                onVerticalScroll = ::onHomeScroll,
                                listState = homeState, quickState = quickState,
                                bottomPadding = pageBottomPadding, modifier = fade,
                            )
                            Destination.Library -> LibraryCollectionsPage(
                                library = library, playCounts = playCounts, recentTimes = recentTimes, liked = liked,
                                artwork = artwork, currentSong = currentSong, isPlaying = playback.isPlaying,
                                onSongClick = playback::select, onLike = { liked = history.toggleLiked(it) },
                                category = libraryCategory, onCategoryChange = { libraryCategory = it },
                                overviewState = libraryState, detailState = libraryDetailState,
                                bottomPadding = pageBottomPadding, modifier = fade,
                            )
                            else -> MusicListPage(
                                destination = page, library = library, query = query, artwork = artwork,
                                currentSong = currentSong, isPlaying = playback.isPlaying, onSongClick = playback::select,
                                appearance = appearance, onAppearanceChange = onAppearanceChange,
                                settingsBackdrop = wallpaperBackdrop,
                                listState = stateFor(page), bottomPadding = pageBottomPadding, modifier = fade,
                            )
                        }
                    }
                }
                StatusBarBackdrop(input = pageInput, liveBlur = appearance.liveBlur)
                FloatingNavigation(
                    selected = destination, previousTab = previousTab, query = query,
                    onQueryChange = { query = it.take(120) },
                    onSelectTab = { tab ->
                        if (imeVisible) { keyboard?.hide(); focusManager.clearFocus(force = true) }
                        previousTab = tab
                        destination = tab
                    },
                    onOpenSearch = { if (destination != Destination.Search) { previousTab = destination; destination = Destination.Search } },
                    onReturnToTab = { closeSearch() }, onSearchDone = { keyboard?.hide() },
                    imeVisible = imeVisible, pageBackdrop = pageBackdrop, pageInput = pageInput, liveBlur = appearance.liveBlur,
                    miniSong = currentSong, miniPreviousSong = playback.peekPrevious(sessionSongs),
                    miniNextSong = playback.peekNext(sessionSongs), artwork = artwork, miniPlaying = playback.isPlaying,
                    miniLoading = playback.isLoading, miniError = playback.errorMessage, miniProgress = progress,
                    miniCollapsed = miniCollapsed, onMiniToggle = playback::toggle,
                    onMiniPrevious = { playback.previous(sessionSongs) },
                    onMiniNext = { playback.next(sessionSongs) },
                    onMiniOpen = {
                        if (destination == Destination.Search && imeVisible) { keyboard?.hide(); focusManager.clearFocus(force = true) }
                        allSongsMenu = null
                        showProfile = false
                        showNowPlaying = true
                    },
                )
            }
            ProfileMenu(
                profileName = profileName, onNameChange = { name ->
                    profileName = name.trim().take(28).ifBlank { "Alex" }
                    profilePrefs.edit().putString("name", profileName).apply()
                },
                expanded = showProfile, onExpandedChange = {
                    if (it && imeVisible) { keyboard?.hide(); focusManager.clearFocus(force = true) }
                    showProfile = it
                },
                pageInput = pageInput, liveBlur = appearance.liveBlur,
                onSettings = { previousTab = Destination.Settings; destination = Destination.Settings },
            )
            if (allSongsScrim > 0.001f) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = allSongsScrim))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null,
                        enabled = allSongsMenu != null) { allSongsMenu = null })
            }
        }
        AnimatedVisibility(
            visible = showNowPlaying && currentSong != null,
            enter = fadeIn(tween(280)) + slideInVertically(tween(460, easing = FastOutSlowInEasing)) { it / 4 },
            exit = fadeOut(tween(260)) + slideOutVertically(tween(360, easing = FastOutSlowInEasing)) { it / 5 },
        ) {
            // Retain the last song through the exit animation; deleting the
            // current song closes the player after Android confirms deletion.
            currentSong?.let { song ->
                NowPlayingScreen(
                    song = song, artwork = artwork, playback = playback, songs = sessionSongs,
                    liked = song.historyKey in liked, onLike = { liked = history.toggleLiked(song) },
                    onDismiss = { showNowPlaying = false },
                    modifier = Modifier.fillMaxSize()
                        .then(if (playerBlur > 0.dp) Modifier.blur(playerBlur) else Modifier)
                        .then(if (appearance.liveBlur) Modifier.hazeSource(state = hazeState, zIndex = 1f,
                            key = PLAYER_SOURCE_KEY) else Modifier)
                        .then(if (songOptions.visible) Modifier.clearAndSetSemantics { } else Modifier),
                )
            }
        }
        SongOptionsHost(
            controller = songOptions, liked = liked, input = optionsInput, liveBlur = appearance.liveBlur,
            darkSurface = showNowPlaying || colors.background.luminance() < 0.5f,
            onLike = { liked = history.toggleLiked(it) },
            onShare = { song -> shareLocalSong(context, song) { songActions.error = it } },
            onDelete = { songActions.deleteCandidate = it },
            onPlayNext = { song ->
                playback.playNext(song)
                Toast.makeText(context, "${song.title} will play next", Toast.LENGTH_SHORT).show()
            },
            onDetails = { songActions.detailsSong = it },
            onFindArtist = { song ->
                showNowPlaying = false
                keyboard?.hide(); focusManager.clearFocus(force = true)
                if (destination != Destination.Search) previousTab = destination
                query = song.artist.take(120)
                destination = Destination.Search
            },
        )
        SongActionDialogs(controller = songActions, onDeleted = { song -> playback.removeDeletedSong(song.id) })
        AnimatedVisibility(visible = !startupReady,
            enter = fadeIn(tween(220)), exit = fadeOut(tween(650, easing = FastOutSlowInEasing))) {
            StartupLoadingScreen()
        }
    }
    }
}

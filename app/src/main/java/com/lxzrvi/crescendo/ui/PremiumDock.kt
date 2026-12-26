/*
 * Premium monochrome dock: navbar + search + mini player with live blur.
 *
 * Live blur needs Android 12+. Older versions get a solid translucent fill.
 */
package com.lxzrvi.crescendo.ui

import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Brush
import coil3.compose.AsyncImage
import com.composables.icons.lucide.Download
import com.composables.icons.lucide.Heart
import com.composables.icons.lucide.History
import com.composables.icons.lucide.Plus
import com.lxzrvi.crescendo.data.Downloads
import com.lxzrvi.crescendo.data.LocalStore
import com.lxzrvi.crescendo.ui.detail.SongZoomHost
import com.lxzrvi.crescendo.ui.detail.rememberTint
import java.util.Calendar
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.lxzrvi.crescendo.R
import com.styropyr0.prismal.sources.PrismalGlassLayer
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import kotlin.math.exp
import androidx.compose.runtime.withFrameNanos
import com.lxzrvi.crescendo.ui.music.quickPicks
import com.lxzrvi.crescendo.ui.music.topPicks
import com.lxzrvi.crescendo.ui.music.QuickPicks
import com.lxzrvi.crescendo.ui.music.TopPicks
import com.lxzrvi.crescendo.data.RecentSearches
import com.lxzrvi.crescendo.ui.theme.FontSettings
import com.lxzrvi.crescendo.ui.theme.AppFont
import androidx.compose.foundation.border
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.composables.icons.lucide.Accessibility
import com.composables.icons.lucide.Bell
import com.composables.icons.lucide.CirclePlay
import com.composables.icons.lucide.Cloud
import com.composables.icons.lucide.HardDrive
import com.composables.icons.lucide.House
import com.composables.icons.lucide.Info
import com.composables.icons.lucide.Languages
import com.composables.icons.lucide.Library
import com.composables.icons.lucide.Lock
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Music
import com.composables.icons.lucide.Pause
import com.composables.icons.lucide.Play
import com.composables.icons.lucide.Search
import com.composables.icons.lucide.Settings
import com.composables.icons.lucide.Shuffle
import com.composables.icons.lucide.SkipForward
import com.composables.icons.lucide.Unlink
import com.composables.icons.lucide.User
import com.composables.icons.lucide.Volume2
import com.composables.icons.lucide.X
import com.composables.icons.lucide.Youtube
import com.lxzrvi.crescendo.auth.YouTubeConnectActivity
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager as PlayerController
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.ui.music.Artwork
import com.lxzrvi.crescendo.ui.music.ConnectYouTubeCard
import com.lxzrvi.crescendo.ui.music.MediaRow
import com.lxzrvi.crescendo.ui.music.MusicColors
import com.lxzrvi.crescendo.ui.music.MusicViewModel
import com.lxzrvi.crescendo.ui.music.ShelfHeader
import com.lxzrvi.crescendo.ui.music.ShelfRow
import com.lxzrvi.crescendo.ui.music.StatusRow
import com.lxzrvi.crescendo.ui.music.TrackRow
import com.lxzrvi.crescendo.ui.detail.CoverSheet
import com.lxzrvi.crescendo.ui.detail.DetailHost
import com.lxzrvi.crescendo.data.Saved
import com.lxzrvi.crescendo.data.Shelf
import com.lxzrvi.crescendo.ui.nowplaying.NowPlayingSheet
import com.lxzrvi.crescendo.ui.nowplaying.isDefault
import com.lxzrvi.crescendo.ui.nowplaying.rememberArt
import com.lxzrvi.crescendo.ui.settings.ArtworkSettingsCard
import com.lxzrvi.crescendo.ui.theme.Inter
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// ---------------------------------------------------------------- tokens

private data class Palette(
    val bg: Color, val surface: Color, val fill: Color,
    val fg: Color, val muted: Color, val glass: Color, val dark: Boolean
)

private val Light = Palette(
    Color(0xFFEFEFEF), Color.White, Color(0x14000000),
    Color(0xFF0D0D0D), Color(0xFF575757), Color(0x40FFFFFF), false
)
private val Dark = Palette(
    Color(0xFF000000), Color(0xFF151515), Color(0x1FFFFFFF),
    Color(0xFFF4F4F4), Color(0xFFABABAB), Color(0x52282828), true
)

private val LocalPalette = staticCompositionLocalOf { Light }

private fun Palette.music() = MusicColors(bg = bg, surface = surface, fill = fill, fg = fg, muted = muted)

private fun Context.openYouTubeConnect() = startActivity(Intent(this, YouTubeConnectActivity::class.java))

/* Critically damped springs: quick, no overshoot, no shake */
private fun <T> snappy() = spring<T>(dampingRatio = 1f, stiffness = 500f)

private enum class ThemeMode { System, Light, Dark }

// ---------------------------------------------------------------- data

private data class Entry(val title: String, val meta: String, val icon: ImageVector)

private val tabTitles = listOf("Home", "Library", "Settings")

private val settingsEntries = listOf(
    Entry("Notifications", "Alerts and sounds", Lucide.Bell),
    Entry("Privacy", "Permissions", Lucide.Lock),
    Entry("Language", "English", Lucide.Languages),
    Entry("Storage", "Cache and downloads", Lucide.HardDrive),
    Entry("Audio", "Equalizer and output", Lucide.Volume2),
    Entry("Accessibility", "Motion and text", Lucide.Accessibility),
    Entry("Backup", "Sync your data", Lucide.Cloud),
    Entry("About", "Version 0.1", Lucide.Info)
)

// ---------------------------------------------------------------- app

@Composable
fun PremiumDockApp() {
    var mode by rememberSaveable { mutableStateOf(ThemeMode.System) }
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    CompositionLocalProvider(LocalPalette provides if (dark) Dark else Light) {
        Screen(mode, onMode = { mode = it })
    }
}

@Composable
private fun Screen(mode: ThemeMode, onMode: (ThemeMode) -> Unit) {
    val p = LocalPalette.current
    val haze = NowPlayingSheet.haze
    val glass = rememberPrismalGlassLayer()
    val vm: MusicViewModel = viewModel()
    val context = LocalContext.current
    val toast by vm.toast.collectAsStateWithLifecycle()
    LaunchedEffect(toast) {
        toast?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            vm.consumeToast()
        }
    }
    val bg by animateColorAsState(p.bg, tween(220), label = "bg")

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var compact by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    val searchList = rememberLazyListState()
    val lists = listOf(rememberLazyListState(), rememberLazyListState(), rememberLazyListState())

    fun closeSearch() {
        searching = false
        RecentSearches.add(query)   // the text and the results stay for next time
    }
    BackHandler(enabled = searching) { closeSearch() }

    /* Fold only after 40dp of deliberate travel in one direction */
    val threshold = with(LocalDensity.current) { 40.dp.toPx() }
    val scrollFold = remember(threshold) {
        object : NestedScrollConnection {
            var travel = 0f
            override fun onPostScroll(
                consumed: androidx.compose.ui.geometry.Offset,
                available: androidx.compose.ui.geometry.Offset,
                source: NestedScrollSource
            ): androidx.compose.ui.geometry.Offset {
                val dy = consumed.y
                if (dy != 0f) {
                    if (dy * travel < 0f) travel = 0f
                    travel += dy
                    if (travel < -threshold) compact = true
                    if (travel > threshold) compact = false
                }
                if (available.y > 0f) compact = false // reached the top
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }

    Box(Modifier.fillMaxSize().background(bg)) {
        /* Everything inside this box is what the glass blurs */
        Box(Modifier.fillMaxSize().hazeSource(haze).prismalGlassLayer(glass).background(bg)) {
            /* every tab stays composed once built, so a switch only has to place it */
            var built by remember { mutableStateOf(setOf(tab)) }
            LaunchedEffect(Unit) {
                delay(900)
                built = setOf(0, 1, 2)
            }
            if (tab !in built) built = built + tab
            Box(Modifier.fillMaxSize().nestedScroll(scrollFold)) {
                (0..2).filter { it in built }.forEach { page ->
                    key(page) {
                        val shown = page == tab
                        val enter by animateFloatAsState(if (shown) 1f else 0f, tween(if (shown) 170 else 0), label = "page")
                        Box(
                            Modifier.fillMaxSize()
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(constraints)
                                    layout(placeable.width, placeable.height) { if (shown) placeable.place(0, 0) }
                                }
                                .graphicsLayer {
                                    alpha = enter
                                    translationY = (1f - enter) * 12.dp.toPx()
                                }
                        ) {
                            val list = @Composable { Page(page, lists[page], mode, onMode, vm) { tab = 2; vm.closePages() } }
                            when (page) {
                                0 -> PullReload(p.fg, { vm.refreshHome(); vm.home.first { !it.loading } }, content = list)
                                1 -> PullReload(p.fg, { vm.refreshLibrary(force = true); vm.library.first { !it.loading } }, content = list)
                                else -> list()
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = searching,
                enter = slideInHorizontally(snappy()) { it / 12 } + fadeIn(tween(200)),
                exit = slideOutHorizontally(snappy()) { it / 12 } + fadeOut(tween(140))
            ) {
                SearchPage(query, vm, searchList) { picked -> query = picked; vm.onQuery(picked) }
            }

            /* artist / album / playlist pages sit over the tabs, under the dock */
            DetailHost(vm)
        }

        Dock(
            glass = glass,
            tab = tab,
            searching = searching,
            compact = compact && !searching,
            query = query,
            onQuery = { query = it; vm.onQuery(it) },
            onTab = { tab = it; compact = false; vm.closePages() },
            onExpand = { compact = false },
            onSearch = { searching = true; compact = false; vm.closePages() },
            onCloseSearch = { closeSearch() },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(start = 12.dp, end = 12.dp, bottom = 18.dp)
        )

        CoverSheet()
        SongZoomHost(vm, haze)

        /* with the player fully open, a touch must never reach the pages or the dock behind it */
        val covered by remember { derivedStateOf { NowPlayingSheet.target && NowPlayingSheet.progress.value > .99f } }
        if (covered) Box(
            Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } }
            }
        )
    }
}

// ---------------------------------------------------------------- pages

private val pagePadding = PaddingValues(start = 20.dp, end = 20.dp, top = 56.dp, bottom = 190.dp)

private val Wordmark = FontFamily(Font(R.font.crescendo_mark))

/** "Crescendo" with a greeting under it, and the profile picture at the right. */
@Composable
private fun AppHeader(vm: MusicViewModel, onProfile: () -> Unit) {
    val p = LocalPalette.current
    val account by vm.account.collectAsStateWithLifecycle()
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            in 17..21 -> "Good evening"
            else -> "Good night"
        }
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(11.dp)).background(Color.Black), Alignment.Center) {
                    /* the launcher art keeps a wide safe margin, so it is drawn larger than its tile */
                    Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(60.dp))
                }
                Text(
                    "Crescendo", color = p.fg, fontSize = 34.sp, lineHeight = 42.sp, fontFamily = Wordmark,
                    maxLines = 1, modifier = Modifier.padding(start = 10.dp),
                )
            }
            Text(
                account?.name?.let { "$greeting, ${it.substringBefore(' ')}" } ?: greeting,
                color = p.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(p.surface).clickable(onClick = onProfile),
            Alignment.Center,
        ) {
            val photo = account?.photoUrl
            if (photo == null) Icon(Lucide.User, "Profile", tint = p.fg, modifier = Modifier.size(21.dp))
            else AsyncImage(photo, "Profile", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

@Composable
private fun Page(page: Int, state: LazyListState, mode: ThemeMode, onMode: (ThemeMode) -> Unit, vm: MusicViewModel, onProfile: () -> Unit) {
    /* Stagger plays when the page enters, not again while scrolling */
    var entering by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(500)
        entering = false
    }

    val home by vm.home.collectAsStateWithLifecycle()
    val library by vm.library.collectAsStateWithLifecycle()
    LazyColumn(
        state = state,
        modifier = Modifier.fillMaxSize(),
        contentPadding = pagePadding,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "title") { AppHeader(vm, onProfile) }
        when (page) {
            0 -> homeItems(vm, home, library, entering)
            1 -> libraryItems(vm, library, entering)
            else -> settingsItems(vm, mode, onMode, entering)
        }
    }
}

/* Same entrance as the original rows: fade + 10dp rise, staggered by index */
@Composable
private fun Modifier.stagger(index: Int, entering: Boolean): Modifier {
    val play = remember { entering && index < 8 }
    val enter = remember { Animatable(if (play) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (play) {
            delay(index * 25L)
            enter.animateTo(1f, snappy())
        }
    }
    return graphicsLayer {
        alpha = enter.value
        translationY = (1f - enter.value) * 10.dp.toPx()
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.homeItems(
    vm: MusicViewModel,
    home: MusicViewModel.HomeState,
    library: MusicViewModel.LibraryState,
    entering: Boolean,
) {
    item(key = "connect") {
        val connected by vm.connected.collectAsStateWithLifecycle()
        val context = LocalContext.current
        if (!connected) {
            ConnectYouTubeCard(
                LocalPalette.current.music(),
                "See your own mixes, liked songs, playlists and history",
                modifier = Modifier.stagger(0, entering),
            ) { context.openYouTubeConnect() }
        }
    }
    item(key = "home-state") {
        val colors = LocalPalette.current.music()
        when {
            home.loading && home.shelves.isEmpty() -> StatusRow("Loading your music…", colors, loading = true)
            home.error != null && home.shelves.isEmpty() -> StatusRow("Couldn't load: ${home.error}. Tap to retry", colors) { vm.refreshHome() }
            else -> {}
        }
    }
    val top = topPicks(home.shelves)
    if (top.isNotEmpty()) item(key = "top-picks") {
        Box(Modifier.padding(bottom = 12.dp)) { TopPicks(top, LocalPalette.current.music()) { vm.open(it) } }
    }
    val quick = quickPicks(home.shelves, library.history + library.liked)
    if (quick.isNotEmpty()) item(key = "quick-picks") {
        Box(Modifier.padding(bottom = 12.dp)) { QuickPicks(quick, LocalPalette.current.music()) { vm.playSong(it, quick) } }
    }
    itemsIndexed(
        home.shelves.filterNot { it.title.equals("Quick picks", ignoreCase = true) }.distinctBy { it.title },
        key = { _, shelf -> "shelf-" + shelf.title },
    ) { i, shelf ->
        ShelfRow(shelf, LocalPalette.current.music(), onOpen = { vm.open(it) }, modifier = Modifier.padding(bottom = 12.dp).stagger(i + 1, entering))
    }
    item(key = "home-more") {
        val colors = LocalPalette.current.music()
        if (home.loadingMore) StatusRow("Loading more sections…", colors, loading = true)
        else if (home.shelves.isNotEmpty()) StatusRow("${home.shelves.size} sections • tap to refresh", colors) { vm.refreshHome() }
    }
}

private fun localCard(id: String, name: String, count: Int) =
    MediaCard.Playlist(id, name, if (count == 1) "1 song" else "$count songs", null)

private fun androidx.compose.foundation.lazy.LazyListScope.libraryItems(
    vm: MusicViewModel,
    lib: MusicViewModel.LibraryState,
    entering: Boolean,
) {
    val liked = (LocalStore.liked + lib.liked).distinctBy { it.id }
    val history = (LocalStore.history + lib.history).distinctBy { it.id }
    val downloads = Downloads.tracks
    val made = LocalStore.playlists
    val playlists = (made.map { it.card() } + Saved.cards.filterIsInstance<MediaCard.Playlist>() + lib.playlists).distinctBy { it.id }
    val albums = (Saved.cards.filterIsInstance<MediaCard.Album>() + lib.albums).distinctBy { it.id }
    val artists = (Saved.cards.filterIsInstance<MediaCard.Artist>() + lib.artists).distinctBy { it.id }

    item(key = "connect") {
        val connected by vm.connected.collectAsStateWithLifecycle()
        val context = LocalContext.current
        LaunchedEffect(connected) { vm.refreshLibrary() }
        if (!connected) {
            ConnectYouTubeCard(
                LocalPalette.current.music(),
                "Sign in to YouTube once; your library syncs here",
                modifier = Modifier.stagger(0, entering),
            ) { context.openYouTubeConnect() }
        }
    }
    item(key = "tiles") {
        Column(Modifier.stagger(1, entering).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LibraryTile(Lucide.Heart, "Liked", "${liked.size} songs", Color(0xFFE0527A), Modifier.weight(1f)) {
                    vm.open(localCard(LocalStore.LIKED, "Liked songs", liked.size))
                }
                LibraryTile(Lucide.History, "History", "${history.size} songs", Color(0xFF7A6BE0), Modifier.weight(1f)) {
                    vm.open(localCard(LocalStore.HISTORY, "History", history.size))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LibraryTile(Lucide.Download, "Downloads", "${downloads.size} songs", Color(0xFF2E9E6B), Modifier.weight(1f)) {
                    vm.open(localCard(LocalStore.DOWNLOADS, "Downloads", downloads.size))
                }
                LibraryTile(Lucide.Plus, "New playlist", "On this phone", Color(0xFFD9822B), Modifier.weight(1f)) {
                    vm.open(LocalStore.create().card())
                }
            }
        }
    }
    item(key = "lib-state") {
        val connected by vm.connected.collectAsStateWithLifecycle()
        val colors = LocalPalette.current.music()
        when {
            connected && lib.loading && lib.isEmpty -> StatusRow("Syncing your library…", colors, loading = true)
            connected && lib.error != null && lib.isEmpty ->
                StatusRow("Couldn't sync: ${lib.error}. Tap to retry", colors) { vm.refreshLibrary(force = true) }
            else -> {}
        }
    }
    fun shelf(key: String, title: String, cards: List<MediaCard>) {
        if (cards.isNotEmpty()) item(key = key) {
            Box(Modifier.padding(bottom = 12.dp)) {
                ShelfRow(Shelf(title, cards), LocalPalette.current.music(), onOpen = { vm.open(it) })
            }
        }
    }
    fun songs(key: String, title: String, list: List<Track>, all: MediaCard) {
        if (list.isEmpty()) return
        item(key = "$key-head") {
            ShelfHeader("$title • ${list.size}", LocalPalette.current.music()) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    RoundButton(Lucide.Shuffle, "Shuffle $title") { vm.playAll(list, shuffle = true) }
                    RoundButton(Lucide.CirclePlay, "Play $title") { vm.playAll(list) }
                }
            }
        }
        items(list.take(5), key = { "$key-${it.id}" }) { track ->
            TrackRow(track, LocalPalette.current.music()) { vm.playSong(track, list) }
        }
        if (list.size > 5) item(key = "$key-all") {
            Box(Modifier.padding(bottom = 12.dp)) {
                StatusRow("Show all ${list.size}", LocalPalette.current.music()) { vm.open(all) }
            }
        }
    }
    shelf("recent", "Recently played", history.take(15).map { MediaCard.Song(it) })
    shelf("playlists", "Playlists", playlists)
    songs("liked", "Liked songs", liked, localCard(LocalStore.LIKED, "Liked songs", liked.size))
    shelf("albums", "Albums", albums)
    shelf("artists", "Artists", artists)
    songs("downloads", "Downloads", downloads, localCard(LocalStore.DOWNLOADS, "Downloads", downloads.size))
    songs("history", "History", history, localCard(LocalStore.HISTORY, "History", history.size))
}

@Composable
private fun LibraryTile(icon: ImageVector, name: String, detail: String, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(p.surface).clickable(onClick = onClick).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(11.dp)).background(accent), Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(21.dp))
        }
        Column(Modifier.padding(start = 10.dp)) {
            Text(name, color = p.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(detail, color = p.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.settingsItems(
    vm: MusicViewModel,
    mode: ThemeMode,
    onMode: (ThemeMode) -> Unit,
    entering: Boolean
) {
    item(key = "theme") { ThemeSegment(mode, onMode) }
    item(key = "font") { FontPicker() }
    item(key = "artwork") { ArtworkSettingsCard(LocalPalette.current.music(), Modifier.stagger(1, entering)) }
    item(key = "yt-account") {
        val account by vm.account.collectAsStateWithLifecycle()
        val connected by vm.connected.collectAsStateWithLifecycle()
        val context = LocalContext.current
        val p = LocalPalette.current
        if (connected) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(p.surface)
                    .padding(14.dp)
                    .stagger(0, entering),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Artwork(account?.photoUrl, 40.dp, p.music(), CircleShape, Lucide.Youtube)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(account?.name ?: "YouTube Music", color = p.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(account?.email ?: account?.handle ?: "Connected", color = p.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                RoundButton(Lucide.Unlink, "Disconnect YouTube Music") { vm.disconnectYouTube() }
            }
        } else {
            ConnectYouTubeCard(p.music(), "Personal home, liked songs, playlists", modifier = Modifier.stagger(0, entering)) {
                context.openYouTubeConnect()
            }
        }
    }
    itemsIndexed(settingsEntries, key = { _, e -> e.title }) { i, entry ->
        Row1(entry, i, Modifier.stagger(i + 2, entering))
    }
}

@Composable
private fun Row1(
    entry: Entry,
    index: Int,
    modifier: Modifier = Modifier,
    query: String = "",
    onClick: (() -> Unit)? = null
) {
    val p = LocalPalette.current
    val tile = when (index % 3) {
        0 -> p.fg
        1 -> p.muted
        else -> p.fill
    }
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(p.surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(tile),
            contentAlignment = Alignment.Center
        ) {
            Icon(entry.icon, null, tint = if (index % 3 == 2) p.fg else p.surface, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(highlight(entry.title, query, p.fill), color = p.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(highlight(entry.meta, query, p.fill), color = p.muted, fontSize = 12.sp)
        }
    }
}

private fun highlight(text: String, query: String, mark: Color) = buildAnnotatedString {
    val at = if (query.isBlank()) -1 else text.indexOf(query, ignoreCase = true)
    if (at < 0) {
        append(text)
    } else {
        append(text.substring(0, at))
        withStyle(SpanStyle(background = mark)) { append(text.substring(at, at + query.length)) }
        append(text.substring(at + query.length))
    }
}

private val Browse = listOf(
    "Bollywood hits" to Color(0xFFD9486E), "Punjabi" to Color(0xFFD9822B), "Romantic" to Color(0xFFB8417F),
    "Lofi chill" to Color(0xFF5662C9), "Party" to Color(0xFF8A49C4), "Sad songs" to Color(0xFF3B6EA8),
    "Hip hop" to Color(0xFF9A5B3A), "Workout" to Color(0xFFC4453B), "90s classics" to Color(0xFF2E8E8A),
    "Devotional" to Color(0xFFB58A23), "English pop" to Color(0xFF2E9E6B), "K-pop" to Color(0xFF6E58C7),
)

@Composable
private fun SearchPage(query: String, vm: MusicViewModel, list: LazyListState, onPick: (String) -> Unit) {
    val p = LocalPalette.current
    val colors = p.music()
    val state by vm.search.collectAsStateWithLifecycle()
    val home by vm.home.collectAsStateWithLifecycle()
    val q = query.trim()
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize().background(p.bg),
        contentPadding = pagePadding,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            val count = when {
                q.isEmpty() -> "Songs, albums, artists, playlists, videos"
                state.loading && state.groups.isEmpty() -> "Searching…"
                state.error != null -> "Search failed: ${state.error}"
                state.groups.isEmpty() -> "Nothing found"
                else -> "${state.resultCount} results"
            }
            Column(Modifier.padding(bottom = 4.dp)) {
                Text("Search", color = p.fg, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
                Text(count, color = p.muted, fontSize = 13.sp)
            }
        }
        if (RecentSearches.items.isNotEmpty()) item(key = "recent") { RecentBox(if (q.isEmpty()) 8 else 3, onPick) }
        if (q.isEmpty()) {
            item(key = "browse-head") { ShelfHeader("Browse", colors) }
            items(Browse.chunked(2), key = { it.first().first }) { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { (name, tone) ->
                        Box(
                            Modifier.weight(1f).height(84.dp).clip(RoundedCornerShape(14.dp))
                                .background(Brush.linearGradient(listOf(tone, androidx.compose.ui.graphics.lerp(tone, Color.Black, .45f))))
                                .clickable { onPick(name) }.padding(12.dp),
                            Alignment.BottomStart,
                        ) { Text(name, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                    }
                }
            }
            val songs = quickPicks(home.shelves, emptyList())
            if (songs.isNotEmpty()) {
                item(key = "trend-head") { Box(Modifier.padding(top = 12.dp)) { ShelfHeader("Trending now", colors) } }
                items(songs.take(8), key = { "trend-" + it.id }) { track ->
                    TrackRow(track, colors) { vm.playSong(track, songs) }
                }
            }
        }
        if (state.loading && state.groups.isEmpty() && q.isNotEmpty()) {
            item(key = "loading") {
                Box(Modifier.fillMaxWidth().padding(top = 48.dp), Alignment.Center) { SpinningLoader(p.fg) }
            }
        }
        if (q.isNotEmpty()) state.groups.forEach { group ->
            item(key = "h-" + group.title) {
                Column {
                    Spacer(Modifier.height(6.dp))
                    ShelfHeader(group.title, colors)
                }
            }
            if (group.title == "Albums" || group.title == "Artists" || group.title == "Playlists") {
                item(key = "s-" + group.title) {
                    ShelfRow(group.copy(title = ""), colors, onOpen = { RecentSearches.add(q); vm.open(it) })
                }
            } else {
                items(group.items, key = { group.title + it::class.simpleName + it.id }) { card ->
                    MediaRow(card, colors, showKind = group.title == "Top results") { RecentSearches.add(q); vm.open(card) }
                }
            }
        }
    }
}

/** Recent searches, one under another. */
@Composable
private fun RecentBox(limit: Int, onPick: (String) -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.surface).padding(vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent searches", color = p.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                "Clear", color = p.muted, fontSize = 12.sp,
                modifier = Modifier.clip(CircleShape).clickable { RecentSearches.clear() }.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        RecentSearches.items.take(limit).forEach { text ->
            Row(
                Modifier.fillMaxWidth().clickable { onPick(text) }.padding(start = 14.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Lucide.History, null, tint = p.muted, modifier = Modifier.size(17.dp))
                Text(
                    text, color = p.fg, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 12.dp)
                )
                Box(Modifier.size(32.dp).clip(CircleShape).clickable { RecentSearches.remove(text) }, Alignment.Center) {
                    Icon(Lucide.X, "Remove", tint = p.muted, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
private fun FontPicker() {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(p.surface).padding(14.dp)) {
        Text("Font", color = p.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        AppFont.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { font ->
                    val on = FontSettings.current == font
                    Row(
                        Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(14.dp))
                            .background(if (on) p.fg else p.fill)
                            .clickable { FontSettings.set(font) }.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Aa", color = if (on) p.bg else p.fg, fontFamily = font.family, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(
                            font.label, color = if (on) p.bg else p.fg, fontFamily = font.family, fontSize = 12.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 10.dp)
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ThemeSegment(mode: ThemeMode, onMode: (ThemeMode) -> Unit) {
    val p = LocalPalette.current
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(46.dp).clip(CircleShape).background(p.surface).padding(4.dp)
    ) {
        val slot = maxWidth / 3
        val x by animateDpAsState(slot * mode.ordinal, snappy(), label = "theme")
        Box(
            Modifier.width(slot).fillMaxHeight()
                .graphicsLayer { translationX = x.toPx() }
                .clip(CircleShape).background(p.fill)
        )
        Row(Modifier.fillMaxSize()) {
            ThemeMode.entries.forEach { item ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable { onMode(item) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(item.name, color = if (item == mode) p.fg else p.muted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- dock

/* Reads the animated values in the layout phase, so moving never recomposes */
private fun Modifier.place(x: State<Dp>, y: State<Dp>, width: State<Dp>) = layout { measurable, _ ->
    val w = width.value.roundToPx().coerceAtLeast(0)
    val h = 56.dp.roundToPx()
    val placeable = measurable.measure(Constraints.fixed(w, h))
    layout(w, h) { placeable.place(x.value.roundToPx(), y.value.roundToPx()) }
}

/** The colour of the playing cover, for the hairlines around the floating surfaces. */
@Composable
private fun rememberAccent(): Color {
    val p = LocalPalette.current
    val cover by produceState(PlayerController.state.value.track?.thumbnail) {
        PlayerController.state.collect { value = it.track?.thumbnail }
    }
    val tint = rememberTint(cover)
    /* light enough to show on black, deep enough to show on white */
    val target = if (cover == null) p.fg else androidx.compose.ui.graphics.lerp(tint.dominant, p.fg, .2f)
    return target
}

/* One material and one shadow for every floating surface */
@Composable
private fun Modifier.glass(backdrop: PrismalGlassLayer): Modifier {
    val p = LocalPalette.current
    val accent = rememberAccent()
    SideEffect { NowPlayingSheet.accent = accent }
    /* mostly clear: just enough of the page colour to keep the labels readable */
    return this
        .liquid(backdrop, CircleShape, p.glass.copy(alpha = p.glass.alpha * .55f), 9.dp)
        .border(1.dp, Brush.linearGradient(listOf(accent.copy(.8f), accent.copy(.12f), accent.copy(.55f))), CircleShape) // Now Playing opens with the same
        .pointerInput(Unit) {} // touches must not fall through to the list underneath
}

@Composable
private fun Dock(
    glass: PrismalGlassLayer,
    tab: Int,
    searching: Boolean,
    compact: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    onTab: (Int) -> Unit,
    onExpand: () -> Unit,
    onSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier.widthIn(max = 420.dp).fillMaxWidth().height(122.dp)) {
        val full = maxWidth
        val row = minOf(336.dp, full)
        val side = (full - row) / 2
        val top = 66.dp

        @Composable
        fun anim(target: Dp) = animateDpAsState(target, snappy(), label = "dock")

        val navX = anim(if (searching || compact) 0.dp else side)
        val navW = anim(if (searching || compact) 56.dp else row - 64.dp)
        val searchX = anim(
            when {
                searching -> 64.dp
                compact -> full - 56.dp
                else -> side + row - 56.dp
            }
        )
        val searchW = anim(if (searching) full - 64.dp else 56.dp)
        val miniX = anim(if (compact) 64.dp else 0.dp)
        val miniY = anim(if (compact) top else 0.dp)
        val miniW = anim(if (compact) full - 128.dp else full)
        val rowY = rememberUpdatedState(top)

        /* The pill is the closed end of the Now Playing container transform. It stays composed so a
           swipe that started on it keeps tracking the finger. */
        Box(
            Modifier.place(miniX, miniY, miniW)
                .onGloballyPositioned { NowPlayingSheet.pill = it.boundsInRoot() }
        ) {
            MiniPlayer(compact, Modifier.fillMaxSize().glass(glass))
        }

        NavPill(
            selected = tab,
            folded = searching || compact,
            tabWidth = (row - 74.dp) / 3,
            onTab = onTab,
            onFoldedClick = if (searching) onCloseSearch else onExpand,
            modifier = Modifier.place(navX, rowY, navW),
            surface = Modifier.glass(glass)
        )

        SearchShell(
            searching, query, onQuery, onSearch, onCloseSearch,
            Modifier.place(searchX, rowY, searchW).glass(glass)
        )
    }
}

private val outlineIcons = listOf(Lucide.House, Lucide.Library, Lucide.Settings)
private val filledIcons = outlineIcons

@Composable
private fun NavPill(
    selected: Int,
    folded: Boolean,
    tabWidth: Dp,
    onTab: (Int) -> Unit,
    onFoldedClick: () -> Unit,
    modifier: Modifier,
    surface: Modifier
) {
    val p = LocalPalette.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tabPx = with(density) { tabWidth.toPx() }
    val padPx = with(density) { 5.dp.toPx() }

    val position = remember { Animatable(selected.toFloat()) } // in tab units
    var finger by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var following by remember { mutableStateOf(false) } // icons track the selector until it has landed

    val current by rememberUpdatedState(selected)
    val isFolded by rememberUpdatedState(folded)
    val tabCallback by rememberUpdatedState(onTab)
    val foldedCallback by rememberUpdatedState(onFoldedClick)

    LaunchedEffect(selected) {
        position.animateTo(selected.toFloat(), snappy())
        following = false
    }

    fun select(index: Int) = tabCallback(index)

    /* one step per frame towards the finger: no restarts, so no jumps */
    LaunchedEffect(dragging) {
        if (!dragging) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (dragging) {
            val now = withFrameNanos { it }
            val step = 1f - exp(-(now - last) / 1e9f * 22f)
            last = now
            if (dragging) position.snapTo(position.value + (finger - position.value) * step)
        }
    }

    Box(
        modifier
            .then(surface)
            .pointerInput(tabPx) {
                detectTapGestures { tap ->
                    if (isFolded) foldedCallback()
                    else select(((tap.x - padPx) / tabPx).toInt().coerceIn(0, 2))
                }
            }
            .pointerInput(tabPx) {
                fun follow(x: Float) { finger = ((x - padPx) / tabPx - .5f).coerceIn(0f, 2f) }
                fun release() {
                    if (!dragging) return
                    dragging = false
                    val index = finger.roundToInt()
                    /* the page switches at once; the selector settles on its own */
                    if (index != current) tabCallback(index)
                    else scope.launch {
                        position.animateTo(index.toFloat(), spring(dampingRatio = .86f, stiffness = 420f))
                        following = false
                    }
                }
                detectHorizontalDragGestures(
                    onDragStart = {
                        if (!isFolded) {
                            follow(it.x)
                            dragging = true
                            following = true
                        }
                    },
                    onDragEnd = { release() },
                    onDragCancel = { release() }
                ) { change, _ ->
                    if (!dragging) return@detectHorizontalDragGestures
                    change.consume()
                    follow(change.position.x)
                }
            }
    ) {
        /* Selector: same 5dp gap on all four sides */
        val pillAlpha by animateFloatAsState(if (folded) 0f else 1f, tween(120), label = "pillAlpha")
        Box(
            Modifier
                .padding(top = 5.dp)
                .requiredSize(tabWidth, 46.dp)
                .align(Alignment.TopStart)
                .graphicsLayer {
                    translationX = padPx + position.value * tabPx
                    alpha = pillAlpha
                }
                .clip(CircleShape)
                .background(p.fill)
        )

        repeat(3) { i ->
            val active = selected == i
            val x by animateDpAsState(if (folded && active) 5.dp else 5.dp + tabWidth * i, snappy(), label = "tabX")
            val width by animateDpAsState(if (folded && active) 46.dp else tabWidth, snappy(), label = "tabW")
            val visible by animateFloatAsState(if (folded && !active) 0f else 1f, tween(120), label = "tabAlpha")
            val chosen by animateFloatAsState(if (active) 1f else 0f, tween(180), label = "chosen")

            /* While dragging, icons follow the finger; on tap only the two tabs involved change */
            val ratio = {
                if (following) (1f - abs(position.value - i)).coerceIn(0f, 1f) else chosen
            }

            Box(
                Modifier
                    .padding(top = 5.dp)
                    .align(Alignment.TopStart)
                    .graphicsLayer {
                        translationX = x.toPx()
                        alpha = visible
                    }
                    .requiredSize(width, 46.dp)
                    .clip(CircleShape)
                    .background(if (folded && active) p.fill else Color.Transparent)
                    .semantics {
                        role = Role.Tab
                        this.selected = active
                        onClick(label = tabTitles[i]) {
                            if (folded) onFoldedClick() else select(i)
                            true
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(outlineIcons[i], tabTitles[i], tint = p.muted, modifier = Modifier.graphicsLayer { alpha = 1f - ratio() })
                Icon(
                    filledIcons[i], null, tint = p.fg,
                    modifier = Modifier.graphicsLayer {
                        val r = ratio()
                        alpha = r
                        scaleX = 0.85f + 0.15f * r
                        scaleY = scaleX
                    }
                )
            }
        }
    }
}

@Composable
private fun SearchShell(
    searching: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    onSearch: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier
) {
    val p = LocalPalette.current
    Box(modifier) {
        AnimatedVisibility(
            visible = searching,
            enter = fadeIn(tween(180, delayMillis = 60)),
            exit = fadeOut(tween(80)),
            modifier = Modifier.fillMaxSize()
        ) {
            Row(
                Modifier.fillMaxSize().padding(start = 18.dp, end = 56.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                /* No auto-focus: the keyboard opens only when the field is tapped */
                BasicTextField(
                    value = query,
                    onValueChange = onQuery,
                    singleLine = true,
                    textStyle = TextStyle(color = p.fg, fontSize = 16.sp, fontFamily = Inter),
                    cursorBrush = SolidColor(p.fg),
                    modifier = Modifier.weight(1f),
                    decorationBox = { field ->
                        if (query.isEmpty()) Text("Search...", color = p.muted, fontSize = 16.sp)
                        field()
                    }
                )
                RoundButton(Lucide.X, "Clear or close search") {
                    if (query.isEmpty()) onClose() else onQuery("")
                }
            }
        }
        Box(Modifier.align(Alignment.CenterEnd).size(56.dp), contentAlignment = Alignment.Center) {
            RoundButton(Lucide.Search, "Search") { onSearch() }
        }
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, label, tint = LocalPalette.current.fg)
    }
}

@Composable
private fun MiniPlayer(compact: Boolean, modifier: Modifier) {
    val p = LocalPalette.current
    val state by PlayerController.state.collectAsStateWithLifecycle()
    val track: Track? = state.track
    val npScope = rememberCoroutineScope()
    val screenH = LocalWindowInfo.current.containerSize.height.toFloat().coerceAtLeast(1f)

    /* Smooth the 500ms position ticks into a continuous hairline */
    val progress by animateFloatAsState(state.progress, tween(450, easing = LinearEasing), label = "progress")

    /* the player draws cover, title and artist itself once it is moving; hide ours so there is only one */
    val own = Modifier.graphicsLayer { alpha = if (NowPlayingSheet.progress.value > .001f) 0f else 1f }
    SideEffect {
        NowPlayingSheet.titleColor = p.fg
        NowPlayingSheet.artistColor = p.muted
        NowPlayingSheet.glass = p.glass
        NowPlayingSheet.backdrop = p.bg
        NowPlayingSheet.surface = if (p.dark) Color(0xFF232323) else Color(0xFFF7F7F7)
        if (compact) NowPlayingSheet.nextRect = Rect.Zero
    }

    Row(
        modifier
            .pointerInput(track != null) {
                if (track == null) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    NowPlayingSheet.armed = true
                    try {
                        do { val event = awaitPointerEvent(PointerEventPass.Final) } while (event.changes.any { it.pressed })
                    } finally {
                        NowPlayingSheet.armed = false
                    }
                }
            }
            .drawWithContent {
                drawContent()
                /* Hairline on the top edge, cropped by the pill's corners */
                drawRect(p.fg.copy(alpha = 0.7f), size = Size(size.width * progress, 0.75.dp.toPx()))
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                enabled = track != null,
            ) { npScope.launch { NowPlayingSheet.expand() } }
            .pointerInput(track != null) {
                if (track == null) return@pointerInput
                /* swipe up: the pill itself grows into the Now Playing screen, following the finger */
                var total = 0f
                val tracker = VelocityTracker()
                val travel = { NowPlayingSheet.pill.top.takeIf { it > 0f } ?: (screenH * .8f) }
                fun end() {
                    val v = tracker.calculateVelocity().y
                    npScope.launch { NowPlayingSheet.settle(v, travel()) }
                }
                detectVerticalDragGestures(
                    onDragStart = { total = 0f; tracker.resetTracking() },
                    onDragEnd = { end() },
                    onDragCancel = { end() },
                ) { change, dy ->
                    change.consume()
                    total += dy
                    tracker.addPosition(change.uptimeMillis, change.position)
                    npScope.launch { NowPlayingSheet.drag(-total / travel()) }
                }
            }
            .padding(start = 5.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val thumb = Modifier.onGloballyPositioned { NowPlayingSheet.thumb = it.boundsInRoot() }.then(own)
        val art = track?.let { rememberArt(it) }
        if (art == null || art.isDefault) Artwork(null, 46.dp, p.music(), CircleShape, Lucide.Music, thumb)
        else Image(art.cover, null, thumb.size(46.dp).clip(CircleShape), contentScale = ContentScale.Crop)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(
                track?.title ?: "Nothing playing",
                color = p.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().onGloballyPositioned { NowPlayingSheet.title = it.boundsInRoot() }.then(own)
            )
            Text(
                when {
                    state.error != null -> state.error!!
                    state.buffering -> "Loading…"
                    track != null -> track.artist
                    else -> "Pick a song to start"
                },
                color = p.muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().onGloballyPositioned { NowPlayingSheet.artist = it.boundsInRoot() }.then(own)
            )
        }
        Box(Modifier.onGloballyPositioned { NowPlayingSheet.playRect = it.boundsInRoot() }.then(own)) {
            RoundButton(if (state.playing) Lucide.Pause else Lucide.Play, if (state.playing) "Pause" else "Play") {
                if (track != null) PlayerController.toggle()
            }
        }
        if (!compact) {
            Box(Modifier.onGloballyPositioned { NowPlayingSheet.nextRect = it.boundsInRoot() }.then(own)) {
                RoundButton(Lucide.SkipForward, "Next") { PlayerController.next() }
            }
        }
    }
}

/*
 * Premium monochrome dock: navbar + search + mini player with live blur.
 *
 * Live blur needs Android 12+. Older versions get a solid translucent fill.
 */
package com.lxzrvi.crescendo.ui

import com.lxzrvi.crescendo.ui.settings.BackgroundRows
import com.lxzrvi.crescendo.ui.settings.BehaviourRows
import com.lxzrvi.crescendo.ui.settings.StorageRows
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.State
import com.lxzrvi.crescendo.ui.detail.StatusShade
import com.lxzrvi.crescendo.data.DeviceSongs
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import dev.chrisbanes.haze.HazeProgressive
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import com.lxzrvi.crescendo.ui.settings.AccentPickerHost
import androidx.compose.runtime.rememberUpdatedState
import com.lxzrvi.crescendo.ui.settings.PlaybackRows
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableFloatStateOf
import com.lxzrvi.crescendo.ui.music.ArtistCircles
import com.lxzrvi.crescendo.data.UiPrefs
import com.lxzrvi.crescendo.ui.music.SuggestionGallery
import com.lxzrvi.crescendo.ui.music.LibraryCard
import com.lxzrvi.crescendo.ui.music.libraryLook
import com.lxzrvi.crescendo.ui.music.NewPlaylistLook
import com.lxzrvi.crescendo.ui.music.SearchSuggestions
import com.lxzrvi.crescendo.ui.settings.SettingsSection
import com.lxzrvi.crescendo.ui.settings.FontCard
import com.lxzrvi.crescendo.ui.settings.FontCardHost
import com.lxzrvi.crescendo.ui.detail.SegmentBar
import com.lxzrvi.crescendo.ui.settings.SizeRows
import com.lxzrvi.crescendo.ui.settings.MotionRows
import com.lxzrvi.crescendo.ui.settings.AccountCard
import androidx.compose.ui.text.style.TextAlign
import com.lxzrvi.crescendo.data.Reque
import com.lxzrvi.crescendo.ui.nowplaying.PlayGlyph
import com.lxzrvi.crescendo.ui.nowplaying.NextGlyph
import com.lxzrvi.crescendo.ui.music.ExplicitMark
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Brush
import coil3.compose.AsyncImage
import com.lxzrvi.crescendo.data.Downloads
import com.lxzrvi.crescendo.data.LocalStore
import com.lxzrvi.crescendo.data.Accent
import com.lxzrvi.crescendo.ui.settings.AccentSettings
import com.lxzrvi.crescendo.ui.detail.SongZoomHost
import com.lxzrvi.crescendo.ui.detail.rememberTint
import java.util.Calendar
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.lxzrvi.crescendo.R
import com.styropyr0.prismal.components.PrismalGlassBottomTabs
import com.styropyr0.prismal.components.PrismalGlassBottomTab
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.requiredWidth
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
import com.composables.icons.lucide.Lucide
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
    Entry("Notifications", "Alerts and sounds", Ios.Bell),
    Entry("Privacy", "Permissions", Ios.Lock),
    Entry("Language", "English", Ios.Globe),
    Entry("Storage", "Cache and downloads", Ios.HardDrive),
    Entry("Audio", "Equalizer and output", Ios.Speaker),
    Entry("Accessibility", "Motion and text", Ios.Accessibility),
    Entry("Backup", "Sync your data", Ios.Cloud),
    Entry("About", "Version 0.1", Ios.Info)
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

    var tab by rememberSaveable { mutableIntStateOf(UiPrefs.startTab) }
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
            val at = animateFloatAsState(tab.toFloat(), tween(420, easing = CubicBezierEasing(.3f, 0f, .12f, 1f)), label = "pages")
            val photo = vm.account.collectAsStateWithLifecycle().value?.photoUrl
            val glow = rememberHomeGlow(photo)
            Box(Modifier.fillMaxSize().nestedScroll(scrollFold)) {
                (0..2).filter { it in built }.forEach { page ->
                    key(page) {
                        /* placed while any part of it is on screen */
                        val shown by remember(page) { derivedStateOf { abs(at.value - page) < .999f } }
                        Box(
                            Modifier.fillMaxSize()
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(constraints)
                                    layout(placeable.width, placeable.height) { if (shown) placeable.place(0, 0) }
                                }
                                .graphicsLayer { translationX = (page - at.value) * size.width }
                                /* outside the pull-to-reload, so the colours stay put while the list is dragged down */
                                .then(if (page == 0 && UiPrefs.homeGlow) Modifier.homeGlow(glow, lists[0]) else Modifier)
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
                enter = slideInHorizontally(tween(420, easing = CubicBezierEasing(.3f, 0f, .12f, 1f))) { -it },
                exit = slideOutHorizontally(tween(360, easing = CubicBezierEasing(.3f, 0f, .12f, 1f))) { -it }
            ) {
                SearchPage(query, vm, searchList) { picked -> query = picked; vm.onQuery(picked) }
            }

            SettingsPageHost(mode, onMode, visible = tab == 2 && !searching)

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

        val moved by remember {
            derivedStateOf { searching && searchList.canScrollBackward || !searching && lists[tab].canScrollBackward }
        }
        val paged = vm.pages.collectAsStateWithLifecycle().value.isNotEmpty()
        StatusShade(haze, moved && !paged, p.bg)

        CoverSheet(haze)
        FontCardHost(haze)
        AccentPickerHost()
        SongZoomHost(vm, haze)
        PlaylistEditorHost(vm)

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

private val pagePadding = PaddingValues(start = 20.dp, end = 20.dp, top = 56.dp, bottom = 204.dp)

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
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Crescendo", color = p.fg, fontSize = 36.sp, lineHeight = 44.sp, fontFamily = Wordmark, maxLines = 1)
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
            if (photo == null) Icon(Ios.User, "Profile", tint = p.fg, modifier = Modifier.size(21.dp))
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
        item(key = "title") {
            val connected by vm.connected.collectAsStateWithLifecycle()
            val context = LocalContext.current
            AppHeader(vm) { if (connected) onProfile() else context.openYouTubeConnect() }
        }
        when (page) {
            0 -> homeItems(vm, home, library, entering)
            1 -> libraryItems(vm, library, entering)
            else -> settingsItems(vm, mode, onMode, entering)
        }
    }
}

/**
 * The two colours at the top of Home: the chosen accent, or else the playing cover's, or else the
 * profile picture's. Every change melts into the next.
 */
@Composable
private fun rememberHomeGlow(photo: String?): Pair<State<Color>, State<Color>> {
    val cover by produceState(PlayerController.state.value.track?.thumbnail) {
        PlayerController.state.collect { value = it.track?.thumbnail }
    }
    val played = rememberTint(cover)
    val profile = rememberTint(photo)
    val own = Accent.argb?.let { Color(it) }
    val first = own ?: if (cover != null) played.dominant else if (photo != null) profile.dominant else Color(0xFF7C6CFF)
    val second = own?.let { androidx.compose.ui.graphics.lerp(it, if (photo != null) profile.dominant else Color(0xFF4FA3FF), .35f) }
        ?: androidx.compose.ui.graphics.lerp(first, if (photo != null) profile.dominant else Color(0xFF4FA3FF), .45f)
    return animateColorAsState(first, tween(1100), label = "glowA") to animateColorAsState(second, tween(1100), label = "glowB")
}

/** Soft clouds of those colours, fading down. They leave with the title as the page scrolls. */
private fun Modifier.homeGlow(colors: Pair<State<Color>, State<Color>>, list: LazyListState): Modifier = drawBehind {
    if (list.firstVisibleItemIndex > 0) return@drawBehind
    val first = colors.first.value
    val second = colors.second.value
    val top = -list.firstVisibleItemScrollOffset.toFloat()
    val wide = size.width
    val tall = 340.dp.toPx()
    fun cloud(color: Color, x: Float, y: Float, radius: Float) {
        val at = Offset(wide * x, top + tall * y)
        drawCircle(Brush.radialGradient(listOf(color, color.copy(0f)), at, radius), radius, at)
    }
    drawRect(Brush.verticalGradient(listOf(first.copy(.34f), first.copy(.12f), Color.Transparent), top, top + tall), Offset(0f, top), Size(wide, tall))
    cloud(first.copy(.45f), .08f, .08f, wide * .55f)
    cloud(second.copy(.36f), .9f, .02f, wide * .6f)
    cloud(second.copy(.16f), .55f, .42f, wide * .42f)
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
    val quick = quickPicks(home.shelves, library.history + library.liked)
    item(key = "reque") {
        LaunchedEffect(Unit) { Reque.refresh() }
        /* the stand-in is taken once, so the cards do not shuffle about while you listen */
        val standIn = remember(quick.isNotEmpty()) { quick }
        val picks = Reque.picks.ifEmpty { standIn }
        if (picks.isNotEmpty()) Box(Modifier.padding(bottom = 12.dp)) {
            SuggestionGallery(picks, LocalPalette.current.music()) { vm.playSong(it, picks) }
        }
    }
    if (quick.isNotEmpty()) item(key = "quick-picks") {
        Box(Modifier.padding(bottom = 12.dp)) { QuickPicks(quick, LocalPalette.current.music()) { vm.playSong(it, quick) } }
    }
    val top = topPicks(home.shelves)
    if (top.isNotEmpty()) item(key = "top-picks") {
        Box(Modifier.padding(bottom = 12.dp)) { TopPicks(top, LocalPalette.current.music()) { vm.open(it) } }
    }
    itemsIndexed(
        home.shelves.filterNot { it.title.equals("Quick picks", ignoreCase = true) }.distinctBy { it.title },
        key = { _, shelf -> "shelf-" + shelf.title },
    ) { i, shelf ->
        ShelfRow(shelf, LocalPalette.current.music(), onOpen = { vm.open(it) }, modifier = Modifier.padding(bottom = 12.dp).stagger(i + 1, entering))
    }
    if (Reque.artists.isNotEmpty()) item(key = "suggested-artists") {
        Box(Modifier.padding(bottom = 12.dp)) {
            ShelfRow(Shelf("Suggested artists", Reque.artists), LocalPalette.current.music(), onOpen = { vm.open(it) })
        }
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
        Column(Modifier.stagger(1, entering).padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            fun open(id: String, name: String, count: Int) = vm.open(localCard(id, name, count))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LibraryCard(libraryLook(LocalStore.LIKED)!!, "Liked songs", "${liked.size} songs", Modifier.weight(1f)) {
                    open(LocalStore.LIKED, "Liked songs", liked.size)
                }
                LibraryCard(libraryLook(LocalStore.HISTORY)!!, "History", "${history.size} songs", Modifier.weight(1f)) {
                    open(LocalStore.HISTORY, "History", history.size)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LibraryCard(libraryLook(LocalStore.DOWNLOADS)!!, "Downloads", "${downloads.size} songs", Modifier.weight(1f)) {
                    open(LocalStore.DOWNLOADS, "Downloads", downloads.size)
                }
                LibraryCard(NewPlaylistLook, "New playlist", "On this phone", Modifier.weight(1f)) {
                    PlaylistEditor.id = LocalStore.create().id
                }
            }
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val here = DeviceSongs.tracks
            fun show() = scope.launch {
                DeviceSongs.load(context)
                open("local:device", "Offline", DeviceSongs.tracks.size)
            }
            val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) show() }
            LaunchedEffect(Unit) { DeviceSongs.load(context) }
            LibraryCard(
                libraryLook("local:device")!!, "Offline", if (here.isEmpty()) "Songs on this phone" else "${here.size} songs on this phone",
                Modifier.fillMaxWidth(), ratio = 3f,
            ) { if (DeviceSongs.allowed(context)) show() else ask.launch(DeviceSongs.permission) }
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
                    RoundButton(Ios.Shuffle, "Shuffle $title") { vm.playAll(list, shuffle = true) }
                    RoundButton(Ios.CirclePlay, "Play $title") { vm.playAll(list) }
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

private fun androidx.compose.foundation.lazy.LazyListScope.settingsItems(
    vm: MusicViewModel,
    mode: ThemeMode,
    onMode: (ThemeMode) -> Unit,
    entering: Boolean
) {
    item(key = "yt-account") {
        val account by vm.account.collectAsStateWithLifecycle()
        val connected by vm.connected.collectAsStateWithLifecycle()
        val context = LocalContext.current
        val colors = LocalPalette.current.music()
        AccountCard(
            if (connected) account?.name ?: "YouTube Music" else "Sign in",
            if (connected) account?.email ?: account?.handle ?: "Connected" else "YouTube Music: your mixes, likes and playlists",
            account?.photoUrl?.takeIf { connected }, colors,
            Modifier.stagger(0, entering).then(if (connected) Modifier else Modifier.clickable { context.openYouTubeConnect() }),
        ) {
            if (connected) RoundButton(Ios.Unlink, "Disconnect YouTube Music") { vm.disconnectYouTube() }
            else Icon(Ios.ChevronRight, null, tint = colors.fg, modifier = Modifier.size(18.dp))
        }
    }
    item(key = "groups") {
        val colors = LocalPalette.current.music()
        Column(Modifier.stagger(1, entering).padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.surface).padding(vertical = 4.dp)) {
            SettingsPage.entries.forEach { page ->
                Row(
                    Modifier.fillMaxWidth().clickable { SettingsNav.open = page }.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(32.dp).clip(RoundedCornerShape(9.dp)).background(page.tone), Alignment.Center) {
                        Icon(page.icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(page.title, color = colors.fg, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        Text(page.detail, color = colors.muted, fontSize = 11.5.sp, maxLines = 1)
                    }
                    Icon(Ios.ChevronRight, null, tint = colors.muted, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

private enum class SettingsPage(val title: String, val detail: String, val icon: ImageVector, val tone: Color) {
    Look("Personalisation", "Theme, font, accent and sizes", Ios.Picture, Color(0xFF7C6CFF)),
    Motion("Motion and glass", "Liquid effect, colours, blur", Ios.Disc, Color(0xFF2E9E6B)),
    Playback("Playback and sound", "Equaliser, quality, crossfade", Ios.Speaker, Color(0xFFE0527A)),
    Artwork("Artwork", "Cover quality", Ios.PicturePlus, Color(0xFFD9822B)),
    Behaviour("Gestures and behaviour", "Mini player, player, start-up", Ios.User, Color(0xFF3B82C4)),
    Storage("Storage and privacy", "Search history, image cache", Ios.History, Color(0xFF8A6FD1)),
    More("More", "About and everything else", Ios.Info, Color(0xFF5B6070)),
}

private object SettingsNav {
    var open by mutableStateOf<SettingsPage?>(null)
}

@Composable
private fun SettingsPageHost(mode: ThemeMode, onMode: (ThemeMode) -> Unit, visible: Boolean) {
    val target = SettingsNav.open.takeIf { visible }
    var last by remember { mutableStateOf(SettingsPage.Look) }
    if (target != null) last = target
    BackHandler(target != null) { SettingsNav.open = null }
    AnimatedVisibility(
        visible = target != null,
        enter = slideInHorizontally(tween(300)) { it / 3 } + fadeIn(tween(200)),
        exit = slideOutHorizontally(tween(260)) { it / 3 } + fadeOut(tween(180)),
    ) {
        val p = LocalPalette.current
        val colors = p.music()
        Column(
            Modifier.fillMaxSize().background(p.bg).pointerInput(Unit) {}.verticalScroll(rememberScrollState()).padding(pagePadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoundButton(Ios.ChevronLeft, "Back") { SettingsNav.open = null }
                Text(last.title, color = p.fg, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 10.dp))
            }
            when (last) {
                SettingsPage.Look -> {
                    SettingsSection("Theme", colors) { Box(Modifier.padding(14.dp)) { ThemeSegment(mode, onMode) } }
                    SettingsSection("Text", colors) {
                        Row(
                            Modifier.fillMaxWidth().clickable { FontCard.open = true }.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Font", color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                            Text(FontSettings.current.label, color = colors.muted, fontSize = 13.sp)
                            Icon(Ios.ChevronRight, null, tint = colors.muted, modifier = Modifier.padding(start = 6.dp).size(16.dp))
                        }
                        SizeRows(colors)
                    }
                    SettingsSection("Accent colour", colors) { Box(Modifier.padding(top = 14.dp)) { AccentSettings(colors) } }
                }
                SettingsPage.Motion -> {
                    SettingsSection("Glass", colors) { MotionRows(colors) }
                    SettingsSection("Background", colors) { BackgroundRows(colors) }
                }
                SettingsPage.Behaviour -> SettingsSection("Gestures and player", colors) { BehaviourRows(colors) }
                SettingsPage.Storage -> SettingsSection("Storage", colors) { StorageRows(colors) }
                SettingsPage.Playback -> SettingsSection("Playback", colors) { PlaybackRows(colors) }
                SettingsPage.Artwork -> SettingsSection("Covers", colors) { ArtworkSettingsCard(colors) }
                SettingsPage.More -> SettingsSection("More", colors) { settingsEntries.forEachIndexed { i, entry -> Row1(entry, i) } }
            }
        }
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
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(tile),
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

private val SearchKinds = listOf("All", "Songs", "Artists", "Albums", "Playlists", "Videos")

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SearchPage(query: String, vm: MusicViewModel, list: LazyListState, onPick: (String) -> Unit) {
    val p = LocalPalette.current
    val colors = p.music()
    val state by vm.search.collectAsStateWithLifecycle()
    val home by vm.home.collectAsStateWithLifecycle()
    val q = query.trim()
    var kind by rememberSaveable { mutableIntStateOf(0) }
    val safe = with(LocalDensity.current) { (WindowInsets.statusBars.getTop(this) + 6.dp.toPx()) }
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
        if (q.isEmpty() && RecentSearches.items.isNotEmpty()) item(key = "recent") { RecentBox(onPick) }
        /* stops just under the status bar while the results move beneath it */
        stickyHeader(key = "kinds") {
            SegmentBar(
                SearchKinds, kind, null,
                track = p.surface, pill = p.fg.copy(.14f), pillHeld = p.fg.copy(.24f), text = p.fg,
                select = { kind = it },
                modifier = Modifier.graphicsLayer {
                    val info = list.layoutInfo
                    val own = info.visibleItemsInfo.firstOrNull { it.key == "kinds" } ?: return@graphicsLayer
                    translationY = (safe - (own.offset - info.viewportStartOffset)).coerceAtLeast(0f)
                },
            )
        }
        if (q.isNotEmpty()) item(key = "suggest") { SearchSuggestions(q, colors, onPick) }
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
        if (q.isNotEmpty()) state.groups.filter { kind == 0 || it.title == SearchKinds[kind] }.forEach { group ->
            item(key = "h-" + group.title) {
                Column {
                    Spacer(Modifier.height(6.dp))
                    ShelfHeader(group.title, colors)
                }
            }
            if (group.title == "Artists") {
                item(key = "s-" + group.title) {
                    ArtistCircles(group.items, colors) { RecentSearches.add(q); vm.open(it) }
                }
            } else if (group.title == "Albums" || group.title == "Playlists") {
                item(key = "s-" + group.title) {
                    ShelfRow(group.copy(title = ""), colors, onOpen = { RecentSearches.add(q); vm.open(it) })
                }
            } else {
                items(group.items, key = { group.title + it::class.simpleName + it.id }) { card ->
                    MediaRow(card, colors) { RecentSearches.add(q); vm.open(card) }
                }
            }
        }
    }
}

/** Recent searches, one under another. */
@Composable
private fun RecentBox(onPick: (String) -> Unit) {
    val p = LocalPalette.current
    var all by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.surface).padding(vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent searches", color = p.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(
                "Clear", color = p.muted, fontSize = 12.sp,
                modifier = Modifier.clip(CircleShape).clickable { RecentSearches.clear() }.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
        /* four rows and no taller; the rest wait behind "All" */
        RecentSearches.items.take(if (all) RecentSearches.items.size else 4).forEach { text ->
            Row(
                Modifier.fillMaxWidth().clickable { onPick(text) }.padding(start = 14.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Ios.History, null, tint = p.muted, modifier = Modifier.size(17.dp))
                Text(
                    text, color = p.fg, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 12.dp)
                )
                Box(Modifier.size(32.dp).clip(CircleShape).clickable { RecentSearches.remove(text) }, Alignment.Center) {
                    Icon(Ios.Close, "Remove", tint = p.muted, modifier = Modifier.size(15.dp))
                }
            }
        }
        if (RecentSearches.items.size > 4) Text(
            if (all) "Show less" else "All (${RecentSearches.items.size})",
            color = p.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clickable { all = !all }.padding(vertical = 10.dp),
        )
    }
}

@Composable
private fun ThemeSegment(mode: ThemeMode, onMode: (ThemeMode) -> Unit) {
    val p = LocalPalette.current
    val glass = rememberPrismalGlassLayer()
    Box {
        Box(Modifier.matchParentSize().prismalGlassLayer(glass).background(p.surface))
        SegmentBar(
            ThemeMode.entries.map { it.name }, mode.ordinal, glass,
            track = p.fill, pill = p.bg.copy(.9f), pillHeld = p.bg.copy(.55f), text = p.fg,
            select = { onMode(ThemeMode.entries[it]) },
        )
    }
}

// ---------------------------------------------------------------- dock

/* Reads the animated values in the layout phase, so moving never recomposes */
private fun Modifier.place(x: State<Dp>, y: State<Dp>, width: State<Dp>) = layout { measurable, _ ->
    val w = width.value.roundToPx().coerceAtLeast(0)
    val h = 64.dp.roundToPx()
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
    val own = Accent.argb
    val target = if (own != null) Color(own) else if (cover == null) p.fg else androidx.compose.ui.graphics.lerp(tint.dominant, p.fg, .2f)
    return animateColorAsState(target, tween(900), label = "accent").value
}

/* One material and one shadow for every floating surface */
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
    BoxWithConstraints(modifier.widthIn(max = 420.dp).fillMaxWidth().height(136.dp)) {
        val full = maxWidth
        val row = minOf(352.dp, full)
        val side = (full - row) / 2
        val top = 72.dp

        @Composable
        fun anim(target: Dp) = animateDpAsState(target, snappy(), label = "dock")

        val navX = anim(if (searching || compact) 0.dp else side)
        val navW = anim(if (searching || compact) 64.dp else row - 72.dp)
        val searchX = anim(
            when {
                searching -> 72.dp
                compact -> full - 64.dp
                else -> side + row - 64.dp
            }
        )
        val searchW = anim(if (searching) full - 72.dp else 64.dp)
        val miniX = anim(if (compact) 72.dp else 0.dp)
        val miniY = anim(if (compact) top else 0.dp)
        val miniW = anim(if (compact) full - 144.dp else full)
        val rowY = rememberUpdatedState(top)
        val p = LocalPalette.current
        val accent = rememberAccent()
        val tint = barTint(p.dark)
        SideEffect {
            NowPlayingSheet.accent = accent
            NowPlayingSheet.liquid = glass
            NowPlayingSheet.glass = tint
        }

        /* The pill is the closed end of the Now Playing container transform. It stays composed so a
           swipe that started on it keeps tracking the finger. */
        /* there is no mini player until a song has been started */
        val playingSomething by produceState(PlayerController.state.value.track != null) {
            PlayerController.state.collect { value = it.track != null }
        }
        val arrive by animateFloatAsState(if (playingSomething) 1f else 0f, snappy(), label = "mini")
        if (playingSomething || arrive > .01f) Box(
            Modifier.place(miniX, miniY, miniW)
                .onGloballyPositioned { NowPlayingSheet.pill = it.boundsInRoot() }
                /* once the player is growing out of the pill, that shape is the only one: the pill is not drawn at all */
                .drawWithContent { if (NowPlayingSheet.progress.value <= .001f) drawContent() }
                .graphicsLayer {
                    alpha = arrive.coerceIn(0f, 1f)
                    translationY = (1f - arrive) * 24.dp.toPx()
                }
        ) {
            MiniPlayer(compact, Modifier.fillMaxSize().liquidPill(glass, tint, NowPlayingSheet.press))
        }

        NavPill(
            selected = tab,
            folded = searching || compact,
            width = row - 72.dp,
            glass = glass,
            accent = accent,
            onTab = onTab,
            onFoldedClick = if (searching) onCloseSearch else onExpand,
            modifier = Modifier.place(navX, rowY, navW),
        )

        SearchShell(
            searching, query, onQuery, onSearch, onCloseSearch,
            Modifier.place(searchX, rowY, searchW).liquidPill(glass, tint)
        )
    }
}

private val outlineIcons = listOf(Ios.Home, Ios.Library, Ios.Gear)
private val filledIcons = outlineIcons

/** Prismal's tab bar, with its big travelling droplet; folds into one glass circle. */
@Composable
private fun NavPill(
    selected: Int,
    folded: Boolean,
    width: Dp,
    glass: PrismalGlassLayer,
    accent: Color,
    onTab: (Int) -> Unit,
    onFoldedClick: () -> Unit,
    modifier: Modifier,
) {
    val p = LocalPalette.current
    val current = rememberUpdatedState(selected)
    val select = remember { { current.value } }
    val pick by rememberUpdatedState(onTab)
    val open by animateFloatAsState(if (folded) 0f else 1f, tween(220), label = "navOpen")
    Box(modifier) {
        if (open > 0f) Box(
            Modifier.wrapContentWidth(Alignment.Start, unbounded = true).requiredWidth(width)
                .graphicsLayer { alpha = open }
        ) {
            if (!UiPrefs.liquid) SolidTabs(selected, accent) { if (it != current.value) pick(it) }
            else PrismalGlassBottomTabs(
                selectedTabIndex = select,
                onTabSelected = { if (it != current.value) pick(it) },
                backdrop = glass,
                tabsCount = 3,
                dropletContentTint = accent,
                pressGlow = if (p.dark) .25f else .7f,
                renderWithLowOverhead = true,
                isLightTheme = !p.dark,
            ) {
                repeat(3) { i ->
                    PrismalGlassBottomTab(onClick = { pick(i) }) {
                        Icon(outlineIcons[i], tabTitles[i], tint = p.fg, modifier = Modifier.size(24.dp))
                        Text(tabTitles[i], color = p.fg, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
        if (open < 1f) Box(
            Modifier.size(64.dp)
                .graphicsLayer { alpha = 1f - open }
                .liquidPill(glass, barTint(p.dark))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onFoldedClick),
            Alignment.Center
        ) {
            Icon(outlineIcons[selected], tabTitles[selected], tint = accent)
        }
    }
}

/** The tab bar without any glass, for when the liquid effect is off. */
@Composable
private fun SolidTabs(selected: Int, accent: Color, onTab: (Int) -> Unit) {
    val p = LocalPalette.current
    val at by animateFloatAsState(selected.toFloat(), snappy(), label = "tab")
    BoxWithConstraints(Modifier.fillMaxWidth().height(64.dp).clip(CircleShape).background(barTint(p.dark).copy(alpha = .96f)).padding(4.dp)) {
        val slot = maxWidth / 3
        Box(Modifier.width(slot).fillMaxHeight().graphicsLayer { translationX = at * size.width }.clip(CircleShape).background(p.fill))
        Row(Modifier.fillMaxSize()) {
            repeat(3) { i ->
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable { onTab(i) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    val tone = if (i == selected) accent else p.fg
                    Icon(outlineIcons[i], tabTitles[i], tint = tone, modifier = Modifier.size(24.dp))
                    Text(tabTitles[i], color = tone, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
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
                RoundButton(Ios.Close, "Clear or close search") {
                    if (query.isEmpty()) onClose() else onQuery("")
                }
            }
        }
        Box(Modifier.align(Alignment.CenterEnd).size(64.dp), contentAlignment = Alignment.Center) {
            RoundButton(Ios.Search, "Search") { onSearch() }
        }
    }
}

/** A button drawn with the player's own shapes. */
@Composable
private fun MiniButton(label: String, onClick: () -> Unit, glyph: @Composable () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape)
            .semantics { contentDescription = label }
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { glyph() }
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
                NowPlayingSheet.backdrop = p.bg
        NowPlayingSheet.surface = if (p.dark) Color(0xFF232323) else Color(0xFFF7F7F7)
        if (compact) NowPlayingSheet.nextRect = Rect.Zero
    }

    /* sideways swipe: the song slides out and the next or previous one slides in */
    val side = remember { Animatable(0f) }
    var wideness by remember { mutableFloatStateOf(1f) }
    /* nothing that way: the contents only give a little and stretch */
    fun blocked(x: Float) = if (x < 0f) !state.hasNext else x > 0f && !state.hasPrevious
    val canNext by rememberUpdatedState(state.hasNext)
    val canPrevious by rememberUpdatedState(state.hasPrevious)
    val slide = Modifier.graphicsLayer {
        val x = side.value
        val part = (abs(x) / wideness).coerceIn(0f, 1f)
        if (blocked(x)) {
            translationX = x * .07f
            scaleX = 1f + part * .09f
            transformOrigin = TransformOrigin(if (x < 0f) 1f else 0f, .5f)
        } else {
            translationX = x
            alpha = 1f - part
        }
    }

    Row(
        modifier
            .onSizeChanged { wideness = it.width.toFloat().coerceAtLeast(1f) * .6f }
            .pointerInput(track != null, UiPrefs.miniSwipe) {
                if (track == null || !UiPrefs.miniSwipe) return@pointerInput
                var total = 0f
                val tracker = VelocityTracker()
                fun end() {
                    val v = tracker.calculateVelocity().x
                    val there = if (total < 0f) canNext else canPrevious
                    val go = there && (abs(total) > size.width * .2f || (abs(v) > 800f && abs(total) > 24.dp.toPx()))
                    npScope.launch {
                        if (go) {
                            val way = if (total < 0f) -1f else 1f
                            side.animateTo(way * wideness, tween(130))
                            if (way < 0f) PlayerController.next() else PlayerController.previousSong()
                            side.snapTo(-way * wideness)
                        }
                        side.animateTo(0f, spring(.85f, 380f))
                    }
                }
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f; tracker.resetTracking() },
                    onDragEnd = { end() },
                    onDragCancel = { npScope.launch { side.animateTo(0f, spring(.85f, 380f)) } },
                ) { change, dx ->
                    change.consume()
                    total += dx
                    tracker.addPosition(change.uptimeMillis, change.position)
                    npScope.launch { side.snapTo(total) }
                }
            }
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
                drawRect(Accent.argb?.let { Color(it) } ?: p.fg.copy(alpha = 0.7f), size = Size(size.width * progress, 1.5.dp.toPx()))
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
                var rose = false        // once the player has come up, coming back down never closes it
                val tracker = VelocityTracker()
                val travel = { NowPlayingSheet.pill.top.takeIf { it > 0f } ?: (screenH * .8f) }
                fun end() {
                    val v = tracker.calculateVelocity().y
                    /* pulled down: the player closes and the pill goes with it */
                    if (UiPrefs.miniClose && !rose && total > 36.dp.toPx()) PlayerController.close()
                    else npScope.launch {
                        /* a short, quick flick is enough to open */
                        if (rose && (total < -56.dp.toPx() && v < 300f || v < -350f)) NowPlayingSheet.expand(-v / travel())
                        else NowPlayingSheet.settle(v, travel())
                    }
                }
                detectVerticalDragGestures(
                    onDragStart = {
                        total = 0f; rose = false; tracker.resetTracking()
                        /* the press swell is let go: the contents rise from exactly where they rest, without spreading */
                        npScope.launch { NowPlayingSheet.press.animateTo(0f, spring(1f, 700f)) }
                    },
                    onDragEnd = { end() },
                    onDragCancel = { end() },
                ) { change, dy ->
                    change.consume()
                    total += dy
                    if (total < 0f) rose = true
                    tracker.addPosition(change.uptimeMillis, change.position)
                    npScope.launch { NowPlayingSheet.drag(-total / travel()) }
                }
            }
            .padding(start = 9.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val thumb = slide.onGloballyPositioned { NowPlayingSheet.thumb = it.boundsInRoot() }.then(own)
        val art = track?.let { rememberArt(it) }
        if (art == null || art.isDefault) Artwork(null, 46.dp, p.music(), CircleShape, Ios.Note, thumb)
        else Image(art.cover, null, thumb.size(46.dp).clip(CircleShape), contentScale = ContentScale.Crop)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp).then(slide)) {
            Row(
                Modifier.fillMaxWidth().onGloballyPositioned { NowPlayingSheet.title = it.boundsInRoot() }.then(own),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    track?.title ?: "Nothing playing",
                    color = p.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (track?.explicit == true) ExplicitMark(p.muted)
            }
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
            MiniButton(if (state.playing) "Pause" else "Play", { if (track != null) PlayerController.toggle() }) {
                PlayGlyph(state.playing, p.fg)
            }
        }
        if (!compact) {
            Box(Modifier.onGloballyPositioned { NowPlayingSheet.nextRect = it.boundsInRoot() }.then(own)) {
                MiniButton("Next", { PlayerController.next() }) { NextGlyph(p.fg) }
            }
        }
    }
}

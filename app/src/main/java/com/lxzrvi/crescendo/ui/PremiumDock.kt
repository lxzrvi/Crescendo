/*
 * Premium monochrome dock: navbar + search + mini player with live blur.
 *
 * Live blur needs Android 12+. Older versions get a solid translucent fill.
 */
package com.lxzrvi.crescendo.ui

import com.lxzrvi.crescendo.ui.discover.ShortsHost
import com.lxzrvi.crescendo.ui.discover.TryDiscover
import com.lxzrvi.crescendo.ui.discover.Discover
import com.lxzrvi.crescendo.ui.discover.DiscoverScreen
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import com.lxzrvi.crescendo.ui.detail.DismissalHost
import com.lxzrvi.crescendo.ui.settings.SettingsSearchBar
import com.lxzrvi.crescendo.ui.settings.SettingsNav
import com.lxzrvi.crescendo.data.Online
import com.lxzrvi.crescendo.ui.music.OfflineBanner
import com.lxzrvi.crescendo.ui.music.AllowDeviceSongs
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.Column
import com.lxzrvi.crescendo.ui.settings.SettingsHome
import com.lxzrvi.crescendo.ui.settings.SettingsSubPage
import com.lxzrvi.crescendo.ui.settings.homeOrder
import com.lxzrvi.crescendo.ui.settings.rememberTick
import com.lxzrvi.crescendo.data.Options
import androidx.compose.runtime.mutableStateMapOf
import com.lxzrvi.crescendo.ui.music.SearchPage
import com.lxzrvi.crescendo.ui.music.SearchUi
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.luminance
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.mutableFloatStateOf
import com.lxzrvi.crescendo.ui.music.ArtistCircles
import com.lxzrvi.crescendo.data.UiPrefs
import com.lxzrvi.crescendo.ui.music.SuggestionGallery
import com.lxzrvi.crescendo.ui.music.LibraryCard
import com.lxzrvi.crescendo.ui.music.libraryLook
import com.lxzrvi.crescendo.ui.music.NewPlaylistLook
import com.lxzrvi.crescendo.ui.music.SearchSuggestions
import com.lxzrvi.crescendo.ui.settings.FontCard
import com.lxzrvi.crescendo.ui.settings.FontCardHost
import com.lxzrvi.crescendo.ui.detail.SegmentBar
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


private val tabTitles = listOf("Home", "Library", "Settings", "Discover")

// ---------------------------------------------------------------- app

@Composable
fun PremiumDockApp() {
    val mode = ThemeMode.entries[Options.int("theme").coerceIn(0, 2)]
    val dark = when (mode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val base = if (dark) Dark else Light
    val ground = Options.int(if (dark) "groundDark" else "groundLight")
    val grounded = if (ground == 0) base else base.copy(bg = Color(ground))
    /* over a picture the cards let some of it through */
    val palette = if (!Wallpaper.on) grounded else grounded.copy(surface = grounded.surface.copy(alpha = Wallpaper.cardAlpha))
    CompositionLocalProvider(LocalPalette provides palette) {
        Screen()
    }
}

@Composable
private fun Screen() {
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
    val lists = listOf(rememberLazyListState(), rememberLazyListState(), rememberLazyListState(), rememberLazyListState())
    /* page ids stay put; this is the order they stand in along the bar */
    val order = if (Options.flag("discoverTab")) listOf(0, 1, 3, 2) else listOf(0, 1, 2)
    if (tab !in order) tab = 0

    fun closeSearch() {
        searching = false
        if (SearchUi.submitted) RecentSearches.add(query)   // the text and the results stay for next time
    }
    /* registered first, so every other back step is taken before the app offers to leave */
    var leaving by remember { mutableStateOf(false) }
    BackHandler(enabled = !leaving) { leaving = true }
    /* from Library or Settings, back leads home first */
    BackHandler(enabled = tab != 0 && !leaving) { tab = 0; compact = false }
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
            WallpaperLayer(p.dark)
            /* every tab stays composed once built, so a switch only has to place it */
            var built by remember { mutableStateOf(setOf(tab)) }
            LaunchedEffect(Unit) {
                delay(900)
                built = setOf(0, 1, 2, 3)
            }
            if (tab !in built) built = built + tab
            val at = animateFloatAsState(order.indexOf(tab).toFloat(), tween(420, easing = CubicBezierEasing(.3f, 0f, .12f, 1f)), label = "pages")
            val photo = vm.account.collectAsStateWithLifecycle().value?.photoUrl
            val glow = rememberHomeGlow(photo)
            Box(Modifier.fillMaxSize().nestedScroll(scrollFold)) {
                order.filter { it in built }.forEach { page ->
                    key(page) {
                        /* placed while any part of it is on screen */
                        val shown by remember(page, order) { derivedStateOf { abs(at.value - order.indexOf(page)) < .999f } }
                        Box(
                            Modifier.fillMaxSize()
                                .layout { measurable, constraints ->
                                    val placeable = measurable.measure(constraints)
                                    layout(placeable.width, placeable.height) { if (shown) placeable.place(0, 0) }
                                }
                                .graphicsLayer { translationX = (order.indexOf(page) - at.value) * size.width }
                                /* outside the pull-to-reload, so the colours stay put while the list is dragged down */
                                .then(if (page == 0 && UiPrefs.homeGlow) Modifier.homeGlow(glow, lists[0]) else Modifier)
                        ) {
                            val list = @Composable { Page(page, lists[page], vm) { tab = 2; vm.closePages() } }
                            when (page) {
                                0 -> PullReload(p.fg, { vm.refreshHome(); vm.home.first { !it.loading } }, content = list)
                                1 -> PullReload(p.fg, { vm.refreshLibrary(force = true); vm.library.first { !it.loading } }, content = list)
                                3 -> DiscoverScreen(vm, p.music(), vm.library.collectAsStateWithLifecycle().value.artists, lists[3], asTab = true)
                                else -> list()
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = searching,
                enter = slideInHorizontally(tween(460, delayMillis = 40, easing = CubicBezierEasing(.3f, 0f, .12f, 1f))) { it },
                exit = slideOutHorizontally(tween(360, easing = CubicBezierEasing(.3f, 0f, .12f, 1f))) { it }
            ) {
                SearchPage(query, vm, searchList, p.music()) { picked -> query = picked; vm.onQuery(picked) }
            }

            SettingsSubPage(p.music(), visible = tab == 2 && !searching)

            AnimatedVisibility(
                visible = Discover.open,
                enter = slideInHorizontally(tween(440, easing = CubicBezierEasing(.3f, 0f, .12f, 1f))) { it },
                exit = slideOutHorizontally(tween(340, easing = CubicBezierEasing(.3f, 0f, .12f, 1f))) { it }
            ) {
                val saved = vm.library.collectAsStateWithLifecycle().value.artists
                DiscoverScreen(vm, p.music(), saved, rememberLazyListState())
            }

            /* artist / album / playlist pages sit over the tabs, under the dock */
            DetailHost(vm)
        }

        Dock(
            glass = glass,
            tab = order.indexOf(tab),
            order = order,
            searching = searching,
            compact = compact && !searching,
            query = query,
            onQuery = { query = it; SearchUi.submitted = false; vm.onQuery(it) },
            onTab = { tab = order[it]; compact = false; Discover.open = false; vm.closePages() },
            onExpand = { compact = false },
            onSearch = { searching = true; compact = false; Discover.open = false; vm.closePages() },
            onCloseSearch = { closeSearch() },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                .padding(start = if (order.size > 3) 6.dp else 12.dp, end = if (order.size > 3) 6.dp else 12.dp, bottom = 18.dp)
        )

        val moved by remember {
            derivedStateOf { searching && searchList.canScrollBackward || !searching && lists[tab].canScrollBackward }
        }
        val paged = vm.pages.collectAsStateWithLifecycle().value.isNotEmpty()
        StatusShade(haze, if (searching) searchList else lists[tab], moved && !paged && !searching && !Discover.open && !(tab == 2 && SettingsNav.open != null), p.bg)

        /* the settings search stays where it is, clear of the clock and above the header blur */
        AnimatedVisibility(tab == 2 && !searching && !paged && !Discover.open && SettingsNav.open == null, enter = fadeIn(tween(220)), exit = fadeOut(tween(140))) {
            SettingsSearchBar(p.music(), haze)
        }

        CoverSheet(haze)
        FontCardHost(haze)
        AccentPickerHost()
        SongZoomHost(vm, haze)
        DismissalHost(haze)
        PlaylistEditorHost(vm)
        ShortsHost(vm)
        ExitCard(leaving, haze) { leaving = false }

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
private fun Page(page: Int, state: LazyListState, vm: MusicViewModel, onProfile: () -> Unit) {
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
        /* settings cards sit close to the edges, under their pinned search */
        contentPadding = if (page == 2) PaddingValues(start = 10.dp, end = 10.dp, top = 140.dp, bottom = 204.dp) else pagePadding,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        /* Settings starts straight at its cards */
        if (page != 2) item(key = "title") {
            val connected by vm.connected.collectAsStateWithLifecycle()
            val context = LocalContext.current
            AppHeader(vm) { if (connected) onProfile() else context.openYouTubeConnect() }
        }
        if (page == 0 && !Options.flag("discoverSeen") && !Options.flag("discoverTab")) item(key = "try-discover") {
            TryDiscover(LocalPalette.current.music()) { open ->
                Options.set("discoverSeen", true)
                if (open) Discover.open = true
            }
        }
        when (page) {
            0 -> homeItems(vm, home, library, entering)
            1 -> libraryItems(vm, library, entering)
            else -> item(key = "settings") { SettingsHome(vm, LocalPalette.current.music()) }
        }
        item(key = "footer") { Footer(LocalPalette.current.muted) }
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
@Composable
private fun Modifier.homeGlow(colors: Pair<State<Color>, State<Color>>, list: LazyListState): Modifier {
    /* the heights already passed, so the colours keep sliding after the title itself has gone */
    val heights = remember(list) { HashMap<Int, Int>() }
    return drawBehind {
    val index = list.firstVisibleItemIndex
    list.layoutInfo.visibleItemsInfo.forEach { heights[it.index] = it.size }
    val gap = 10.dp.toPx()
    var passed = list.firstVisibleItemScrollOffset.toFloat()
    for (i in 0 until index) passed += (heights[i] ?: return@drawBehind) + gap
    val tall = 340.dp.toPx()
    if (passed >= tall) return@drawBehind
    val first = colors.first.value
    val second = colors.second.value
    val top = -passed
    val wide = size.width
    fun cloud(color: Color, x: Float, y: Float, radius: Float) {
        val at = Offset(wide * x, top + tall * y)
        drawCircle(Brush.radialGradient(listOf(color, color.copy(0f)), at, radius), radius, at)
    }
    drawRect(Brush.verticalGradient(listOf(first.copy(.34f), first.copy(.12f), Color.Transparent), top, top + tall), Offset(0f, top), Size(wide, tall))
    cloud(first.copy(.45f), .08f, .08f, wide * .55f)
    cloud(second.copy(.36f), .9f, .02f, wide * .6f)
    cloud(second.copy(.16f), .55f, .42f, wide * .42f)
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
                "See your mixes, liked songs, playlists and history, all in one place",
                modifier = Modifier.stagger(0, entering),
            ) { context.openYouTubeConnect() }
        }
    }
    item(key = "home-state") {
        val colors = LocalPalette.current.music()
        LaunchedEffect(Unit) { if (home.error != null) vm.refreshHome() }   // the internet is back
        when {
            home.loading && home.shelves.isEmpty() -> StatusRow("Loading your music…", colors, loading = true)
            home.error != null && home.shelves.isEmpty() -> StatusRow("${home.error}. Tap to retry", colors) { vm.refreshHome() }
            else -> {}
        }
    }
    if (!Online.online) {
        offlineItems(vm)
        return
    }
    /* whatever was marked "not interested" stays off Home; search still finds it */
    val shelves = home.shelves.map { s -> s.copy(items = s.items.filterNot { Reque.isBlocked(it.id) }) }.filter { it.items.isNotEmpty() }
    val quick = quickPicks(shelves, library.history + library.liked).filterNot { Reque.isBlocked(it.id) }
    item(key = "taste") { TasteShelf(vm) }
    homeOrder().forEach { section -> when (section) {
        "reque" -> {
            item(key = "reque") {
                LaunchedEffect(Unit) { Reque.refresh() }
                /* the stand-in is taken once, so the cards do not shuffle about while you listen */
                val standIn = remember(quick.isNotEmpty()) { quick }
                val picks = Reque.picks.ifEmpty { standIn }.filterNot { Reque.isBlocked(it.id) }
                if (picks.isNotEmpty() && Options.flag("personal", true)) Box(Modifier.padding(bottom = 12.dp)) {
                    if (Options.int("suggestStyle") == 0) com.lxzrvi.crescendo.ui.music.CurvedSuggestions(picks, LocalPalette.current.music()) { vm.playSong(it, picks) }
                    else SuggestionGallery(picks, LocalPalette.current.music()) { vm.playSong(it, picks) }
                }
            }
        }
        "quick" -> {
            if (quick.isNotEmpty()) item(key = "quick-picks") {
                Box(Modifier.padding(bottom = 12.dp)) { QuickPicks(quick, LocalPalette.current.music()) { vm.playSong(it, quick) } }
            }
        }
        "top" -> {
            val top = topPicks(shelves)
            if (top.isNotEmpty()) item(key = "top-picks") {
                Box(Modifier.padding(bottom = 12.dp)) { TopPicks(top, LocalPalette.current.music()) { vm.open(it) } }
            }
        }
        "shelves" -> {
            itemsIndexed(
                shelves.filterNot { it.title.equals("Quick picks", ignoreCase = true) }.distinctBy { it.title },
                key = { _, shelf -> "shelf-" + shelf.title },
            ) { i, shelf ->
                ShelfRow(shelf, LocalPalette.current.music(), onOpen = { vm.open(it) }, modifier = Modifier.padding(bottom = 12.dp).stagger(i + 1, entering))
            }
        }
        "artists" -> {
            if (Reque.artists.size > 6 && Options.flag("personal", true)) item(key = "suggested-artists") {
                Box(Modifier.padding(bottom = 12.dp)) {
                    ShelfRow(Shelf("Suggested artists", Reque.artists.drop(6).filterNot { Reque.isBlocked(it.id) }), LocalPalette.current.music(), onOpen = { vm.open(it) })
                }
            }
        }
    } }
    /* the foot of Home: what you saved, who you play, and the way into Discover */
    val liked = (LocalStore.liked + library.liked).distinctBy { it.id }.filterNot { Reque.isBlocked(it.id) }
    if (liked.isNotEmpty()) item(key = "home-liked") {
        Box(Modifier.padding(bottom = 12.dp)) {
            ShelfRow(Shelf("Your liked songs", liked.take(20).map { MediaCard.Song(it) }), LocalPalette.current.music(), onOpen = { vm.open(it) })
        }
    }
    val albums = (Saved.cards.filterIsInstance<MediaCard.Album>() + library.albums).distinctBy { it.id }.filterNot { Reque.isBlocked(it.id) }
    if (albums.isNotEmpty()) item(key = "home-albums") {
        Box(Modifier.padding(bottom = 12.dp)) {
            ShelfRow(Shelf("Saved albums", albums), LocalPalette.current.music(), onOpen = { vm.open(it) })
        }
    }
    val followed = (Saved.cards.filterIsInstance<MediaCard.Artist>() + library.artists).distinctBy { it.id }
    val favourites = (Reque.artists.take(6) + followed).distinctBy { it.id }.filterNot { Reque.isBlocked(it.id) }
    if (favourites.isNotEmpty()) item(key = "home-top-artists") {
        Box(Modifier.padding(bottom = 12.dp)) {
            ShelfRow(Shelf("Your top artists", favourites), LocalPalette.current.music(), onOpen = { vm.open(it) })
        }
    }
    if (!Options.flag("discoverTab")) item(key = "home-discover") {
        DiscoverDoor(favourites) { Discover.open = true }
    }
    item(key = "home-more") {
        val colors = LocalPalette.current.music()
        if (home.loadingMore) StatusRow("Loading more sections…", colors, loading = true)
        else if (home.shelves.isNotEmpty()) StatusRow("${home.shelves.size} sections • tap to refresh", colors) { vm.refreshHome() }
    }
}

/** The way into Discover, showing a few of the faces inside. */
@Composable
private fun DiscoverDoor(artists: List<MediaCard>, open: () -> Unit) {
    Row(
        Modifier
            .padding(bottom = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFFC026D3), Color(0xFFF97316))))
            .clickable(onClick = open)
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Discover", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Releases, videos and pictures from your artists", color = Color.White.copy(.85f), fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.width(76.dp).height(40.dp)) {
            artists.take(3).forEachIndexed { i, card ->
                AsyncImage(
                    card.thumbnail, null,
                    Modifier.padding(start = (i * 18).dp).size(40.dp).clip(CircleShape).border(2.dp, Color.White, CircleShape),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Icon(Ios.ChevronRight, null, tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

/* songs for the languages and genres chosen in Settings, fetched once per choice */
private val tasteFound = mutableStateMapOf<String, List<Track>>()

/** No internet: Home is filled with what can play from the phone. */
private fun LazyListScope.offlineItems(vm: MusicViewModel) {
    val saved = Downloads.tracks
    val device = DeviceSongs.tracks
    val here = (saved + device).map { it.id }.toSet()
    val recent = LocalStore.history.filter { it.id in here }.take(16)
    item(key = "offline-banner") {
        val context = LocalContext.current
        LaunchedEffect(Unit) { DeviceSongs.load(context) }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OfflineBanner(LocalPalette.current.music())
            if (!DeviceSongs.allowed(context)) AllowDeviceSongs(LocalPalette.current.music())
        }
    }
    if (recent.isNotEmpty()) item(key = "offline-recent") {
        QuickPicks(recent, LocalPalette.current.music(), "Recently played") { vm.playSong(it, recent) }
    }
    if (saved.isNotEmpty()) item(key = "offline-saved") {
        QuickPicks(saved, LocalPalette.current.music(), "Downloads") { vm.playSong(it, saved) }
    }
    if (device.isNotEmpty()) {
        item(key = "offline-device-title") { ShelfHeader("On this phone", LocalPalette.current.music()) }
        itemsIndexed(device, key = { _, t -> "device-row-" + t.id }) { _, track ->
            TrackRow(track, LocalPalette.current.music()) { vm.playSong(track, device) }
        }
    }
    if (saved.isEmpty() && device.isEmpty()) item(key = "offline-empty") {
        StatusRow("No songs saved on this phone yet", LocalPalette.current.music()) {}
    }
}

@Composable
private fun TasteShelf(vm: MusicViewModel) {
    val words = (Options.text("langs") + "," + Options.text("genres")).split(',').filter { it.isNotBlank() }.take(4)
    if (words.isEmpty()) return
    val key = words.joinToString(",")
    LaunchedEffect(key) {
        if (tasteFound[key] == null) {
            val found = words.flatMap { runCatching { vm.searchSongs("$it hit songs") }.getOrDefault(emptyList()).take(8) }.distinctBy { it.id }
            if (found.isNotEmpty()) tasteFound[key] = found
        }
    }
    val songs = tasteFound[key] ?: return
    Box(Modifier.padding(bottom = 12.dp)) {
        ShelfRow(Shelf("For your taste", songs.map { MediaCard.Song(it) }), LocalPalette.current.music(), onOpen = { card ->
            if (card is MediaCard.Song) vm.playSong(card.track, songs)
        })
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
    /* signed in, what YouTube remembers comes first */
    val history = (lib.history + LocalStore.history).distinctBy { it.id }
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
    order: List<Int>,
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
        /* four tabs get more room than three */
        val row = minOf(if (order.size > 3) 408.dp else 352.dp, full)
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
            order = order,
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

private val outlineIcons = listOf(Ios.Home, Ios.Library, Ios.Gear, Ios.Discover)
private val filledIcons = outlineIcons

/** Prismal's tab bar, with its big travelling droplet; folds into one glass circle. */
@Composable
private fun NavPill(
    selected: Int,
    order: List<Int>,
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
    val tick = rememberTick()
    val pick by rememberUpdatedState { i: Int -> tick(); onTab(i) }
    val open by animateFloatAsState(if (folded) 0f else 1f, tween(220), label = "navOpen")
    Box(modifier) {
        if (open > 0f) Box(
            Modifier.wrapContentWidth(Alignment.Start, unbounded = true).requiredWidth(width)
                .graphicsLayer { alpha = open }
        ) {
            if (!UiPrefs.liquid) SolidTabs(selected, order, accent) { if (it != current.value) pick(it) }
            else key(order.size) { PrismalGlassBottomTabs(
                selectedTabIndex = select,
                onTabSelected = { if (it != current.value) pick(it) },
                backdrop = glass,
                tabsCount = order.size,
                dropletContentTint = accent,
                pressGlow = if (p.dark) .25f else .7f,
                renderWithLowOverhead = true,
                isLightTheme = !p.dark,
            ) {
                order.forEachIndexed { i, page ->
                    PrismalGlassBottomTab(onClick = { pick(i) }) {
                        Icon(outlineIcons[page], tabTitles[page], tint = p.fg, modifier = Modifier.size(24.dp))
                        Text(tabTitles[page], color = p.fg, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            } }
        }
        if (open < 1f) Box(
            Modifier.size(64.dp)
                .graphicsLayer { alpha = 1f - open }
                .liquidPill(glass, barTint(p.dark))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onFoldedClick),
            Alignment.Center
        ) {
            Icon(outlineIcons[order[selected]], tabTitles[order[selected]], tint = accent)
        }
    }
}

/** The tab bar without any glass, for when the liquid effect is off. */
@Composable
private fun SolidTabs(selected: Int, order: List<Int>, accent: Color, onTab: (Int) -> Unit) {
    val p = LocalPalette.current
    val at by animateFloatAsState(selected.toFloat(), snappy(), label = "tab")
    BoxWithConstraints(Modifier.fillMaxWidth().height(64.dp).clip(CircleShape).background(barTint(p.dark).copy(alpha = .96f)).padding(4.dp)) {
        val slot = maxWidth / order.size
        Box(Modifier.width(slot).fillMaxHeight().graphicsLayer { translationX = at * size.width }.clip(CircleShape).background(p.fill))
        Row(Modifier.fillMaxSize()) {
            order.forEachIndexed { i, page ->
                Column(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape).clickable { onTab(i) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    val tone = if (i == selected) accent else p.fg
                    Icon(outlineIcons[page], tabTitles[page], tint = tone, modifier = Modifier.size(24.dp))
                    Text(tabTitles[page], color = tone, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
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
    val focus = LocalFocusManager.current
    val accent = rememberAccent()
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
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        if (query.isNotBlank()) { SearchUi.submitted = true; RecentSearches.add(query) }
                        focus.clearFocus()
                    }),
                    modifier = Modifier.weight(1f).onFocusChanged {
                        if (it.isFocused) { SearchUi.opened = true; SearchUi.submitted = false }
                    },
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
            Box(
                Modifier.size(42.dp).clip(CircleShape)
                    .clickable(remember { MutableInteractionSource() }, null) {
                        if (searching && query.isNotBlank()) { SearchUi.submitted = true; RecentSearches.add(query); focus.clearFocus() }
                        else onSearch()
                    },
                Alignment.Center,
            ) {
                Icon(Ios.Search, "Search", tint = p.fg, modifier = Modifier.size(23.dp))
            }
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
    val line = rememberAccent()   // follows the cover when the accent is set to it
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
                drawRect(line, size = Size(size.width * progress, 1.5.dp.toPx()))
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

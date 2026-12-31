@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.lxzrvi.crescendo.ui.detail

import com.lxzrvi.crescendo.data.Follows
import com.lxzrvi.crescendo.ui.motion.MotionClip
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.lxzrvi.crescendo.ui.music.ArtRim
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.graphics.TransformOrigin
import com.lxzrvi.crescendo.ui.Ios
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.animation.core.animateFloatAsState
import com.styropyr0.prismal.sources.PrismalGlassLayer
import com.lxzrvi.crescendo.ui.liquid
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.combinedClickable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.ArtistDetail
import com.lxzrvi.crescendo.data.CustomCovers
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.data.Saved
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.ui.SpinningLoader
import com.lxzrvi.crescendo.ui.music.MusicViewModel
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val Tabs = listOf("Popular", "Albums", "Playlists", "Bio")

/** Artist page: big photo header, latest release, sticky tabs, about. */
@Composable
internal fun ArtistScreen(vm: MusicViewModel, card: MediaCard, close: () -> Unit, report: (Rect, Any?) -> Unit) {
    val context = LocalContext.current
    var detail by remember { mutableStateOf<ArtistDetail?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        failed = null
        runCatching { vm.artistDetail(card) }
            .mapCatching { page ->
                /* some channels have no song shelf: fall back to a search for the name */
                if (page != null && page.songs.size >= 5) page
                else {
                    /* some artist pages arrive with a single song: fill from their full list, then from search */
                    val name = page?.name ?: card.title
                    val full = page?.allSongsId?.let { runCatching { vm.songsOf(it) }.getOrNull() }.orEmpty()
                    val found = if ((page?.songs.orEmpty() + full).distinctBy { it.id }.size >= 5) emptyList()
                    else runCatching { vm.searchSongs(name) }.getOrDefault(emptyList())
                        .filter { it.artist.contains(name, ignoreCase = true) }
                    val songs = (page?.songs.orEmpty() + full + found).distinctBy { it.id }
                    page?.copy(songs = songs)
                        ?: ArtistDetail(card.title, card.thumbnail, null, null, songs, null, null, emptyList(), emptyList())
                }
            }
            .onSuccess { detail = it }
            .onFailure { failed = com.lxzrvi.crescendo.data.plain(it, "Couldn't open this artist") }
    }

    /* the tapped picture stays the header: swapping in another one after it lands reads as a jump */
    val photo: Any? = CustomCovers.get(card.id) ?: card.thumbnail ?: detail?.thumbnail
    val tint = rememberTint(photo)
    val now = rememberNow()
    val toaster = remember { Toaster() }
    val scope = rememberCoroutineScope()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) toaster.say(if (CustomCovers.set(context, card.id, uri)) "Photo & theme updated" else "Couldn't use that picture")
    }

    val haptic = LocalHapticFeedback.current
    fun openMenu() {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val songs = detail?.songs.orEmpty()
        val name = detail?.name ?: card.title
        CoverMenu.show(
            CoverRequest(
                card.id, name, detail?.audience ?: "Artist", photo, tint,
                coverActions(
                    context, card, name, "https://music.youtube.com/channel/${card.id}", songs, photo,
                    hasCustom = CustomCovers.get(card.id) != null,
                    change = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    say = toaster::say,
                ),
            )
        )
    }
    /* the plus and the three dots open the same compact card as everything else */
    fun openCard(sharing: Boolean, at: Rect) {
        val songs = detail?.songs.orEmpty()
        val name = detail?.name ?: card.title
        CoverMenu.show(
            CoverRequest(
                card.id, name, detail?.audience ?: "Artist", photo, tint,
                buildList {
                    if (sharing) add(CoverAction(Ios.Share, "Share") { share(context, name, "https://music.youtube.com/channel/${card.id}") })
                    val on = Follows.has(card.id)
                    if (!sharing) add(CoverAction(if (on) Ios.Check else Ios.Plus, if (on) "Following" else "Follow") {
                        val artist = MediaCard.Artist(card.id, name, detail?.audience.orEmpty(), card.thumbnail ?: detail?.thumbnail)
                        toaster.say(if (Follows.toggle(artist)) "Following. Find them in Discover" else "Unfollowed")
                    })
                    add(CoverAction(Ios.ListEnd, "Add to queue") {
                        if (songs.isEmpty()) toaster.say("Songs are still loading") else {
                            CRIPlayerManager.enqueue(songs)
                            toaster.say("Added to queue")
                        }
                    })
                },
                anchor = at,
            )
        )
    }
    DisposableEffect(card.id) { onDispose { CoverMenu.dismiss(card.id) } }

    var tab by remember { mutableIntStateOf(0) }
    var direction by remember { mutableIntStateOf(0) }
    var generation by remember { mutableIntStateOf(0) }
    var changedAt by remember { mutableStateOf(System.currentTimeMillis()) }
    var showAll by remember { mutableStateOf(false) }
    var everySong by remember { mutableStateOf<List<Track>?>(null) }
    var bioOpen by remember { mutableStateOf(false) }
    LaunchedEffect(detail) { if (detail != null) { changedAt = System.currentTimeMillis(); generation++ } }

    val popular = detail?.songs.orEmpty()
    val list = if (showAll) everySong ?: popular else popular.take(5)
    val playable = everySong?.takeIf { showAll } ?: popular

    val state = rememberLazyListState()
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val stickAt = with(LocalDensity.current) { (status + 2.dp).roundToPx() }
    val stuck by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.key == "tabs" }
            if (item != null) item.offset <= stickAt else state.firstVisibleItemIndex > 1
        }
    }

    fun select(index: Int) {
        if (index == tab) return
        /* the new list is simply there: nothing slides in again */
        direction = 0
        tab = index
        if (stuck) scope.launch { state.scrollToItem(1, -stickAt) }
    }

    val pageGlass = rememberPrismalGlassLayer()     // the page colour, behind the tabs in the list
    val listGlass = rememberPrismalGlassLayer()     // the list itself, behind the tabs stuck on top
    val frost = remember { HazeState() }
    Box(Modifier.fillMaxSize()) {
        val ground = Brush.verticalGradient(0f to tint.deep, .5f to tint.deep, 1f to PageEnd)
        /* the list is sampled on top of the page colour, so its text and buttons blur under the stuck tabs */
        Box(Modifier.fillMaxSize().hazeSource(frost).prismalGlassLayer(listGlass).background(ground)) {
        Box(Modifier.fillMaxSize().prismalGlassLayer(pageGlass).background(ground))
        LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 190.dp)) {
            item(key = "hero") {
                val heroGlass = rememberPrismalGlassLayer()
                Box(Modifier.fillMaxWidth()) {
                    Backdrop(photo, detail?.name ?: card.title, detail?.latest?.title, tint, Modifier.matchParentSize().prismalGlassLayer(heroGlass).onGloballyPositioned { report(it.fullBounds(), large(photo)) })
                    Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().height(status + 440.dp)) {
                    Box(
                        Modifier.fillMaxSize().combinedClickable(null, null, onLongClick = ::openMenu) {}
                    )
                    Row(Modifier.fillMaxWidth().padding(top = status + 12.dp, start = 16.dp, end = 16.dp), Arrangement.SpaceBetween) {
                        GlassButton(BACK, glass = heroGlass) { close() }
                        val more = remember { arrayOf(Rect.Zero) }
                        Box(Modifier.onGloballyPositioned { more[0] = it.boundsInRoot() }) {
                            GlassButton(MORE, glass = heroGlass) { openCard(sharing = true, at = more[0]) }
                        }
                    }
                    Column(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        detail?.audience?.let {
                            Text(audienceLabel(it), color = Color.White.copy(.75f), fontSize = 12.sp, modifier = Modifier.rise(generation, 0, changedAt))
                        }
                        Text(
                            detail?.name ?: card.title, color = Color.White, fontSize = 38.sp, lineHeight = 42.sp,
                            fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        Box(Modifier.padding(top = 20.dp)) {
                            ActionRow(
                                tint,
                                playing = now.playing && playable.any { it.id == now.id },
                                shuffled = now.shuffled,
                                added = com.lxzrvi.crescendo.data.Follows.has(card.id),
                                onShuffle = {
                                    CRIPlayerManager.toggleShuffle()
                                    toaster.say(if (now.shuffled) "Shuffle off" else "Shuffle enabled")
                                },
                                onPlay = { playOrPause(playable, now) },
                                onAdd = { openCard(sharing = false, at = it) },
                                glass = heroGlass,
                            )
                        }
                    }
                }
                /* room for the latest release while it loads, so the photo never changes size under the flight */
                if (detail == null && failed == null) Spacer(Modifier.height(162.dp))
                detail?.latest?.let { latest ->
                    val spot = remember { CoverSpot() }
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
                            .bounce(RoundedCornerShape(24.dp), .97f) { spot.remember(14f); vm.open(latest) }
                            .liquid(heroGlass, RoundedCornerShape(24.dp), Color.White.copy(.08f), 14.dp)
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Picture(latest.thumbnail, spot.track().size(118.dp).clip(RoundedCornerShape(14.dp)).border(.8.dp, ArtRim, RoundedCornerShape(14.dp)))
                        Column(Modifier.weight(1f).padding(start = 16.dp)) {
                            Text("RECENT", color = androidx.compose.ui.graphics.lerp(tint.dominant, Color.White, .4f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Text(latest.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(latest.subtitle, color = Color.White.copy(.6f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                    }
                }
            }
            item(key = "tabs") {
                TabsBar(tab, tint, false, pageGlass, ::select, Modifier.graphicsLayer { alpha = if (stuck) 0f else 1f })
            }

            when {
                failed != null -> item(key = "failed") {
                    Text(
                        "$failed. Tap to retry", color = Color.White.copy(.65f), fontSize = 13.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().clickable { attempt++ }.padding(24.dp),
                    )
                }
                detail == null -> item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(top = 36.dp), Alignment.Center) { SpinningLoader(Color.White) }
                }
                tab == 0 -> {
                    item(key = "popular-head") {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(if (showAll) "All Songs" else "Popular", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(
                                if (showAll) "Popular" else "All", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.bounce(CircleShape, .94f) {
                                    showAll = !showAll
                                    changedAt = System.currentTimeMillis()
                                    generation++
                                    val id = detail?.allSongsId
                                    if (showAll && everySong == null && id != null) scope.launch {
                                        runCatching { vm.songsOf(id) }.onSuccess { if (it.isNotEmpty()) everySong = it }
                                            .onFailure { toaster.say("Couldn't load all songs") }
                                    }
                                }.background(if (showAll) tint.dominant.copy(.44f) else Color.White.copy(.10f))
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }
                    itemsIndexed(list, key = { _, t -> "song-" + t.id }) { i, track ->
                        SongRow(track, tint, track.id == now.id, Modifier.rise(generation, i, changedAt, if (i == 0) direction else 0), toaster::say) {
                            vm.playSong(track, playable)
                        }
                    }
                }
                tab == 1 -> {
                    val albums = detail?.albums.orEmpty()
                    if (albums.isEmpty()) item(key = "no-albums") { Empty("No albums") }
                    items(albums.chunked(2), key = { "albums-" + it.first().id }) { pair ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                                .rise(generation, albums.indexOf(pair.first()) / 2, changedAt, direction),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            pair.forEach { album ->
                                val spot = remember(album.id) { CoverSpot() }
                                Column(Modifier.weight(1f).bounce(RoundedCornerShape(14.dp), .94f) { spot.remember(14f); vm.open(album) }) {
                                    Square(album.thumbnail, spot.track())
                                    Text(album.title, color = Color.White, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                                    Text(album.subtitle, color = Color.White.copy(.55f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
                tab == 2 -> {
                    val lists = detail?.playlists.orEmpty()
                    if (lists.isEmpty()) item(key = "no-lists") { Empty("No playlists") }
                    itemsIndexed(lists, key = { _, c -> "list-" + c.id }) { i, playlist ->
                        val spot = remember { CoverSpot() }
                        Row(
                            Modifier.rise(generation, i, changedAt, direction).fillMaxWidth().padding(horizontal = 12.dp)
                                .bounce(RoundedCornerShape(14.dp), .97f) { spot.remember(10f); vm.open(playlist) }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Picture(playlist.thumbnail, spot.track().size(62.dp).clip(RoundedCornerShape(10.dp)).border(.8.dp, ArtRim, RoundedCornerShape(10.dp)))
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(playlist.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(playlist.subtitle, color = Color.White.copy(.55f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                else -> item(key = "bio") {
                    val web = LocalUriHandler.current
                    Column(Modifier.rise(generation, 0, changedAt, direction).padding(horizontal = 20.dp, vertical = 14.dp)) {
                        Text(detail?.bio ?: "No biography available", color = Color.White.copy(.82f), fontSize = 13.5.sp, lineHeight = 22.sp)
                        Text(
                            "See this artist on YouTube Music ↗", color = androidx.compose.ui.graphics.lerp(tint.dominant, Color.White, .55f),
                            fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline,
                            modifier = Modifier.clickable { runCatching { web.openUri("https://music.youtube.com/channel/${card.id}") } }.padding(vertical = 14.dp),
                        )
                    }
                }
            }

            detail?.bio?.let { bio ->
                if (tab != 3) item(key = "about") {
                    Column(Modifier.fillMaxWidth().padding(top = 22.dp).padding(horizontal = 20.dp, vertical = 18.dp)) {
                        Text("About the Artist", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        detail?.audience?.let {
                            Text(audienceLabel(it), color = tint.dominant, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 10.dp))
                        }
                        Text(bio, color = Color.White.copy(.7f), fontSize = 13.sp, lineHeight = 20.sp, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp))
                        Text(
                            "READ MORE", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                            modifier = Modifier.padding(top = 14.dp).bounce(CircleShape) { bioOpen = true }
                                .background(Color.White.copy(.12f)).padding(horizontal = 22.dp, vertical = 13.dp),
                        )
                    }
                }
            }
            /* keeps the tabs from jumping when a short tab follows a long one */
            item(key = "tail") { Spacer(Modifier.fillParentMaxHeight(.45f)) }
        }
        }

        StatusShade(frost, state, true, tint.deep)
        if (stuck) TabsBar(tab, tint, true, listGlass, ::select, Modifier.padding(top = status + 2.dp))
        if (bioOpen) BioModal(detail?.name.orEmpty(), detail?.bio.orEmpty(), tint) { bioOpen = false }
        ToastView(toaster, Modifier.align(Alignment.TopCenter))
    }
}

/** The service sends the bare number of subscribers; say what it counts. */
private fun audienceLabel(text: String) =
    if (text.contains("subscriber", true) || text.contains("listener", true) || text.contains("follower", true)) text else "$text subscribers"

@Composable
private fun Empty(text: String) {
    Text(text, color = Color.White.copy(.6f), fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp))
}

@Composable
private fun Square(url: String?, modifier: Modifier) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Picture(url, modifier.size(maxWidth).clip(RoundedCornerShape(14.dp)).border(.8.dp, ArtRim, RoundedCornerShape(14.dp)))
    }
}

internal const val HERO_BIAS = -.56f

internal fun heroShade(tint: Tint) = Brush.verticalGradient(
    0f to Color.Black.copy(.18f), .18f to Color.Transparent, .55f to Color.Transparent,
    .8f to tint.deep.copy(.38f), 1f to tint.deep.copy(.55f),
)

internal const val HERO_ZOOM = 1.12f

/** The photo, a little close, down to the tabs; its foot dissolves into whatever the page is there, so no edge can show. */
@Composable
private fun Backdrop(photo: Any?, name: String, record: String?, tint: Tint, modifier: Modifier) {
    val at = BiasAlignment(0f, HERO_BIAS)
    Box(
        modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; clip = true }
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(.66f to Color.Black, .86f to Color.Black.copy(.5f), 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            }
    ) {
        val zoom = Modifier.fillMaxSize().graphicsLayer {
            scaleX = HERO_ZOOM; scaleY = HERO_ZOOM
            transformOrigin = TransformOrigin(.5f, .3f)
        }
        if (photo == null) Image(painterResource(R.drawable.cover_default_dark), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else {
            /* the list's small picture is already there; the large one lays itself over it */
            AsyncImage(whole(photo), null, zoom, alignment = at, contentScale = ContentScale.Crop)
            AsyncImage(whole(large(photo)), null, zoom, alignment = at, contentScale = ContentScale.Crop)
        }
        if (name.isNotBlank() && record != null) MotionClip(record, name, record, Modifier.fillMaxSize())
        Box(Modifier.fillMaxSize().background(heroShade(tint)))
    }
}

/** Popular, albums, playlists and bio. */
@Composable
private fun TabsBar(selected: Int, tint: Tint, stuck: Boolean, glass: PrismalGlassLayer, select: (Int) -> Unit, modifier: Modifier) {
    SegmentBar(
        Tabs, selected, glass,
        track = tint.deep.copy(.55f),
        pill = Color.White.copy(.16f), pillHeld = tint.dominant.copy(.34f), text = Color.White,
        select = select,
        modifier = modifier.padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

@Composable
private fun BioModal(name: String, bio: String, tint: Tint, dismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val open = remember { Animatable(0f) }
    LaunchedEffect(Unit) { open.animateTo(1f, spring(.65f, 340f)) }
    fun close() {
        scope.launch {
            open.animateTo(0f, tween(220))
            dismiss()
        }
    }
    BackHandler { close() }
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = open.value.coerceIn(0f, 1f) }
            .background(Color.Black.copy(.65f))
            .clickable(null, null) { close() }
            .padding(24.dp),
        Alignment.Center,
    ) {
        Column(
            Modifier
                .graphicsLayer {
                    val v = open.value
                    scaleX = .92f + .08f * v
                    scaleY = scaleX
                    translationY = (1f - v) * 36.dp.toPx()
                }
                .fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(tint.deep.copy(.98f))
                .border(.5.dp, Color.White.copy(.14f), RoundedCornerShape(26.dp))
                .clickable(null, null) { }
                .padding(20.dp),
        ) {
            Text(name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                bio, color = Color.White.copy(.82f), fontSize = 13.5.sp, lineHeight = 22.sp,
                modifier = Modifier.padding(top = 12.dp).heightIn(max = 380.dp).verticalScroll(rememberScrollState()),
            )
            Text(
                "Done", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp).fillMaxWidth().bounce(CircleShape) { close() }
                    .background(tint.dominant.copy(.44f)).padding(vertical = 12.dp),
            )
        }
    }
}

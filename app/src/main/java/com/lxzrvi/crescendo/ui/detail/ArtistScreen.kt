@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.lxzrvi.crescendo.ui.detail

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
                if (page != null && page.songs.isNotEmpty()) page
                else {
                    val songs = vm.searchSongs(card.title)
                    page?.copy(songs = songs)
                        ?: ArtistDetail(card.title, card.thumbnail, null, null, songs, null, null, emptyList(), emptyList())
                }
            }
            .onSuccess { detail = it }
            .onFailure { failed = it.message ?: "Couldn't open this artist" }
    }

    val photo: Any? = CustomCovers.get(card.id) ?: detail?.thumbnail ?: card.thumbnail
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
    DisposableEffect(card.id) { onDispose { CoverMenu.dismiss(card.id) } }

    var tab by remember { mutableIntStateOf(0) }
    var direction by remember { mutableIntStateOf(36) }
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
    val stickAt = with(LocalDensity.current) { (status + 10.dp).roundToPx() }
    val stuck by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val item = info.visibleItemsInfo.firstOrNull { it.key == "tabs" }
            if (item != null) item.offset <= stickAt else state.firstVisibleItemIndex > 2
        }
    }

    fun select(index: Int) {
        if (index == tab) return
        direction = if (index > tab) 36 else -36
        tab = index
        changedAt = System.currentTimeMillis()
        generation++
        if (stuck) scope.launch { state.scrollToItem(2, -stickAt) }
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to tint.deep, .5f to tint.deep, 1f to PageEnd))) {
        LazyColumn(state = state, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 190.dp)) {
            item(key = "hero") {
                Box(Modifier.fillMaxWidth().height(status + 440.dp)) {
                    Backdrop(photo, tint, Modifier.fillMaxSize().onGloballyPositioned { report(it.fullBounds(), large(photo)) })
                    Box(
                        Modifier.fillMaxSize().combinedClickable(null, null, onLongClick = ::openMenu) {}
                    )
                    Row(Modifier.fillMaxWidth().padding(top = status + 12.dp, start = 16.dp, end = 16.dp), Arrangement.SpaceBetween) {
                        GlassButton(BACK) { close() }
                        GlassButton(SHARE) { share(context, detail?.name ?: card.title, "https://music.youtube.com/channel/${card.id}") }
                    }
                    Column(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        detail?.audience?.let {
                            Text(it, color = Color.White.copy(.75f), fontSize = 12.sp, modifier = Modifier.rise(generation, 0, changedAt))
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
                                added = Saved.has(card.id),
                                onShuffle = {
                                    CRIPlayerManager.toggleShuffle()
                                    toaster.say(if (now.shuffled) "Shuffle off" else "Shuffle enabled")
                                },
                                onPlay = { playOrPause(playable, now) },
                                onAdd = { toaster.say(if (Saved.toggle(card)) "Added to Library" else "Removed from Library") },
                            )
                        }
                    }
                }
            }
            item(key = "recent") {
                detail?.latest?.let { latest ->
                    val spot = remember { CoverSpot() }
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
                            .bounce(RoundedCornerShape(22.dp), .97f) { spot.remember(15f); vm.open(latest) }
                            .background(Color.White.copy(.06f)).border(1.dp, Color.White.copy(.10f), RoundedCornerShape(22.dp))
                            .padding(horizontal = 14.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Picture(latest.thumbnail, spot.track().size(70.dp).clip(RoundedCornerShape(15.dp)))
                        Column(Modifier.weight(1f).padding(start = 14.dp)) {
                            Text("RECENT", color = tint.dominant, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Text(latest.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(latest.subtitle, color = Color.White.copy(.55f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            item(key = "tabs") {
                TabsBar(tab, tint, false, ::select, Modifier.graphicsLayer { alpha = if (stuck) 0f else 1f })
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
                                .bounce(RoundedCornerShape(14.dp), .97f) { spot.remember(12f); vm.open(playlist) }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Picture(playlist.thumbnail, spot.track().size(56.dp).clip(RoundedCornerShape(12.dp)))
                            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                                Text(playlist.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(playlist.subtitle, color = Color.White.copy(.55f), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                else -> item(key = "bio") {
                    Text(
                        detail?.bio ?: "No biography available", color = Color.White.copy(.82f), fontSize = 13.5.sp, lineHeight = 22.sp,
                        modifier = Modifier.rise(generation, 0, changedAt, direction).padding(horizontal = 20.dp, vertical = 14.dp),
                    )
                }
            }

            detail?.bio?.let { bio ->
                if (tab != 3) item(key = "about") {
                    Column(Modifier.fillMaxWidth().padding(top = 22.dp).padding(horizontal = 20.dp, vertical = 18.dp)) {
                        Text("About the Artist", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        detail?.audience?.let {
                            Text(it, color = tint.dominant, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 10.dp))
                        }
                        Text(bio, color = Color.White.copy(.7f), fontSize = 13.sp, lineHeight = 20.sp, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 10.dp))
                        Text(
                            "READ MORE", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                            modifier = Modifier.padding(top = 14.dp).bounce(CircleShape) { bioOpen = true }
                                .background(Color.White.copy(.12f)).padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                }
            }
            /* keeps the tabs from jumping when a short tab follows a long one */
            item(key = "tail") { Spacer(Modifier.fillParentMaxHeight(.45f)) }
        }

        if (stuck) TabsBar(tab, tint, true, ::select, Modifier.padding(top = status + 2.dp))
        if (bioOpen) BioModal(detail?.name.orEmpty(), detail?.bio.orEmpty(), tint) { bioOpen = false }
        ToastView(toaster, Modifier.align(Alignment.TopCenter))
    }
}

@Composable
private fun Empty(text: String) {
    Text(text, color = Color.White.copy(.6f), fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp))
}

@Composable
private fun Square(url: String?, modifier: Modifier) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        Picture(url, modifier.size(maxWidth).clip(RoundedCornerShape(14.dp)))
    }
}

/** Sharp photo, a blurred copy taking over towards the bottom, then the fade into the page colour. */
@Composable
private fun Backdrop(photo: Any?, tint: Tint, modifier: Modifier) {
    fun Modifier.mask(vararg stops: Pair<Float, Color>) = this
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(Brush.verticalGradient(*stops), blendMode = BlendMode.DstIn)
        }
    val at = BiasAlignment(0f, -.56f)
    Box(modifier) {
        Box(Modifier.fillMaxSize().mask(0f to Color.Black, .55f to Color.Black.copy(.9f), 1f to Color.Transparent)) {
            Image(painterResource(R.drawable.cover_default_dark), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (photo != null) AsyncImage(large(photo), null, Modifier.fillMaxSize(), alignment = at, contentScale = ContentScale.Crop)
        }
        if (photo != null) AsyncImage(
            large(photo), null,
            Modifier.fillMaxSize().mask(0f to Color.Transparent, .55f to Color.Black.copy(.72f), 1f to Color.Transparent)
                .graphicsLayer { scaleX = 1.12f; scaleY = 1.12f }.blur(26.dp, BlurredEdgeTreatment.Rectangle),
            alignment = at, contentScale = ContentScale.Crop,
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0f to tint.deep.copy(.14f), .68f to tint.deep.copy(.55f), 1f to tint.deep)
            )
        )
    }
}

/** Tabs with a sliding pill; drag along the bar to scrub between them. */
@Composable
private fun TabsBar(selected: Int, tint: Tint, stuck: Boolean, select: (Int) -> Unit, modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val position = remember { Animatable(selected.toFloat()) }
    var scrubbing by remember { mutableStateOf(false) }
    val current by rememberUpdatedState(selected)
    val choose by rememberUpdatedState(select)
    LaunchedEffect(selected) { position.animateTo(selected.toFloat(), tween(400, easing = Ease)) }

    BoxWithConstraints(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).height(44.dp).clip(CircleShape)
            .background(if (stuck) tint.deep.copy(.94f) else Color.White.copy(.07f))
            .padding(4.dp)
    ) {
        val slot: Dp = maxWidth / Tabs.size
        val slotPx = with(LocalDensity.current) { slot.toPx() }
        Box(
            Modifier.width(slot).fillMaxHeight()
                .graphicsLayer { translationX = position.value * slotPx }
                .clip(CircleShape)
                .background(if (scrubbing) tint.dominant.copy(.38f) else Color.White.copy(.16f))
        )
        Row(
            Modifier.fillMaxSize()
                .pointerInput(slotPx) { detectTapGestures { choose((it.x / slotPx).toInt().coerceIn(0, Tabs.lastIndex)) } }
                .pointerInput(slotPx) {
                    var x = 0f
                    fun end() {
                        scrubbing = false
                        val nearest = (x / slotPx - .5f).roundToInt().coerceIn(0, Tabs.lastIndex)
                        if (nearest == current) scope.launch { position.animateTo(nearest.toFloat(), spring(.8f, 400f)) }
                        else choose(nearest)
                    }
                    detectHorizontalDragGestures(
                        onDragStart = { x = it.x; scrubbing = true },
                        onDragEnd = { end() },
                        onDragCancel = { end() },
                    ) { change, _ ->
                        change.consume()
                        x = change.position.x
                        scope.launch { position.snapTo((x / slotPx - .5f).coerceIn(0f, Tabs.lastIndex.toFloat())) }
                    }
                }
        ) {
            Tabs.forEachIndexed { i, name ->
                val on = abs(position.value - i) < .5f
                Box(Modifier.weight(1f).fillMaxHeight(), Alignment.Center) {
                    Text(
                        name, color = if (on) Color.White else Color.White.copy(.6f), fontSize = 12.5.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }
    }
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

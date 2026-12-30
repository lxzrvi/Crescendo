@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.lxzrvi.crescendo.ui.detail

import androidx.compose.foundation.lazy.rememberLazyListState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.lxzrvi.crescendo.ui.Ios
import androidx.compose.foundation.layout.navigationBarsPadding
import com.lxzrvi.crescendo.ui.music.ArtRim
import androidx.compose.ui.layout.boundsInRoot
import com.lxzrvi.crescendo.ui.music.LibraryCard
import com.lxzrvi.crescendo.ui.music.libraryLook
import androidx.compose.ui.graphics.lerp
import com.lxzrvi.crescendo.data.LocalStore
import com.lxzrvi.crescendo.ui.PlaylistEditor
import androidx.compose.ui.draw.blur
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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.CollectionDetail
import com.lxzrvi.crescendo.data.CustomCovers
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.data.Saved
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.ui.SpinningLoader
import com.lxzrvi.crescendo.ui.music.MusicViewModel
import com.lxzrvi.crescendo.ui.nowplaying.Ico
import com.lxzrvi.crescendo.ui.theme.Inter
import kotlinx.coroutines.delay

private val Orders = listOf("Default order", "Title A to Z", "Shortest first", "Longest first")

/** "A, B, C & 4 more": who is on this list, the most frequent first. */
private fun artistsIn(tracks: List<Track>): String {
    val names = tracks.flatMap { it.artist.split(", ") }.filter { it.isNotBlank() }
        .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key }
    return names.take(3).joinToString(", ") + if (names.size > 3) " & ${names.size - 3} more" else ""
}

private fun lengthOf(tracks: List<Track>): String {
    val count = if (tracks.size == 1) "1 track" else "${tracks.size} tracks"
    val minutes = tracks.sumOf { it.durationSeconds ?: 0 } / 60
    return when {
        minutes <= 0 -> count
        minutes < 60 -> "$count • $minutes min"
        else -> "$count • ${minutes / 60} hr ${minutes % 60} min"
    }
}

/** Each singer's name opens that singer's page. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArtistLinks(who: String, modifier: Modifier, open: (String) -> Unit) {
    val more = who.substringAfterLast(" & ", "").takeIf { it.endsWith(" more") }
    val names = (if (more != null) who.substringBeforeLast(" & ") else who)
        .split(",", "&").map { it.trim() }.filter { it.isNotEmpty() }
    FlowRow(modifier, horizontalArrangement = Arrangement.Center) {
        names.forEachIndexed { i, name ->
            Text(
                if (i < names.lastIndex) "$name, " else name, color = Color.White.copy(.92f), fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { open(name) }.padding(vertical = 3.dp),
            )
        }
        if (more != null) Text(" & $more", color = Color.White.copy(.65f), fontSize = 12.5.sp, modifier = Modifier.padding(vertical = 3.dp))
    }
}

/** Album / playlist page. */
@Composable
internal fun CollectionScreen(
    vm: MusicViewModel,
    card: MediaCard,
    close: () -> Unit,
    hideCover: () -> Boolean,
    report: (Rect, Any?) -> Unit,
) {
    val context = LocalContext.current
    var detail by remember { mutableStateOf<CollectionDetail?>(null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    var loadedAt by remember { mutableStateOf(System.currentTimeMillis()) }
    /* a playlist made here is read again when it is edited */
    val mine = if (card.id.startsWith("local:pl:")) LocalStore.playlist(card.id) else null
    LaunchedEffect(attempt, mine) {
        failed = null
        runCatching { vm.collectionDetail(card) }
            .onSuccess { detail = it; loadedAt = System.currentTimeMillis(); if (it == null) failed = "Couldn't open this" }
            .onFailure { failed = com.lxzrvi.crescendo.data.plain(it, "Couldn't open this") }
    }

    val isList = card is MediaCard.Playlist
    val custom = CustomCovers.get(card.id)
    val cover: Any? = custom ?: detail?.thumbnail ?: card.thumbnail
    /* the app's own lists wear the same card they had in the library */
    val look = if (custom == null) libraryLook(card.id) else null
    val sampled = rememberTint(cover)
    val tint = if (look == null) sampled else Tint(look.accent, lerp(look.accent, Color.Black, .82f))
    val now = rememberNow()
    val toaster = remember { Toaster() }
    var order by remember { mutableIntStateOf(0) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val all = detail?.tracks.orEmpty()
    val sorted = remember(all, order) {
        when (order) {
            1 -> all.sortedBy { it.title.lowercase() }
            2 -> all.sortedBy { it.durationSeconds ?: Int.MAX_VALUE }
            3 -> all.sortedByDescending { it.durationSeconds ?: 0 }
            else -> all
        }
    }
    val tracks = if (query.isBlank()) sorted else sorted.filter { it.title.contains(query.trim(), ignoreCase = true) }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) toaster.say(if (CustomCovers.set(context, card.id, uri)) "Cover updated" else "Couldn't use that picture")
    }
    BackHandler(searching) { searching = false; query = "" }
    val own = card.id.startsWith("local:pl:")
    var chosen by remember { mutableStateOf<Set<String>>(emptySet()) }
    BackHandler(chosen.isNotEmpty()) { chosen = emptySet() }
    fun toggle(id: String) { chosen = if (id in chosen) chosen - id else chosen + id }
    val haptic = LocalHapticFeedback.current
    val local = card.id.startsWith("local:")
    fun openMenu() {
        if (card.id.startsWith("local:pl:")) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            PlaylistEditor.id = card.id
        }
        if (local) return
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val name = detail?.title ?: card.title
        val url = if (isList) "https://music.youtube.com/playlist?list=${card.id.removePrefix("VL")}"
        else "https://music.youtube.com/browse/${card.id}"
        CoverMenu.show(
            CoverRequest(
                card.id, name, detail?.meta?.ifBlank { null } ?: card.subtitle, cover, tint,
                coverActions(
                    context, card, name, url, all, cover,
                    hasCustom = custom != null,
                    change = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    say = toaster::say,
                ),
            )
        )
    }
    /* plus: library and queue. Three dots: share and queue. Both open beside their button */
    fun openCard(share: Boolean, at: Rect) {
        val name = detail?.title ?: card.title
        val url = if (isList) "https://music.youtube.com/playlist?list=${card.id.removePrefix("VL")}"
        else "https://music.youtube.com/browse/${card.id}"
        CoverMenu.show(
            CoverRequest(
                card.id, name, card.subtitle, cover, tint,
                buildList {
                    if (share && !local) add(CoverAction(Ios.Share, "Share") { share(context, name, url) })
                    if (share && card.id.startsWith("local:pl:")) add(CoverAction(Ios.Picture, "Edit playlist") { PlaylistEditor.id = card.id })
                    if (!share && !local) {
                        val saved = Saved.has(card.id)
                        add(CoverAction(if (saved) Ios.Check else Ios.Plus, if (saved) "Remove from Library" else "Add to Library") {
                            toaster.say(if (Saved.toggle(card)) "Added to Library" else "Removed from Library")
                        })
                    }
                    add(CoverAction(Ios.ListEnd, "Add to queue") {
                        if (sorted.isEmpty()) toaster.say("Songs are still loading") else {
                            CRIPlayerManager.enqueue(sorted)
                            toaster.say("Added ${sorted.size} songs")
                        }
                    })
                },
                anchor = at,
            )
        )
    }
    DisposableEffect(card.id) { onDispose { CoverMenu.dismiss(card.id) } }

    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val coverSize = minOf(320, LocalConfiguration.current.screenWidthDp - 88).dp
    val list = rememberPrismalGlassLayer()       // the page, seen through the top buttons
    val behind = rememberPrismalGlassLayer()     // the cover's colours, seen through the action buttons
    val scroll = rememberLazyListState()
    val frost = remember { HazeState() }
    Box(Modifier.fillMaxSize().drawBehind { drawRect(tint.page) }) {
        /* a tiny copy of the cover, blown up and blurred over the whole page: no edge anywhere */
        /* everything under the top buttons is sampled, on an opaque ground, so text and buttons blur too */
        Box(Modifier.fillMaxSize().hazeSource(frost).prismalGlassLayer(list).drawBehind { drawRect(tint.page) }) {
        Box(Modifier.fillMaxSize().prismalGlassLayer(behind).drawBehind { drawRect(tint.page) }) {
            if (cover != null) AsyncImage(
                ImageRequest.Builder(context).data(cover).size(40).build(), null,
                Modifier.fillMaxSize().graphicsLayer { scaleX = 1.6f; scaleY = 1.6f; alpha = .6f }.blur(90.dp),
                contentScale = ContentScale.Crop,
            )
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, 1f to tint.page)))
        }
        LazyColumn(Modifier.fillMaxSize(), state = scroll, contentPadding = PaddingValues(top = status + 70.dp, bottom = 190.dp)) {
            item(key = "hero") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (look != null) LibraryCard(
                        look, card.title, if (all.size == 1) "1 song" else "${all.size} songs",
                        Modifier.padding(top = 6.dp).size(coverSize),
                    ) else Picture(
                        cover,
                        Modifier.padding(top = 6.dp).size(coverSize)
                            .onGloballyPositioned { report(it.fullBounds(), large(cover)) }
                            .graphicsLayer { alpha = if (hideCover()) 0f else 1f }
                            .clip(RoundedCornerShape(14.dp))
                            .border(.8.dp, ArtRim, RoundedCornerShape(14.dp))
                            .combinedClickable(null, null, onLongClick = ::openMenu) {},
                    )
                    Text(
                        detail?.title ?: card.title, color = Color.White, fontSize = 24.sp, lineHeight = 29.sp,
                        fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 16.dp).rise(0, 1, loadedAt),
                    )
                    val who = remember(all, detail?.by) { artistsIn(all).ifBlank { detail?.by.orEmpty() } }
                    if (who.isNotBlank()) ArtistLinks(who, Modifier.padding(top = 6.dp)) { vm.openArtist(it) }
                    Text(
                        if (detail == null) card.subtitle else lengthOf(all), color = Color.White.copy(.65f), fontSize = 12.sp,
                        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp),
                    )
                    Box(Modifier.padding(top = 20.dp, bottom = 14.dp)) {
                        ActionRow(
                            tint,
                            playing = now.playing && all.any { it.id == now.id },
                            shuffled = now.shuffled,
                            added = local || Saved.has(card.id),
                            onShuffle = {
                                CRIPlayerManager.toggleShuffle()
                                toaster.say(if (now.shuffled) "Shuffle off" else "Shuffle enabled")
                            },
                            onPlay = { playOrPause(sorted, now) },
                            onAdd = { openCard(share = false, at = it) },
                            glass = behind,
                        )
                    }
                }
            }
            when {
                failed != null -> item(key = "failed") {
                    Text(
                        "$failed. Tap to retry", color = Color.White.copy(.65f), fontSize = 13.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().clickable { attempt++ }.padding(24.dp),
                    )
                }
                detail == null -> item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(top = 24.dp), Alignment.Center) { SpinningLoader(Color.White) }
                }
                tracks.isEmpty() -> item(key = "none") {
                    Text(
                        if (query.isBlank()) "No playable songs" else "No match", color = Color.White.copy(.6f), fontSize = 13.sp,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp),
                    )
                }
                else -> itemsIndexed(tracks, key = { _, t -> t.id }) { i, track ->
                    SongRow(
                        track, tint, track.id == now.id,
                        Modifier.animateItem(placementSpec = spring(.82f, 260f)).rise(0, i + 3, loadedAt),
                        toaster::say,
                        onHold = if (own) ({ toggle(track.id) }) else null,
                        picked = if (chosen.isEmpty()) null else track.id in chosen,
                    ) { if (chosen.isEmpty()) vm.playSong(track, sorted) else toggle(track.id) }
                }
            }
        }

        }

        StatusShade(frost, scroll, true, tint.page)

        /* back button and the search / sort / more pill */
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = status + 12.dp, start = 16.dp, end = 16.dp)) {
            GlassButton(BACK, glass = list, blur = 18.dp) { close() }
            val width by animateDpAsState(if (searching) maxWidth - 56.dp else 142.dp, tween(420, easing = Ease), label = "pill")
            val extra by animateDpAsState(if (searching) 0.dp else 46.dp, tween(420, easing = Ease), label = "extra")
            Row(
                Modifier.align(Alignment.TopEnd).width(width).height(46.dp)
                    .liquid(list, CircleShape, Color.White.copy(.14f), 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                if (searching) {
                    val focus = remember { FocusRequester() }
                    LaunchedEffect(Unit) { delay(120); focus.requestFocus() }
                    BasicTextField(
                        query, { query = it }, singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontFamily = Inter),
                        cursorBrush = SolidColor(Color.White),
                        modifier = Modifier.weight(1f).padding(start = 16.dp).focusRequester(focus),
                        decorationBox = { field ->
                            if (query.isEmpty()) Text("Search tracks...", color = Color.White.copy(.5f), fontSize = 14.sp)
                            field()
                        },
                    )
                }
                Box(Modifier.size(46.dp).press { searching = !searching; if (!searching) query = "" }, Alignment.Center) {
                    Ico(if (searching) CLOSE else FIND, Color.White, Modifier.size(20.dp))
                }
                Box(
                    Modifier.width(extra).height(46.dp).press {
                        order = (order + 1) % Orders.size
                        toaster.say(Orders[order])
                    }.background(Color.White.copy(if (order > 0) .16f else 0f)),
                    Alignment.Center,
                ) { if (extra > 8.dp) Ico(SORT, Color.White, Modifier.size(19.dp)) }
                val more = remember { arrayOf(Rect.Zero) }
                Box(
                    Modifier.width(extra).height(46.dp).onGloballyPositioned { more[0] = it.boundsInRoot() }
                        .press { openCard(share = true, at = more[0]) },
                    Alignment.Center,
                ) { if (extra > 8.dp) Ico(MORE, Color.White, Modifier.size(20.dp)) }
            }
        }
        if (chosen.isNotEmpty()) Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 160.dp)
                .fillMaxWidth().clip(CircleShape).background(Color(0xFF1C1C1E)).padding(horizontal = 18.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            @Composable
            fun act(label: String, color: Color, run: () -> Unit) = Text(
                label, color = color, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(CircleShape).clickable(onClick = run).padding(horizontal = 12.dp, vertical = 10.dp),
            )
            Text("${chosen.size} selected", color = Color.White, fontSize = 13.sp, modifier = Modifier.weight(1f))
            fun picked() = all.filter { it.id in chosen }
            act("Move", Color.White) {
                val songs = picked()
                val others = LocalStore.playlists.filter { it.id != card.id }
                if (others.isEmpty()) toaster.say("Make another playlist first") else CoverMenu.show(
                    CoverRequest(
                        card.id, "Move ${songs.size} songs to", "", cover, tint,
                        others.map { other ->
                            CoverAction(Ios.ListPlus, other.name) {
                                songs.forEach { LocalStore.add(other.id, it); LocalStore.drop(card.id, it.id) }
                                chosen = emptySet()
                                toaster.say("Moved to ${other.name}")
                            }
                        },
                    )
                )
            }
            act("Remove", Color(0xFFFF5C6E)) {
                picked().forEach { LocalStore.drop(card.id, it.id) }
                chosen = emptySet()
                toaster.say("Removed")
            }
            act("Done", Color.White.copy(.7f)) { chosen = emptySet() }
        }
        ToastView(toaster, Modifier.align(Alignment.TopCenter))
    }
}

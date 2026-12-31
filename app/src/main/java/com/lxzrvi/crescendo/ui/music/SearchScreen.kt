package com.lxzrvi.crescendo.ui.music

import com.lxzrvi.crescendo.ui.Footer

import com.lxzrvi.crescendo.data.Options
import com.lxzrvi.crescendo.ui.SpinningLoader
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.data.RecentSearches
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.detail.CoverSpot
import com.lxzrvi.crescendo.ui.detail.SegmentBar
import com.lxzrvi.crescendo.ui.detail.StatusShade
import com.lxzrvi.crescendo.ui.nowplaying.NowPlayingSheet
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

/** Where the search page is: browsing, looking at what was searched before, typing, or showing results. */
object SearchUi {
    /** The field has been tapped. */
    var opened by mutableStateOf(false)
    /** The search key was pressed, or a ready-made search picked. */
    var submitted by mutableStateOf(false)
}

private val Kinds = listOf("All", "Songs", "Artists", "Albums", "Playlists", "Videos")

@Composable
fun SearchPage(query: String, vm: MusicViewModel, list: LazyListState, colors: MusicColors, onQuery: (String) -> Unit) {
    val state by vm.search.collectAsStateWithLifecycle()
    val q = query.trim()
    val results = q.isNotEmpty() && SearchUi.submitted
    var kind by rememberSaveable { mutableIntStateOf(0) }
    val focus = LocalFocusManager.current
    val frost = remember { HazeState() }
    val glass = rememberPrismalGlassLayer()
    val top = with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }

    fun search(text: String) {
        onQuery(text)
        SearchUi.submitted = true
        SearchUi.opened = true
        RecentSearches.add(text)
        focus.clearFocus()
    }
    val pages by vm.pages.collectAsStateWithLifecycle()
    BackHandler(enabled = (SearchUi.opened || q.isNotEmpty()) && pages.isEmpty() && !NowPlayingSheet.target) {
        focus.clearFocus()
        onQuery("")
        SearchUi.opened = false
        SearchUi.submitted = false
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().hazeSource(frost).prismalGlassLayer(glass).background(colors.bg),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = if (results) top + 66.dp else 56.dp, bottom = 204.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            fun open(card: MediaCard) {
                RecentSearches.add(q)
                vm.open(card)
            }
            fun songs(items: List<MediaCard>, key: String) =
                items(items, key = { key + it::class.simpleName + it.id }) { card -> MediaRow(card, colors) { open(card) } }
            fun faces(items: List<MediaCard>, key: String) =
                items(items.chunked(3), key = { key + it.first().id }) { row -> FaceRow(row, colors, ::open) }
            fun head(title: String) = item(key = "head-$title") {
                Box(Modifier.padding(top = 6.dp)) { ShelfHeader(title, colors) }
            }

            if (!results) item(key = "title") {
                Text("Search", color = colors.fg, fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
            }
            when {
                q.isEmpty() && !SearchUi.opened -> items(Topics.chunked(2), key = { it.first().name }) { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { topic ->
                            TopicCard(topic, Modifier.weight(1f), search = { name -> vm.searchSongs(name).mapNotNull { it.thumbnail } }) { search(topic.name) }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                q.isEmpty() -> {
                    if (RecentSearches.items.isEmpty()) item(key = "none") {
                        Text("Songs and artists you search for will show here.", color = colors.muted, fontSize = 13.sp)
                    } else item(key = "recent") { RecentBox(colors, ::search) }
                }
                !results -> {
                    songs(state.groups.firstOrNull { it.title == "Songs" }?.items.orEmpty().take(6), "typing")
                    faces(state.groups.firstOrNull { it.title == "Artists" }?.items.orEmpty().take(3), "typing")
                    if (Options.flag("suggest", true)) item(key = "words") { SearchSuggestions(q, colors, ::search, onQuery) }
                }
                else -> {
                    val note = when {
                        state.loading && state.groups.isEmpty() -> "Searching…"
                        state.error != null -> "Search failed: ${state.error}"
                        state.groups.isEmpty() -> "Nothing found"
                        else -> "${state.resultCount} results"
                    }
                    item(key = "count") { Text(note, color = colors.muted, fontSize = 13.sp) }
                    if (state.loading && state.groups.isEmpty()) item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(top = 40.dp), Alignment.Center) { SpinningLoader(colors.fg) }
                    }
                    state.groups.filter { kind == 0 || it.title == Kinds[kind] }.forEach { group ->
                        val items = if (kind != 0) group.items else group.items.take(if (group.title == "Songs") 8 else 6)
                        if (kind == 0) head(group.title)
                        when (group.title) {
                            "Artists" -> faces(items, group.title)
                            "Albums", "Playlists" ->
                                if (kind == 0) item(key = "row-" + group.title) { ShelfRow(group.copy(title = ""), colors, onOpen = ::open) }
                                else songs(items, group.title)
                            else -> songs(items, group.title)
                        }
                    }
                }
            }
            item(key = "footer") { Footer(colors.muted) }
        }
        StatusShade(frost, list, true, colors.bg)
        if (results) SegmentBar(
            Kinds, kind, glass,
            track = colors.surface.copy(.55f), pill = colors.fg.copy(.16f), pillHeld = colors.fg.copy(.26f), text = colors.fg,
            select = { kind = it },
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = top + 8.dp),
        )
    }
}

/** Up to three artists as square cards. */
@Composable
private fun FaceRow(cards: List<MediaCard>, colors: MusicColors, open: (MediaCard) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val side = (maxWidth - 20.dp) / 3
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            cards.forEach { card ->
                val cover = remember(card.id) { CoverSpot() }
                Column(
                    Modifier.size(side, side + 36.dp).clip(RoundedCornerShape(14.dp)).clickable { cover.remember(14f); open(card) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Artwork(card.thumbnail, side, colors, RoundedCornerShape(14.dp), Ios.User, cover.track())
                    Text(
                        card.title, color = colors.fg, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 5.dp),
                    )
                }
            }
        }
    }
}

/** Recent searches, one under another. */
@Composable
private fun RecentBox(colors: MusicColors, pick: (String) -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surface).padding(vertical = 10.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent searches", color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("Clear", color = colors.muted, fontSize = 12.sp, modifier = Modifier.clip(CircleShape).clickable { RecentSearches.clear() }.padding(horizontal = 8.dp, vertical = 2.dp))
        }
        RecentSearches.items.take(if (all) RecentSearches.items.size else 6).forEach { text ->
            Row(Modifier.fillMaxWidth().clickable { pick(text) }.padding(start = 14.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Ios.History, null, tint = colors.muted, modifier = Modifier.size(17.dp))
                Text(text, color = colors.fg, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 12.dp))
                Box(Modifier.size(32.dp).clip(CircleShape).clickable { RecentSearches.remove(text) }, Alignment.Center) {
                    Icon(Ios.Close, "Remove", tint = colors.muted, modifier = Modifier.size(15.dp))
                }
            }
        }
        if (RecentSearches.items.size > 6) Text(
            if (all) "Show less" else "All (${RecentSearches.items.size})",
            color = colors.fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().clickable { all = !all }.padding(vertical = 10.dp),
        )
    }
}

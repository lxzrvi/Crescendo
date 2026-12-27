package com.lxzrvi.crescendo.ui.music

import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.luminance
import com.lxzrvi.crescendo.ui.detail.rememberHold
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import com.lxzrvi.crescendo.ui.bleed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.data.Shelf
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.ui.detail.CoverSpot
import com.lxzrvi.crescendo.ui.detail.large

/** A few albums and playlists from across the home shelves, one from each in turn. */
fun topPicks(shelves: List<Shelf>): List<MediaCard> {
    val rows = shelves.map { shelf -> shelf.items.filterNot { it is MediaCard.Song } }.filter { it.isNotEmpty() }
    return (0 until 3).flatMap { i -> rows.mapNotNull { it.getOrNull(i) } }.distinctBy { it.id }.take(10)
}

/** Songs to start right away: YouTube's own quick picks first, then other songs and your history. */
fun quickPicks(shelves: List<Shelf>, mine: List<Track>): List<Track> {
    val ordered = shelves.sortedByDescending { it.title.equals("Quick picks", ignoreCase = true) }
    val songs = ordered.flatMap { shelf -> shelf.items.filterIsInstance<MediaCard.Song>().map { it.track } }
    return (songs + mine).distinctBy { it.id }.take(20)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TopPicks(cards: List<MediaCard>, colors: MusicColors, onOpen: (MediaCard) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        ShelfHeader("Top picks", colors)
        LazyRow(Modifier.bleed(), horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
            items(cards, key = { it.id }) { card ->
                val spot = remember { CoverSpot() }
                val hold = rememberHold(colors.fg.luminance() > .5f)
                Box(
                    Modifier.size(width = 232.dp, height = 320.dp).clip(RoundedCornerShape(14.dp))
                        .combinedClickable(
                            onLongClick = if (card is MediaCard.Song) ({ hold.open(card.track) }) else null,
                        ) { spot.remember(14f); onOpen(card) }
                        .then(hold.modifier)
                        .background(colors.surface)
                ) {
                    AsyncImage(large(card.thumbnail), null, spot.track().fillMaxSize(), contentScale = ContentScale.Crop)
                    Column(
                        Modifier.align(Alignment.BottomStart).fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.82f))))
                            .padding(start = 14.dp, end = 14.dp, top = 36.dp, bottom = 14.dp)
                    ) {
                        Text(card.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(card.subtitle, color = Color.White.copy(.7f), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** Four songs to a column; swipe sideways for more. */
@Composable
fun QuickPicks(tracks: List<Track>, colors: MusicColors, title: String = "Quick picks", play: (Track) -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        ShelfHeader(title, colors)
        LazyRow(Modifier.bleed(), horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
            items(tracks.chunked(4), key = { it.first().id }) { group ->
                Column(Modifier.fillParentMaxWidth(.94f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    group.forEach { track -> TrackRow(track, colors) { play(track) } }
                }
            }
        }
    }
}

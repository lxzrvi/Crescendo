package com.lxzrvi.crescendo.ui.music

import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextAlign
import com.lxzrvi.crescendo.ui.Ios
import androidx.compose.foundation.Image
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import com.lxzrvi.crescendo.ui.bleed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.composables.icons.lucide.Lucide
import com.composables.icons.lucide.Youtube
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.data.Shelf
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.ui.SpinningLoader
import com.lxzrvi.crescendo.ui.detail.CoverSpot
import com.lxzrvi.crescendo.ui.detail.rememberHold
import androidx.compose.runtime.remember

/** Minimal colour contract so these components work inside the dock's monochrome palette. */
data class MusicColors(
    val bg: Color,
    val surface: Color,
    val fill: Color,
    val fg: Color,
    val muted: Color,
)

/** The rim the suggestion cards wear. */
val ArtRim = Brush.linearGradient(listOf(Color.White.copy(.30f), Color.White.copy(.08f), Color.White.copy(.24f)))

@Composable
fun Artwork(
    url: String?,
    size: androidx.compose.ui.unit.Dp,
    colors: MusicColors,
    shape: Shape = RoundedCornerShape(size / 4),
    fallback: ImageVector = Ios.Note,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier.size(size).clip(shape).background(colors.fill).border(.8.dp, ArtRim, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (fallback == Lucide.Youtube) {
            if (url == null) Icon(fallback, null, tint = colors.fg, modifier = Modifier.size(size * 0.42f))
        } else {
            /* default cover: shown when there is none, and stays underneath if the image fails */
            Image(
                painterResource(if (colors.bg.luminance() < .5f) R.drawable.cover_default_dark else R.drawable.cover_default_light),
                null, Modifier.matchParentSize(), contentScale = ContentScale.Crop,
            )
        }
        if (url != null) {
            AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
        }
    }
}

private fun MediaCard.fallbackIcon(): ImageVector = when (this) {
    is MediaCard.Song -> Ios.Note
    is MediaCard.Album -> Ios.Disc
    is MediaCard.Playlist -> Ios.ListMusic
    is MediaCard.Artist -> Ios.User
}

private fun MediaCard.kindLabel(): String = when (this) {
    is MediaCard.Song -> "Song"
    is MediaCard.Album -> "Album"
    is MediaCard.Playlist -> "Playlist"
    is MediaCard.Artist -> "Artist"
}

@Composable
fun ShelfHeader(title: String, colors: MusicColors, action: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            color = colors.fg,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        action?.invoke()
    }
}

/** Horizontal shelf of square cards. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShelfRow(shelf: Shelf, colors: MusicColors, onOpen: (MediaCard) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        if (shelf.title.isNotBlank()) ShelfHeader(shelf.title, colors)
        LazyRow(
            modifier = Modifier.bleed(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 20.dp),
        ) {
            items(shelf.items, key = { it::class.simpleName + it.id }) { card ->
                val cover = remember { CoverSpot() }
                val hold = rememberHold(colors.fg.luminance() > .5f)
                Column(
                    Modifier
                        .width(156.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .combinedClickable(
                            onLongClick = if (card is MediaCard.Song) ({ hold.open(card.track) }) else null,
                        ) { cover.remember(if (card is MediaCard.Artist) 78f else 14f); onOpen(card) }
                        .then(hold.modifier),
                ) {
                    Artwork(
                        url = card.thumbnail,
                        size = 156.dp,
                        colors = colors,
                        shape = if (card is MediaCard.Artist) CircleShape else RoundedCornerShape(14.dp),
                        fallback = card.fallbackIcon(),
                        modifier = cover.track(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        card.title,
                        color = colors.fg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp,
                    )
                    Text(
                        card.subtitle,
                        color = colors.muted,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Artists as a row of faces. */
@Composable
fun ArtistCircles(cards: List<MediaCard>, colors: MusicColors, onOpen: (MediaCard) -> Unit) {
    LazyRow(modifier = Modifier.bleed(), horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(horizontal = 20.dp)) {
        items(cards, key = { it.id }) { card ->
            val cover = remember { CoverSpot() }
            Column(
                Modifier.width(96.dp).clip(RoundedCornerShape(16.dp)).clickable { cover.remember(48f); onOpen(card) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Artwork(card.thumbnail, 96.dp, colors, CircleShape, Ios.User, cover.track())
                Text(
                    card.title, color = colors.fg, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

/** One song / result row – same proportions as the dock's list rows. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MediaRow(
    card: MediaCard,
    colors: MusicColors,
    modifier: Modifier = Modifier,
    showKind: Boolean = false,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    val cover = remember { CoverSpot() }
    val hold = rememberHold(colors.fg.luminance() > .5f)
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onLongClick = if (card is MediaCard.Song) ({ hold.open(card.track) }) else null,
            ) { cover.remember(if (card is MediaCard.Artist) 24f else 10f); onClick() }
            .then(hold.modifier)
            .padding(horizontal = 2.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(
            url = card.thumbnail,
            size = 46.dp,
            colors = colors,
            shape = if (card is MediaCard.Artist) CircleShape else RoundedCornerShape(9.dp),
            fallback = card.fallbackIcon(),
            modifier = cover.track(),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    card.title,
                    color = colors.fg,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (card is MediaCard.Song && card.track.explicit) ExplicitMark(colors.muted)
            }
            Text(
                if (showKind) "${card.kindLabel()} • ${card.subtitle}" else card.subtitle,
                color = colors.muted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            Text(trailing, color = colors.muted, fontSize = 12.sp)
        }
        if (card is MediaCard.Song) {
            Text(
                "⋮", color = colors.muted, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clip(CircleShape).clickable { hold.open(card.track) }.padding(horizontal = 11.dp, vertical = 4.dp),
            )
        } else if (trailing == null) {
            Icon(Ios.ChevronRight, null, tint = colors.muted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun TrackRow(track: Track, colors: MusicColors, modifier: Modifier = Modifier, onClick: () -> Unit) {
    MediaRow(
        card = MediaCard.Song(track),
        colors = colors,
        modifier = modifier,
        trailing = track.durationSeconds?.let { formatDuration(it) },
        onClick = onClick,
    )
}

/** Call-to-action shown when no YouTube session is connected. */
@Composable
fun ConnectYouTubeCard(colors: MusicColors, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(colors.fg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Lucide.Youtube, null, tint = colors.surface, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Connect YouTube Music", color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = colors.muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Ios.ChevronRight, null, tint = colors.muted, modifier = Modifier.size(18.dp))
    }
}

/** Plain status line (loading / error / empty). */
@Composable
fun StatusRow(text: String, colors: MusicColors, loading: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            SpinningLoader(colors.fg, Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
        }
        Text(text, color = colors.muted, fontSize = 13.sp)
    }
}

fun formatDuration(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return if (m >= 60) "%d:%02d:%02d".format(m / 60, m % 60, s) else "%d:%02d".format(m, s)
}

/** The small "E" beside the name of an explicit song. */
@Composable
fun ExplicitMark(color: Color) {
    Box(
        Modifier.padding(start = 6.dp).size(15.dp).background(color.copy(color.alpha * .2f), RoundedCornerShape(3.5.dp)),
        contentAlignment = Alignment.Center,
    ) { Text("E", color = color.copy(color.alpha * .85f), fontSize = 10.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold) }
}

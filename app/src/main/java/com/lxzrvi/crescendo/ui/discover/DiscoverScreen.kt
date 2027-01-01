package com.lxzrvi.crescendo.ui.discover

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.Mark
import com.lxzrvi.crescendo.data.Marks
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.lxzrvi.crescendo.data.Follows
import com.lxzrvi.crescendo.data.MusicNews
import com.lxzrvi.crescendo.data.Story
import com.lxzrvi.crescendo.ui.Footer
import kotlinx.coroutines.launch
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.lxzrvi.crescendo.data.LocalStore
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.data.Reque
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.data.YouTubeMusic
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.SpinningLoader
import com.lxzrvi.crescendo.ui.WallpaperLayer
import com.lxzrvi.crescendo.ui.music.MusicColors
import com.lxzrvi.crescendo.ui.music.MusicViewModel
import com.lxzrvi.crescendo.ui.settings.dark
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** One post of the feed: a new record, a video or a picture of an artist. */
sealed interface Post {
    val key: String
    val artist: MediaCard.Artist

    data class Release(override val artist: MediaCard.Artist, val card: MediaCard, val face: String?) : Post {
        override val key get() = "release:" + card.id
    }

    data class Video(override val artist: MediaCard.Artist, val track: Track, val face: String?) : Post {
        override val key get() = "video:" + track.id
    }

    data class Photo(override val artist: MediaCard.Artist, val picture: String, val about: String) : Post {
        override val key get() = "photo:" + artist.id
    }
}

internal enum class View { Feed, Liked, Saved }

/* a spread of languages and places, to pick from at random */
private val WorldArtists = listOf(
    "Taylor Swift", "The Weeknd", "Billie Eilish", "Drake", "Bad Bunny", "BTS", "BLACKPINK", "Ed Sheeran", "Dua Lipa",
    "Ariana Grande", "Kendrick Lamar", "SZA", "Coldplay", "Imagine Dragons", "Karol G", "Shakira", "Burna Boy", "Rema",
    "Tyla", "Stromae", "Rosalía", "YOASOBI", "Jay Chou", "Amr Diab", "Arijit Singh", "Shreya Ghoshal", "A.R. Rahman",
    "Diljit Dosanjh", "AP Dhillon", "Karan Aujla", "Anirudh Ravichander", "Atif Aslam", "Anuv Jain", "Olivia Rodrigo",
    "Sabrina Carpenter", "Post Malone", "Travis Scott", "Bruno Mars", "Lady Gaga", "Harry Styles", "Linkin Park",
    "Arctic Monkeys", "Hans Zimmer", "Alan Walker", "Martin Garrix", "NewJeans", "Anitta", "Peso Pluma",
)

object Discover {
    var open by mutableStateOf(false)
    /* the one post whose video is running inside the feed */
    internal var playing by mutableStateOf<String?>(null)
    internal var following by mutableStateOf(false)
    internal var view by mutableStateOf(View.Feed)
    internal val posts = mutableStateListOf<Post>()
    internal val faces = mutableStateListOf<MediaCard.Artist>()
    internal val news = mutableStateListOf<Story>()
    internal var loading by mutableStateOf(false)
    private var loadedFor = ""

    /** The artists you play most come first, then the ones you follow. */
    suspend fun load(followed: List<MediaCard>, force: Boolean = false) {
        var artists = (Follows.artists + Reque.artists + followed).filterIsInstance<MediaCard.Artist>()
            .distinctBy { it.id }.filterNot { Reque.isBlocked(it.id) }.take(6)
        val key = artists.map { it.id }.sorted().joinToString()
        if (loading || (!force && key == loadedFor && posts.isNotEmpty())) return
        loading = true
        try {
            if (artists.isEmpty()) {
                artists = LocalStore.history.map { it.artist.split(",", "&").first().trim() }.filter { it.isNotEmpty() }
                    .distinct().take(5).mapNotNull { YouTubeMusic.findArtist(it) }
            }
            /* not only your own: who is on the charts, and names from all over, new ones every time */
            val world = coroutineScope {
                val chart = async {
                    runCatching { YouTubeMusic.charts() }.getOrDefault(emptyList())
                        .flatMap { it.items }.filterIsInstance<MediaCard.Artist>().shuffled().take(10)
                }
                val named = WorldArtists.shuffled().take(12).map { async { runCatching { YouTubeMusic.findArtist(it) }.getOrNull() } }
                (chart.await() + named.awaitAll().filterNotNull()).distinctBy { it.id }
                    .filter { other -> !Reque.isBlocked(other.id) && artists.none { it.id == other.id } }
                    .shuffled()
            }
            val everyone = artists + world
            val found = coroutineScope {
                everyone.take(artists.size + 8).map { card ->
                    async {
                        val detail = runCatching { YouTubeMusic.artist(card.id) }.getOrNull()
                        val videos = runCatching { YouTubeMusic.videos("${card.title} official video") }.getOrDefault(emptyList())
                        val face = detail?.thumbnail ?: card.thumbnail
                        buildList<Post> {
                            detail?.latest?.let { add(Post.Release(card, it, face)) }
                            videos.take(2).forEach { add(Post.Video(card, it, face)) }
                            if (face != null) add(Post.Photo(card, face, detail?.audience.orEmpty()))
                            detail?.albums?.filter { it.id != detail.latest?.id }?.take(2)?.forEach { add(Post.Release(card, it, face)) }
                        }
                    }
                }.awaitAll()
            }
            /* one from each artist in turn, so nobody takes over the top */
            val mixed = buildList {
                var round = 0
                while (found.any { round < it.size }) {
                    found.forEach { list -> list.getOrNull(round)?.let { add(it) } }
                    round++
                }
            }.distinctBy { it.key }
            faces.clear()
            faces.addAll(everyone.filterIsInstance<MediaCard.Artist>())
            posts.clear()
            posts.addAll(mixed)
            loadedFor = key
            val names = Follows.artists.ifEmpty { artists.filterIsInstance<MediaCard.Artist>() }.map { it.title }
            val read = MusicNews.about(names)
            news.clear()
            news.addAll(read)
        } finally {
            loading = false
        }
    }
}

private fun Post.mark(): Mark = when (this) {
    is Post.Video -> Mark(key, true, track.title, artist.id, artist.title, face, track.thumbnail, track.id)
    is Post.Release -> Mark(key, false, card.title, artist.id, artist.title, face, card.thumbnail)
    is Post.Photo -> Mark(key, false, about.ifBlank { "See ${artist.title}" }, artist.id, artist.title, picture, picture)
}

/** Stories of the artists, then an edge to edge feed of their videos, records and pictures. */
@Composable
fun DiscoverScreen(vm: MusicViewModel, colors: MusicColors, followed: List<MediaCard>, state: LazyListState, asTab: Boolean = false) {
    BackHandler(enabled = !asTab) { Discover.open = false }
    BackHandler(enabled = Discover.view != View.Feed) { Discover.view = View.Feed }
    LaunchedEffect(Follows.artists, Reque.artists, followed) { Discover.load(followed) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fetching by remember { mutableStateOf<String?>(null) }
    fun watch(artist: MediaCard.Artist) {
        if (fetching != null) return
        fetching = artist.id
        scope.launch {
            val videos = Shorts.latest(artist.title)
            fetching = null
            if (videos.isEmpty()) Toast.makeText(context, "No videos found for ${artist.title}", Toast.LENGTH_SHORT).show()
            else Shorts.play(artist, videos)
        }
    }
    val posts = Discover.posts.toList()
    val cards = posts.associateBy { it.key }
    val marks = when (Discover.view) {
        View.Liked -> Marks.liked
        View.Saved -> Marks.saved
        View.Feed -> posts.filter { !Discover.following || Follows.has(it.artist.id) }.map { it.mark() }
    }
    val videos = marks.filter { it.video }
    fun open(mark: Mark) {
        val post = cards[mark.key]
        vm.open(if (post is Post.Release) post.card else MediaCard.Artist(mark.artistId, mark.artist, "", mark.face))
    }
    Box(Modifier.fillMaxSize().then(if (asTab) Modifier else Modifier.background(colors.bg).pointerInput(Unit) {})) {
        if (!asTab) WallpaperLayer(colors.dark)
        val faces = (Follows.artists + Discover.faces).distinctBy { it.id }
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            state = state,
            contentPadding = PaddingValues(top = 4.dp, bottom = 204.dp),
        ) {
            item(key = "head") { Header(colors, asTab) { scope.launch { Discover.load(followed, force = true) } } }
            if (Discover.view != View.Feed) item(key = "banner") {
                Row(Modifier.fillMaxWidth().background(colors.fill).padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(if (Discover.view == View.Liked) "Liked posts" else "Saved posts", color = colors.fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("Back to feed", color = Color(0xFF3B82F6), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { Discover.view = View.Feed })
                }
            }
            if (Discover.view == View.Feed && faces.isNotEmpty()) item(key = "faces") {
                Column {
                    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(faces, key = { it.id }) { artist -> Face(artist, colors, fetching == artist.id, { vm.open(artist) }) { watch(artist) } }
                    }
                    Line(colors)
                }
            }
            if (marks.isEmpty()) item(key = "empty") {
                Column(Modifier.fillMaxWidth().padding(48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val waiting = Discover.view == View.Feed && Discover.loading
                    if (waiting) SpinningLoader(colors.fg, Modifier.size(26.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(
                        when {
                            waiting -> "Finding what's new…"
                            Discover.view == View.Liked -> "You haven't liked any posts yet."
                            Discover.view == View.Saved -> "You haven't saved any posts yet."
                            Discover.following -> "You are not following anyone yet."
                            else -> "Follow an artist or play a few songs to fill this page."
                        },
                        color = colors.muted, fontSize = 13.sp,
                    )
                    if (Discover.view == View.Feed && Discover.following) Text(
                        "Show all posts", color = Color(0xFF3B82F6), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { Discover.following = false }.padding(10.dp),
                    )
                }
            }
            val first = if (Discover.view == View.Feed) 4 else marks.size
            items(marks.take(first), key = { it.key }) { PostCard(vm, colors, it, (cards[it.key] as? Post.Release)?.card, scope, videos, ::open) }
            if (Discover.view == View.Feed && Discover.news.isNotEmpty()) item(key = "news") {
                Column {
                    Text("In the music world", color = colors.fg, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp, top = 14.dp, bottom = 6.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(Discover.news.take(14), key = { it.link }) { StoryCard(it, colors, Modifier.width(250.dp), 3) }
                    }
                    Spacer(Modifier.height(14.dp))
                    Line(colors)
                }
            }
            items(marks.drop(first), key = { it.key }) { PostCard(vm, colors, it, (cards[it.key] as? Post.Release)?.card, scope, videos, ::open) }
            if (Discover.view == View.Feed && Discover.news.size > 14) {
                item(key = "world-head") {
                    Text("Around the world", color = colors.fg, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 12.dp, top = 16.dp, bottom = 4.dp))
                }
                items(Discover.news.drop(14).take(30), key = { "world:" + it.link }) {
                    StoryCard(it, colors, Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), 3)
                }
            }
            item(key = "footer") { Footer(colors.muted) }
        }
    }
}

/** A headline under its picture; without one, the paper's name stands on a plain band. */
@Composable
private fun StoryCard(story: Story, colors: MusicColors, modifier: Modifier, lines: Int) {
    val context = LocalContext.current
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(colors.surface)
            .clickable { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(story.link))) } },
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .background(Brush.linearGradient(listOf(Color(0xFF334155), Color(0xFF0F172A)))),
            Alignment.Center,
        ) {
            Text(story.source.ifEmpty { "Music news" }, color = Color.White.copy(.85f), fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.padding(12.dp))
            story.picture?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        }
        Column(Modifier.padding(12.dp)) {
            Text(story.title, color = colors.fg, fontSize = 13.sp, lineHeight = 17.sp, minLines = lines, maxLines = lines, overflow = TextOverflow.Ellipsis)
            Text(
                listOf(story.source, story.date).filter { it.isNotEmpty() }.joinToString(" · "),
                color = colors.muted, fontSize = 10.sp, maxLines = 1, modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

@Composable
private fun Line(colors: MusicColors) {
    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.fg.copy(.08f)))
}

@Composable
private fun Header(colors: MusicColors, asTab: Boolean, refresh: () -> Unit) {
    var filter by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!asTab) {
                Box(Modifier.size(34.dp).clip(CircleShape).clickable { Discover.open = false }, Alignment.Center) {
                    Icon(Ios.ChevronLeft, "Back", tint = colors.fg, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(4.dp))
            }
            Box {
                Row(Modifier.clickable { filter = true }, verticalAlignment = Alignment.CenterVertically) {
                    Text("Discover", color = colors.fg, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-.4).sp)
                    Spacer(Modifier.width(5.dp))
                    Icon(Ios.ChevronDown, "Filter", tint = colors.fg, modifier = Modifier.size(17.dp))
                }
                DropdownMenu(filter, { filter = false }) {
                    listOf("All" to false, "Following" to true).forEach { (name, only) ->
                        DropdownMenuItem(
                            text = { Text(name) },
                            trailingIcon = { if (Discover.following == only) Icon(Ios.Check, null, Modifier.size(16.dp)) },
                            onClick = { Discover.following = only; Discover.view = View.Feed; filter = false },
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Box {
                Box(Modifier.size(38.dp).clip(CircleShape).clickable { menu = true }, Alignment.Center) {
                    Icon(Ios.Menu, "Menu", tint = colors.fg, modifier = Modifier.size(23.dp))
                }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(text = { Text("Show something new") }, onClick = { Discover.view = View.Feed; menu = false; refresh() })
                    listOf(Triple("All feed", View.Feed, Discover.posts.size), Triple("Liked", View.Liked, Marks.liked.size), Triple("Saved", View.Saved, Marks.saved.size))
                        .forEach { (name, to, n) ->
                            DropdownMenuItem(text = { Text(name) }, trailingIcon = { Text("$n", fontSize = 11.sp) }, onClick = { Discover.view = to; menu = false })
                        }
                }
            }
        }
        Line(colors)
    }
}

@Composable
private fun Face(artist: MediaCard.Artist, colors: MusicColors, busy: Boolean, page: () -> Unit, watch: () -> Unit) {
    val seen = artist.id in Marks.watched
    Column(Modifier.width(68.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val ring = if (seen) Brush.linearGradient(listOf(colors.muted.copy(.5f), colors.muted.copy(.5f)))
        else Brush.linearGradient(listOf(Color(0xFFF09433), Color(0xFFDC2743), Color(0xFFBC1888)))
        Box(
            Modifier.size(64.dp).border(if (seen) 1.5.dp else 2.5.dp, ring, CircleShape).padding(5.dp).clip(CircleShape).clickable(onClick = watch),
            Alignment.Center,
        ) {
            AsyncImage(artist.thumbnail, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (busy) SpinningLoader(Color.White, Modifier.size(22.dp))
        }
        Text(
            artist.title, color = if (seen) colors.muted else colors.fg, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clickable(onClick = page).padding(vertical = 4.dp),
        )
    }
}

@Composable
private fun PostCard(
    vm: MusicViewModel, colors: MusicColors, mark: Mark, card: MediaCard?, scope: CoroutineScope,
    videos: List<Mark>, open: (Mark) -> Unit,
) {
    val context = LocalContext.current
    val artist = MediaCard.Artist(mark.artistId, mark.artist, "", mark.face)
    val liked = Marks.isLiked(mark.key)
    val saved = Marks.isSaved(mark.key)
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clickable { open(mark.copy(key = "")) }, verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(mark.face, null, Modifier.size(30.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                Spacer(Modifier.width(8.dp))
                Text(mark.artist, color = colors.fg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FollowPill(artist, colors)
            PlayMenu(vm, mark, card, colors.fg, scope)
        }
        val inset = Modifier.padding(horizontal = 12.dp).clip(RoundedCornerShape(18.dp))
        if (mark.video) Box(inset) { VideoPost(mark, watch = { full -> Watch.open(mark, videos, colors, full) }) }
        else {
            val burst = remember { Animatable(0f) }
            val bursts = rememberCoroutineScope()
            Box(
                inset.fillMaxWidth().aspectRatio(1f).background(colors.surface).pointerInput(mark.key) {
                    detectTapGestures(
                        onTap = { open(mark) },
                        onDoubleTap = {
                            if (!Marks.isLiked(mark.key)) Marks.like(mark)
                            bursts.launch {
                                burst.snapTo(0f)
                                burst.animateTo(1f, tween(850))
                                burst.snapTo(0f)
                            }
                        },
                    )
                },
                Alignment.Center,
            ) {
                AsyncImage(mark.picture, mark.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Icon(
                    Ios.Heart, null, tint = Color.White,
                    modifier = Modifier.size(90.dp).graphicsLayer {
                        val t = burst.value
                        alpha = if (t <= 0f) 0f else if (t < .75f) .95f else (1f - t) * 3.8f
                        val s = if (t < .2f) t * 6f else if (t < .35f) 1.2f - (t - .2f) * 1.4f else 1f
                        scaleX = s
                        scaleY = s
                    },
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Act(if (liked) Ios.Heart else Ios.HeartLine, "Like", if (liked) Red else colors.fg) { Marks.like(mark) }
            Act(Ios.Share, "Share", colors.fg) { send(context, "${mark.title} · ${mark.artist}", mark.videoId) }
            Spacer(Modifier.weight(1f))
            Act(if (saved) Ios.BookmarkFill else Ios.Bookmark, "Save", colors.fg) { Marks.save(mark) }
        }
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(mark.artist) }
                append("  ")
                append(mark.title)
            },
            color = colors.fg, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().clickable { if (mark.video) Watch.open(mark, videos, colors) else open(mark) }
                .padding(start = 12.dp, end = 12.dp, bottom = 6.dp),
        )
        Text(
            "View ${mark.artist}'s profile ›", color = colors.muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().clickable { open(mark.copy(key = "")) }.padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 12.dp),
        )
        Line(colors)
    }
}

@Composable
private fun Act(icon: ImageVector, label: String, tone: Color, click: () -> Unit) {
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = click), Alignment.Center) {
        Icon(icon, label, tint = tone, modifier = Modifier.size(22.dp))
    }
}

/** A still until play is pressed; then it runs right in the feed, muted to begin with. */
@Composable
private fun VideoPost(mark: Mark, watch: (full: Boolean) -> Unit) {
    val running = Discover.playing == mark.key
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(Color.Black).clickable { watch(false) }) {
        if (running) {
            val clip = rememberClip(mark.videoId, muted = true)
            DisposableEffect(mark.key) { onDispose { if (Discover.playing == mark.key) Discover.playing = null } }
            Screen(clip, mark.picture, Modifier.fillMaxSize())
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.85f))))) {
                Seek(clip, Modifier.fillMaxWidth().height(24.dp).padding(horizontal = 10.dp))
                Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Act(if (clip.playing && !clip.ended) Ios.Pause else Ios.Play, "Play or pause", Color.White) { clip.toggle() }
                    Act(if (clip.muted) Ios.Muted else Ios.Speaker, "Sound", Color.White) {
                        if (clip.muted) CRIPlayerManager.pause()
                        clip.mute(!clip.muted)
                    }
                    Text("${clock(clip.position)} / ${clock(clip.length)}", color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    Act(Ios.Maximize, "Full screen", Color.White) { watch(true) }
                }
            }
        } else {
            AsyncImage(mark.picture, mark.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            Box(
                Modifier.align(Alignment.Center).size(56.dp).clip(CircleShape).background(Color.Black.copy(.55f))
                    .clickable { Discover.playing = mark.key },
                Alignment.Center,
            ) { Icon(Ios.Play, "Play", tint = Color.White, modifier = Modifier.size(24.dp)) }
        }
    }
}

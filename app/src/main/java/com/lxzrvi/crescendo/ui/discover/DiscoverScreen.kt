package com.lxzrvi.crescendo.ui.discover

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

object Discover {
    var open by mutableStateOf(false)
    internal val posts = mutableStateListOf<Post>()
    internal val faces = mutableStateListOf<MediaCard.Artist>()
    internal val news = mutableStateListOf<Story>()
    internal var loading by mutableStateOf(false)
    private var loadedFor = ""

    /** The artists you play most come first, then the ones you follow. */
    suspend fun load(followed: List<MediaCard>, force: Boolean = false) {
        var artists = (Follows.artists + Reque.artists + followed).filterIsInstance<MediaCard.Artist>()
            .distinctBy { it.id }.filterNot { Reque.isBlocked(it.id) }.take(10)
        val key = artists.joinToString { it.id }
        if (loading || (!force && key == loadedFor && posts.isNotEmpty())) return
        loading = true
        try {
            if (artists.isEmpty()) {
                artists = LocalStore.history.map { it.artist.split(",", "&").first().trim() }.filter { it.isNotEmpty() }
                    .distinct().take(5).mapNotNull { YouTubeMusic.findArtist(it) }
            }
            val found = coroutineScope {
                artists.map { card ->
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
            faces.addAll(artists)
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

/** The artists you follow: their short videos, releases and pictures, with the news around them. */
@Composable
fun DiscoverScreen(vm: MusicViewModel, colors: MusicColors, followed: List<MediaCard>, state: LazyListState, asTab: Boolean = false) {
    BackHandler(enabled = !asTab) { Discover.open = false }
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
            else Shorts.play(videos)
        }
    }
    Box(Modifier.fillMaxSize().then(if (asTab) Modifier else Modifier.background(colors.bg).pointerInput(Unit) {})) {
        if (!asTab) WallpaperLayer(colors.dark)
        val faces = (Follows.artists + Discover.faces).distinctBy { it.id }
        val posts = Discover.posts.toList()
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            state = state,
            contentPadding = PaddingValues(top = 8.dp, bottom = 204.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            item(key = "head") {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!asTab) {
                        Box(
                            Modifier.size(38.dp).clip(CircleShape).background(colors.surface).clickable { Discover.open = false },
                            Alignment.Center,
                        ) { Icon(Ios.ChevronLeft, "Back", tint = colors.fg, modifier = Modifier.size(20.dp)) }
                        Spacer(Modifier.width(12.dp))
                    }
                    Text("Discover", color = colors.fg, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
            }
            if (faces.isNotEmpty()) item(key = "faces") {
                Column {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(faces, key = { it.id }) { artist ->
                            Column(Modifier.width(76.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                val ring = Brush.sweepGradient(listOf(Color(0xFF3B82F6), Color(0xFFA855F7), Color(0xFFEC4899), Color(0xFF3B82F6)))
                                Box(
                                    Modifier.size(72.dp)
                                        .then(if (Follows.has(artist.id)) Modifier.border(2.5.dp, ring, CircleShape) else Modifier.border(1.dp, colors.muted.copy(.4f), CircleShape))
                                        .padding(5.dp).clip(CircleShape).clickable { watch(artist) },
                                    Alignment.Center,
                                ) {
                                    AsyncImage(artist.thumbnail, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    if (fetching == artist.id) SpinningLoader(Color.White, Modifier.size(24.dp))
                                }
                                Text(
                                    artist.title, color = colors.fg, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.clickable { vm.open(artist) }.padding(vertical = 4.dp),
                                )
                            }
                        }
                    }
                    if (Follows.artists.isEmpty()) Text(
                        "Hold any artist and choose Follow to keep them here.",
                        color = colors.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
            if (posts.isEmpty()) item(key = "empty") {
                Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (Discover.loading) SpinningLoader(colors.fg, Modifier.size(26.dp))
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (Discover.loading) "Finding what's new…" else "Follow an artist or play a few songs to fill this page.",
                        color = colors.muted, fontSize = 13.sp,
                    )
                }
            }
            items(posts.take(6), key = { it.key }) { post -> PostCard(vm, colors, post) }
            if (Discover.news.isNotEmpty()) {
                item(key = "news-head") {
                    Text("In the music world", color = colors.fg, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp))
                }
                items(Discover.news.take(12), key = { "news:" + it.link }) { story ->
                    Column(
                        Modifier.padding(horizontal = 12.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(colors.surface)
                            .clickable { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(story.link))) } }
                            .padding(14.dp),
                    ) {
                        Text(story.title, color = colors.fg, fontSize = 14.sp, lineHeight = 19.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        Text(listOf(story.source, story.date).filter { it.isNotEmpty() }.joinToString(" · "), color = colors.muted, fontSize = 11.sp)
                    }
                }
            }
            items(posts.drop(6), key = { it.key }) { post -> PostCard(vm, colors, post) }
            item(key = "footer") { Footer(colors.muted) }
        }
    }
}

@Composable
private fun PostCard(vm: MusicViewModel, colors: MusicColors, post: Post) {
    val face: String?
    val line: String
    val picture: String?
    val title: String
    val shape: Float
    val tap: () -> Unit
    when (post) {
        is Post.Release -> {
            face = post.face; line = "New on the shelf"; picture = post.card.thumbnail; title = post.card.title; shape = 1f
            tap = { vm.open(post.card) }
        }
        is Post.Video -> {
            face = post.face; line = "Video"; picture = post.track.thumbnail; title = post.track.title; shape = 16f / 9f
            tap = {
                val videos = Discover.posts.filterIsInstance<Post.Video>().map { it.track }
                Shorts.play(videos, videos.indexOfFirst { it.id == post.track.id })
            }
        }
        is Post.Photo -> {
            face = post.picture; line = post.about.ifBlank { "Artist" }; picture = post.picture; title = "See ${post.artist.title}"; shape = .8f
            tap = { vm.open(post.artist) }
        }
    }
    Column {
        Row(
            Modifier.fillMaxWidth().clickable { vm.open(post.artist) }.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(face, null, Modifier.size(36.dp).clip(CircleShape), contentScale = ContentScale.Crop)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(post.artist.title, color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(line, color = colors.muted, fontSize = 11.sp, maxLines = 1)
            }
        }
        Box(Modifier.padding(horizontal = 8.dp).fillMaxWidth().aspectRatio(shape).clip(RoundedCornerShape(20.dp)).background(colors.surface).clickable(onClick = tap)) {
            AsyncImage(picture, title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            if (post is Post.Video) Box(
                Modifier.align(Alignment.Center).size(56.dp).clip(CircleShape).background(Color.Black.copy(.5f)), Alignment.Center,
            ) { Icon(Ios.Play, "Play", tint = Color.White, modifier = Modifier.size(24.dp)) }
        }
        Text(
            title, color = colors.fg, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

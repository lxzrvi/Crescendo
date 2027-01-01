package com.lxzrvi.crescendo.ui.discover

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.lxzrvi.crescendo.core.cri.extractor.NewPipeAdapter
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.Mark
import com.lxzrvi.crescendo.data.Marks
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.music.MusicViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.search.SearchInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

/** An artist's short videos, one tall screen after another, like stories. */
object Shorts {
    var videos by mutableStateOf<List<Track>>(emptyList())
        private set
    var artist: MediaCard.Artist? = null
        private set

    fun play(of: MediaCard.Artist, list: List<Track>) {
        if (list.isEmpty()) return
        CRIPlayerManager.pause()
        Discover.playing = null
        artist = of
        Marks.watch(of.id)
        videos = list
    }

    /** How long ago each was put up, in YouTube's own words. */
    internal val ages = HashMap<String, String>()

    fun close() { videos = emptyList() }

    /** An artist's newest short videos, newest first. */
    suspend fun latest(artist: String): List<Track> = withContext(Dispatchers.IO) {
        val found = listOf("$artist shorts", "$artist new video").flatMap { query ->
            runCatching {
                NewPipeAdapter.ensureInit(NewPipeAdapter.defaultClient())
                val handler = ServiceList.YouTube.searchQHFactory.fromQuery(query, listOf("videos"), "")
                SearchInfo.getInfo(ServiceList.YouTube, handler).relatedItems.filterIsInstance<StreamInfoItem>()
            }.getOrDefault(emptyList())
        }
        val own = found.filter {
            it.name.contains(artist, true) || it.uploaderName.orEmpty().contains(artist, true)
        }.filter { it.duration in 1..360 }
        /* the newest first, whatever its length; a short wins only between two of the same time */
        own.sortedWith(
            compareByDescending<StreamInfoItem> { it.uploadDate?.instant?.epochSecond ?: 0L }
                .thenByDescending { it.isShortFormContent || it.duration <= 90 }
        ).map {
            val id = if ("v=" in it.url) it.url.substringAfter("v=").substringBefore('&') else it.url.substringAfterLast('/').substringBefore('?')
            it.textualUploadDate?.let { age -> synchronized(ages) { ages[id] = age } }
            Track(id = id, title = it.name, artist = it.uploaderName.orEmpty().ifBlank { artist }, thumbnail = it.thumbnails.lastOrNull()?.url)
        }.distinctBy { it.id }.take(12)
    }
}

internal fun send(context: Context, title: String, videoId: String) {
    val link = if (videoId.isBlank()) title else "$title\nhttps://youtu.be/$videoId"
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link)
    runCatching { context.startActivity(Intent.createChooser(intent, "Share")) }
}

/** The story viewer and the watch page, above everything else. */
@Composable
fun ShortsHost(vm: MusicViewModel) {
    /* outlives the story viewer, which the menu closes before the player opens */
    val player = rememberCoroutineScope()
    WatchHost()
    val list = Shorts.videos
    val artist = Shorts.artist
    if (list.isEmpty() || artist == null) return
    BackHandler { Shorts.close() }
    var at by remember(list) { mutableIntStateOf(0) }
    val track = list[at.coerceIn(0, list.lastIndex)]
    fun next() { if (at < list.lastIndex) at++ else Shorts.close() }
    fun previous() { if (at > 0) at-- }
    val context = LocalContext.current
    Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {}) {
        key(track.id) {
            val clip = rememberClip(track.id)
            LaunchedEffect(clip.ended, clip.failed) { if (clip.ended) next() }
            Screen(clip, track.thumbnail, Modifier.fillMaxSize())
            /* left third goes back, the rest goes on; holding pauses */
            Box(
                Modifier.fillMaxSize().padding(top = 90.dp, bottom = 120.dp).pointerInput(clip) {
                    detectTapGestures(
                        onPress = {
                            val held = System.currentTimeMillis()
                            val released = tryAwaitRelease()
                            if (released && System.currentTimeMillis() - held < 250) {
                                if (it.x < size.width * .34f) previous() else next()
                            } else clip.player.playWhenReady = clip.playing
                        },
                        onLongPress = { clip.player.playWhenReady = false },
                    )
                }
            )
            Column(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color.Black.copy(.75f), Color.Transparent)))
                    .statusBarsPadding().padding(12.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    list.indices.forEach { i ->
                        Box(Modifier.weight(1f).height(2.5.dp).clip(CircleShape).background(Color.White.copy(.35f))) {
                            val part = if (i < at) 1f else if (i == at) clip.fraction else 0f
                            Box(Modifier.fillMaxHeight().fillMaxWidth(part).background(Color.White))
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(artist.thumbnail, null, Modifier.size(36.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(artist.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            listOfNotNull(Shorts.ages[track.id], track.title).joinToString(" · "),
                            color = Color.White.copy(.8f), fontSize = 11.sp, maxLines = 1,
                        )
                    }
                    val shown = Mark("video:" + track.id, true, track.title, artist.id, artist.title, artist.thumbnail, track.thumbnail, track.id)
                    PlayMenu(vm, shown, null, Color.White, player) { Shorts.close() }
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).background(Color.Black.copy(.45f)).clickable { Shorts.close() },
                        Alignment.Center,
                    ) { Icon(Ios.Close, "Close", tint = Color.White, modifier = Modifier.size(18.dp)) }
                }
            }
            val mark = Mark("video:" + track.id, true, track.title, artist.id, artist.title, artist.thumbnail, track.thumbnail, track.id)
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(.85f))))
                    .navigationBarsPadding().padding(bottom = 18.dp, top = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Row(
                  Modifier.padding(bottom = 16.dp).clip(CircleShape).background(Color.White.copy(.18f))
                      .clickable { Shorts.close(); vm.open(artist) }.padding(start = 6.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
              ) {
                  AsyncImage(artist.thumbnail, null, Modifier.size(28.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                  Spacer(Modifier.width(8.dp))
                  Text("View ${artist.title}'s profile", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
              }
              Row(horizontalArrangement = Arrangement.spacedBy(36.dp, Alignment.CenterHorizontally)) {
                val liked = Marks.isLiked(mark.key)
                val saved = Marks.isSaved(mark.key)
                Round(if (liked) Ios.Heart else Ios.HeartLine, "Like", if (liked) Red else Color.White) { Marks.like(mark) }
                Round(Ios.Share, "Share", Color.White) { send(context, track.title, track.id) }
                Round(if (saved) Ios.BookmarkFill else Ios.Bookmark, "Save", Color.White) { Marks.save(mark) }
              }
            }
        }
    }
}

@Composable
private fun Round(icon: ImageVector, label: String, tone: Color, click: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(Color.White.copy(.18f)).clickable(onClick = click), Alignment.Center) {
            Icon(icon, label, tint = tone, modifier = Modifier.size(22.dp))
        }
        Text(label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

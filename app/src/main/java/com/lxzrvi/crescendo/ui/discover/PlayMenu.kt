package com.lxzrvi.crescendo.ui.discover

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.Mark
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.data.YouTubeMusic
import com.lxzrvi.crescendo.ui.music.MusicViewModel
import com.lxzrvi.crescendo.ui.nowplaying.NowPlayingSheet
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class How(val label: String) {
    Now("Play now"), Radio("Start radio"), Next("Play next"), Queue("Add to queue")
}

/* the songs behind a post: its video, its record, or else what a search for it finds */
private suspend fun tracksOf(mark: Mark, card: MediaCard?): List<Track> {
    if (mark.video && mark.videoId.isNotBlank()) {
        return listOf(Track(id = mark.videoId, title = mark.title, artist = mark.artist, thumbnail = mark.picture))
    }
    val own = runCatching {
        when (card) {
            is MediaCard.Song -> listOf(card.track)
            is MediaCard.Album -> YouTubeMusic.albumTracks(card.id)
            is MediaCard.Playlist -> YouTubeMusic.playlistTracks(card.id)
            else -> emptyList()
        }
    }.getOrDefault(emptyList())
    if (own.isNotEmpty()) return own
    /* a picture of an artist stands for their songs */
    val words = if (mark.key.startsWith("photo:")) mark.artist else "${mark.title} ${mark.artist}"
    return runCatching { YouTubeMusic.search(words) }.getOrDefault(emptyList())
        .flatMap { it.items }.filterIsInstance<MediaCard.Song>().map { it.track }.distinctBy { it.id }.take(20)
}

/**
 * Three dots with what can be done with a post in the player. [scope] must outlive the menu, and
 * [before] clears whatever is covering the player.
 */
@Composable
internal fun PlayMenu(
    vm: MusicViewModel,
    mark: Mark,
    card: MediaCard?,
    tint: Color,
    scope: CoroutineScope,
    before: () -> Unit = {},
) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    fun run(how: How) {
        open = false
        before()
        scope.launch {
            val tracks = tracksOf(mark, card)
            if (tracks.isEmpty()) {
                Toast.makeText(context, "Nothing to play was found", Toast.LENGTH_SHORT).show()
                return@launch
            }
            when (how) {
                How.Now -> vm.playAll(tracks)
                How.Radio -> vm.playSong(tracks.first())
                How.Next -> tracks.take(20).asReversed().forEach { CRIPlayerManager.playNext(it) }
                How.Queue -> CRIPlayerManager.enqueue(tracks)
            }
            if (how == How.Now || how == How.Radio) {
                Discover.playing = null
                /* the mini player has to be there before the player can grow out of it */
                delay(350)
                NowPlayingSheet.expand()
            } else Toast.makeText(context, if (how == How.Next) "Playing next" else "Added to queue", Toast.LENGTH_SHORT).show()
        }
    }
    Box {
        Box(Modifier.size(36.dp).clip(CircleShape).clickable { open = true }, Alignment.Center) {
            Canvas(Modifier.size(20.dp)) {
                for (i in -1..1) drawCircle(tint, 2.dp.toPx(), Offset(center.x, center.y + i * 6.dp.toPx()))
            }
        }
        DropdownMenu(open, { open = false }) {
            How.entries.forEach { how -> DropdownMenuItem(text = { Text(how.label) }, onClick = { run(how) }) }
        }
    }
}

package com.lxzrvi.crescendo.ui.detail

import com.lxzrvi.crescendo.data.Follows
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import com.lxzrvi.crescendo.data.MediaCard
import com.lxzrvi.crescendo.data.Saved
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.data.YouTubeMusic
import com.lxzrvi.crescendo.ui.Ios
import com.lxzrvi.crescendo.ui.music.MusicViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What a long press on an artist, album or playlist offers. */
@Composable
internal fun CardMenu(
    card: MediaCard,
    colors: MenuColors,
    vm: MusicViewModel,
    onNotInterested: () -> Unit,
    close: (then: () -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf<String?>(null) }
    val artist = card is MediaCard.Artist
    val kind = if (artist) "artist" else if (card is MediaCard.Album) "album" else "playlist"
    val url = when {
        card.id.startsWith("local:") -> null
        card is MediaCard.Playlist -> "https://music.youtube.com/playlist?list=" + card.id.removePrefix("VL")
        else -> "https://music.youtube.com/browse/" + card.id
    }

    fun done(message: String) {
        note = message
        scope.launch { delay(600); close {} }
    }
    /* the songs are only fetched once something needs them */
    fun songs(use: (List<Track>) -> String) {
        note = "Loading…"
        scope.launch {
            val found = runCatching {
                if (artist) YouTubeMusic.artist(card.id)?.songs.orEmpty() else vm.collectionDetail(card)?.tracks.orEmpty()
            }.getOrDefault(emptyList())
            done(if (found.isEmpty()) "No songs to play" else use(found))
        }
    }

    Text(card.title, color = colors.label, fontSize = 15.sp, maxLines = 1, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
    note?.let { Text(it, color = colors.secondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) }
    Separator(colors)
    MenuRow(colors, Ios.Play, "Play") { songs { CRIPlayerManager.play(it, 0); "Playing" } }
    MenuRow(colors, Ios.Shuffle, "Shuffle play") { songs { CRIPlayerManager.play(it.shuffled(), 0); "Playing" } }
    MenuRow(colors, Ios.ListEnd, "Add to queue") { songs { CRIPlayerManager.enqueue(it); "Added to queue" } }
    MenuRow(colors, if (artist) Ios.User else Ios.ListMusic, "Open $kind") { close { vm.open(card) } }
    if (url != null) {
        Separator(colors)
        val saved = Saved.has(card.id)
        if (card is MediaCard.Artist) {
            val on = Follows.has(card.id)
            MenuRow(colors, if (on) Ios.Check else Ios.Plus, if (on) "Following" else "Follow") {
                done(if (Follows.toggle(card)) "Following. Find them in Discover" else "Unfollowed")
            }
        } else MenuRow(colors, if (saved) Ios.Check else Ios.Plus, if (saved) "Remove from Library" else "Add to Library") {
            done(if (Saved.toggle(card)) "Added to Library" else "Removed from Library")
        }
        MenuRow(colors, Ios.Share, "Share") { close { share(context, card.title, url) } }
        MenuRow(colors, Ios.Copy, "Copy link") {
            context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(card.title, url))
            done("Link copied")
        }
        Separator(colors)
        MenuRow(colors, Ios.ThumbsDown, "Not interested", onClick = onNotInterested)
    }
}

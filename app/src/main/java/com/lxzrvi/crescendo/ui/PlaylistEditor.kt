package com.lxzrvi.crescendo.ui

import com.lxzrvi.crescendo.ui.detail.PopMenu
import com.lxzrvi.crescendo.ui.detail.DarkMenu
import com.lxzrvi.crescendo.ui.detail.LightMenu
import com.lxzrvi.crescendo.ui.nowplaying.NowPlayingSheet
import androidx.compose.foundation.layout.heightIn
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.lxzrvi.crescendo.data.CustomCovers
import com.lxzrvi.crescendo.data.LocalStore
import com.lxzrvi.crescendo.data.Track
import com.lxzrvi.crescendo.ui.music.MusicViewModel
import kotlinx.coroutines.delay

/** Which playlist is being edited. */
object PlaylistEditor {
    var id by mutableStateOf<String?>(null)
}

@Composable
fun PlaylistEditorHost(vm: MusicViewModel) {
    val id = PlaylistEditor.id ?: return
    key(id) { Editor(vm, id) { PlaylistEditor.id = null } }
}

/** One card: cover, name, song search, and the songs already in. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Editor(vm: MusicViewModel, id: String, close: () -> Unit) {
    val playlist = LocalStore.playlist(id) ?: return
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val bg = if (dark) Color(0xFF18181A) else Color(0xFFF7F7F8)
    val fg = if (dark) Color.White else Color(0xFF111111)
    val muted = fg.copy(.55f)
    val fill = fg.copy(.08f)

    var name by remember { mutableStateOf(playlist.name) }
    var query by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Track>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<String?>(null) }   // the song whose actions are open
    LaunchedEffect(query) {
        if (query.isBlank()) { found = emptyList(); searching = false; return@LaunchedEffect }
        delay(400)
        searching = true
        found = runCatching { vm.searchSongs(query.trim()) }.getOrDefault(emptyList()).take(20)
        searching = false
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) CustomCovers.set(context, id, uri)
    }
    val cover: Any? = CustomCovers.get(id) ?: playlist.tracks.firstOrNull()?.thumbnail

    PopMenu(NowPlayingSheet.haze, null, onGone = close, colors = if (dark) DarkMenu else LightMenu, wanted = 360.dp) { _ ->
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(84.dp).clip(RoundedCornerShape(16.dp)).background(fill)
                        .clickable { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    Alignment.Center,
                ) {
                    if (cover != null) AsyncImage(cover, null, Modifier.size(84.dp), contentScale = ContentScale.Crop)
                    else Text("Add\ncover", color = muted, fontSize = 12.sp)
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text("Playlist name", color = muted, fontSize = 11.sp)
                    BasicTextField(
                        name, { name = it; if (it.isNotBlank()) LocalStore.rename(id, it.trim()) }, singleLine = true,
                        textStyle = TextStyle(color = fg, fontSize = 19.sp, fontWeight = FontWeight.Bold),
                        cursorBrush = SolidColor(fg), modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    )
                }
            }
            Box(Modifier.padding(top = 14.dp).fillMaxWidth().clip(CircleShape).background(fill).padding(horizontal = 16.dp, vertical = 11.dp)) {
                if (query.isEmpty()) Text("Search songs to add", color = muted, fontSize = 14.sp)
                BasicTextField(
                    query, { query = it }, singleLine = true, textStyle = TextStyle(color = fg, fontSize = 14.sp),
                    cursorBrush = SolidColor(fg), modifier = Modifier.fillMaxWidth(),
                )
            }
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 320.dp).padding(top = 8.dp)) {
                if (query.isNotBlank()) {
                    if (searching) item { Text("Searching…", color = muted, fontSize = 13.sp, modifier = Modifier.padding(8.dp)) }
                    items(found, key = { "f" + it.id }) { t ->
                        val has = playlist.tracks.any { it.id == t.id }
                        SongLine(t, fg, muted, if (has) "Added" else "Add", Modifier.clickable { if (!has) LocalStore.add(id, t) })
                    }
                } else {
                    if (playlist.tracks.isEmpty()) item {
                        Text("No songs yet", color = muted, fontSize = 13.sp, modifier = Modifier.padding(8.dp))
                    }
                    items(playlist.tracks, key = { it.id }) { t ->
                        Column(Modifier.animateItem()) {
                            SongLine(t, fg, muted, "⋮", Modifier.combinedClickable(onLongClick = { picked = t.id }) { picked = if (picked == t.id) null else t.id })
                            if (picked == t.id) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(fill).padding(vertical = 4.dp)) {
                                Action("Move up", fg) { LocalStore.shift(id, t.id, -1) }
                                Action("Move down", fg) { LocalStore.shift(id, t.id, 1) }
                                LocalStore.playlists.filter { it.id != id }.forEach { other ->
                                    Action("Move to ${other.name}", fg) { LocalStore.add(other.id, t); LocalStore.drop(id, t.id); picked = null }
                                }
                                Action("Remove", Color(0xFFFF5C6E)) { LocalStore.drop(id, t.id); picked = null }
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(
                    "Delete playlist", color = Color(0xFFFF5C6E), fontSize = 13.sp,
                    modifier = Modifier.clip(CircleShape).clickable { close(); CustomCovers.remove(id); LocalStore.delete(id) }.padding(8.dp),
                )
                Text(
                    "Done", color = bg, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(CircleShape).background(fg).clickable(onClick = close).padding(horizontal = 26.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun SongLine(track: Track, fg: Color, muted: Color, action: String, modifier: Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        AsyncImage(track.thumbnail, null, Modifier.size(42.dp).clip(RoundedCornerShape(9.dp)), contentScale = ContentScale.Crop)
        Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
            Text(track.title, color = fg, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artist, color = muted, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(action, color = muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 6.dp))
    }
}

@Composable
private fun Action(label: String, color: Color, act: () -> Unit) {
    Text(label, color = color, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().clickable(onClick = act).padding(horizontal = 16.dp, vertical = 9.dp))
}

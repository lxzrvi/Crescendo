@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.lxzrvi.crescendo.ui.home

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lxzrvi.crescendo.R
import com.lxzrvi.crescendo.data.AlbumArtworkLoader
import com.lxzrvi.crescendo.data.MusicLibraryState
import com.lxzrvi.crescendo.data.PlaylistController
import com.lxzrvi.crescendo.data.Song
import com.lxzrvi.crescendo.data.UserPlaylist
import com.lxzrvi.crescendo.ui.theme.styledCorner
import com.lxzrvi.crescendo.ui.theme.AppText

internal class PlaylistDialogsState {
    var creating by mutableStateOf(false)
    var renameId by mutableStateOf<String?>(null)
    var deleteId by mutableStateOf<String?>(null)
    var addSong by mutableStateOf<Song?>(null)
}

/** The overview and detail both use the real on-device library, never demo tracks. */
@Composable
internal fun PlaylistsPage(
    library: MusicLibraryState,
    controller: PlaylistController,
    dialogs: PlaylistDialogsState,
    selectedId: String?,
    onSelectedIdChange: (String?) -> Unit,
    artwork: AlbumArtworkLoader,
    currentSong: Song?,
    isPlaying: Boolean,
    onPlay: (List<Song>, Song) -> Unit,
    overviewState: LazyListState,
    detailState: LazyListState,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val statusInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val songs = (library as? MusicLibraryState.Ready)?.songs.orEmpty()
    val byId = remember(songs) { songs.associateBy { it.id } }
    val selected = controller.playlists.firstOrNull { it.id == selectedId }
    val playlistSongs = remember(selected, byId) { selected?.songIds.orEmpty().mapNotNull(byId::get) }
    LaunchedEffect(selectedId, selected) {
        if (selectedId != null && selected == null) onSelectedIdChange(null)
    }
    LaunchedEffect(selectedId) { if (selectedId != null) detailState.scrollToItem(0) }

    LazyColumn(
        state = if (selected == null) overviewState else detailState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = ContentSidePadding, end = ContentSidePadding,
            top = statusInset + 24.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (selected == null) {
            item(key = "playlist-heading") {
                Row(Modifier.fillMaxWidth().padding(end = 48.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Playlists", style = AppText.pageHeading, color = colors.onBackground,
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = { dialogs.creating = true }) { Text("Create") }
                }
            }
            if (controller.playlists.isEmpty()) {
                item(key = "playlist-empty") {
                    Text("Create a playlist, then add songs from their options menu.",
                        color = colors.onBackground.copy(alpha = 0.65f), fontSize = 14.sp, lineHeight = 20.sp,
                        modifier = Modifier.padding(vertical = 16.dp))
                }
            }
            items(controller.playlists, key = { it.id }) { playlist ->
                PlaylistCard(playlist, byId, artwork, onOpen = { onSelectedIdChange(playlist.id) },
                    onRename = { dialogs.renameId = playlist.id }, onDelete = { dialogs.deleteId = playlist.id })
            }
        } else {
            item(key = "playlist-detail-heading") {
                Column(Modifier.padding(bottom = 12.dp)) {
                    TextButton(onClick = { onSelectedIdChange(null) }) { Text("‹  Playlists") }
                    Row(Modifier.fillMaxWidth().padding(end = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(selected.name, style = AppText.pageHeading, color = colors.onBackground,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        IconButton(onClick = { dialogs.renameId = selected.id },
                            modifier = Modifier.semantics { contentDescription = "Rename ${selected.name}" }) {
                            Icon(painterResource(R.drawable.ic_edit_profile), contentDescription = null)
                        }
                        IconButton(onClick = { dialogs.deleteId = selected.id },
                            modifier = Modifier.semantics { contentDescription = "Delete ${selected.name}" }) {
                            Icon(painterResource(R.drawable.ic_delete), contentDescription = null)
                        }
                    }
                    val unavailable = selected.songIds.size - playlistSongs.size
                    val summary = "${playlistSongs.size} available ${if (playlistSongs.size == 1) "song" else "songs"}" +
                        if (unavailable > 0) " · $unavailable hidden or unavailable" else ""
                    Text(summary, color = colors.onBackground.copy(alpha = 0.60f), style = AppText.songArtist)
                }
            }
            when (library) {
                MusicLibraryState.Loading -> item(key = "loading") { Text("Loading your music…") }
                is MusicLibraryState.Error -> item(key = "error") { Text(library.message) }
                is MusicLibraryState.Ready -> {
                    if (playlistSongs.isEmpty()) item(key = "empty") {
                        Text("No available songs here yet. Long-press a song and choose Add to playlist.",
                            color = colors.onBackground.copy(alpha = 0.65f), fontSize = 14.sp,
                            lineHeight = 20.sp, modifier = Modifier.padding(vertical = 16.dp))
                    }
                    items(playlistSongs, key = { it.id }) { song ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            SongListRow(song = song, artwork = artwork, playing = isPlaying && currentSong?.id == song.id,
                                onClick = { onPlay(playlistSongs, song) }, modifier = Modifier.weight(1f), showMore = true)
                            IconButton(onClick = { controller.remove(selected.id, song.id) },
                                modifier = Modifier.semantics { contentDescription = "Remove ${song.title} from ${selected.name}" }) {
                                Icon(painterResource(R.drawable.ic_close), contentDescription = null,
                                    tint = colors.onBackground.copy(alpha = 0.55f), modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: UserPlaylist,
    byId: Map<String, Song>,
    artwork: AlbumArtworkLoader,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(styledCorner(18.dp)))
        .background(colors.onBackground.copy(alpha = 0.055f))
        .clickable(role = Role.Button, onClick = onOpen).padding(start = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        val first = playlist.songIds.firstNotNullOfOrNull(byId::get)
        if (first != null) SongArtwork(first, artwork, Modifier.size(58.dp).clip(RoundedCornerShape(styledCorner(11.dp))), 58.dp)
        else Box(Modifier.size(58.dp).clip(RoundedCornerShape(styledCorner(11.dp)))
            .background(colors.primary.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
            Icon(painterResource(R.drawable.ic_nav_playlist), contentDescription = null, tint = colors.primary)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(playlist.name, style = AppText.songTitle, color = colors.onBackground,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${playlist.songIds.size} ${if (playlist.songIds.size == 1) "song" else "songs"}",
                style = AppText.songArtist, color = colors.onBackground.copy(alpha = 0.6f))
        }
        IconButton(onClick = onRename, modifier = Modifier.semantics { contentDescription = "Rename ${playlist.name}" }) {
            Icon(painterResource(R.drawable.ic_edit_profile), contentDescription = null, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onDelete, modifier = Modifier.semantics { contentDescription = "Delete ${playlist.name}" }) {
            Icon(painterResource(R.drawable.ic_delete), contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

/** Creation, rename, delete and add-to-playlist share the same persistent controller. */
@Composable
internal fun PlaylistDialogs(
    controller: PlaylistController,
    state: PlaylistDialogsState,
    onDeleteSelected: (String) -> Unit,
) {
    val context = LocalContext.current
    if (state.creating) {
        var name by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { state.creating = false },
            title = { Text("Create playlist") },
            text = {
                OutlinedTextField(name, onValueChange = { name = it.take(60) }, singleLine = true,
                    label = { Text("Playlist name") }, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val created = controller.create(name)
                    if (created != null) {
                        Toast.makeText(context, "Created ${created.name}", Toast.LENGTH_SHORT).show()
                    }
                    state.creating = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { state.creating = false }) { Text("Cancel") } },
        )
    }
    state.renameId?.let { id ->
        val playlist = controller.playlists.firstOrNull { it.id == id }
        if (playlist != null) {
            var name by rememberSaveable(id) { mutableStateOf(playlist.name) }
            AlertDialog(onDismissRequest = { state.renameId = null }, title = { Text("Rename playlist") },
                text = { OutlinedTextField(name, onValueChange = { name = it.take(60) }, singleLine = true,
                    label = { Text("Playlist name") }, modifier = Modifier.fillMaxWidth()) },
                confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = {
                    controller.rename(id, name); state.renameId = null
                }) { Text("Save") } },
                dismissButton = { TextButton(onClick = { state.renameId = null }) { Text("Cancel") } })
        }
    }
    state.deleteId?.let { id ->
        val playlist = controller.playlists.firstOrNull { it.id == id }
        if (playlist != null) AlertDialog(onDismissRequest = { state.deleteId = null },
            title = { Text("Delete playlist?") },
            text = { Text("Delete ${playlist.name}? The songs themselves will stay on your device.") },
            confirmButton = { TextButton(onClick = {
                controller.delete(id); onDeleteSelected(id); state.deleteId = null
            }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { state.deleteId = null }) { Text("Cancel") } })
    }
    state.addSong?.let { song ->
        var newName by rememberSaveable(song.id) { mutableStateOf("") }
        AlertDialog(onDismissRequest = { state.addSong = null }, title = { Text("Add to playlist") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(song.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(newName, onValueChange = { newName = it.take(40) }, singleLine = true,
                        label = { Text("New playlist name") }, modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                    Spacer(Modifier.height(8.dp))
                    if (controller.playlists.isEmpty()) Text("You don't have any playlists yet.", fontSize = 14.sp)
                    else Column(Modifier.heightIn(max = 220.dp).verticalScroll(rememberScrollState())) {
                        controller.playlists.forEach { playlist ->
                            val added = song.id in playlist.songIds
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(styledCorner(12.dp)))
                                .clickable(enabled = !added, role = Role.Button) {
                                    controller.add(playlist.id, song.id)
                                    state.addSong = null
                                    Toast.makeText(context, "Added to ${playlist.name}", Toast.LENGTH_SHORT).show()
                                }.padding(horizontal = 8.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("${playlist.name} · ${playlist.songIds.size}", modifier = Modifier.weight(1f),
                                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(if (added) "Added" else "Add", color = MaterialTheme.colorScheme.primary, fontSize = 12.sp)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(enabled = newName.isNotBlank(), onClick = {
                controller.create(newName, firstSongId = song.id)?.let { created ->
                    state.addSong = null
                    Toast.makeText(context, "Added to ${created.name}", Toast.LENGTH_SHORT).show()
                }
            }) { Text("Create") } },
            dismissButton = { TextButton(onClick = { state.addSong = null }) { Text("Cancel") } })
    }
}

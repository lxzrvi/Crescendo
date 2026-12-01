package com.lxzrvi.crescendo.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/** Song IDs include the MediaStore volume, so the same row number on an SD card is distinct. */
internal data class UserPlaylist(val id: String, val name: String, val songIds: List<String>)

/** Pure operations keep ordering stable and prevent duplicates. */
internal fun addPlaylistSong(playlist: UserPlaylist, songId: String): UserPlaylist =
    if (songId.isBlank() || songId in playlist.songIds) playlist
    else playlist.copy(songIds = playlist.songIds + songId)

internal fun removePlaylistSong(playlist: UserPlaylist, songId: String): UserPlaylist =
    playlist.copy(songIds = playlist.songIds.filterNot { it == songId })

internal fun normalizePlaylistName(name: String): String = name.trim().take(60)

/** Construct the initial snapshot before the controller persists it once. */
internal fun newPlaylist(id: String, name: String, firstSongId: String? = null): UserPlaylist? {
    val normalized = normalizePlaylistName(name)
    if (normalized.isBlank()) return null
    return UserPlaylist(id, normalized, listOfNotNull(firstSongId?.takeIf { it.isNotBlank() }))
}

/** A single JSON value keeps playlist order and song order across activity/process recreation. */
internal class PlaylistStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("playlists", Context.MODE_PRIVATE)

    fun load(): List<UserPlaylist> {
        val raw = prefs.getString("items", null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                val seen = HashSet<String>()
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val id = item.optString("id").trim()
                    val name = normalizePlaylistName(item.optString("name"))
                    if (id.isBlank() || name.isBlank() || !seen.add(id)) continue
                    val ids = item.optJSONArray("songs") ?: JSONArray()
                    val songs = buildList {
                        for (songIndex in 0 until ids.length()) {
                            ids.optString(songIndex).takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }.distinct()
                    add(UserPlaylist(id, name, songs))
                }
            }
        } catch (_: Exception) {
            // Don't crash the library if preferences are damaged.
            emptyList()
        }
    }

    fun save(playlists: List<UserPlaylist>) {
        val array = JSONArray()
        playlists.forEach { playlist ->
            val songs = JSONArray()
            playlist.songIds.forEach { songs.put(it) }
            array.put(JSONObject().put("id", playlist.id).put("name", playlist.name).put("songs", songs))
        }
        prefs.edit().putString("items", array.toString()).apply()
    }
}

/** The screen observes one immutable snapshot after every mutation. */
internal class PlaylistController(private val store: PlaylistStore) {
    var playlists by mutableStateOf(store.load())
        private set

    private fun update(value: List<UserPlaylist>) {
        playlists = value
        store.save(value)
    }

    fun create(name: String, firstSongId: String? = null): UserPlaylist? {
        val playlist = newPlaylist(UUID.randomUUID().toString(), name, firstSongId) ?: return null
        update(playlists + playlist)
        return playlist
    }

    fun rename(id: String, name: String) {
        val normalized = normalizePlaylistName(name)
        if (normalized.isNotBlank()) update(playlists.map { if (it.id == id) it.copy(name = normalized) else it })
    }

    fun delete(id: String) = update(playlists.filterNot { it.id == id })

    fun add(id: String, songId: String) = update(playlists.map {
        if (it.id == id) addPlaylistSong(it, songId) else it
    })

    fun remove(id: String, songId: String) = update(playlists.map {
        if (it.id == id) removePlaylistSong(it, songId) else it
    })

    /** Remove confirmed device deletions, but retain temporarily unavailable/filtered tracks. */
    fun removeDeletedSong(songId: String) = update(playlists.map { removePlaylistSong(it, songId) })
}

package com.lxzrvi.crescendo.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** A playlist made on this phone. [id] starts with "local:". */
data class LocalPlaylist(val id: String, val name: String, val tracks: List<Track>) {
    fun card() = MediaCard.Playlist(
        id, name, "${tracks.size} songs",
        CustomCovers.get(id)?.let { "file://${it.absolutePath}" } ?: tracks.firstOrNull()?.thumbnail,
    )
}

internal fun Track.toJson(): JSONObject = JSONObject()
    .put("id", id).put("title", title).put("artist", artist).put("album", album.orEmpty())
    .put("thumb", thumbnail.orEmpty()).put("seconds", durationSeconds ?: 0).put("explicit", explicit)

internal fun JSONObject.toTrack() = Track(
    getString("id"), getString("title"), optString("artist"), optString("album").ifBlank { null },
    optString("thumb").ifBlank { null }, optInt("seconds").takeIf { it > 0 }, optBoolean("explicit"),
)

internal fun JSONArray.tracks(): List<Track> = (0 until length()).map { getJSONObject(it).toTrack() }
internal fun List<Track>.toJsonArray() = JSONArray().also { a -> forEach { a.put(it.toJson()) } }

/** Liked songs, play history and playlists kept on this phone. */
object LocalStore {
    const val LIKED = "local:liked"
    const val HISTORY = "local:history"
    const val DOWNLOADS = "local:downloads"

    private var prefs: SharedPreferences? = null
    var liked by mutableStateOf<List<Track>>(emptyList())
        private set
    var history by mutableStateOf<List<Track>>(emptyList())
        private set
    var playlists by mutableStateOf<List<LocalPlaylist>>(emptyList())
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val store = context.applicationContext.getSharedPreferences("library", Context.MODE_PRIVATE)
        prefs = store
        fun list(key: String) = runCatching { JSONArray(store.getString(key, "[]")).tracks() }.getOrDefault(emptyList())
        liked = list("liked")
        history = list("history")
        playlists = runCatching {
            val array = JSONArray(store.getString("playlists", "[]"))
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                LocalPlaylist(o.getString("id"), o.getString("name"), o.getJSONArray("tracks").tracks())
            }
        }.getOrDefault(emptyList())
    }

    fun setLiked(track: Track, on: Boolean) {
        liked = if (on) listOf(track) + liked.filterNot { it.id == track.id } else liked.filterNot { it.id == track.id }
        prefs?.edit()?.putString("liked", liked.toJsonArray().toString())?.apply()
    }

    fun played(track: Track) {
        if (history.firstOrNull()?.id == track.id) return
        history = (listOf(track) + history.filterNot { it.id == track.id }).take(100)
        prefs?.edit()?.putString("history", history.toJsonArray().toString())?.apply()
    }

    fun forget(trackId: String) {
        history = history.filterNot { it.id == trackId }
        prefs?.edit()?.putString("history", history.toJsonArray().toString())?.apply()
    }

    fun playlist(id: String): LocalPlaylist? = playlists.firstOrNull { it.id == id }

    fun create(name: String = "My Playlist ${playlists.size + 1}"): LocalPlaylist {
        val made = LocalPlaylist("local:pl:${System.currentTimeMillis()}", name, emptyList())
        savePlaylists(playlists + made)
        return made
    }

    /** Returns false when the song was already there. */
    fun add(playlistId: String, track: Track): Boolean {
        val target = playlist(playlistId) ?: return false
        if (target.tracks.any { it.id == track.id }) return false
        savePlaylists(playlists.map { if (it.id == playlistId) it.copy(tracks = it.tracks + track) else it })
        return true
    }

    private fun change(id: String, to: (LocalPlaylist) -> LocalPlaylist) =
        savePlaylists(playlists.map { if (it.id == id) to(it) else it })

    fun rename(id: String, name: String) = change(id) { it.copy(name = name) }

    fun drop(id: String, trackId: String) = change(id) { list -> list.copy(tracks = list.tracks.filterNot { it.id == trackId }) }

    /** One place up (-1) or down (+1). */
    fun shift(id: String, trackId: String, by: Int) = change(id) { list ->
        val from = list.tracks.indexOfFirst { it.id == trackId }
        val to = from + by
        if (from < 0 || to !in list.tracks.indices) list
        else list.copy(tracks = list.tracks.toMutableList().apply { add(to, removeAt(from)) })
    }

    fun delete(id: String) = savePlaylists(playlists.filterNot { it.id == id })

    private fun savePlaylists(next: List<LocalPlaylist>) {
        playlists = next
        val array = JSONArray()
        next.forEach { array.put(JSONObject().put("id", it.id).put("name", it.name).put("tracks", it.tracks.toJsonArray())) }
        prefs?.edit()?.putString("playlists", array.toString())?.apply()
    }
}

package com.lxzrvi.crescendo.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** Artists the listener follows. They feed Discover, and are kept apart from the library. */
object Follows {
    private var prefs: SharedPreferences? = null
    var artists by mutableStateOf<List<MediaCard.Artist>>(emptyList())
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val store = context.applicationContext.getSharedPreferences("follows", Context.MODE_PRIVATE)
        prefs = store
        artists = runCatching {
            val array = JSONArray(store.getString("artists", "[]"))
            List(array.length()) { i ->
                val o = array.getJSONObject(i)
                MediaCard.Artist(o.getString("id"), o.getString("title"), o.optString("sub"), o.optString("thumb").ifBlank { null })
            }
        }.getOrDefault(emptyList())
    }

    fun has(id: String) = artists.any { it.id == id }

    /** Follow or unfollow; true when now followed. */
    fun toggle(artist: MediaCard.Artist): Boolean {
        val add = !has(artist.id)
        artists = if (add) listOf(artist) + artists else artists.filterNot { it.id == artist.id }
        val array = JSONArray()
        artists.forEach { array.put(JSONObject().put("id", it.id).put("title", it.title).put("sub", it.subtitle).put("thumb", it.thumbnail.orEmpty())) }
        prefs?.edit()?.putString("artists", array.toString())?.apply()
        return add
    }
}

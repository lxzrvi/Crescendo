package com.lxzrvi.crescendo.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** One post as Discover remembers it, enough to show it again in Liked or Saved. */
data class Mark(
    val key: String,
    val video: Boolean,
    val title: String,
    val artistId: String,
    val artist: String,
    val face: String?,
    val picture: String?,
    val videoId: String = "",
)

/** Likes, saves and watched stories of Discover, kept on the phone. */
object Marks {
    private var prefs: SharedPreferences? = null
    var liked by mutableStateOf<List<Mark>>(emptyList())
        private set
    var saved by mutableStateOf<List<Mark>>(emptyList())
        private set
    var watched by mutableStateOf<Set<String>>(emptySet())
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val store = context.applicationContext.getSharedPreferences("marks", Context.MODE_PRIVATE)
        prefs = store
        liked = read(store, "liked")
        saved = read(store, "saved")
    }

    fun isLiked(key: String) = liked.any { it.key == key }
    fun isSaved(key: String) = saved.any { it.key == key }

    fun like(mark: Mark): Boolean {
        val on = !isLiked(mark.key)
        liked = if (on) listOf(mark) + liked else liked.filterNot { it.key == mark.key }
        write("liked", liked)
        return on
    }

    fun save(mark: Mark): Boolean {
        val on = !isSaved(mark.key)
        saved = if (on) listOf(mark) + saved else saved.filterNot { it.key == mark.key }
        write("saved", saved)
        return on
    }

    /* rings turn grey until the app is opened again, so new videos are noticed */
    fun watch(artistId: String) {
        watched = watched + artistId
    }

    private fun read(store: SharedPreferences, name: String): List<Mark> = runCatching {
        val array = JSONArray(store.getString(name, "[]"))
        List(array.length()) { i ->
            val o = array.getJSONObject(i)
            Mark(
                o.getString("key"), o.optBoolean("video"), o.optString("title"), o.optString("artistId"), o.optString("artist"),
                o.optString("face").ifBlank { null }, o.optString("picture").ifBlank { null }, o.optString("videoId"),
            )
        }
    }.getOrDefault(emptyList())

    private fun write(name: String, list: List<Mark>) {
        val array = JSONArray()
        list.take(200).forEach {
            array.put(
                JSONObject().put("key", it.key).put("video", it.video).put("title", it.title).put("artistId", it.artistId)
                    .put("artist", it.artist).put("face", it.face.orEmpty()).put("picture", it.picture.orEmpty()).put("videoId", it.videoId)
            )
        }
        prefs?.edit()?.putString(name, array.toString())?.apply()
    }
}

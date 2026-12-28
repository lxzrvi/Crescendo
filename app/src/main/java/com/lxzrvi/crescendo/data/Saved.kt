package com.lxzrvi.crescendo.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** Artists, albums and playlists added with the "+" button. Kept on this phone. */
object Saved {
    private var prefs: SharedPreferences? = null
    var cards by mutableStateOf<List<MediaCard>>(emptyList())
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val store = context.applicationContext.getSharedPreferences("saved", Context.MODE_PRIVATE)
        prefs = store
        cards = runCatching {
            val array = JSONArray(store.getString("cards", "[]"))
            (0 until array.length()).mapNotNull { i ->
                val o = array.getJSONObject(i)
                val id = o.getString("id")
                val title = o.getString("title")
                val subtitle = o.optString("subtitle")
                val thumb = o.optString("thumb").ifBlank { null }
                when (o.getString("kind")) {
                    "album" -> MediaCard.Album(id, title, subtitle, thumb, null)
                    "playlist" -> MediaCard.Playlist(id, title, subtitle, thumb)
                    "artist" -> MediaCard.Artist(id, title, subtitle, thumb)
                    else -> null
                }
            }
        }.getOrDefault(emptyList())
    }

    fun has(id: String): Boolean = cards.any { it.id == id }

    /** Add or remove; returns true when the card is now saved. */
    fun toggle(card: MediaCard): Boolean {
        val add = !has(card.id)
        cards = if (add) listOf(card) + cards else cards.filterNot { it.id == card.id }
        val array = JSONArray()
        cards.forEach {
            val kind = when (it) {
                is MediaCard.Album -> "album"
                is MediaCard.Playlist -> "playlist"
                is MediaCard.Artist -> "artist"
                is MediaCard.Song -> "song"
            }
            array.put(
                JSONObject().put("kind", kind).put("id", it.id).put("title", it.title)
                    .put("subtitle", it.subtitle).put("thumb", it.thumbnail.orEmpty()),
            )
        }
        prefs?.edit()?.putString("cards", array.toString())?.apply()
        return add
    }
}

/** Pictures the user picked for an artist or a playlist. */
object CustomCovers {
    private var dir: File? = null
    private var version by mutableIntStateOf(0)

    private class Found(val file: File?)
    private val found = HashMap<String, Found>()

    fun init(context: Context) {
        dir = File(context.applicationContext.filesDir, "covers").apply { mkdirs() }
    }

    private fun name(id: String) = id.filter { it.isLetterOrDigit() || it == '-' || it == '_' }

    /** The newest picked picture for [id], or null. Reading it recomposes when a new one is set. */
    fun get(id: String): File? {
        val key = "$version/$id"
        return found.getOrPut(key) {
            Found(dir?.listFiles { f -> f.name.startsWith(name(id) + ".") }?.maxByOrNull { it.lastModified() })
        }.file
    }

    /** Go back to the original picture. */
    fun remove(id: String) {
        dir?.listFiles { f -> f.name.startsWith(name(id) + ".") }?.forEach { it.delete() }
        version++
    }

    /** Copy the picked image into the app; a new file name each time so image caches notice. */
    fun set(context: Context, id: String, source: Uri): Boolean {
        val folder = dir ?: return false
        return runCatching {
            val target = File(folder, "${name(id)}.${System.currentTimeMillis()}")
            context.contentResolver.openInputStream(source)!!.use { input -> target.outputStream().use { input.copyTo(it) } }
            folder.listFiles { f -> f.name.startsWith(name(id) + ".") && f != target }?.forEach { it.delete() }
            version++
        }.isSuccess
    }
}

/** The last few searches, newest first. */
object RecentSearches {
    private var prefs: SharedPreferences? = null
    var items by mutableStateOf<List<String>>(emptyList())
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val store = context.applicationContext.getSharedPreferences("searches", Context.MODE_PRIVATE)
        prefs = store
        items = runCatching {
            val array = JSONArray(store.getString("items", "[]"))
            (0 until array.length()).map { array.getString(it) }
        }.getOrDefault(emptyList())
    }

    fun add(query: String) {
        val q = query.trim()
        if (q.length < 2 || !UiPrefs.saveSearches) return
        save((listOf(q) + items.filterNot { it.equals(q, ignoreCase = true) }).take(8))
    }

    fun remove(query: String) = save(items - query)
    fun clear() = save(emptyList())

    private fun save(next: List<String>) {
        items = next
        prefs?.edit()?.putString("items", JSONArray(next).toString())?.apply()
    }
}

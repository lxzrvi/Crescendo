package com.lxzrvi.crescendo.data

/*
 * CRI REQUE, on the phone: learns from what is played, finished, skipped, liked and searched,
 * gathers candidates from the radios of the songs that matter, and ranks them with variety rules.
 * Nothing leaves the device apart from the ordinary YouTube Music radio and search requests.
 */

import androidx.compose.runtime.mutableStateListOf
import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lxzrvi.crescendo.core.cri.player.CRIPlayerManager
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max

object Reque {
    /** What is remembered about one song. */
    private class Heard(
        val id: String, val title: String, val artist: String, val thumbnail: String?,
        var plays: Int = 0, var finished: Int = 0, var skipped: Int = 0, var last: Long = 0L,
    )

    private var prefs: SharedPreferences? = null
    private val scope = MainScope()
    private val heard = LinkedHashMap<String, Heard>()
    private val blocked = mutableStateListOf<String>()   // observed, so a hidden card leaves at once
    /* how often a suggestion was shown without being played */
    private val shown = HashMap<String, Int>()

    var picks by mutableStateOf<List<Track>>(emptyList())
        private set
    /** Artists listened to most, as cards. */
    var artists by mutableStateOf<List<MediaCard>>(emptyList())
        private set
    /* made once per run of the app: what is on screen only changes when it is opened again */
    private var made = false
    private var working = false

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences("reque", Context.MODE_PRIVATE)
        load()
        picks = saved("picks").mapNotNull { o ->
            val id = o.optString("id")
            if (id.isBlank() || id in blocked) null
            else Track(id, o.optString("title"), o.optString("artist"), thumbnail = o.optString("thumb").ifBlank { null })
        }
        artists = saved("artists").map { MediaCard.Artist(it.optString("id"), it.optString("title"), it.optString("sub"), it.optString("thumb").ifBlank { null }) }
        scope.launch {
            var current: Track? = null
            var furthest = 0L
            var length = 0L
            CRIPlayerManager.state.collect { s ->
                val track = s.track
                if (track?.id != current?.id) {
                    current?.let { note(it, furthest, length) }
                    current = track
                    furthest = 0L
                    length = 0L
                } else {
                    furthest = max(furthest, s.positionMs)
                    if (s.durationMs > 0) length = s.durationMs
                }
            }
        }
    }

    /** A song has been left: how far did it get? A skip counts against it a little, never as a dislike. */
    private fun note(track: Track, reached: Long, length: Long) {
        if (track.id.isBlank() || reached < 3_000) return
        val entry = heard.remove(track.id) ?: Heard(track.id, track.title, track.artist, track.thumbnail)
        entry.plays++
        val part = if (length > 0) reached.toFloat() / length else 0f
        if (part >= .7f) entry.finished++ else if (part < .25f) entry.skipped++
        entry.last = System.currentTimeMillis()
        heard[track.id] = entry
        while (heard.size > 400) heard.remove(heard.keys.first())
        shown.remove(track.id)
        save()
    }

    fun block(id: String) {
        if (id !in blocked) blocked.add(id)
        save()
    }

    fun unblock(id: String) {
        blocked.remove(id)
        save()
    }

    fun isBlocked(id: String) = id in blocked

    private fun artistOf(name: String) = name.split(",", "&", "•").first().trim().lowercase()

    /* recent listening weighs more than old: half as much after two weeks */
    private fun weight(e: Heard, now: Long): Float {
        val days = (now - e.last) / 86_400_000f
        val liked = if (Favorites.has(e.id)) 2f else 0f
        return (e.finished * 1.5f + e.plays * .5f - e.skipped * .7f + liked).coerceAtLeast(0f) * exp(-days / 20f)
    }

    private fun saved(key: String): List<JSONObject> = runCatching {
        val array = JSONArray(prefs?.getString(key, "[]") ?: "[]")
        List(array.length()) { array.getJSONObject(it) }
    }.getOrDefault(emptyList())

    /**
     * Builds the next suggestions, once per run. They are shown straight away only when there is nothing
     * on screen yet; otherwise they are kept for the next time the app is opened.
     */
    suspend fun refresh() {
        val now = System.currentTimeMillis()
        if (working || made) return
        working = true
        try {
            val ranked = heard.values.sortedByDescending { weight(it, now) }
            val history = LocalStore.history
            /* seeds: what matters most, what was just on, and something liked at random so it moves */
            val seeds = (
                ranked.take(8).shuffled().take(3).map { it.id } +
                    history.take(5).shuffled().take(2).map { it.id } +
                    LocalStore.liked.shuffled().take(1).map { it.id }
                ).distinct()
            if (seeds.isEmpty()) return
            /* a song that several radios agree on is a closer match */
            val found = LinkedHashMap<String, Track>()
            val agreement = HashMap<String, Float>()
            seeds.forEach { seed ->
                runCatching { YouTubeMusic.radio(seed) }.getOrDefault(emptyList()).forEachIndexed { i, t ->
                    if (t.id == seed) return@forEachIndexed
                    found.getOrPut(t.id) { t }
                    agreement[t.id] = (agreement[t.id] ?: 0f) + 1f - i / 80f
                }
            }
            val next = rank(found.values.toList(), agreement, 24)
            if (next.isNotEmpty()) {
                made = true
                if (picks.isEmpty()) picks = next
                next.forEach { shown[it.id] = (shown[it.id] ?: 0) + 1 }
                val array = JSONArray()
                next.forEach { array.put(JSONObject().put("id", it.id).put("title", it.title).put("artist", it.artist).put("thumb", it.thumbnail.orEmpty())) }
                prefs?.edit()?.putString("picks", array.toString())?.apply()
                save()
            }
            favouriteArtists(now)
        } finally {
            working = false
        }
    }

    private suspend fun favouriteArtists(now: Long) {
        val score = LinkedHashMap<String, Float>()
        fun add(name: String, by: Float) {
            val artist = name.split(",", "&", "•").first().trim()
            if (artist.isNotEmpty()) score[artist] = (score[artist] ?: 0f) + by
        }
        heard.values.forEach { add(it.artist, weight(it, now)) }
        LocalStore.liked.forEach { add(it.artist, 1f) }
        LocalStore.history.take(50).forEach { add(it.artist, .5f) }
        val cards = score.entries.sortedByDescending { it.value }.take(10).mapNotNull { YouTubeMusic.findArtist(it.key) }.distinctBy { it.id }
        if (cards.isEmpty()) return
        if (artists.isEmpty()) artists = cards
        val array = JSONArray()
        cards.forEach { array.put(JSONObject().put("id", it.id).put("title", it.title).put("sub", it.subtitle).put("thumb", it.thumbnail.orEmpty())) }
        prefs?.edit()?.putString("artists", array.toString())?.apply()
    }

    /** Best first, with no artist taking over and nothing just heard. */
    private fun rank(candidates: List<Track>, agreement: Map<String, Float>, count: Int): List<Track> {
        val now = System.currentTimeMillis()
        val taste = HashMap<String, Float>()
        heard.values.forEach { e -> artistOf(e.artist).let { taste[it] = (taste[it] ?: 0f) + weight(e, now) } }
        LocalStore.liked.forEach { t -> artistOf(t.artist).let { taste[it] = (taste[it] ?: 0f) + 1f } }
        val top = (taste.values.maxOrNull() ?: 0f).coerceAtLeast(1f)
        val searched = RecentSearches.items.map { it.lowercase() }

        fun score(t: Track): Float {
            val artist = artistOf(t.artist)
            val known = ln(1f + (taste[artist] ?: 0f)) / ln(1f + top)
            val close = ((agreement[t.id] ?: 0f) / 2f).coerceAtMost(1f)
            val asked = if (searched.any { it.length > 2 && (artist.contains(it) || t.title.lowercase().contains(it)) }) 1f else 0f
            val entry = heard[t.id]
            val fresh = if (entry == null) 1f else (((now - entry.last) / 86_400_000f) / 14f).coerceAtMost(1f)
            val unknown = if (artist !in taste) 1f else 0f
            val skips = (entry?.skipped ?: 0) * .15f
            val tired = (shown[t.id] ?: 0) * .08f
            return close * .35f + known * .25f + asked * .10f + fresh * .15f + unknown * .15f - skips - tired +
                Math.random().toFloat() * .08f
        }

        val cooling = heard.values.filter { now - it.last < 6 * 3_600_000 }.map { it.id }.toSet()
        val perArtist = HashMap<String, Int>()
        val titles = HashSet<String>()
        val out = ArrayList<Track>()
        candidates.filter { it.id !in blocked && it.id !in cooling }
            .map { it to score(it) }.sortedByDescending { it.second }
            .forEach { (t, _) ->
                val artist = artistOf(t.artist)
                /* the same song uploaded twice counts once */
                val title = t.title.lowercase().substringBefore('(').substringBefore('[').trim()
                if (out.size < count && (perArtist[artist] ?: 0) < 2 && titles.add("$title|$artist")) {
                    perArtist[artist] = (perArtist[artist] ?: 0) + 1
                    out.add(t)
                }
            }
        return out
    }

    /** Orders a radio's songs for the queue with the same rules. */
    fun forQueue(candidates: List<Track>): List<Track> =
        rank(candidates, candidates.mapIndexed { i, t -> t.id to (2f - i / 25f).coerceAtLeast(0f) }.toMap(), candidates.size)

    private fun load() {
        val store = prefs ?: return
        runCatching {
            val array = JSONArray(store.getString("heard", "[]"))
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val id = o.getString("id")
                heard[id] = Heard(
                    id, o.optString("title"), o.optString("artist"), o.optString("thumb").ifBlank { null },
                    o.optInt("plays"), o.optInt("finished"), o.optInt("skipped"), o.optLong("last"),
                )
            }
            val no = JSONArray(store.getString("blocked", "[]"))
            for (i in 0 until no.length()) blocked.add(no.getString(i))
            val seen = JSONObject(store.getString("shown", "{}") ?: "{}")
            seen.keys().forEach { shown[it] = seen.optInt(it) }
        }
    }

    private fun save() {
        val array = JSONArray()
        heard.values.forEach {
            array.put(
                JSONObject().put("id", it.id).put("title", it.title).put("artist", it.artist)
                    .put("thumb", it.thumbnail.orEmpty()).put("plays", it.plays).put("finished", it.finished)
                    .put("skipped", it.skipped).put("last", it.last)
            )
        }
        val seen = JSONObject()
        shown.entries.toList().takeLast(300).forEach { seen.put(it.key, it.value) }
        prefs?.edit()?.putString("heard", array.toString())?.putString("blocked", JSONArray(blocked.toList()).toString())
            ?.putString("shown", seen.toString())?.apply()
    }
}

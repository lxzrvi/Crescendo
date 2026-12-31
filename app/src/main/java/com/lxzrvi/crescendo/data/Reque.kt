package com.lxzrvi.crescendo.data

/*
 * CRI REQUE, on the phone: learns from what is played, finished, skipped, liked and searched,
 * gathers candidates from the radios of the songs that matter, and ranks them with variety rules.
 * Genre and mood are read from the words in titles; the audio itself is not analysed.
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
        var repeats: Int = 0, var seconds: Int = 0,
    )

    private var prefs: SharedPreferences? = null
    private val scope = MainScope()
    private val heard = LinkedHashMap<String, Heard>()
    private val blocked = mutableStateListOf<String>()   // observed, so a hidden card leaves at once
    /* how often a suggestion was shown without being played */
    private val shown = HashMap<String, Int>()
    private val shownAt = HashMap<String, Long>()
    /* artists the listener turned down: once counts against them, twice keeps them out */
    private val strikes = HashMap<String, Int>()
    /* already offered since the app was opened */
    private val offered = HashSet<String>()

    /* words that give away a genre or a mood */
    private val Words = mapOf(
        "romantic" to listOf("love", "ishq", "pyaar", "pyar", "dil ", "mohabbat", "romantic"),
        "sad" to listOf("sad", "broken", "bewafa", "dard", "judai", "alone"),
        "party" to listOf("party", "dance", "club", "dj ", "nachle"),
        "lofi" to listOf("lofi", "lo-fi", "slowed", "reverb", "chill"),
        "devotional" to listOf("bhajan", "aarti", "mantra", "krishna", "shiv", "hanuman"),
        "hip hop" to listOf("rap", "hip hop", "drill"),
        "remix" to listOf("remix", "mashup"),
        "punjabi" to listOf("punjabi", "jatt"),
        "haryanvi" to listOf("haryanvi"),
        "bhojpuri" to listOf("bhojpuri"),
    )

    private fun tags(title: String, artist: String): List<String> {
        val text = "$title $artist ".lowercase()
        return Words.filter { (_, words) -> words.any { text.contains(it) } }.keys.toList()
    }

    private fun titleKey(title: String, artist: String) =
        title.lowercase().substringBefore('(').substringBefore('[').trim() + "|" + artistOf(artist)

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
                    /* the same song from the top again, after nearly finishing: a repeat */
                    if (length > 0 && s.positionMs < 3_000 && furthest > length * .8f) {
                        current?.let { note(it, furthest, length) }
                        furthest = 0L
                    }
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
        val now = System.currentTimeMillis()
        if (entry.plays > 0 && now - entry.last < 86_400_000L) entry.repeats++
        entry.plays++
        if (length > 0) entry.seconds = (length / 1000).toInt()
        val part = if (length > 0) reached.toFloat() / length else 0f
        if (part >= .7f) entry.finished++ else if (part < .25f) entry.skipped++
        entry.last = now
        heard[track.id] = entry
        while (heard.size > 400) heard.remove(heard.keys.first())
        shown.remove(track.id)
        save()
    }

    fun block(id: String, artist: String? = null) {
        if (id !in blocked) {
            blocked.add(id)
            (artist ?: heard[id]?.artist)?.let { artistOf(it) }?.takeIf { it.isNotEmpty() }?.let { strikes[it] = (strikes[it] ?: 0) + 1 }
        }
        save()
    }

    fun unblock(id: String) {
        if (blocked.remove(id)) heard[id]?.let { e ->
            val name = artistOf(e.artist)
            strikes[name]?.let { if (it <= 1) strikes.remove(name) else strikes[name] = it - 1 }
        }
        save()
    }

    fun isBlocked(id: String) = id in blocked

    private fun artistOf(name: String) = name.split(",", "&", "•").first().trim().lowercase()

    /* recent listening weighs more than old: half as much after two weeks */
    private fun weight(e: Heard, now: Long): Float {
        val days = (now - e.last) / 86_400_000f
        val liked = if (Favorites.has(e.id)) 2f else 0f
        return (e.finished * 1.5f + e.plays * .5f + e.repeats - e.skipped * .7f + liked).coerceAtLeast(0f) * exp(-days / 20f)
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
            val queued = CRIPlayerManager.state.value.queue
            val next = rank(found.values.filterNot { t -> queued.any { it.id == t.id } }, agreement, 24, queued)
            if (next.isNotEmpty()) {
                made = true
                if (picks.isEmpty()) picks = next
                next.forEach { shown[it.id] = (shown[it.id] ?: 0) + 1; shownAt[it.id] = now }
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

    /** Best first: liked enough, not queued, not tired of, with room for something new. */
    private fun rank(candidates: List<Track>, agreement: Map<String, Float>, count: Int, queued: List<Track> = emptyList()): List<Track> {
        val now = System.currentTimeMillis()
        val taste = HashMap<String, Float>()
        val genre = HashMap<String, Float>()
        val tagPlays = HashMap<String, Int>()
        val tagSkips = HashMap<String, Int>()
        heard.values.forEach { e ->
            val w = weight(e, now)
            artistOf(e.artist).let { taste[it] = (taste[it] ?: 0f) + w }
            tags(e.title, e.artist).forEach {
                genre[it] = (genre[it] ?: 0f) + w
                tagPlays[it] = (tagPlays[it] ?: 0) + e.plays
                tagSkips[it] = (tagSkips[it] ?: 0) + e.skipped
            }
        }
        LocalStore.liked.forEach { t -> artistOf(t.artist).let { taste[it] = (taste[it] ?: 0f) + 1f } }
        Follows.artists.forEach { a -> artistOf(a.title).let { taste[it] = (taste[it] ?: 0f) + 2f } }
        val top = (taste.values.maxOrNull() ?: 0f).coerceAtLeast(1f)
        val topGenre = (genre.values.maxOrNull() ?: 0f).coerceAtLeast(1f)
        val chosen = (Options.text("genres") + "," + Options.text("langs")).lowercase().split(',').filter { it.isNotBlank() }
        val searched = RecentSearches.items.map { it.lowercase() }
        /* the mood of the moment: what ran to the end in the last three hours */
        val mood = heard.values.filter { now - it.last < 3 * 3_600_000 && it.finished > 0 }
            .flatMap { tags(it.title, it.artist) }.toSet()
        val usual = heard.values.filter { it.finished > 0 && it.seconds > 0 }.map { it.seconds }.sorted()
            .let { if (it.isEmpty()) 0 else it[it.size / 2] }

        fun score(t: Track): Float {
            val artist = artistOf(t.artist)
            val kinds = tags(t.title, t.artist)
            val known = ln(1f + (taste[artist] ?: 0f)) / ln(1f + top)
            val close = ((agreement[t.id] ?: 0f) / 2f).coerceAtMost(1f)
            val liking = kinds.maxOfOrNull { (genre[it] ?: 0f) / topGenre } ?: 0f
            val picked = if (kinds.any { it in chosen }) 1f else 0f
            val now3 = if (kinds.any { it in mood }) 1f else 0f
            val asked = if (searched.any { it.length > 2 && (artist.contains(it) || t.title.lowercase().contains(it)) }) 1f else 0f
            val entry = heard[t.id]
            val fresh = if (entry == null) 1f else (((now - entry.last) / 86_400_000f) / 14f).coerceAtMost(1f)
            val length = t.durationSeconds?.takeIf { usual > 0 }?.let { 1f - (kotlin.math.abs(it - usual) / 240f).coerceAtMost(1f) } ?: 0f
            val skips = (entry?.skipped ?: 0) * .15f
            val unwanted = if (kinds.any { (tagPlays[it] ?: 0) >= 4 && (tagSkips[it] ?: 0) > (tagPlays[it] ?: 0) * .6f }) .2f else 0f
            val refused = (strikes[artist] ?: 0) * .35f
            val tired = (shown[t.id] ?: 0) * .08f
            return close * .35f + known * .22f + liking * .10f + picked * .08f + now3 * .15f + asked * .08f + fresh * .12f +
                length * .04f - skips - unwanted - refused - tired + Math.random().toFloat() * .06f
        }

        fun resting(t: Track): Boolean {
            val entry = heard[t.id]
            if (entry != null) {
                val away = now - entry.last
                if (away < 6 * 3_600_000) return true
                /* skipped songs stay away longer each time */
                if (entry.skipped > entry.finished && away < entry.skipped * 3 * 86_400_000L) return true
            }
            /* offered again and again without being played: leave it for ten days */
            return (shown[t.id] ?: 0) >= 4 && now - (shownAt[t.id] ?: 0L) < 10 * 86_400_000L
        }

        val perArtist = HashMap<String, Int>()
        val titles = HashSet<String>()
        queued.forEach { titles.add(titleKey(it.title, it.artist)) }
        val scored = candidates
            .filter { it.id !in blocked && (strikes[artistOf(it.artist)] ?: 0) < 2 && !resting(it) }
            .map { it to score(it) }.sortedByDescending { it.second }
        /* weak matches are only used when nothing better is left */
        val good = scored.filter { it.second >= .12f }.let { if (it.size >= 5) it else scored.take(10) }
        /* two known artists, then one new one */
        val (familiar, new) = good.map { it.first }.partition { artistOf(it.artist) in taste }
        val mixed = ArrayList<Track>()
        var f = 0
        var n = 0
        while (f < familiar.size || n < new.size) {
            repeat(2) { if (f < familiar.size) mixed.add(familiar[f++]) }
            if (n < new.size) mixed.add(new[n++])
        }
        val out = ArrayList<Track>()
        mixed.sortedBy { it.id in offered }.forEach { t ->
            val artist = artistOf(t.artist)
            /* the same song uploaded twice counts once */
            if (out.size < count && (perArtist[artist] ?: 0) < 2 && titles.add(titleKey(t.title, t.artist))) {
                perArtist[artist] = (perArtist[artist] ?: 0) + 1
                out.add(t)
            }
        }
        offered.addAll(out.map { it.id })
        return out
    }

    /** Orders a radio's songs for the queue with the same rules, leaving out what is already queued. */
    fun forQueue(candidates: List<Track>): List<Track> = rank(
        candidates, candidates.mapIndexed { i, t -> t.id to (2f - i / 25f).coerceAtLeast(0f) }.toMap(), 20,
        CRIPlayerManager.state.value.queue,
    )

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
                    o.optInt("repeats"), o.optInt("seconds"),
                )
            }
            val no = JSONArray(store.getString("blocked", "[]"))
            for (i in 0 until no.length()) blocked.add(no.getString(i))
            val seen = JSONObject(store.getString("shown", "{}") ?: "{}")
            seen.keys().forEach { shown[it] = seen.optInt(it) }
            val at = JSONObject(store.getString("shownAt", "{}") ?: "{}")
            at.keys().forEach { shownAt[it] = at.optLong(it) }
            val against = JSONObject(store.getString("strikes", "{}") ?: "{}")
            against.keys().forEach { strikes[it] = against.optInt(it) }
        }
    }

    private fun save() {
        val array = JSONArray()
        heard.values.forEach {
            array.put(
                JSONObject().put("id", it.id).put("title", it.title).put("artist", it.artist)
                    .put("thumb", it.thumbnail.orEmpty()).put("plays", it.plays).put("finished", it.finished)
                    .put("skipped", it.skipped).put("last", it.last).put("repeats", it.repeats).put("seconds", it.seconds)
            )
        }
        val seen = JSONObject()
        shown.entries.toList().takeLast(300).forEach { seen.put(it.key, it.value) }
        val at = JSONObject()
        shownAt.entries.toList().takeLast(300).forEach { at.put(it.key, it.value) }
        val against = JSONObject()
        strikes.forEach { against.put(it.key, it.value) }
        prefs?.edit()?.putString("shownAt", at.toString())?.putString("strikes", against.toString())?.apply()
        prefs?.edit()?.putString("heard", array.toString())?.putString("blocked", JSONArray(blocked.toList()).toString())
            ?.putString("shown", seen.toString())?.apply()
    }
}

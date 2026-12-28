package com.lxzrvi.crescendo.core.cri.artwork

import com.lxzrvi.crescendo.core.cri.artwork.model.CRIArtworkSource
import com.lxzrvi.crescendo.data.Track
import org.json.JSONObject
import java.net.URLEncoder

/** One place that can propose artwork URLs for a track. Candidates are returned best-first and verified later. */
interface CRIArtworkProvider {
    val source: CRIArtworkSource
    val enabled: Boolean
    /** Candidate image URLs, best first. Must not throw for "not found" – return an empty list. */
    suspend fun candidates(track: Track): List<String>
}

private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
private val hiRes get() = CRIArtworkSettings.preferHiRes

/** The thumbnail that came with the track (YouTube Music CDN) – upscaled to a square. */
object EmbeddedArtwork : CRIArtworkProvider {
    override val source = CRIArtworkSource.EMBEDDED
    override val enabled get() = true

    /** Ask the image CDN for a square that matches the chosen cover quality. */
    fun upscale(url: String?): String? {
        if (url == null) return null
        val px = CRIArtworkSettings.requestPx
        return when {
            "googleusercontent.com" in url || "ggpht.com" in url ->
                /* only the size changes: flags such as -p decide the framing and must stay */
                url.replace(Regex("=w\\d+-h\\d+"), "=w$px-h$px").replace(Regex("=s\\d+"), "=s$px")
            "mzstatic.com" in url -> url.replace(Regex("\\d+x\\d+bb"), "${px}x${px}bb")
            else -> url
        }
    }

    override suspend fun candidates(track: Track): List<String> {
        val raw = track.thumbnail?.takeIf { it.isNotBlank() } ?: return emptyList()
        val up = upscale(raw)
        return listOfNotNull(up, raw.takeIf { it != up })
    }
}

/** Video thumbnails – always exist for a YouTube id, 16:9 (maxres first when hi-res is preferred). */
object YouTubeArtwork : CRIArtworkProvider {
    override val source = CRIArtworkSource.YOUTUBE
    override val enabled get() = CRIArtworkSettings.youtube
    override suspend fun candidates(track: Track): List<String> {
        val id = track.id.takeIf { it.length == 11 } ?: return emptyList()
        val hq = "https://i.ytimg.com/vi/$id/hqdefault.jpg"
        val max = "https://i.ytimg.com/vi/$id/maxresdefault.jpg"
        return if (hiRes) listOf(max, hq) else listOf(hq)
    }
}

/** iTunes Search API – square covers, free, no key. artworkUrl100 → 600/1200 px by rewriting the path. */
object ITunesArtwork : CRIArtworkProvider {
    override val source = CRIArtworkSource.ITUNES
    override val enabled get() = CRIArtworkSettings.itunes
    override suspend fun candidates(track: Track): List<String> {
        val term = "${CRIArtworkMatcher.primaryArtist(track.artist)} ${CRIArtworkMatcher.normalize(track.title)}".trim()
        if (term.isBlank()) return emptyList()
        val body = CRIArtworkHttp.getText("https://itunes.apple.com/search?term=${enc(term)}&entity=song&limit=10") ?: return emptyList()
        val results = runCatching { JSONObject(body).optJSONArray("results") }.getOrNull() ?: return emptyList()
        val out = ArrayList<Pair<Float, String>>()
        for (i in 0 until results.length()) {
            val r = results.optJSONObject(i) ?: continue
            val url = r.optString("artworkUrl100").takeIf { it.isNotBlank() } ?: continue
            val score = CRIArtworkMatcher.score(track, r.optString("trackName"), r.optString("artistName"))
            if (score >= CRIArtworkMatcher.MIN_SCORE) out += score to url
        }
        val big = if (hiRes) "1200x1200bb" else "600x600bb"
        return out.sortedByDescending { it.first }.map { it.second.replace(Regex("\\d+x\\d+bb"), big) }.distinct().take(3)
    }
}

/** MusicBrainz recording search + Cover Art Archive. 1 request / second and a descriptive User-Agent, as required. */
object MusicBrainzArtwork : CRIArtworkProvider {
    override val source = CRIArtworkSource.MUSICBRAINZ
    override val enabled get() = CRIArtworkSettings.musicBrainz
    private val throttle = CRIArtworkHttp.Throttle(1100)

    override suspend fun candidates(track: Track): List<String> {
        val artist = CRIArtworkMatcher.primaryArtist(track.artist)
        val title = CRIArtworkMatcher.normalize(track.title)
        if (artist.isBlank() || title.isBlank()) return emptyList()
        val q = "recording:\"${title.replace("\"", "")}\" AND artist:\"${artist.replace("\"", "")}\""
        val body = throttle.run {
            CRIArtworkHttp.getText("https://musicbrainz.org/ws/2/recording?query=${enc(q)}&fmt=json&limit=5")
        } ?: return emptyList()
        val recs = runCatching { JSONObject(body).optJSONArray("recordings") }.getOrNull() ?: return emptyList()
        val releases = ArrayList<String>()
        for (i in 0 until recs.length()) {
            val r = recs.optJSONObject(i) ?: continue
            val credit = r.optJSONArray("artist-credit")?.optJSONObject(0)?.optString("name")
            if (!CRIArtworkMatcher.accepts(track, r.optString("title"), credit)) continue
            val rel = r.optJSONArray("releases") ?: continue
            for (j in 0 until rel.length()) rel.optJSONObject(j)?.optString("id")?.takeIf { it.isNotBlank() }?.let { releases += it }
            if (releases.size >= 4) break
        }
        val size = if (hiRes) "front-1200" else "front-500"
        return releases.distinct().take(4).map { "https://coverartarchive.org/release/$it/$size" }
    }
}

/** Deezer public search – big square covers, no key needed. */
object DeezerArtwork : CRIArtworkProvider {
    override val source = CRIArtworkSource.DEEZER
    override val enabled get() = CRIArtworkSettings.deezer
    override suspend fun candidates(track: Track): List<String> {
        val artist = CRIArtworkMatcher.primaryArtist(track.artist)
        val title = CRIArtworkMatcher.normalize(track.title)
        if (title.isBlank()) return emptyList()
        val q = if (artist.isBlank()) title else "artist:\"$artist\" track:\"$title\""
        val body = CRIArtworkHttp.getText("https://api.deezer.com/search?q=${enc(q)}&limit=10") ?: return emptyList()
        val data = runCatching { JSONObject(body).optJSONArray("data") }.getOrNull() ?: return emptyList()
        val out = ArrayList<Pair<Float, String>>()
        for (i in 0 until data.length()) {
            val r = data.optJSONObject(i) ?: continue
            val score = CRIArtworkMatcher.score(track, r.optString("title"), r.optJSONObject("artist")?.optString("name"))
            if (score < CRIArtworkMatcher.MIN_SCORE) continue
            val album = r.optJSONObject("album") ?: continue
            val url = (if (hiRes) album.optString("cover_xl") else "").ifBlank { album.optString("cover_big") }.ifBlank { album.optString("cover_medium") }
            if (url.isNotBlank()) out += score to url
        }
        return out.sortedByDescending { it.first }.map { it.second }.distinct().take(3)
    }
}

/** Last.fm track.getInfo – only when the user pasted an API key and switched it on. */
object LastFmArtwork : CRIArtworkProvider {
    override val source = CRIArtworkSource.LASTFM
    override val enabled get() = CRIArtworkSettings.lastFm && CRIArtworkSettings.lastFmApiKey.isNotBlank()
    override suspend fun candidates(track: Track): List<String> {
        val key = CRIArtworkSettings.lastFmApiKey.takeIf { it.isNotBlank() } ?: return emptyList()
        val artist = CRIArtworkMatcher.primaryArtist(track.artist)
        val title = CRIArtworkMatcher.normalize(track.title)
        if (artist.isBlank() || title.isBlank()) return emptyList()
        val url = "https://ws.audioscrobbler.com/2.0/?method=track.getInfo&api_key=${enc(key)}&artist=${enc(artist)}&track=${enc(title)}&autocorrect=1&format=json"
        val body = CRIArtworkHttp.getText(url) ?: return emptyList()
        val t = runCatching { JSONObject(body).optJSONObject("track") }.getOrNull() ?: return emptyList()
        if (!CRIArtworkMatcher.accepts(track, t.optString("name"), t.optJSONObject("artist")?.optString("name"))) return emptyList()
        val images = t.optJSONObject("album")?.optJSONArray("image") ?: return emptyList()
        val bySize = HashMap<String, String>()
        for (i in 0 until images.length()) {
            val im = images.optJSONObject(i) ?: continue
            bySize[im.optString("size")] = im.optString("#text")
        }
        val order = if (hiRes) listOf("mega", "extralarge", "large") else listOf("extralarge", "large")
        return order.mapNotNull { bySize[it]?.takeIf { u -> u.isNotBlank() } }.distinct()
    }
}

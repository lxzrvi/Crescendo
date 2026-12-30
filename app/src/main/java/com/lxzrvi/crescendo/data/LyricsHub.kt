package com.lxzrvi.crescendo.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.math.abs

enum class LyricsProvider(val label: String) {
    AUTO("Auto"),
    YOUTUBE("YouTube Music"),
    LRCLIB("LRCLIB"),
    BETTER("BetterLyrics"),
    PLUS("LyricsPlus"),
    KUGOU("KuGou"),
    CUSTOM("Custom"),
}

enum class LyricsEffect(val label: String) {
    SCALE("Zoom"), SLIDE("Slide up"), WORDS("Word lift"), SWEEP("Apple karaoke"), FOCUS("Focus"), FLIP("Flip"), BOUNCE("Bounce")
}

data class FoundLyrics(val lyrics: Lyrics, val source: LyricsProvider)

/** Lyrics settings (kept on the phone), the free providers, and translation. */
object LyricsHub {
    private var prefs: SharedPreferences? = null

    var provider by mutableStateOf(LyricsProvider.AUTO)
        private set
    var effect by mutableStateOf(LyricsEffect.SCALE)
        private set
    /** False shows timed lyrics as a plain page too. */
    var timed by mutableStateOf(true)
        private set
    fun chooseTimed(on: Boolean) { timed = on; prefs?.edit()?.putBoolean("timed", on)?.apply() }

    /** Target language code; blank = no translation. */
    var language by mutableStateOf("")
        private set
    /** Show the original line together with its translation. */
    var both by mutableStateOf(true)
        private set
    /** 0 keeps the lines white. */
    var colour by mutableIntStateOf(0)
        private set
    fun chooseColour(argb: Int) { colour = argb; prefs?.edit()?.putInt("colour", argb)?.apply() }
    var italic by mutableStateOf(false)
        private set
    fun chooseItalic(on: Boolean) { italic = on; prefs?.edit()?.putBoolean("italic", on)?.apply() }

    var size by mutableFloatStateOf(22f)
        private set
    var mainSize by mutableFloatStateOf(27f)
        private set
    private var offsetVersion by mutableIntStateOf(0)
    private var folder: File? = null

    /** Goes up when a lyrics file is added or removed, so the player reads again. */
    var customVersion by mutableIntStateOf(0)
        private set

    val languages = listOf(
        "" to "Off", "en" to "English", "hi" to "Hindi", "ur" to "Urdu", "pa" to "Punjabi", "bn" to "Bangla",
        "ta" to "Tamil", "te" to "Telugu", "es" to "Spanish", "fr" to "French", "ar" to "Arabic", "ja" to "Japanese", "ko" to "Korean",
    )

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("lyrics", Context.MODE_PRIVATE)
        prefs = p
        folder = File(context.applicationContext.filesDir, "lyrics")
        timed = p.getBoolean("timed", true)
        colour = p.getInt("colour", 0)
        italic = p.getBoolean("italic", false)
        provider = LyricsProvider.entries.firstOrNull { it.name == p.getString("provider", null) } ?: LyricsProvider.AUTO
        effect = LyricsEffect.entries.firstOrNull { it.name == p.getString("effect", null) } ?: LyricsEffect.SCALE
        language = p.getString("language", "").orEmpty()
        both = p.getBoolean("both", true)
        size = p.getFloat("size", 22f)
        mainSize = p.getFloat("main", 27f)
    }

    fun chooseProvider(v: LyricsProvider) { provider = v; prefs?.edit()?.putString("provider", v.name)?.apply() }
    fun chooseEffect(v: LyricsEffect) { effect = v; prefs?.edit()?.putString("effect", v.name)?.apply() }
    fun chooseLanguage(v: String) { language = v; prefs?.edit()?.putString("language", v)?.apply() }
    fun chooseBoth(v: Boolean) { both = v; prefs?.edit()?.putBoolean("both", v)?.apply() }
    fun chooseSize(v: Float) { size = v.coerceIn(16f, 32f); prefs?.edit()?.putFloat("size", size)?.apply() }
    fun chooseMainSize(v: Float) { mainSize = v.coerceIn(20f, 40f); prefs?.edit()?.putFloat("main", mainSize)?.apply() }

    /** Timing shift for one song in ms; positive shows the lines earlier. */
    fun offset(trackId: String): Long {
        offsetVersion
        return prefs?.getLong("offset:$trackId", 0L) ?: 0L
    }

    fun setOffset(trackId: String, ms: Long) {
        prefs?.edit()?.putLong("offset:$trackId", ms.coerceIn(-15_000, 15_000))?.apply()
        offsetVersion++
    }

    private fun customFile(trackId: String): File? =
        folder?.let { File(it, trackId.replace(Regex("[^A-Za-z0-9_-]"), "_")) }

    fun hasCustom(trackId: String): Boolean {
        customVersion
        return customFile(trackId)?.isFile == true
    }

    /** Keeps a copy of the user's .lrc / .ttml / .txt file for this song. False if it cannot be read. */
    suspend fun importCustom(context: Context, trackId: String, uri: Uri): Boolean {
        val saved = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    val out = ByteArrayOutputStream()
                    val chunk = ByteArray(8192)
                    while (out.size() <= MAX_FILE) {
                        val n = input.read(chunk)
                        if (n < 0) break
                        out.write(chunk, 0, n)
                    }
                    out.toByteArray()
                } ?: return@runCatching false
                if (bytes.size > MAX_FILE || parse(String(bytes, Charsets.UTF_8)) == null) return@runCatching false
                val file = customFile(trackId) ?: return@runCatching false
                file.parentFile?.mkdirs()
                file.writeBytes(bytes)
                true
            }.getOrDefault(false)
        }
        if (saved) customVersion++
        return saved
    }

    fun removeCustom(trackId: String) {
        customFile(trackId)?.delete()
        customVersion++
    }

    private fun parse(body: String): Lyrics? {
        val text = body.removePrefix("\uFEFF")
        return if (text.trimStart().startsWith("<")) ttml(text) else lrc(text) ?: plainText(text)
    }

    private const val MAX_FILE = 512 * 1024

    private val http by lazy { OkHttpClient.Builder().callTimeout(9, TimeUnit.SECONDS).build() }

    private fun get(url: String): String? = runCatching {
        http.newCall(Request.Builder().url(url).header("User-Agent", "Crescendo/1.0 (Android)").build()).execute().use {
            if (it.isSuccessful) it.body.string() else null
        }
    }.getOrNull()

    private fun url(base: String, vararg query: Pair<String, String>): String =
        base.toHttpUrl().newBuilder().apply { query.forEach { addQueryParameter(it.first, it.second) } }.build().toString()

    /** The chosen provider first; if it has nothing, the others, preferring timed lyrics. */
    suspend fun find(track: Track, seconds: Int): FoundLyrics? = withContext(Dispatchers.IO) {
        val auto = listOf(
            LyricsProvider.BETTER, LyricsProvider.LRCLIB, LyricsProvider.PLUS,
            LyricsProvider.YOUTUBE, LyricsProvider.KUGOU,
        )
        if (provider == LyricsProvider.CUSTOM) {
            /* without a file for this song, search as usual */
            val own = runCatching { customFile(track.id)?.takeIf { it.isFile }?.readText()?.let(::parse) }.getOrNull()
            if (own != null) return@withContext FoundLyrics(own, LyricsProvider.CUSTOM)
        }
        val order = if (provider == LyricsProvider.AUTO || provider == LyricsProvider.CUSTOM) auto
        else listOf(provider) + auto.filterNot { it == provider }
        var plain: FoundLyrics? = null
        for (source in order) {
            val found = runCatching { from(source, track, seconds) }.getOrNull()?.takeIf { it.lines.isNotEmpty() } ?: continue
            if (found.synced) return@withContext FoundLyrics(found, source)
            if (plain == null) plain = FoundLyrics(found, source)
        }
        plain
    }

    private suspend fun from(source: LyricsProvider, track: Track, seconds: Int): Lyrics? {
        /* video titles carry noise the databases do not know about */
        val title = track.title.replace(Regex("""\s*[(\[][^)\]]*(official|video|audio|lyric|from|feat)[^)\]]*[)\]]""", RegexOption.IGNORE_CASE), "").trim()
        val artist = track.artist.split(",", "&", "•").first().trim()
        return when (source) {
            LyricsProvider.AUTO, LyricsProvider.CUSTOM -> null
            LyricsProvider.YOUTUBE -> YouTubeMusic.lyrics(track.id)
            LyricsProvider.LRCLIB -> lrclib(title, artist, seconds)
            LyricsProvider.BETTER -> better(title, artist, seconds)
            LyricsProvider.PLUS -> plus(title, artist, seconds)
            LyricsProvider.KUGOU -> kugou(title, artist, seconds)
        }
    }

    private fun JSONArray.objects() = (0 until length()).mapNotNull { optJSONObject(it) }
    private fun JSONObject.text(key: String) = if (isNull(key)) "" else optString(key)

    private val stamp = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")

    private fun fraction(s: String) = if (s.isEmpty()) 0L else s.padEnd(3, '0').take(3).toLong()

    private fun lrc(body: String): Lyrics? {
        val timed = body.lines().flatMap { row ->
            val marks = stamp.findAll(row).toList()
            val text = row.replace(stamp, "").replace(Regex("""<[^>]*>"""), "").trim()
            marks.map { m -> m.groupValues[1].toLong() * 60_000 + m.groupValues[2].toLong() * 1000 + fraction(m.groupValues[3]) to text }
        }.sortedBy { it.first }
        val lines = timed.mapIndexedNotNull { i, (at, text) ->
            if (text.isBlank()) null else LyricLine(text, at, timed.getOrNull(i + 1)?.first)
        }
        return lines.takeIf { it.isNotEmpty() }?.let { Lyrics(it, synced = true) }
    }

    private fun plainText(body: String): Lyrics? = body.lines().map { it.trim() }.filter { it.isNotEmpty() }
        .takeIf { it.isNotEmpty() }?.let { rows -> Lyrics(rows.map { LyricLine(it) }, synced = false) }

    private fun lrclib(title: String, artist: String, seconds: Int): Lyrics? {
        val body = get(url("https://lrclib.net/api/search", "track_name" to title, "artist_name" to artist)) ?: return null
        val all = JSONArray(body).objects()
            .filter { seconds <= 0 || abs(it.optDouble("duration", 0.0) - seconds) <= 8 }
            .sortedBy { abs(it.optDouble("duration", 0.0) - seconds) }
        all.firstOrNull { it.text("syncedLyrics").isNotBlank() }?.let { return lrc(it.text("syncedLyrics")) }
        return all.firstOrNull { it.text("plainLyrics").isNotBlank() }?.let { plainText(it.text("plainLyrics")) }
    }

    private fun clock(value: String): Long? {
        val parts = value.removeSuffix("s").split(":")
        var total = 0.0
        for (part in parts) total = total * 60 + (part.toDoubleOrNull() ?: return null)
        return (total * 1000).toLong()
    }

    private fun unescape(s: String) = s.replace("&amp;", "&").replace("&apos;", "'").replace("&#39;", "'")
        .replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">")

    /** BetterLyrics answers with Apple-style TTML inside JSON. */
    private fun better(title: String, artist: String, seconds: Int): Lyrics? {
        val extra = if (seconds > 0) arrayOf("d" to seconds.toString()) else emptyArray()
        val body = get(url("https://lyrics-api.boidu.dev/getLyrics", "s" to title, "a" to artist, *extra)) ?: return null
        return ttml(JSONObject(body).text("ttml").ifBlank { return null })
    }

    private fun ttml(ttml: String): Lyrics? {
        val attr = { tag: String, name: String -> Regex("""\b$name="([^"]*)"""").find(tag)?.groupValues?.get(1)?.let(::clock) }
        val lines = Regex("""(<p\b[^>]*>)(.*?)</p>""", RegexOption.DOT_MATCHES_ALL).findAll(ttml).mapNotNull { p ->
            val start = attr(p.groupValues[1], "begin") ?: return@mapNotNull null
            val inner = p.groupValues[2]
            val words = Regex("""(<span\b[^>]*>)([^<]*)</span>(\s*)""").findAll(inner).mapNotNull { s ->
                val a = attr(s.groupValues[1], "begin") ?: return@mapNotNull null
                val b = attr(s.groupValues[1], "end") ?: return@mapNotNull null
                LyricWord(unescape(s.groupValues[2]) + if (s.groupValues[3].isEmpty()) "" else " ", a, b)
            }.toList()
            val text = unescape(inner.replace(Regex("<[^>]+>"), "")).replace(Regex("\\s+"), " ").trim()
            if (text.isEmpty()) null else LyricLine(text, start, attr(p.groupValues[1], "end"), words)
        }.toList()
        return lines.takeIf { it.isNotEmpty() }?.let { Lyrics(it, synced = true) }
    }

    private fun plus(title: String, artist: String, seconds: Int): Lyrics? {
        val hosts = listOf("https://lyricsplus.prjktla.my.id", "https://lyricsplus.binimum.org", "https://lyricsplus-seven.vercel.app")
        val extra = if (seconds > 0) arrayOf("duration" to seconds.toString()) else emptyArray()
        for (host in hosts) {
            val body = get(url("$host/v2/lyrics/get", "title" to title, "artist" to artist, *extra)) ?: continue
            val rows = runCatching { JSONObject(body).optJSONArray("lyrics") }.getOrNull() ?: continue
            val lines = rows.objects().mapNotNull { row ->
                val text = row.text("text").trim()
                val start = row.optLong("time", -1)
                if (text.isEmpty() || start < 0) return@mapNotNull null
                val words = row.optJSONArray("syllabus")?.objects().orEmpty().map {
                    val at = it.optLong("time", start)
                    LyricWord(it.text("text"), at, at + it.optLong("duration"))
                }
                LyricLine(text, start, start + row.optLong("duration", 4000), words)
            }
            if (lines.isNotEmpty()) return Lyrics(lines, synced = true)
        }
        return null
    }

    private fun kugou(title: String, artist: String, seconds: Int): Lyrics? {
        val search = get(
            url(
                "https://mobileservice.kugou.com/api/v3/search/song", "version" to "9108", "plat" to "0",
                "pagesize" to "8", "showtype" to "0", "keyword" to "$title - $artist",
            )
        ) ?: return null
        val songs = JSONObject(search.substring(search.indexOf('{'), search.lastIndexOf('}') + 1))
            .optJSONObject("data")?.optJSONArray("info")?.objects().orEmpty()
        val song = songs.filter { seconds <= 0 || abs(it.optInt("duration") - seconds) <= 8 }
            .minByOrNull { abs(it.optInt("duration") - seconds) } ?: return null
        val found = get(url("https://lyrics.kugou.com/search", "ver" to "1", "man" to "yes", "client" to "pc", "hash" to song.text("hash"))) ?: return null
        val pick = JSONObject(found).optJSONArray("candidates")?.optJSONObject(0) ?: return null
        val file = get(
            url(
                "https://lyrics.kugou.com/download", "fmt" to "lrc", "charset" to "utf8", "client" to "pc", "ver" to "1",
                "id" to pick.text("id"), "accesskey" to pick.text("accesskey"),
            )
        ) ?: return null
        val content = JSONObject(file).text("content").ifBlank { return null }
        return lrc(String(Base64.decode(content, Base64.DEFAULT), Charsets.UTF_8))
    }

    private val translations = HashMap<String, List<String>>()

    /** Free Google endpoint; lines travel in batches, one per row. Null when it fails. */
    suspend fun translate(key: String, lines: List<String>, to: String): List<String>? = withContext(Dispatchers.IO) {
        val id = "$key|$to|${lines.hashCode()}"
        synchronized(translations) { translations[id] }?.let { return@withContext it }
        val batches = mutableListOf(mutableListOf<String>())
        var length = 0
        for (line in lines) {
            if (length + line.length > 1400 && batches.last().isNotEmpty()) { batches.add(mutableListOf()); length = 0 }
            batches.last().add(line.replace('\n', ' '))
            length += line.length + 1
        }
        val out = ArrayList<String>(lines.size)
        for (batch in batches) {
            val body = get(
                url(
                    "https://translate.googleapis.com/translate_a/single", "client" to "gtx", "sl" to "auto",
                    "tl" to to, "dt" to "t", "q" to batch.joinToString("\n"),
                )
            ) ?: return@withContext null
            val parts = runCatching { JSONArray(body).getJSONArray(0) }.getOrNull() ?: return@withContext null
            val rows = buildString { for (i in 0 until parts.length()) append(parts.getJSONArray(i).optString(0)) }.split("\n")
            batch.indices.forEach { out.add(rows.getOrNull(it)?.trim().orEmpty()) }
        }
        synchronized(translations) { translations[id] = out }
        out
    }
}

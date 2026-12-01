package com.lxzrvi.crescendo.data

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import kotlin.math.roundToInt
import kotlin.random.Random

internal sealed interface LyricsResult {
    data class Found(val document: LyricsDocument) : LyricsResult
    data class Unavailable(val message: String) : LyricsResult
    data class Failed(val message: String) : LyricsResult
}

/** Local imports and bounded ID3 first; network lookup only when lyrics are opened. */
internal class LyricsRepository(context: Context) {
    private val app = context.applicationContext
    private val networkMutex = Mutex()
    private val nextRequestAt = mutableMapOf<LyricsProvider, Long>()
    private val ratePrefs = app.getSharedPreferences("lyrics_network", Context.MODE_PRIVATE)
    private val maxTextBytes = 512 * 1024
    private val localDir get() = File(app.noBackupFilesDir, "lyrics_local")
    private val cacheDir get() = File(app.cacheDir, "lyrics_online")

    suspend fun importLocal(song: Song, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val bytes = app.contentResolver.openInputStream(uri)?.use { readLimited(it, maxTextBytes) }
                ?: return@withContext false
            val text = decodeLocalText(bytes)
            if ('\u0000' in text || text.count { it == '\uFFFD' } > 3 || parseLyricsText(text, "Local lyrics") == null) return@withContext false
            localDir.mkdirs()
            localFile(song).writeText(text, Charsets.UTF_8)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    suspend fun load(song: Song, online: Boolean): LyricsResult {
        val local = withContext(Dispatchers.IO) {
            try {
                val file = localFile(song)
                if (file.isFile && file.length() <= maxTextBytes) {
                    parseLyricsText(file.readText(Charsets.UTF_8), "Local lyrics")
                } else null
            } catch (_: Exception) { null }
        }
        if (local != null) return LyricsResult.Found(local)

        val embedded = withContext(Dispatchers.IO) { loadEmbedded(song) }
        if (embedded != null) return LyricsResult.Found(embedded)

        val cached = withContext(Dispatchers.IO) {
            try {
                val file = onlineFile(song)
                if (!file.isFile) null
                else if (file.length() > maxTextBytes ||
                    !isOnlineLyricsCacheFresh(file.lastModified(), System.currentTimeMillis())) {
                    file.delete(); null
                } else {
                    val json = JSONObject(file.readText())
                    // SyncLRC is used on demand without persisting its lyric bodies.
                    if (json.optString("_crescendo_provider") == "SyncLRC") { file.delete(); null }
                    else parseCached(json)
                }
            } catch (_: Exception) { null }
        }
        if (cached != null) return cached
        if (!online) return LyricsResult.Unavailable("No local lyrics. Online lyrics are off in Settings.")
        if (song.title.isBlank() || song.artist.isBlank() || song.artist.equals("Unknown artist", true)) {
            return LyricsResult.Unavailable("Artist or title is missing. Choose a local lyrics file instead.")
        }

        val durationSeconds = (song.durationMs / 1000.0).roundToInt()
        var plainFallback: Pair<LyricsResult.Found, String>? = null
        var lastFailure: String? = null
        var knownInstrumental: LyricsResult.Unavailable? = null

        fun consider(body: String, result: LyricsResult?) {
            when (result) {
                is LyricsResult.Found -> if (result.document.synced.isEmpty()) plainFallback = result to body
                is LyricsResult.Unavailable -> if (result.message.contains("instrumental", ignoreCase = true)) knownInstrumental = result
                is LyricsResult.Failed -> lastFailure = result.message
                null -> lastFailure = "Couldn't read the lyrics response."
            }
        }

        val exact = if (!song.album.equals("Unknown album", true) && song.album.isNotBlank() && durationSeconds in 1..3600) {
            request(LyricsProvider.Lrclib, "/api/get", mapOf(
                "track_name" to song.title, "artist_name" to song.artist,
                "album_name" to song.album, "duration" to durationSeconds.toString(),
            ))
        } else HttpResult.NotFound
        when (exact) {
            is HttpResult.Failure -> lastFailure = exact.message
            is HttpResult.Ok -> {
                val parsed = parseResponseObject(exact.body)
                if (parsed is LyricsResult.Found && parsed.document.synced.isNotEmpty()) {
                    saveOnline(song, exact.body); return parsed
                }
                consider(exact.body, parsed)
            }
            HttpResult.NotFound -> Unit
        }
        // Search candidates are accepted only for the same recording.
        if (exact == HttpResult.NotFound) {
            when (val search = request(LyricsProvider.Lrclib, "/api/search",
                mapOf("track_name" to song.title, "artist_name" to song.artist))) {
                is HttpResult.Failure -> lastFailure = search.message
                HttpResult.NotFound -> Unit
                is HttpResult.Ok -> {
                    val match = try { chooseMatch(JSONArray(search.body), song) } catch (_: Exception) { null }
                    if (match != null) {
                        val body = match.toString()
                        val parsed = parseLrclib(match)
                        if (parsed is LyricsResult.Found && parsed.document.synced.isNotEmpty()) {
                            saveOnline(song, body); return parsed
                        }
                        consider(body, parsed)
                    }
                }
            }
        }

        // SyncLRC aggregates several sources. It is only contacted if LRCLIB
        // had no synced match, and every returned recording is checked locally.
        val params = mutableMapOf("track" to song.title, "artist" to song.artist)
        if (song.album.isNotBlank() && !song.album.equals("Unknown album", true)) params["album"] = song.album
        if (durationSeconds > 0) params["duration"] = durationSeconds.toString()
        when (val fallback = request(LyricsProvider.SyncLrc, "/lyrics", params)) {
            is HttpResult.Failure -> if (lastFailure == null) lastFailure = fallback.message
            HttpResult.NotFound -> Unit
            is HttpResult.Ok -> {
                val json = try { JSONObject(fallback.body) } catch (_: Exception) { null }
                if (json != null && syncLrcMatches(json, song)) {
                    val marked = json.put("_crescendo_provider", "SyncLRC")
                    val parsed = parseSyncLrc(marked)
                    if (parsed is LyricsResult.Found && parsed.document.synced.isNotEmpty()) {
                        return parsed
                    }
                    if (plainFallback == null) consider(marked.toString(), parsed)
                }
            }
        }
        plainFallback?.let { (result, body) ->
            if (result.document.source != "SyncLRC") saveOnline(song, body)
            return result
        }
        return knownInstrumental ?: lastFailure?.let { LyricsResult.Failed(it) }
            ?: LyricsResult.Unavailable("No matching lyrics found. You can choose a local lyrics file.")
    }

    private fun loadEmbedded(song: Song): LyricsDocument? = try {
        app.contentResolver.openInputStream(song.uri)?.use { stream ->
            val header = ByteArray(10)
            if (!readFully(stream, header, 0, header.size)) return@use null
            val total = id3TagLength(header) ?: return@use null
            val tag = ByteArray(total)
            header.copyInto(tag)
            if (!readFully(stream, tag, 10, total - 10)) return@use null
            parseEmbeddedId3Lyrics(tag)
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) { null }

    private suspend fun saveOnline(song: Song, json: String): Unit = withContext(Dispatchers.IO) {
        if (json.toByteArray(Charsets.UTF_8).size <= maxTextBytes) {
            try {
                cacheDir.mkdirs()
                val now = System.currentTimeMillis()
                cacheDir.listFiles()?.forEach { file ->
                    if (!isOnlineLyricsCacheFresh(file.lastModified(), now)) file.delete()
                }
                onlineFile(song).writeText(json, Charsets.UTF_8)
            } catch (_: Exception) { /* A cache failure must not hide available lyrics. */ }
        }
    }

    private fun localFile(song: Song): File = File(localDir, "${digest(song.historyKey)}.txt")
    private fun onlineFile(song: Song): File = File(cacheDir,
        "${digest("${song.historyKey}|${song.dateModified}|${song.title}|${song.artist}|${song.album}")}.json")

    private sealed interface HttpResult {
        data class Ok(val body: String) : HttpResult
        data object NotFound : HttpResult
        data class Failure(val message: String) : HttpResult
    }

    private enum class LyricsProvider(val base: String, val label: String, val spacingMs: Long) {
        Lrclib("https://lrclib.net", "LRCLIB", 300L),
        SyncLrc("https://api.synclrc.dev", "SyncLRC", 2_100L),
    }

    private suspend fun request(provider: LyricsProvider, path: String, params: Map<String, String>): HttpResult = networkMutex.withLock {
        val now = SystemClock.elapsedRealtime()
        val retryKey = "retry_until_${provider.name}"
        // Honor the old LRCLIB retry deadline across an app update too.
        val retryUntil = maxOf(ratePrefs.getLong(retryKey, 0L),
            if (provider == LyricsProvider.Lrclib) ratePrefs.getLong("retry_until", 0L) else 0L)
        if (System.currentTimeMillis() < retryUntil) {
            return@withLock HttpResult.Failure("${provider.label} requested a pause. Please try again later.")
        }
        val next = nextRequestAt[provider] ?: 0L
        if (next > now) delay(next - now)
        try {
            withContext(Dispatchers.IO) {
                val query = params.entries.joinToString("&") { (key, value) ->
                    "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value.take(300), "UTF-8")}"
                }
                val connection = URL("${provider.base}$path?$query").openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = 5_000
                    connection.readTimeout = 7_000
                    connection.instanceFollowRedirects = false
                    connection.setRequestProperty("Accept", "application/json")
                    connection.setRequestProperty("User-Agent", "Crescendo/0.2.0 (https://github.com/lxzrvi/Crescendo)")
                    when (connection.responseCode) {
                        200 -> HttpResult.Ok(connection.inputStream.use { String(readLimited(it, maxTextBytes), Charsets.UTF_8) })
                        404 -> HttpResult.NotFound
                        429, 503, 504 -> {
                            val nowWall = System.currentTimeMillis()
                            val header = connection.getHeaderField("Retry-After")?.trim()
                            val seconds = header?.toLongOrNull()
                            val dateMs = if (header != null && seconds == null)
                                connection.getHeaderFieldDate("Retry-After", -1L) else -1L
                            val requested = when {
                                seconds != null -> seconds.coerceAtLeast(1L)
                                    .coerceAtMost((Long.MAX_VALUE - nowWall) / 2_000L) * 1_000L
                                dateMs > nowWall -> dateMs - nowWall
                                connection.responseCode == 429 -> 60_000L
                                else -> 10_000L
                            }
                            // Bound arithmetic, not an ordinary server-provided delay.
                            val base = requested.coerceAtMost((Long.MAX_VALUE - nowWall) / 2L)
                            val jitter = (base * Random.nextDouble(0.0, 0.3)).toLong()
                            val until = if (base > Long.MAX_VALUE - nowWall - jitter) Long.MAX_VALUE else nowWall + base + jitter
                            ratePrefs.edit().putLong(retryKey, until).apply()
                            HttpResult.Failure("${provider.label} requested a pause. Please try again later.")
                        }
                        else -> HttpResult.Failure("Couldn't reach ${provider.label}. Try again or choose a local lyrics file.")
                    }
                } finally { connection.disconnect() }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            HttpResult.Failure("Couldn't reach ${provider.label}. Check your connection or choose a local lyrics file.")
        } finally {
            nextRequestAt[provider] = SystemClock.elapsedRealtime() + provider.spacingMs
        }
    }

}

private fun parseResponseObject(body: String): LyricsResult? = try { parseLrclib(JSONObject(body)) } catch (_: Exception) { null }

private fun parseCached(json: JSONObject): LyricsResult =
    if (json.optString("_crescendo_provider") == "SyncLRC") parseSyncLrc(json) else parseLrclib(json)

private fun parseSyncLrc(json: JSONObject): LyricsResult {
    if (json.optBoolean("instrumental", false)) return LyricsResult.Unavailable("This track is marked as instrumental by SyncLRC.")
    val synced = json.optString("synced", "").takeUnless { it == "null" }.orEmpty()
    val plain = json.optString("plain", "").takeUnless { it == "null" }.orEmpty()
    val result = parseLyricsText(synced, "SyncLRC") ?: parseLyricsText(plain, "SyncLRC")
    return result?.let { LyricsResult.Found(it) }
        ?: LyricsResult.Unavailable("No lyrics found. You can choose a local lyrics file.")
}

private fun syncLrcMatches(json: JSONObject, song: Song): Boolean {
    val expected = LyricsMetadata(song.title, song.artist, song.album, song.durationMs)
    val candidate = LyricsMetadata(json.optString("track", ""), json.optString("artist", ""),
        json.optString("album", ""), (json.optDouble("duration", 0.0) * 1_000.0).toLong())
    return lyricsMatchScore(expected, candidate) != null
}

private fun parseLrclib(json: JSONObject): LyricsResult {
    if (json.optBoolean("instrumental", false)) return LyricsResult.Unavailable("This track is marked as instrumental by LRCLIB.")
    val synced = json.optString("syncedLyrics", "").takeUnless { it == "null" }.orEmpty()
    val plain = json.optString("plainLyrics", "").takeUnless { it == "null" }.orEmpty()
    val result = parseLyricsText(synced, "LRCLIB") ?: parseLyricsText(plain, "LRCLIB")
    return result?.let { LyricsResult.Found(it) }
        ?: LyricsResult.Unavailable("No lyrics found. You can choose a local lyrics file.")
}

private fun chooseMatch(results: JSONArray, song: Song): JSONObject? {
    val expected = LyricsMetadata(song.title, song.artist, song.album, song.durationMs)
    return (0 until results.length()).mapNotNull { results.optJSONObject(it) }.mapNotNull { item ->
        val candidate = LyricsMetadata(
            item.optString("trackName", ""), item.optString("artistName", ""), item.optString("albumName", ""),
            (item.optDouble("duration", 0.0) * 1_000.0).toLong(),
        )
        lyricsMatchScore(expected, candidate)?.let { score -> score to item }
    }.minByOrNull { it.first }?.second
}

private fun digest(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }

private fun decodeLocalText(bytes: ByteArray): String = when {
    bytes.size >= 2 && bytes[0] == 0xff.toByte() && bytes[1] == 0xfe.toByte() -> String(bytes, Charsets.UTF_16LE)
    bytes.size >= 2 && bytes[0] == 0xfe.toByte() && bytes[1] == 0xff.toByte() -> String(bytes, Charsets.UTF_16BE)
    else -> String(bytes, Charsets.UTF_8)
}

private fun readLimited(stream: InputStream, limit: Int): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8_192)
    while (true) {
        val count = stream.read(buffer)
        if (count < 0) break
        if (output.size() + count > limit) throw IllegalArgumentException("Lyrics are too large")
        output.write(buffer, 0, count)
    }
    return output.toByteArray()
}

private fun readFully(stream: InputStream, bytes: ByteArray, start: Int, length: Int): Boolean {
    var count = 0
    while (count < length) {
        val read = stream.read(bytes, start + count, length - count)
        if (read <= 0) return false
        count += read
    }
    return true
}

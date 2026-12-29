package com.lxzrvi.crescendo.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lxzrvi.crescendo.core.cri.CRI
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray

/** Songs saved for offline play, inside the app's own storage. The player reads these before the network. */
object Downloads {
    private var dir: File? = null
    private var prefs: SharedPreferences? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val http by lazy { OkHttpClient() }

    var tracks by mutableStateOf<List<Track>>(emptyList())
        private set
    var busy by mutableStateOf<Set<String>>(emptySet())
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val app = context.applicationContext
        dir = File(app.filesDir, "downloads").apply { mkdirs() }
        val store = app.getSharedPreferences("downloads", Context.MODE_PRIVATE)
        prefs = store
        tracks = runCatching { JSONArray(store.getString("tracks", "[]")).tracks() }.getOrDefault(emptyList())
            .filter { file(it.id) != null }
    }

    private fun target(id: String) = dir?.let { File(it, id.filter { c -> c.isLetterOrDigit() || c == '-' || c == '_' } + ".audio") }

    fun file(id: String): File? = target(id)?.takeIf { it.isFile && it.length() > 0 }

    fun has(id: String): Boolean = tracks.any { it.id == id }

    fun download(track: Track, say: (String) -> Unit) {
        if (has(track.id)) return say("Already downloaded")
        if (track.id in busy) return say("Downloading…")
        if (Options.flag("wifiOnly") && Options.metered()) return say("Waiting for Wi-Fi: downloads are set to Wi-Fi only")
        val out = target(track.id) ?: return say("Couldn't download")
        busy = busy + track.id
        say("Downloading…")
        scope.launch {
            val ok = runCatching { withContext(Dispatchers.IO) { fetch(track.id, out) } }.isSuccess
            busy = busy - track.id
            if (ok) {
                tracks = listOf(track) + tracks.filterNot { it.id == track.id }
                save()
                say("Downloaded")
            } else say("Download failed")
        }
    }

    fun remove(id: String) {
        target(id)?.delete()
        tracks = tracks.filterNot { it.id == id }
        save()
    }

    private fun save() {
        prefs?.edit()?.putString("tracks", tracks.toJsonArray().toString())?.apply()
    }

    /* bounded Range chunks, the same way playback streams: open-ended requests are throttled */
    private suspend fun fetch(id: String, out: File) {
        val stream = CRI.resolver.resolve(id, false)
        val part = File(out.path + ".part")
        val total = stream.contentLength?.takeIf { it > 0 }
        val chunk = stream.chunkSizeBytes.coerceIn(512L * 1024, 8L * 1024 * 1024)
        try {
            part.outputStream().use { sink ->
                var at = 0L
                while (total == null || at < total) {
                    val request = Request.Builder().url(stream.url)
                    stream.headers.forEach { (k, v) -> request.header(k, v) }
                    if (stream.chunkedRange || total != null) {
                        val end = if (total != null) minOf(total, at + chunk) - 1 else at + chunk - 1
                        request.header("Range", "bytes=$at-$end")
                    }
                    val got = http.newCall(request.build()).execute().use { response ->
                        if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                        response.body!!.byteStream().copyTo(sink)
                    }
                    at += got
                    if (got <= 0L || (total == null && (!stream.chunkedRange || got < chunk))) break
                }
                if (at <= 0L || (total != null && at < total)) throw IOException("Incomplete download")
            }
            if (!part.renameTo(out)) throw IOException("Couldn't keep the file")
        } finally {
            part.delete()
        }
    }
}

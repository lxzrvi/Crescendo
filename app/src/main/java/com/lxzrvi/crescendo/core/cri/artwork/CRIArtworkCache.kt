package com.lxzrvi.crescendo.core.cri.artwork

import android.content.Context
import android.content.SharedPreferences
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import com.lxzrvi.crescendo.core.cri.artwork.model.CRIArtwork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Path.Companion.toOkioPath
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Two layers:
 *  - image bytes live in Coil's disk cache (own directory, size capped by [CRIArtworkSettings.cacheLimitMb]);
 *  - the *decision* (which URL / source won for a track, or that nothing was found) lives in a small
 *    JSON map in SharedPreferences, so a track is never looked up twice across launches.
 */
object CRIArtworkCache {
    private const val PREFS = "cri_artwork_cache"
    private const val KEY_META = "meta"
    private const val KEY_NEG = "negative"
    private const val MAX_META = 1500
    private const val MAX_ATTEMPTS = 3

    private var prefs: SharedPreferences? = null
    private val meta = object : LinkedHashMap<String, CRIArtwork>(256, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CRIArtwork>?) = size > MAX_META
    }
    private class Failure(var attempts: Int, var lastAt: Long)
    private val negative = HashMap<String, Failure>()
    @Volatile private var dirty = false
    private var cacheDir: File? = null

    fun init(context: Context) {
        if (prefs != null) return
        val app = context.applicationContext
        prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        cacheDir = File(app.cacheDir, "cri_artwork")
        runCatching {
            val arr = JSONArray(prefs!!.getString(KEY_META, "[]") ?: "[]")
            for (i in 0 until arr.length()) CRIArtwork.fromJson(arr.getJSONObject(i))?.let { meta[it.trackId] = it }
            val neg = JSONObject(prefs!!.getString(KEY_NEG, "{}") ?: "{}")
            neg.keys().forEach { k -> val o = neg.getJSONObject(k); negative[k] = Failure(o.optInt("n"), o.optLong("t")) }
        }
    }

    /** Coil loader with the artwork disk cache; installed as the app-wide singleton. */
    fun imageLoader(context: Context): ImageLoader {
        val app = context.applicationContext
        val dir = cacheDir ?: File(app.cacheDir, "cri_artwork").also { cacheDir = it }
        return ImageLoader.Builder(app)
            .components { add(SharpArtwork()) }
            .memoryCache { MemoryCache.Builder().maxSizePercent(app, .2).build() }
            .diskCache {
                DiskCache.Builder()
                    .directory(dir.toOkioPath())
                    .maxSizeBytes(CRIArtworkSettings.cacheLimitMb * 1024L * 1024L)
                    .build()
            }
            .build()
    }

    fun install(context: Context) {
        init(context)
        CRIArtworkSettings.init(context)
        SingletonImageLoader.setSafe(object : SingletonImageLoader.Factory {
            override fun newImageLoader(context: Context): ImageLoader = imageLoader(context)
        })
    }

    // ------------------------------------------------------------------ metadata

    @Synchronized fun get(trackId: String): CRIArtwork? = meta[trackId]

    @Synchronized fun put(art: CRIArtwork) {
        meta[art.trackId] = art
        negative.remove(art.trackId)
        dirty = true
        persist()
    }

    @Synchronized fun remove(trackId: String) {
        meta.remove(trackId); negative.remove(trackId); dirty = true; persist()
    }

    /** False while a track is inside its retry back-off after failed look-ups. */
    @Synchronized fun shouldRetry(trackId: String): Boolean {
        val f = negative[trackId] ?: return true
        val wait = if (f.attempts >= MAX_ATTEMPTS) 24 * 60 * 60_000L else 10 * 60_000L * f.attempts
        return System.currentTimeMillis() - f.lastAt > wait
    }

    @Synchronized fun recordFailure(trackId: String) {
        val f = negative.getOrPut(trackId) { Failure(0, 0L) }
        f.attempts++; f.lastAt = System.currentTimeMillis()
        dirty = true
        persist()
    }

    @Synchronized fun attempts(trackId: String): Int = negative[trackId]?.attempts ?: 0

    private fun persist() {
        val p = prefs ?: return
        if (!dirty) return
        dirty = false
        val arr = JSONArray().also { a -> meta.values.forEach { a.put(it.toJson()) } }
        val neg = JSONObject().also { o -> negative.forEach { (k, f) -> o.put(k, JSONObject().put("n", f.attempts).put("t", f.lastAt)) } }
        p.edit().putString(KEY_META, arr.toString()).putString(KEY_NEG, neg.toString()).apply()
    }

    // ------------------------------------------------------------------ disk

    suspend fun diskUsageBytes(context: Context): Long = withContext(Dispatchers.IO) {
        runCatching { SingletonImageLoader.get(context).diskCache?.size ?: 0L }.getOrDefault(0L)
    }

    suspend fun clear(context: Context) = withContext(Dispatchers.IO) {
        synchronized(this@CRIArtworkCache) { meta.clear(); negative.clear(); dirty = true; persist() }
        runCatching {
            val loader = SingletonImageLoader.get(context)
            loader.diskCache?.clear()
            loader.memoryCache?.clear()
        }
        Unit
    }

    @Synchronized fun entries(): Int = meta.size
}

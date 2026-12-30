package com.lxzrvi.crescendo.data

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.lxzrvi.crescendo.core.cri.extractor.NewPipeAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** The moving artwork of one record: a square cut and, when there is one, a tall cut. */
data class Motion(val square: String?, val tall: String?)

/**
 * Apple Music's animated album art, found through the public lookup from
 * github.com/m8tec/apple-music-animated-artworks. It answers by artist and album, so a song that
 * does not know its album is first looked up in the iTunes catalogue.
 */
object MotionClips {
    private const val LOOKUP = "https://artwork.m8tec.top/api/v1/artwork/search"
    private val http by lazy { NewPipeAdapter.defaultClient() }
    private val found = ConcurrentHashMap<String, Motion>()
    private val none = ConcurrentHashMap.newKeySet<String>()
    private var cache: SimpleCache? = null

    fun wanted(): Boolean = Options.flag("motion", true) && Online.online &&
        !((Options.flag("motionWifi") || Options.flag("dataSaver")) && Options.metered())

    /** Loops are kept on the phone, so watching one again costs no data. */
    @OptIn(UnstableApi::class)
    @Synchronized
    fun source(context: Context): CacheDataSource.Factory {
        val app = context.applicationContext
        val kept = cache ?: SimpleCache(
            File(app.cacheDir, "canvas"), LeastRecentlyUsedCacheEvictor(150L * 1024 * 1024), StandaloneDatabaseProvider(app),
        ).also { cache = it }
        return CacheDataSource.Factory()
            .setCache(kept)
            .setUpstreamDataSourceFactory(DefaultHttpDataSource.Factory())
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    /** The loop for this song or record, or null when Apple has none for it. */
    suspend fun find(title: String, artist: String, album: String?): Motion? = withContext(Dispatchers.IO) {
        val singer = artist.split(",", "&", " x ", " feat", " ft.").first().trim()
        if (singer.isBlank()) return@withContext null
        val key = "$singer|${album ?: title}".lowercase()
        found[key]?.let { return@withContext it }
        if (!wanted() || key in none) return@withContext null
        runCatching {
            val record = album?.takeIf { it.isNotBlank() } ?: albumOf(title, singer) ?: return@runCatching null
            val url = LOOKUP.toHttpUrl().newBuilder()
                .addQueryParameter("artist", singer)
                .addQueryParameter("album", record)
                .addQueryParameter("title", title)
                .build()
            val json = read(url.toString()) ?: return@runCatching null
            /* the lookup guesses generously: keep the answer only when the singer agrees */
            val named = SearchRank.clean(json.optString("artist"))
            val wantedName = SearchRank.clean(singer)
            if (named.isNotBlank() && !named.contains(wantedName) && !wantedName.contains(named)) return@runCatching null
            val motion = Motion(link(json, "url"), link(json, "url_tall"))
            motion.takeIf { it.square != null || it.tall != null }
        }.getOrNull().also { if (it == null) none.add(key) else found[key] = it }
    }

    private fun link(json: JSONObject, name: String): String? = json.optString(name).takeIf { it.startsWith("https://") }

    private fun albumOf(title: String, singer: String): String? {
        val name = title.substringBefore('(').substringBefore('[').trim().ifBlank { title }
        val url = "https://itunes.apple.com/search".toHttpUrl().newBuilder()
            .addQueryParameter("term", "$name $singer")
            .addQueryParameter("entity", "song")
            .addQueryParameter("limit", "5")
            .build()
        val results = read(url.toString())?.optJSONArray("results") ?: return null
        val must = SearchRank.clean(name)
        for (i in 0 until results.length()) {
            val song = results.getJSONObject(i)
            if (SearchRank.clean(song.optString("trackName")).contains(must)) {
                return song.optString("collectionName").removeSuffix(" - Single").removeSuffix(" - EP").ifBlank { null }
            }
        }
        return null
    }

    private fun read(url: String): JSONObject? =
        http.newCall(Request.Builder().url(url).build()).execute().use { reply ->
            if (reply.isSuccessful) reply.body?.string()?.let { JSONObject(it) } else null
        }
}

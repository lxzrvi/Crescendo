package com.lxzrvi.crescendo.core.cri.artwork

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Tiny OkHttp helper shared by the artwork sources: short timeouts, proper User-Agent, per-host throttling. */
internal object CRIArtworkHttp {
    const val USER_AGENT = "Crescendo/1.0 (github.com/lxzrvi/Crescendo)"

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /** Token bucket with one slot: at most one request per [minIntervalMs] (MusicBrainz asks for 1 req/s). */
    class Throttle(private val minIntervalMs: Long) {
        private val lock = Mutex()
        private var last = 0L
        suspend fun <T> run(block: suspend () -> T): T = lock.withLock {
            val wait = last + minIntervalMs - System.currentTimeMillis()
            if (wait > 0) delay(wait)
            try { block() } finally { last = System.currentTimeMillis() }
        }
    }

    class Head(val code: Int, val mimeType: String?, val length: Long)

    suspend fun getText(url: String, accept: String = "application/json"): String? = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).header("User-Agent", USER_AGENT).header("Accept", accept).build()
        runCatching {
            client.newCall(req).execute().use { r -> if (r.isSuccessful) r.body.string() else null }
        }.getOrNull()
    }

    suspend fun head(url: String): Head? = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).head().header("User-Agent", USER_AGENT).build()
        runCatching {
            client.newCall(req).execute().use { r ->
                Head(r.code, r.header("Content-Type")?.substringBefore(';')?.trim()?.lowercase(), r.header("Content-Length")?.toLongOrNull() ?: -1L)
            }
        }.getOrNull()
    }
}

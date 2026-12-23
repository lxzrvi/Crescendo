package com.lxzrvi.crescendo.core.cri.resolver

import android.util.Log
import com.lxzrvi.crescendo.core.cri.CRIConfig
import com.lxzrvi.crescendo.core.cri.cache.CRICache
import com.lxzrvi.crescendo.core.cri.extractor.CRIExtractor
import com.lxzrvi.crescendo.core.cri.extractor.CRIPermanentException
import com.lxzrvi.crescendo.core.cri.extractor.InnerTubeAdapter
import com.lxzrvi.crescendo.core.cri.extractor.NewPipeAdapter
import com.lxzrvi.crescendo.core.cri.extractor.PipePipeAdapter
import com.lxzrvi.crescendo.core.cri.extractor.YtDlpAdapter
import com.lxzrvi.crescendo.core.cri.fallback.CRIFallback
import com.lxzrvi.crescendo.core.cri.guard.CRIGuard
import com.lxzrvi.crescendo.core.cri.health.CRIHealth
import com.lxzrvi.crescendo.core.cri.model.CRIAudioStream
import com.lxzrvi.crescendo.core.cri.model.CRIResolveException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

/**
 * The single entry point for turning a video id into a playable stream.
 *
 * ```
 * UI / player  ──▶  CRIResolver.resolve(id)
 *                     ├─ CRICache (memory, expiry-aware)
 *                     ├─ CRIFallback.order(extractors) using CRIHealth
 *                     │    NewPipe ▶ InnerTube ▶ PipePipe (if bundled) ▶ yt-dlp (if configured)
 *                     │    each attempt: withTimeout(EXTRACTOR_TIMEOUT_MS) + CRIGuard.validate
 *                     └─ CRIResolveException with every attempt listed
 * ```
 * Concurrent requests for the same id share one in-flight resolve.
 */
class CRIResolver(
    extractors: List<CRIExtractor>,
    val cache: CRICache = CRICache(),
    val health: CRIHealth = CRIHealth(),
    private val fallback: CRIFallback = CRIFallback(health),
) {
    private val extractors: List<CRIExtractor> = extractors.sortedBy { it.priority }
    private val inFlight = HashMap<String, Deferred<CRIAudioStream>>()
    private val inFlightLock = Mutex()

    val extractorIds: List<String> get() = extractors.map { it.id }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Short negative cache so a song that just failed isn't re-resolved in a tight loop. */
    private val recentFailures = HashMap<String, Pair<Long, CRIResolveException>>()

    suspend fun resolve(videoId: String, forceRefresh: Boolean = false): CRIAudioStream {
        if (!forceRefresh) {
            cache.stream(videoId)?.let { return it }
            synchronized(recentFailures) {
                recentFailures[videoId]?.let { (at, err) ->
                    if (System.currentTimeMillis() - at < FAILURE_TTL_MS) throw err else recentFailures.remove(videoId)
                }
            }
        } else {
            cache.invalidateStream(videoId)
            synchronized(recentFailures) { recentFailures.remove(videoId) }
        }
        val deferred = inFlightLock.withLock {
            inFlight[videoId] ?: scope.async(start = CoroutineStart.LAZY) {
                try {
                    doResolve(videoId)
                } catch (e: CRIResolveException) {
                    synchronized(recentFailures) { recentFailures[videoId] = System.currentTimeMillis() to e }
                    throw e
                } finally {
                    inFlightLock.withLock { inFlight.remove(videoId) }
                }
            }.also { inFlight[videoId] = it }
        }
        // Awaiting caller may be cancelled without killing a resolve other callers are sharing.
        return deferred.await()
    }

    /** Drop everything remembered about [videoId] so the next resolve starts clean (user-initiated retry). */
    fun forget(videoId: String) {
        cache.invalidateStream(videoId)
        synchronized(recentFailures) { recentFailures.remove(videoId) }
    }

    /** Warm the cache for the upcoming track; failures are swallowed (they'll surface on play). */
    fun prefetch(videoId: String) {
        scope.launch { runCatching { resolve(videoId) } }
    }

    private suspend fun doResolve(videoId: String): CRIAudioStream {
        val attempts = ArrayList<CRIResolveException.Attempt>()
        val ordered = fallback.order(extractors)
        val deadline = System.currentTimeMillis() + CRIConfig.RESOLVE_BUDGET_MS
        for (extractor in ordered) {
            var attempt = 0
            while (true) {
                val remaining = deadline - System.currentTimeMillis()
                if (remaining <= 0) {
                    attempts += CRIResolveException.Attempt(extractor.id, "resolve budget exhausted", 0)
                    throw CRIResolveException(videoId, attempts)
                }
                val started = System.currentTimeMillis()
                try {
                    val stream = withTimeout(minOf(CRIConfig.EXTRACTOR_TIMEOUT_MS, remaining)) { extractor.extract(videoId) }
                    val verdict = CRIGuard.validate(stream)
                    if (verdict is CRIGuard.Verdict.Reject) throw CRIPermanentException("guard: ${verdict.reason}")
                    val latency = System.currentTimeMillis() - started
                    health.recordSuccess(extractor.id, latency)
                    cache.putStream(stream)
                    Log.i(TAG, "resolved $videoId via ${extractor.id} in ${latency}ms (${stream.mimeType})")
                    return stream
                } catch (e: CancellationException) {
                    if (e is kotlinx.coroutines.TimeoutCancellationException) {
                        val latency = System.currentTimeMillis() - started
                        health.recordFailure(extractor.id, "timeout", latency, permanentForThisItem = false)
                        attempts += CRIResolveException.Attempt(extractor.id, "timeout after ${latency}ms", latency)
                        Log.w(TAG, "${extractor.id} timed out for $videoId")
                        break // next extractor
                    }
                    throw e
                } catch (e: Throwable) {
                    val latency = System.currentTimeMillis() - started
                    val permanent = e is CRIPermanentException
                    val msg = fallback.userMessage(e)
                    health.recordFailure(extractor.id, msg, latency, permanentForThisItem = permanent)
                    attempts += CRIResolveException.Attempt(extractor.id, msg, latency)
                    Log.w(TAG, "${extractor.id} failed for $videoId (attempt ${attempt + 1}): $msg", e)
                    if (fallback.shouldRetry(e, attempt)) { attempt++; continue }
                    break
                }
            }
        }
        throw CRIResolveException(videoId, attempts)
    }

    companion object {
        private const val TAG = "CRIResolver"
        private const val FAILURE_TTL_MS = 15_000L

        /** Default production wiring. */
        fun default(): CRIResolver = CRIResolver(
            listOf(NewPipeAdapter(), InnerTubeAdapter(), PipePipeAdapter(), YtDlpAdapter()),
        )
    }
}

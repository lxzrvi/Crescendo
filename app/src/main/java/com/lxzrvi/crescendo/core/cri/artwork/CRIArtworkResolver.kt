package com.lxzrvi.crescendo.core.cri.artwork

import android.content.Context
import android.graphics.Bitmap
import com.lxzrvi.crescendo.core.cri.artwork.model.CRIArtwork
import com.lxzrvi.crescendo.core.cri.artwork.model.CRIArtworkSource
import com.lxzrvi.crescendo.data.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Crescendo Runtime Intelligence – artwork.
 *
 * Order: embedded thumbnail → YouTube → iTunes → MusicBrainz/Cover Art Archive → Deezer → Last.fm (opt-in),
 * then a generated placeholder. Every candidate goes through [CRIArtworkValidator] before it is accepted, the
 * winning decision is persisted by [CRIArtworkCache], concurrent requests for the same track share one job and
 * failed tracks back off instead of hammering the APIs.
 */
object CRIArtworkResolver {
    private lateinit var app: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = HashMap<String, Deferred<Resolved>>()
    private const val BUDGET_MS = 20_000L

    /** Resolved artwork together with the decoded bitmap (so the UI does not decode twice). */
    class Resolved(val artwork: CRIArtwork, val bitmap: Bitmap?)

    private val providers: List<CRIArtworkProvider> = listOf(
        EmbeddedArtwork, YouTubeArtwork, ITunesArtwork, MusicBrainzArtwork, DeezerArtwork, LastFmArtwork,
    )

    fun init(context: Context) {
        app = context.applicationContext
        CRIArtworkCache.install(app)
    }

    val ready: Boolean get() = ::app.isInitialized

    /** Cached decision only – never touches the network. */
    fun cached(trackId: String): CRIArtwork? = CRIArtworkCache.get(trackId)

    /** Best known URL without resolving: cached winner, else the embedded thumbnail (upscaled). */
    fun quickUrl(track: Track): String? = cached(track.id)?.artworkUrl ?: EmbeddedArtwork.upscale(track.thumbnail)

    /** Resolve (or reuse) artwork for [track]. Safe to call from many places at once. */
    suspend fun resolve(track: Track, force: Boolean = false): Resolved {
        val id = track.id.ifBlank { "none" }
        if (!force) CRIArtworkCache.get(id)?.let { art ->
            if (art.isGenerated && art.source == CRIArtworkSource.GENERATED && CRIArtworkCache.shouldRetry(id) && CRIArtworkSettings.automatic) {
                // nothing was found earlier – but the back-off has expired, try again below
            } else return Resolved(art, null)
        }
        val job = synchronized(inFlight) {
            inFlight.getOrPut(id) {
                scope.async { resolveUncached(id, track) }.also { d -> d.invokeOnCompletion { synchronized(inFlight) { inFlight.remove(id) } } }
            }
        }
        return job.await()
    }

    private suspend fun resolveUncached(id: String, track: Track): Resolved {
        if (!ready) return Resolved(CRIArtwork.generated(id), null)
        val manual = CRIArtworkCache.get(id)?.takeIf { it.source == CRIArtworkSource.MANUAL }
        if (manual?.artworkUrl != null && CRIArtworkSettings.manualReplacement) return Resolved(manual, null)

        val embeddedOnly = !CRIArtworkSettings.automatic || !CRIArtworkCache.shouldRetry(id)
        val chain = if (embeddedOnly) listOf(EmbeddedArtwork) else providers.filter { it.enabled }
        val minEdge = if (CRIArtworkSettings.quality == CRIArtworkSettings.LOW) CRIArtworkValidator.MIN_EDGE else CRIArtworkValidator.HIRES_EDGE
        var fallback: Resolved? = null

        val found = withTimeoutOrNull(BUDGET_MS) {
            for (p in chain) {
                val urls = runCatching { p.candidates(track) }.getOrDefault(emptyList())
                for (url in urls) {
                    val v = CRIArtworkValidator.verify(app, url, CRIArtworkValidator.MIN_EDGE) ?: continue
                    val art = CRIArtworkValidator.describe(id, url, p.source, v)
                    if (v.width >= minEdge || v.height >= minEdge) return@withTimeoutOrNull Resolved(art, v.bitmap)
                    // good enough to show, but keep looking for something sharper
                    if (fallback == null) fallback = Resolved(art, v.bitmap)
                }
            }
            null
        } ?: fallback

        if (found != null) {
            CRIArtworkCache.put(found.artwork)
            return found
        }
        if (!embeddedOnly) CRIArtworkCache.recordFailure(id)
        val gen = CRIArtwork.generated(id)
        if (!embeddedOnly) CRIArtworkCache.put(gen)
        return Resolved(gen, null)
    }

    /** User picked their own image for a track. Verified first; returns false if the URL is not an image. */
    suspend fun setManual(track: Track, url: String): Boolean {
        if (!ready) return false
        val v = CRIArtworkValidator.verify(app, url.trim(), 100) ?: return false
        CRIArtworkCache.put(CRIArtworkValidator.describe(track.id, url.trim(), CRIArtworkSource.MANUAL, v))
        return true
    }

    /** Forget a decision (e.g. the image stopped loading) so the next request resolves again. */
    fun invalidate(trackId: String) = CRIArtworkCache.remove(trackId)
}

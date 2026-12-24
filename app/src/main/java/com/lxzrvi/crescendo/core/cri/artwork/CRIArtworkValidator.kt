package com.lxzrvi.crescendo.core.cri.artwork

import android.content.Context
import android.graphics.Bitmap
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.lxzrvi.crescendo.core.cri.artwork.model.CRIArtwork
import com.lxzrvi.crescendo.core.cri.artwork.model.CRIArtworkSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Makes sure a candidate URL really is a usable image before it is shown or cached:
 *  1. HEAD → content-type must be image/jpeg|png|webp (skipped for trusted CDNs we already know serve images);
 *  2. the bytes are fetched through Coil (so they land in the disk cache) and decoded; tiny images are rejected.
 * The UI therefore never gets a URL that would render as a broken image.
 */
object CRIArtworkValidator {
    private val okMime = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
    private val trusted = listOf("googleusercontent.com", "ggpht.com", "ytimg.com", "mzstatic.com", "dzcdn.net", "coverartarchive.org", "archive.org")

    /** Smallest edge we accept for a cover (list thumbnails are upscaled anyway). */
    const val MIN_EDGE = 200
    /** Smallest edge for "hi-res" – anything smaller keeps the resolver looking for a better source. */
    const val HIRES_EDGE = 500

    class Verified(val bitmap: Bitmap, val mimeType: String?, val width: Int, val height: Int)

    suspend fun verify(context: Context, url: String, minEdge: Int = MIN_EDGE): Verified? {
        var mime: String? = null
        if (trusted.none { it in url }) {
            val head = CRIArtworkHttp.head(url) ?: return null
            if (head.code !in 200..299) return null
            mime = head.mimeType
            if (mime != null && mime !in okMime) return null
        }
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                val req = ImageRequest.Builder(context).data(url).allowHardware(false).size(1200).build()
                (SingletonImageLoader.get(context).execute(req) as? SuccessResult)?.image?.toBitmap()
            }.getOrNull()
        } ?: return null
        if (bmp.width < minEdge || bmp.height < minEdge) return null
        // YouTube serves a 120x90 grey placeholder for missing thumbnails; it is never a square cover.
        if (bmp.width <= 120 && bmp.height <= 90) return null
        return Verified(bmp, mime ?: guessMime(url), bmp.width, bmp.height)
    }

    fun describe(trackId: String, url: String, source: CRIArtworkSource, v: Verified) = CRIArtwork(
        trackId = trackId, artworkUrl = url, source = source,
        width = v.width, height = v.height, mimeType = v.mimeType, isVerified = true,
    )

    private fun guessMime(url: String) = when {
        url.endsWith(".png", true) -> "image/png"
        url.endsWith(".webp", true) -> "image/webp"
        else -> "image/jpeg"
    }
}

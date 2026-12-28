package com.lxzrvi.crescendo.core.cri.player

import androidx.media3.datasource.ContentDataSource
import com.lxzrvi.crescendo.data.DeviceSongs
import android.net.Uri
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.FileDataSource
import androidx.media3.datasource.HttpDataSource
import com.lxzrvi.crescendo.core.cri.CRI
import com.lxzrvi.crescendo.core.cri.model.CRIAudioStream
import com.lxzrvi.crescendo.core.cri.model.CRIResolveException
import com.lxzrvi.crescendo.core.cri.resolver.CRIResolver
import com.lxzrvi.crescendo.data.Downloads
import kotlinx.coroutines.runBlocking
import java.io.IOException
import kotlin.math.min

/**
 * ExoPlayer data source for `crescendo://play/<videoId>` URIs.
 *
 * 1. Asks [CRIResolver] for a playable stream (memory cache → NewPipe → InnerTube → …).
 * 2. Streams it in bounded `Range` chunks (open-ended ranges get throttled by YouTube).
 * 3. If the CDN answers 403/410 (signed URL expired or rotated), drops the cached URL,
 *    re-resolves once with `forceRefresh` and continues from the same byte position.
 */
@UnstableApi
class CRIDataSource(
    private val upstreamFactory: DataSource.Factory,
    private val resolver: CRIResolver = CRI.resolver,
) : BaseDataSource(/* isNetwork = */ true) {

    private var upstream: DataSource? = null
    private var stream: CRIAudioStream? = null
    private var openedUri: Uri? = null
    private var baseSpec: DataSpec? = null
    private var videoId: String = ""

    private var position = 0L
    private var remaining = C.LENGTH_UNSET.toLong()
    private var chunkRemaining = 0L
    private var chunked = false
    private var chunkSize = DEFAULT_CHUNK
    private var refreshed = false

    override fun open(dataSpec: DataSpec): Long {
        videoId = videoIdOf(dataSpec.uri) ?: throw IOException("Not a Crescendo uri: ${dataSpec.uri}")
        transferInitializing(dataSpec)
        openedUri = dataSpec.uri
        position = dataSpec.position
        refreshed = false

        /* a song that was already on the phone */
        if (DeviceSongs.owns(videoId)) {
            val context = DeviceSongs.app ?: throw IOException("Device songs are not ready")
            val local = ContentDataSource(context)
            val length = local.open(dataSpec.buildUpon().setUri(DeviceSongs.uri(videoId)).build())
            upstream = local
            chunked = false
            remaining = length
            chunkRemaining = length
            transferStarted(dataSpec)
            return length
        }

        /* a downloaded song plays from the phone */
        Downloads.file(videoId)?.let { file ->
            val local = FileDataSource()
            val length = local.open(dataSpec.buildUpon().setUri(Uri.fromFile(file)).build())
            upstream = local
            chunked = false
            remaining = length
            chunkRemaining = length
            transferStarted(dataSpec)
            return length
        }

        applyStream(resolve(forceRefresh = false), dataSpec)
        try {
            openUpstream()
        } catch (e: HttpDataSource.InvalidResponseCodeException) {
            if (!refreshed && e.responseCode in REFRESH_CODES) {
                Log.w(TAG, "CDN ${e.responseCode} for $videoId – refreshing stream url")
                refreshed = true
                applyStream(resolve(forceRefresh = true), dataSpec)
                openUpstream()
            } else throw e
        }
        transferStarted(dataSpec)
        return remaining
    }

    private fun resolve(forceRefresh: Boolean): CRIAudioStream = try {
        runBlocking { resolver.resolve(videoId, forceRefresh) }.also { CRI.clearError() }
    } catch (e: CRIResolveException) {
        CRI.reportError(videoId, e.attempts.lastOrNull()?.error ?: "Couldn't load this song")
        throw IOException(e.message, e)
    } catch (e: Exception) {
        CRI.reportError(videoId, e.message)
        throw IOException("Could not resolve stream for $videoId: ${e.message}", e)
    }

    private fun applyStream(resolved: CRIAudioStream, dataSpec: DataSpec) {
        stream = resolved
        chunked = resolved.chunkedRange
        chunkSize = resolved.chunkSizeBytes.coerceIn(512L * 1024, 32L * 1024 * 1024)
        val total = resolved.contentLength
        remaining = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length - (position - dataSpec.position)
            total != null && total > 0 -> (total - position).coerceAtLeast(0)
            else -> C.LENGTH_UNSET.toLong()
        }
        baseSpec = dataSpec.buildUpon()
            .setUri(Uri.parse(resolved.url))
            .setHttpRequestHeaders(resolved.headers)
            .build()
    }

    private fun openUpstream() {
        if (chunked) {
            openNextChunk()
        } else {
            closeUpstream()
            val ds = upstreamFactory.createDataSource().also { upstream = it }
            val len = ds.open(baseSpec!!.buildUpon().setPosition(position).setLength(remaining).build())
            if (remaining == C.LENGTH_UNSET.toLong()) remaining = len
            chunkRemaining = len
        }
    }

    private fun openNextChunk() {
        closeUpstream()
        val want = if (remaining == C.LENGTH_UNSET.toLong()) chunkSize else min(chunkSize, remaining)
        if (want <= 0L) {
            chunkRemaining = 0L
            return
        }
        val ds = upstreamFactory.createDataSource().also { upstream = it }
        val len = ds.open(baseSpec!!.buildUpon().setPosition(position).setLength(want).build())
        chunkRemaining = if (len == C.LENGTH_UNSET.toLong()) want else len
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT

        var attempts = 0
        while (attempts < 3) {
            attempts++
            if (chunkRemaining == 0L) {
                if (!chunked) return C.RESULT_END_OF_INPUT
                try {
                    openNextChunk()
                } catch (e: HttpDataSource.InvalidResponseCodeException) {
                    // URL expired mid-song: refresh once and continue from the same offset.
                    if (!refreshed && e.responseCode in REFRESH_CODES) {
                        refreshed = true
                        val spec = baseSpec ?: throw e
                        applyStream(resolve(forceRefresh = true), spec.buildUpon().setUri(openedUri!!).setPosition(position).setLength(C.LENGTH_UNSET.toLong()).build())
                        openNextChunk()
                    } else throw e
                }
                if (chunkRemaining == 0L) return C.RESULT_END_OF_INPUT
            }
            val ds = upstream ?: return C.RESULT_END_OF_INPUT
            val toRead = if (chunkRemaining == C.LENGTH_UNSET.toLong()) length else min(length.toLong(), chunkRemaining).toInt()
            val n = ds.read(buffer, offset, toRead)
            if (n == C.RESULT_END_OF_INPUT) {
                if (!chunked || remaining == C.LENGTH_UNSET.toLong()) {
                    remaining = 0L
                    return C.RESULT_END_OF_INPUT
                }
                chunkRemaining = 0L
                continue
            }
            if (n > 0) {
                position += n
                if (remaining != C.LENGTH_UNSET.toLong()) remaining -= n
                if (chunkRemaining != C.LENGTH_UNSET.toLong()) chunkRemaining -= n
                bytesTransferred(n)
            }
            return n
        }
        return C.RESULT_END_OF_INPUT
    }

    override fun getUri(): Uri? = openedUri

    override fun close() {
        try {
            closeUpstream()
        } finally {
            if (openedUri != null) transferEnded()
            openedUri = null
            stream = null
            baseSpec = null
        }
    }

    private fun closeUpstream() {
        upstream?.let { runCatching { it.close() } }
        upstream = null
    }

    companion object {
        private const val TAG = "CRIDataSource"
        const val SCHEME = "crescendo"
        private const val DEFAULT_CHUNK = 10L * 1024 * 1024
        private val REFRESH_CODES = setOf(403, 410)

        fun uriFor(videoId: String): Uri = Uri.parse("$SCHEME://play/$videoId")

        fun videoIdOf(uri: Uri): String? =
            if (uri.scheme == SCHEME) uri.lastPathSegment?.takeIf { it.isNotBlank() } else null
    }
}

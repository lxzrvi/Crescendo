package com.lxzrvi.crescendo.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.lxzrvi.crescendo.data.ResolvedStream
import com.lxzrvi.crescendo.data.YouTubeMusic
import kotlinx.coroutines.runBlocking
import java.io.IOException
import kotlin.math.min

/**
 * ExoPlayer data source for `crescendo://play/<videoId>` URIs.
 *
 * 1. Resolves the video id to a real googlevideo URL (+ headers) via [YouTubeMusic.resolveStream].
 * 2. For clients that require *bounded* range requests, splits the download into fixed-size
 *    chunks (`Range: bytes=a-b`) – open-ended ranges get throttled or rejected by YouTube.
 */
@UnstableApi
class ResolvingChunkedDataSource(
    private val upstreamFactory: DataSource.Factory,
) : BaseDataSource(/* isNetwork = */ true) {

    private var upstream: DataSource? = null
    private var stream: ResolvedStream? = null
    private var openedUri: Uri? = null
    private var baseSpec: DataSpec? = null

    private var position = 0L
    private var remaining = C.LENGTH_UNSET.toLong()
    private var chunkRemaining = 0L
    private var chunked = false
    private var chunkSize = DEFAULT_CHUNK

    override fun open(dataSpec: DataSpec): Long {
        val videoId = videoIdOf(dataSpec.uri) ?: throw IOException("Not a Crescendo uri: ${dataSpec.uri}")
        transferInitializing(dataSpec)

        val resolved = try {
            runBlocking { YouTubeMusic.resolveStream(videoId) }
        } catch (e: Exception) {
            throw IOException("Could not resolve stream for $videoId: ${e.message}", e)
        }
        stream = resolved
        openedUri = dataSpec.uri
        chunked = resolved.chunked
        chunkSize = resolved.chunkSize.coerceIn(512L * 1024, 32L * 1024 * 1024)

        position = dataSpec.position
        val total = resolved.contentLength
        remaining = when {
            dataSpec.length != C.LENGTH_UNSET.toLong() -> dataSpec.length
            total != null && total > 0 -> (total - position).coerceAtLeast(0)
            else -> C.LENGTH_UNSET.toLong()
        }
        baseSpec = dataSpec.buildUpon()
            .setUri(Uri.parse(resolved.url))
            .setHttpRequestHeaders(resolved.headers)
            .build()

        if (chunked) {
            openNextChunk()
        } else {
            val ds = upstreamFactory.createDataSource().also { upstream = it }
            val len = ds.open(baseSpec!!.buildUpon().setPosition(position).setLength(remaining).build())
            if (remaining == C.LENGTH_UNSET.toLong()) remaining = len
            chunkRemaining = len
        }
        transferStarted(dataSpec)
        return remaining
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
                openNextChunk()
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
                // Server ended this chunk early – continue from the current position.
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
        const val SCHEME = "crescendo"
        private const val DEFAULT_CHUNK = 10L * 1024 * 1024

        fun uriFor(videoId: String): Uri = Uri.parse("$SCHEME://play/$videoId")

        fun videoIdOf(uri: Uri): String? =
            if (uri.scheme == SCHEME) uri.lastPathSegment?.takeIf { it.isNotBlank() } else null
    }
}

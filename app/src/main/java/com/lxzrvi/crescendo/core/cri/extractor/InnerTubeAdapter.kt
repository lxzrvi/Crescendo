package com.lxzrvi.crescendo.core.cri.extractor

import com.lxzrvi.crescendo.core.cri.model.CRIAudioStream
import com.lxzrvi.crescendo.data.YouTubeMusic

/**
 * Secondary extractor: innertubex (the same library that powers browsing/search).
 * Uses the signed-in YouTube session when one is connected, so it also covers
 * content NewPipe cannot see anonymously.
 */
class InnerTubeAdapter : CRIExtractor {
    override val id = "innertube"
    override val priority = 1

    override suspend fun extract(videoId: String): CRIAudioStream {
        val s = YouTubeMusic.resolveStream(videoId)
        return CRIAudioStream(
            videoId = videoId,
            url = s.url,
            mimeType = s.mimeType,
            bitrate = null,
            contentLength = s.contentLength,
            expiresAtMillis = s.expiresAtMillis ?: expiryFromUrl(s.url),
            headers = s.headers,
            source = id,
            chunkedRange = s.chunked,
            chunkSizeBytes = s.chunkSize,
        )
    }
}

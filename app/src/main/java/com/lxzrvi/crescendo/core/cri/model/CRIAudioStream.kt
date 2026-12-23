package com.lxzrvi.crescendo.core.cri.model

/**
 * A directly playable audio stream produced by one [com.lxzrvi.crescendo.core.cri.extractor.CRIExtractor].
 * Every adapter must map its own result onto this one model.
 */
data class CRIAudioStream(
    val videoId: String,
    val url: String,
    val mimeType: String?,
    val bitrate: Int?,
    val codec: String? = null,
    val contentLength: Long? = null,
    /** Epoch millis after which the signed URL stops working; null = unknown. */
    val expiresAtMillis: Long? = null,
    /** Extra HTTP headers the CDN expects (User-Agent, Origin…). */
    val headers: Map<String, String> = emptyMap(),
    /** Id of the extractor that produced it ("newpipe", "innertube", "ytdlp"…). */
    val source: String,
    /** Request the media in bounded Range chunks instead of one open-ended request. */
    val chunkedRange: Boolean = true,
    val chunkSizeBytes: Long = 10L * 1024 * 1024,
    val resolvedAtMillis: Long = System.currentTimeMillis(),
) {
    fun isExpired(nowMillis: Long = System.currentTimeMillis(), marginMillis: Long = 60_000L): Boolean =
        expiresAtMillis != null && expiresAtMillis - marginMillis <= nowMillis
}

/** Thrown by [com.lxzrvi.crescendo.core.cri.resolver.CRIResolver] when every extractor failed. */
class CRIResolveException(
    val videoId: String,
    val attempts: List<Attempt>,
) : Exception(buildMessage(videoId, attempts)) {
    data class Attempt(val extractor: String, val error: String, val durationMs: Long)

    private companion object {
        fun buildMessage(id: String, attempts: List<Attempt>): String =
            if (attempts.isEmpty()) "No extractor available for $id"
            else "Couldn't resolve $id: " + attempts.joinToString("; ") { "${it.extractor}: ${it.error}" }
    }
}

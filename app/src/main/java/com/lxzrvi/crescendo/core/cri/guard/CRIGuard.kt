package com.lxzrvi.crescendo.core.cri.guard

import com.lxzrvi.crescendo.core.cri.model.CRIAudioStream
import com.lxzrvi.crescendo.core.cri.model.CRITrack

/**
 * Validates whatever an extractor hands back before it is allowed anywhere near the player or the cache.
 * Pure functions – no IO – so they are trivially testable.
 */
object CRIGuard {

    sealed interface Verdict {
        data object Ok : Verdict
        data class Reject(val reason: String) : Verdict
    }

    private val ALLOWED_MIME_PREFIXES = listOf("audio/", "video/webm", "video/mp4", "application/octet-stream")
    private val ALLOWED_HOST_SUFFIXES = listOf(
        ".googlevideo.com", ".youtube.com", ".ytimg.com", ".googleusercontent.com", ".c.youtube.com",
    )

    fun validate(stream: CRIAudioStream, allowAnyHost: Boolean = false): Verdict {
        val url = stream.url.trim()
        if (url.isBlank()) return Verdict.Reject("empty url")
        if (!(url.startsWith("https://") || url.startsWith("http://"))) return Verdict.Reject("not an http(s) url")
        val host = runCatching { java.net.URI(url).host?.lowercase() }.getOrNull()
            ?: return Verdict.Reject("unparseable url")
        if (!allowAnyHost && ALLOWED_HOST_SUFFIXES.none { host.endsWith(it) } && host != "googlevideo.com") {
            return Verdict.Reject("unexpected host $host")
        }
        val mime = stream.mimeType?.lowercase()
        if (mime != null && ALLOWED_MIME_PREFIXES.none { mime.startsWith(it) }) {
            return Verdict.Reject("unsupported mime $mime")
        }
        if (mime != null && mime.contains("mpegurl")) return Verdict.Reject("HLS manifests are not accepted")
        if (stream.isExpired(marginMillis = 0L)) return Verdict.Reject("stream url already expired")
        if (stream.contentLength != null && stream.contentLength <= 0L) return Verdict.Reject("empty content")
        return Verdict.Ok
    }

    fun validate(track: CRITrack): Verdict {
        if (track.id.isBlank() || track.id.length < 8 || track.id.length > 16) return Verdict.Reject("bad video id")
        if (!track.id.all { it.isLetterOrDigit() || it == '-' || it == '_' }) return Verdict.Reject("bad video id chars")
        if (track.title.isBlank()) return Verdict.Reject("missing title")
        return Verdict.Ok
    }

    /** True when the stream may be cached in memory for reuse (never persisted). */
    fun isCacheable(stream: CRIAudioStream): Boolean = validate(stream) is Verdict.Ok
}

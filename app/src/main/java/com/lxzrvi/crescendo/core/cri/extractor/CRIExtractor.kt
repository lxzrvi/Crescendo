package com.lxzrvi.crescendo.core.cri.extractor

import com.lxzrvi.crescendo.core.cri.model.CRIAudioStream

/**
 * One way of turning a YouTube video id into a playable [CRIAudioStream].
 * Never call an extractor from UI code – always go through CRIResolver.
 */
interface CRIExtractor {
    /** Stable id used by health tracking / logs ("newpipe", "innertube", …). */
    val id: String

    /** Lower = tried first (before health adjustments). */
    val priority: Int

    /** False when the adapter cannot work in this build/config (missing backend, not bundled…). */
    val isAvailable: Boolean get() = true

    /** Resolve or throw. Must be safe to call concurrently. */
    suspend fun extract(videoId: String): CRIAudioStream
}

/** Marks a failure that will not go away by retrying the same extractor right now. */
class CRIPermanentException(message: String, cause: Throwable? = null) : Exception(message, cause)

/** Shared helper: read `expire=<epochSeconds>` from a googlevideo URL. */
internal fun expiryFromUrl(url: String): Long? =
    Regex("""[?&]expire=(\d{9,11})""").find(url)?.groupValues?.get(1)?.toLongOrNull()?.times(1000)

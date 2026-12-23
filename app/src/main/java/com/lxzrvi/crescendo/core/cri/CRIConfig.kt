package com.lxzrvi.crescendo.core.cri

/** Tunables for the runtime intelligence layer. Kept in one place so behaviour is easy to audit. */
object CRIConfig {
    /** Hard timeout for one extractor attempt. */
    const val EXTRACTOR_TIMEOUT_MS = 25_000L
    /** Hard timeout for the whole resolve (all extractors). */
    const val RESOLVE_BUDGET_MS = 60_000L
    /** Extra attempts for the same extractor on transient (network) errors. */
    const val RETRIES_PER_EXTRACTOR = 1
    /** How long an extractor is deprioritised after repeated failures. */
    const val HEALTH_COOLDOWN_MS = 5 * 60_000L
    const val HEALTH_FAILURE_THRESHOLD = 3
    /** Max resolved streams kept in memory (URLs are never written to disk). */
    const val STREAM_CACHE_SIZE = 64
    const val TRACK_CACHE_SIZE = 500
    /** Streams without an `expire=` hint are considered stale after this long. */
    const val DEFAULT_STREAM_TTL_MS = 4 * 60 * 60_000L

    /**
     * Optional yt-dlp HTTP backend (`GET {base}/resolve?id=<videoId>` → JSON). Blank = disabled.
     * This is a separate server you host yourself; it is not a native Kotlin extractor.
     */
    @Volatile
    var ytDlpBaseUrl: String = ""
}

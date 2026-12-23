package com.lxzrvi.crescendo.core.cri.fallback

import com.lxzrvi.crescendo.core.cri.CRIConfig
import com.lxzrvi.crescendo.core.cri.extractor.CRIExtractor
import com.lxzrvi.crescendo.core.cri.extractor.CRIPermanentException
import com.lxzrvi.crescendo.core.cri.health.CRIHealth
import kotlinx.coroutines.CancellationException

/**
 * Decides the order extractors are tried in and how many times each one may be retried.
 * No infinite loops: every resolve walks the ordered list exactly once, each extractor gets at most
 * 1 + [CRIConfig.RETRIES_PER_EXTRACTOR] attempts, and permanent errors (private video…) are never retried.
 */
class CRIFallback(private val health: CRIHealth) {

    fun order(extractors: List<CRIExtractor>, now: Long = System.currentTimeMillis()): List<CRIExtractor> =
        extractors.filter { it.isAvailable }
            .sortedWith(compareBy<CRIExtractor> { health.penalty(it.id, now) }.thenBy { it.priority })

    /** Should the *same* extractor be tried again for this item after [error]? */
    fun shouldRetry(error: Throwable, attemptIndex: Int): Boolean {
        if (attemptIndex >= CRIConfig.RETRIES_PER_EXTRACTOR) return false
        if (error is CancellationException) return false
        if (error is CRIPermanentException) return false
        if (error is kotlinx.coroutines.TimeoutCancellationException) return false
        return isTransient(error)
    }

    fun isTransient(error: Throwable): Boolean = when (error) {
        is java.net.SocketTimeoutException, is java.net.UnknownHostException, is java.net.ConnectException,
        is java.io.InterruptedIOException, is javax.net.ssl.SSLException -> true
        is java.io.IOException -> true
        else -> false
    }

    /** Message safe to show in the UI. */
    fun userMessage(error: Throwable): String = when (error) {
        is java.net.UnknownHostException, is java.net.ConnectException -> "You're offline"
        is java.net.SocketTimeoutException, is kotlinx.coroutines.TimeoutCancellationException -> "Timed out"
        is CRIPermanentException -> error.message ?: "Unavailable"
        else -> error.message?.take(120) ?: error::class.java.simpleName
    }
}

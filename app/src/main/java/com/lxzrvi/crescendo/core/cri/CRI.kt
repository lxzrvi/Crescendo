package com.lxzrvi.crescendo.core.cri

import com.lxzrvi.crescendo.core.cri.resolver.CRIResolver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Process-wide access to the Crescendo Runtime Intelligence layer.
 * The activity and the media session service run in the same process, so they share this instance.
 */
object CRI {
    @Volatile
    private var _resolver: CRIResolver? = null

    val resolver: CRIResolver
        get() = _resolver ?: synchronized(this) { _resolver ?: CRIResolver.default().also { _resolver = it } }

    /** Last human-readable resolve failure (for the current item); cleared on the next success. */
    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError

    internal fun reportError(videoId: String, message: String?) {
        _lastError.value = message
    }

    internal fun clearError() {
        _lastError.value = null
    }
}

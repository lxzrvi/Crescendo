package com.lxzrvi.crescendo.core.cri.health

import com.lxzrvi.crescendo.core.cri.CRIConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Tracks success/failure/latency per extractor and tells the resolver which ones to deprioritise.
 * An extractor that fails [CRIConfig.HEALTH_FAILURE_THRESHOLD] times in a row is put in cooldown:
 * it is still *tried*, but only after every healthy extractor has failed.
 */
class CRIHealth {
    data class Stats(
        val id: String,
        val successes: Int = 0,
        val failures: Int = 0,
        val consecutiveFailures: Int = 0,
        val avgLatencyMs: Long = 0,
        val lastError: String? = null,
        val cooldownUntil: Long = 0,
    ) {
        fun inCooldown(now: Long = System.currentTimeMillis()) = now < cooldownUntil
    }

    private val _stats = MutableStateFlow<Map<String, Stats>>(emptyMap())
    val stats: StateFlow<Map<String, Stats>> = _stats

    fun recordSuccess(id: String, latencyMs: Long) = update(id) {
        it.copy(
            successes = it.successes + 1,
            consecutiveFailures = 0,
            avgLatencyMs = if (it.successes == 0) latencyMs else (it.avgLatencyMs * 4 + latencyMs) / 5,
            cooldownUntil = 0,
            lastError = null,
        )
    }

    fun recordFailure(id: String, error: String, latencyMs: Long, permanentForThisItem: Boolean) = update(id) {
        // A per-item failure (private video) says nothing about the extractor's health.
        if (permanentForThisItem) it.copy(lastError = error) else {
            val consecutive = it.consecutiveFailures + 1
            it.copy(
                failures = it.failures + 1,
                consecutiveFailures = consecutive,
                lastError = error,
                cooldownUntil = if (consecutive >= CRIConfig.HEALTH_FAILURE_THRESHOLD)
                    System.currentTimeMillis() + CRIConfig.HEALTH_COOLDOWN_MS else it.cooldownUntil,
            )
        }
    }

    fun of(id: String): Stats = _stats.value[id] ?: Stats(id)

    /** Sort key: healthy first (by priority), then those in cooldown. */
    fun penalty(id: String, now: Long = System.currentTimeMillis()): Int = if (of(id).inCooldown(now)) 1 else 0

    private inline fun update(id: String, f: (Stats) -> Stats) {
        _stats.value = _stats.value + (id to f(of(id)))
    }
}

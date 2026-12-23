package com.lxzrvi.crescendo.core.cri.cache

import com.lxzrvi.crescendo.core.cri.CRIConfig
import com.lxzrvi.crescendo.core.cri.model.CRIAudioStream
import com.lxzrvi.crescendo.core.cri.model.CRITrack

/**
 * In-memory caches only.
 *  - Track metadata / artwork URLs: safe to keep.
 *  - Resolved stream URLs: kept **only in RAM**, dropped on expiry, never written to disk.
 * Disk persistence of signed googlevideo URLs is deliberately not implemented.
 */
class CRICache(
    streamCapacity: Int = CRIConfig.STREAM_CACHE_SIZE,
    trackCapacity: Int = CRIConfig.TRACK_CACHE_SIZE,
) {
    private val streams = Lru<String, CRIAudioStream>(streamCapacity)
    private val tracks = Lru<String, CRITrack>(trackCapacity)
    private val lock = Any()

    fun putTrack(track: CRITrack) = synchronized(lock) { tracks.put(track.id, track) }
    fun track(id: String): CRITrack? = synchronized(lock) { tracks[id] }

    fun putStream(stream: CRIAudioStream) = synchronized(lock) { streams.put(stream.videoId, stream) }

    /** Returns a still-valid stream or null (and evicts it when stale). */
    fun stream(videoId: String, now: Long = System.currentTimeMillis()): CRIAudioStream? = synchronized(lock) {
        val s = streams[videoId] ?: return null
        val stale = s.isExpired(now) || (s.expiresAtMillis == null && now - s.resolvedAtMillis > CRIConfig.DEFAULT_STREAM_TTL_MS)
        if (stale) { streams.remove(videoId); null } else s
    }

    fun invalidateStream(videoId: String) = synchronized(lock) { streams.remove(videoId) }
    fun clearStreams() = synchronized(lock) { streams.clear() }

    private class Lru<K, V>(private val capacity: Int) : LinkedHashMap<K, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > capacity
    }
}

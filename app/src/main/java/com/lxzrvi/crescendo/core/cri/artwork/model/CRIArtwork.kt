package com.lxzrvi.crescendo.core.cri.artwork.model

import org.json.JSONObject

/** Where a piece of artwork came from, in priority order. */
enum class CRIArtworkSource { EMBEDDED, YOUTUBE, ITUNES, MUSICBRAINZ, DEEZER, LASTFM, MANUAL, GENERATED }

/** One resolved artwork for a track. [artworkUrl] is null only for [CRIArtworkSource.GENERATED]. */
data class CRIArtwork(
    val trackId: String,
    val artworkUrl: String?,
    val source: CRIArtworkSource,
    val width: Int = 0,
    val height: Int = 0,
    val mimeType: String? = null,
    val isVerified: Boolean = false,
    val cacheKey: String = "cri-art:$trackId",
    val resolvedAt: Long = System.currentTimeMillis(),
) {
    val isGenerated: Boolean get() = artworkUrl == null || source == CRIArtworkSource.GENERATED

    fun toJson(): JSONObject = JSONObject()
        .put("id", trackId)
        .put("url", artworkUrl ?: JSONObject.NULL)
        .put("src", source.name)
        .put("w", width)
        .put("h", height)
        .put("mime", mimeType ?: JSONObject.NULL)
        .put("ok", isVerified)
        .put("key", cacheKey)
        .put("at", resolvedAt)

    companion object {
        fun generated(trackId: String) = CRIArtwork(trackId, null, CRIArtworkSource.GENERATED, isVerified = true)

        fun fromJson(o: JSONObject): CRIArtwork? = runCatching {
            CRIArtwork(
                trackId = o.getString("id"),
                artworkUrl = o.optString("url").takeIf { it.isNotBlank() && !o.isNull("url") },
                source = CRIArtworkSource.valueOf(o.getString("src")),
                width = o.optInt("w"),
                height = o.optInt("h"),
                mimeType = o.optString("mime").takeIf { it.isNotBlank() && !o.isNull("mime") },
                isVerified = o.optBoolean("ok"),
                cacheKey = o.optString("key", "cri-art:" + o.getString("id")),
                resolvedAt = o.optLong("at"),
            )
        }.getOrNull()
    }
}

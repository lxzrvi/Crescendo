package com.lxzrvi.crescendo.core.cri.artwork

import coil3.intercept.Interceptor
import coil3.request.ImageResult
import coil3.request.SuccessResult

/**
 * Every picture the app loads goes through here: small YouTube / Google images are asked for again at a
 * higher size, and the original address is used if the bigger one does not exist.
 */
class SharpArtwork : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val url = chain.request.data as? String
        if (url == null || !CRIArtworkSettings.sharpen) return chain.proceed()
        for (better in sharper(url)) {
            val result = chain.withRequest(chain.request.newBuilder().data(better).build()).proceed()
            if (result is SuccessResult) return result
        }
        return chain.proceed()
    }

    private fun sharper(url: String): List<String> {
        val px = when (CRIArtworkSettings.quality) {
            CRIArtworkSettings.LOW -> 320
            CRIArtworkSettings.MEDIUM -> 544
            else -> 900
        }
        if ("ytimg.com/vi" in url) {
            val base = url.substringBefore('?').substringBeforeLast('/')
            val names = if (CRIArtworkSettings.quality == CRIArtworkSettings.HIGH) listOf("maxresdefault", "hq720") else listOf("hq720")
            return names.map { "$base/$it.jpg" }.filter { it != url }
        }
        if ("googleusercontent.com" !in url && "ggpht.com" !in url) return emptyList()
        /* only ever upwards */
        val bigger = url
            .replace(Regex("=w(\\d+)-h(\\d+)")) { m ->
                val w = m.groupValues[1].toInt().coerceAtLeast(1)
                val h = m.groupValues[2].toInt()
                if (w >= px) m.value else "=w$px-h${h * px / w}"
            }
            .replace(Regex("=s(\\d+)")) { m -> if (m.groupValues[1].toInt() >= px) m.value else "=s$px" }
        return if (bigger == url) emptyList() else listOf(bigger)
    }
}

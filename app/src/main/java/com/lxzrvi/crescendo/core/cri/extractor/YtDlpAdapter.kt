package com.lxzrvi.crescendo.core.cri.extractor

import com.lxzrvi.crescendo.core.cri.CRIConfig
import com.lxzrvi.crescendo.core.cri.model.CRIAudioStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Optional last-resort extractor backed by a self-hosted yt-dlp HTTP service.
 *
 * Expected contract: `GET {CRIConfig.ytDlpBaseUrl}/resolve?id=<videoId>` →
 * `{"url": "...", "mime": "audio/webm", "bitrate": 160000, "expires": 1700000000}` (expires = epoch seconds).
 * Disabled while [CRIConfig.ytDlpBaseUrl] is blank. yt-dlp itself runs on the server, not on the phone.
 */
class YtDlpAdapter(
    private val client: OkHttpClient = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).build(),
) : CRIExtractor {
    override val id = "ytdlp"
    override val priority = 3
    override val isAvailable: Boolean get() = CRIConfig.ytDlpBaseUrl.isNotBlank()

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun extract(videoId: String): CRIAudioStream = withContext(Dispatchers.IO) {
        val base = CRIConfig.ytDlpBaseUrl.trimEnd('/')
        require(base.isNotBlank()) { "yt-dlp backend not configured" }
        val req = Request.Builder().url("$base/resolve?id=$videoId").get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("yt-dlp backend HTTP ${resp.code}")
            val obj = json.parseToJsonElement(resp.body.string()).jsonObject
            val url = obj["url"]?.jsonPrimitive?.contentOrNull ?: throw IllegalStateException("yt-dlp backend returned no url")
            CRIAudioStream(
                videoId = videoId,
                url = url,
                mimeType = obj["mime"]?.jsonPrimitive?.contentOrNull,
                bitrate = obj["bitrate"]?.jsonPrimitive?.intOrNull,
                expiresAtMillis = obj["expires"]?.jsonPrimitive?.longOrNull?.times(1000) ?: expiryFromUrl(url),
                source = id,
                chunkedRange = true,
            )
        }
    }
}

package com.lxzrvi.crescendo.core.cri.extractor

import com.lxzrvi.crescendo.data.Options
import com.lxzrvi.crescendo.data.PlaybackPrefs
import android.util.Log
import com.lxzrvi.crescendo.core.cri.model.CRIAudioStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.PaidContentException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Primary extractor: TeamNewPipe/NewPipeExtractor (GPL-3.0, JitPack).
 * Picks the best progressive audio-only stream (Opus/WebM or M4A) by bitrate.
 */
class NewPipeAdapter(
    private val okHttp: OkHttpClient = defaultClient(),
) : CRIExtractor {

    override val id = "newpipe"
    override val priority = 0

    init {
        ensureInit(okHttp)
    }

    override suspend fun extract(videoId: String): CRIAudioStream = withContext(Dispatchers.IO) {
        val info = try {
            StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=$videoId")
        } catch (e: PrivateContentException) {
            throw CRIPermanentException("Private video", e)
        } catch (e: PaidContentException) {
            throw CRIPermanentException("Paid content", e)
        } catch (e: GeographicRestrictionException) {
            throw CRIPermanentException("Not available in your region", e)
        } catch (e: ContentNotAvailableException) {
            throw CRIPermanentException(e.message ?: "Content not available", e)
        } catch (e: ReCaptchaException) {
            throw IllegalStateException("YouTube asked for a captcha (rate limited)", e)
        }
        val audio = info.audioStreams
            .filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && !it.content.isNullOrBlank() }
            .filter { it.format == null || it.format in PLAYABLE }
            .let { found ->
                val best = compareBy<AudioStream> { formatRank(it.format) }.thenBy { it.averageBitrate }
                val wanted = if (Options.flag("dataSaver") && Options.metered()) 0 else PlaybackPrefs.quality
                when (wanted) {
                    0 -> found.minByOrNull { it.averageBitrate.takeIf { b -> b > 0 } ?: Int.MAX_VALUE }
                    1 -> found.filter { it.averageBitrate <= 140 }.maxWithOrNull(best) ?: found.maxWithOrNull(best)
                    else -> found.maxWithOrNull(best)
                }
            }
            ?: throw IllegalStateException("NewPipe returned no progressive audio stream")

        val url = audio.content
        CRIAudioStream(
            videoId = videoId,
            url = url,
            mimeType = audio.format?.mimeType,
            bitrate = audio.averageBitrate.takeIf { it > 0 }?.let { it * 1000 } ?: audio.bitrate.takeIf { it > 0 },
            codec = audio.codec,
            contentLength = runCatching { audio.itagItem?.contentLength }.getOrNull()?.takeIf { it > 0 },
            expiresAtMillis = expiryFromUrl(url),
            headers = emptyMap(),
            source = id,
            chunkedRange = true,
        )
    }

    private fun formatRank(f: MediaFormat?): Int = when (f) {
        MediaFormat.WEBMA_OPUS, MediaFormat.OPUS -> 3
        MediaFormat.M4A -> 2
        MediaFormat.WEBMA -> 1
        else -> 0
    }

    companion object {
        private const val TAG = "NewPipeAdapter"
        private val PLAYABLE = setOf(MediaFormat.M4A, MediaFormat.WEBMA, MediaFormat.WEBMA_OPUS, MediaFormat.OPUS, MediaFormat.MP3)

        @Volatile
        private var initialised = false

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        @Synchronized
        fun ensureInit(okHttp: OkHttpClient) {
            if (initialised) return
            val locale = Locale.getDefault()
            val lang = locale.language.ifBlank { "en" }
            val country = locale.country.ifBlank { "IN" }
            NewPipe.init(OkHttpDownloader(okHttp), Localization(lang, country), ContentCountry(country))
            initialised = true
            Log.i(TAG, "NewPipeExtractor initialised ($lang-$country)")
        }
    }

    /** Minimal NewPipe Downloader on OkHttp (same approach as the NewPipe app). */
    private class OkHttpDownloader(private val client: OkHttpClient) : Downloader() {
        override fun execute(request: org.schabi.newpipe.extractor.downloader.Request): Response {
            val method = request.httpMethod()
            val body = request.dataToSend()?.toRequestBody()
            val builder = Request.Builder()
                .url(request.url())
                .method(method, if (method == "POST" || method == "PUT") (body ?: ByteArray(0).toRequestBody()) else body)
                .addHeader("User-Agent", USER_AGENT)
            request.headers().forEach { (name, values) ->
                builder.removeHeader(name)
                values.forEach { builder.addHeader(name, it) }
            }
            client.newCall(builder.build()).execute().use { resp ->
                if (resp.code == 429) throw ReCaptchaException("reCaptcha Challenge requested", request.url())
                val text = resp.body.string()
                return Response(resp.code, resp.message, resp.headers.toMultimap(), text, resp.request.url.toString())
            }
        }

        private companion object {
            const val USER_AGENT =
                "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"
        }
    }
}

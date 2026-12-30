package com.lxzrvi.crescendo.data

import android.content.Context
import com.lxzrvi.crescendo.core.cri.extractor.NewPipeAdapter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Short silent clips that move where a still picture would be. The music video is looked up on
 * YouTube and only its first few megabytes are kept on the phone, so the loop costs that much once.
 */
object MotionClips {
    private const val BYTES = 4L * 1024 * 1024
    private const val KEPT = 24
    private val http by lazy { NewPipeAdapter.defaultClient() }
    private val none = ConcurrentHashMap.newKeySet<String>()

    fun wanted(): Boolean = Options.flag("motion", true) && Online.online &&
        !((Options.flag("motionWifi") || Options.flag("dataSaver")) && Options.metered())

    /** The clip for [key], or null when no video clearly belongs to these words. */
    suspend fun file(context: Context, key: String, name: String, artist: String): File? = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "motion").apply { mkdirs() }
        val out = File(dir, key.hashCode().toUInt().toString(16) + ".mp4")
        if (out.length() > 0) return@withContext out
        if (!wanted() || key in none) return@withContext null
        val half = File(dir, out.name + ".part")
        runCatching {
            val must = SearchRank.clean(name.substringBefore('(').substringBefore('[').ifBlank { name })
            val video = YouTubeMusic.videos("$name $artist official video").take(5).firstOrNull {
                SearchRank.clean(it.title + " " + it.artist).contains(must)
            } ?: return@runCatching null
            NewPipeAdapter.ensureInit(http)
            val info = StreamInfo.getInfo(ServiceList.YouTube, "https://www.youtube.com/watch?v=" + video.id)
            val stream = info.videoOnlyStreams
                .filter { it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.format == MediaFormat.MPEG_4 }
                .filter { it.height in 240..480 }
                .maxByOrNull { it.height }
                ?: return@runCatching null
            val request = Request.Builder().url(stream.content).header("Range", "bytes=0-${BYTES - 1}").build()
            http.newCall(request).execute().use { reply ->
                if (!reply.isSuccessful) return@runCatching null
                half.outputStream().use { reply.body!!.byteStream().copyTo(it) }
            }
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(KEPT)?.forEach { it.delete() }
            half.renameTo(out)
            out
        }.getOrNull().also {
            half.delete()
            if (it == null) none.add(key)
        }
    }
}

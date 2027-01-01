package com.lxzrvi.crescendo.data

import android.util.Xml
import com.lxzrvi.crescendo.core.cri.extractor.NewPipeAdapter
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser

data class Story(val title: String, val link: String, val source: String, val date: String, val picture: String? = null, val at: Long = 0L)

/**
 * Music headlines from two places: the feeds of music magazines, which carry pictures and cover the
 * world, and Google News for the artists you listen to and for music at home.
 */
object MusicNews {
    private val http by lazy { NewPipeAdapter.defaultClient() }

    private val magazines = listOf(
        "Billboard" to "https://www.billboard.com/music/feed/",
        "Rolling Stone" to "https://www.rollingstone.com/music/music-news/feed/",
        "NME" to "https://www.nme.com/news/music/feed",
        "Consequence" to "https://consequence.net/category/music/feed/",
        "uDiscover" to "https://www.udiscovermusic.com/feed/",
        "XXL" to "https://www.xxlmag.com/feed/",
    )

    suspend fun about(artists: List<String>): List<Story> = withContext(Dispatchers.IO) {
        coroutineScope {
            val names = artists.take(4).joinToString(" OR ") { "\"$it\"" }
            val mine = async { if (names.isEmpty()) emptyList() else google("($names) music").take(8) }
            val home = async { google("music new song OR album OR concert").take(14) }
            /* what the whole world is reading, whatever this phone's country */
            val globe = async { google("music tour OR album OR awards OR festival", "US").take(20) }
            val world = magazines.map { (name, url) -> async { feed(url, name).take(10) } }
            val pictured = world.awaitAll().flatten().sortedByDescending { it.at }
            val rest = (mine.await() + home.await() + globe.await()).sortedByDescending { it.at }
            /* two with pictures, then one without, so neither crowds the other out */
            val mixed = buildList {
                val a = pictured.iterator()
                val b = rest.iterator()
                while (a.hasNext() || b.hasNext()) {
                    repeat(2) { if (a.hasNext()) add(a.next()) }
                    if (b.hasNext()) add(b.next())
                }
            }
            mixed.distinctBy { it.title }.distinctBy { it.link }
        }
    }

    private fun google(query: String, country: String = Locale.getDefault().country.ifBlank { "IN" }): List<Story> {
        val url = "https://news.google.com/rss/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", "$query when:14d")
            .addQueryParameter("hl", "en-$country")
            .addQueryParameter("gl", country)
            .addQueryParameter("ceid", "$country:en")
            .build()
        return feed(url.toString(), "")
    }

    private val img = Regex("<img[^>]+src=[\"'](https://[^\"']+)[\"']")

    /* reads any RSS feed; a feed that breaks half way still gives what came before */
    private fun feed(url: String, name: String): List<Story> {
        val out = ArrayList<Story>()
        runCatching {
            val request = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Android) Crescendo").build()
            val body = http.newCall(request).execute().use { if (it.isSuccessful) it.body?.string().orEmpty() else "" }
            val parser = Xml.newPullParser()
            runCatching { parser.setFeature("http://xmlpull.org/v1/doc/features.html#relaxed", true) }
            parser.setInput(body.trimStart().reader())
            var inside = false
            var title = ""
            var link = ""
            var source = ""
            var date = ""
            var text = ""
            var picture: String? = null
            var tag = ""
            while (parser.next() != XmlPullParser.END_DOCUMENT) {
                when (parser.eventType) {
                    XmlPullParser.START_TAG -> {
                        tag = parser.name
                        if (tag == "item") { inside = true; title = ""; link = ""; source = ""; date = ""; text = ""; picture = null }
                        if (inside && picture == null && (tag == "media:content" || tag == "media:thumbnail" || tag == "enclosure")) {
                            val address = parser.getAttributeValue(null, "url")
                            val type = parser.getAttributeValue(null, "type").orEmpty()
                            if (address != null && address.startsWith("https") && (type.isEmpty() || type.startsWith("image"))) picture = address
                        }
                    }
                    XmlPullParser.TEXT -> if (inside) when (tag) {
                        "title" -> title += parser.text
                        "link" -> link += parser.text
                        "source" -> source += parser.text
                        "pubDate" -> date += parser.text
                        "description", "content:encoded" -> text += parser.text
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "item") {
                            inside = false
                            val from = source.trim().ifEmpty { name }
                            val at = runCatching { SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).parse(date.trim())?.time }.getOrNull() ?: 0L
                            /* Google's own descriptions hold only its logo, so magazines alone are searched */
                            val shown = picture ?: if (name.isNotEmpty()) img.find(text)?.groupValues?.get(1) else null
                            if (link.trim().startsWith("http")) out += Story(
                                title.removeSuffix(" - $from").trim(), link.trim(), from, date.trim().take(16), shown, at,
                            )
                        }
                        tag = ""
                    }
                }
            }
        }
        return out
    }
}

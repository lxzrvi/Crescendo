package com.lxzrvi.crescendo.data

import android.util.Xml
import com.lxzrvi.crescendo.core.cri.extractor.NewPipeAdapter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser

data class Story(val title: String, val link: String, val source: String, val date: String)

/** Headlines from the music world, read from Google News' public RSS feed. */
object MusicNews {
    private val http by lazy { NewPipeAdapter.defaultClient() }

    suspend fun about(artists: List<String>): List<Story> = withContext(Dispatchers.IO) {
        val names = artists.take(4).joinToString(" OR ") { "\"$it\"" }
        val mine = if (names.isEmpty()) emptyList() else read("($names) music").take(8)
        val world = read("music new song OR album OR concert").take(14)
        (mine + world).distinctBy { it.title }.distinctBy { it.link }
    }

    private fun read(query: String): List<Story> = runCatching {
        val country = Locale.getDefault().country.ifBlank { "IN" }
        val url = "https://news.google.com/rss/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", "$query when:14d")
            .addQueryParameter("hl", "en-$country")
            .addQueryParameter("gl", country)
            .addQueryParameter("ceid", "$country:en")
            .build()
        val body = http.newCall(Request.Builder().url(url).build()).execute().use { it.body?.string().orEmpty() }
        val parser = Xml.newPullParser()
        parser.setInput(body.reader())
        val out = ArrayList<Story>()
        var inside = false
        var title = ""
        var link = ""
        var source = ""
        var date = ""
        var tag = ""
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> {
                    tag = parser.name
                    if (tag == "item") { inside = true; title = ""; link = ""; source = ""; date = "" }
                }
                XmlPullParser.TEXT -> if (inside) when (tag) {
                    "title" -> title += parser.text
                    "link" -> link += parser.text
                    "source" -> source += parser.text
                    "pubDate" -> date += parser.text
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "item") {
                        inside = false
                        if (link.startsWith("http")) out += Story(title.removeSuffix(" - $source").trim(), link.trim(), source.trim(), date.trim().take(16))
                    }
                    tag = ""
                }
            }
        }
        out
    }.getOrDefault(emptyList())
}

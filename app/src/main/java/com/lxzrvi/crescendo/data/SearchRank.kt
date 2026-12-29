package com.lxzrvi.crescendo.data

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONArray

/** What people search for that starts like this. */
fun completions(query: String): List<String> {
    val address = "https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&ie=utf-8&oe=utf-8&q=" +
        URLEncoder.encode(query, "UTF-8")
    val link = URL(address).openConnection() as HttpURLConnection
    link.connectTimeout = 2500
    link.readTimeout = 2500
    return try {
        val list = JSONArray(link.inputStream.bufferedReader().use { it.readText() }).getJSONArray(1)
        (0 until minOf(list.length(), 8)).map { list.getString(it) }
    } finally {
        link.disconnect()
    }
}

/** Puts what was most likely meant first: forgiving of typos, word order and missing words. */
object SearchRank {
    private val noise = setOf("song", "songs", "gana", "gaana", "ka", "ke", "ki", "the", "by", "wala", "wali", "video", "audio", "mp3")

    fun clean(text: String): String = text.lowercase().map { if (it.isLetterOrDigit() || it.category.code.startsWith("M")) it else ' ' }
        .joinToString("").trim().replace(Regex("\\s+"), " ")

    private fun words(query: String): List<String> {
        val all = clean(query).split(' ').filter { it.isNotEmpty() }
        return all.filterNot { it in noise }.ifEmpty { all }
    }

    /** At most one letter wrong, missing or extra (two for long words). */
    private fun near(a: String, b: String): Boolean {
        val limit = if (a.length >= 8) 2 else if (a.length >= 4) 1 else 0
        if (limit == 0 || kotlin.math.abs(a.length - b.length) > limit) return false
        var row = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val next = IntArray(b.length + 1)
            next[0] = i
            for (j in 1..b.length) next[j] = minOf(next[j - 1] + 1, row[j] + 1, row[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            row = next
        }
        return row[b.length] <= limit
    }

    private fun hit(word: String, inside: List<String>): Float = when {
        inside.any { it == word } -> 3f
        inside.any { it.startsWith(word) } -> 2f
        inside.any { it.contains(word) } -> 1.3f
        inside.any { near(word, it) || (it.length > word.length && near(word, it.take(word.length))) } -> 1.2f
        else -> 0f
    }

    fun score(query: String, title: String, by: String): Float {
        val words = words(query)
        if (words.isEmpty()) return 0f
        val name = clean(title)
        val maker = clean(by)
        val inName = name.split(' ')
        val inMaker = maker.split(' ')
        var total = 0f
        words.forEach { total += maxOf(hit(it, inName), hit(it, inMaker) * .7f) }
        total /= words.size
        val whole = words.joinToString(" ")
        if (name == whole) total += 3f else if (name.startsWith(whole)) total += 1.5f else if (whole in name) total += .8f
        return total
    }

    /** The service's own order still counts; matching words move a result up. */
    fun <T> sort(query: String, items: List<T>, title: (T) -> String, by: (T) -> String): List<T> =
        items.withIndex().sortedByDescending { (i, item) -> score(query, title(item), by(item)) + 2.5f / (1f + i * .2f) }.map { it.value }
}

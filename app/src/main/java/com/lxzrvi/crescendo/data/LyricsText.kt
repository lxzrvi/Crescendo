package com.lxzrvi.crescendo.data

/** Timestamps are absolute playback milliseconds, not line numbers. */
internal data class LyricLine(val timeMs: Long, val text: String)
internal data class LyricsDocument(
    val synced: List<LyricLine> = emptyList(),
    val plain: String? = null,
    val source: String,
)

private val lrcTime = Regex("\\[(\\d{1,4}):(\\d{2})(?:[.:](\\d{1,3}))?\\]")
private val lrcOffset = Regex("(?i)^\\s*\\[offset:([+-]?\\d+)\\]\\s*$")
private val lrcMetadata = Regex("(?i)^\\s*\\[(ar|al|ti|au|by|re|ve|length|offset):[^]]*]\\s*$")
private val wordTime = Regex("<\\d{1,4}:\\d{2}(?:[.:]\\d{1,3})?>")

/** Parse common LRC files, including repeated timestamps and millisecond offsets. */
internal fun parseLyricsText(raw: String, source: String): LyricsDocument? {
    val text = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
    val rows = text.lines()
    val offset = rows.firstNotNullOfOrNull { lrcOffset.matchEntire(it)?.groupValues?.get(1)?.toLongOrNull() }
        ?.coerceIn(-3_600_000L, 3_600_000L) ?: 0L
    val synced = ArrayList<LyricLine>()
    for (row in rows) {
        val matches = lrcTime.findAll(row).toList()
        if (matches.isEmpty()) continue
        val words = wordTime.replace(lrcTime.replace(row, ""), "").trim()
        if (words.isBlank()) continue
        for (match in matches) {
            val minutes = match.groupValues[1].toLongOrNull() ?: continue
            val seconds = match.groupValues[2].toLongOrNull() ?: continue
            if (seconds >= 60) continue
            val fractional = match.groupValues[3]
            val millis = when (fractional.length) {
                1 -> (fractional.toLongOrNull() ?: 0L) * 100L
                2 -> (fractional.toLongOrNull() ?: 0L) * 10L
                3 -> fractional.toLongOrNull() ?: 0L
                else -> 0L
            }
            synced.add(LyricLine((minutes * 60_000L + seconds * 1_000L + millis + offset).coerceAtLeast(0L), words))
        }
    }
    if (synced.isNotEmpty()) return LyricsDocument(synced = synced.sortedBy { it.timeMs }, source = source)
    val plain = rows.filterNot { lrcMetadata.matches(it) }.joinToString("\n").trim()
    return plain.takeIf { it.isNotBlank() }?.let { LyricsDocument(plain = it, source = source) }
}

/** Index of the most recently started line; -1 before the first timestamp. */
internal fun activeLyricIndex(lines: List<LyricLine>, positionMs: Long): Int {
    var low = 0
    var high = lines.size
    while (low < high) {
        val mid = (low + high) ushr 1
        if (lines[mid].timeMs <= positionMs) low = mid + 1 else high = mid
    }
    return low - 1
}

/** Conservative fallback matching: exact title/artist and duration within five seconds. */
internal data class LyricsMetadata(val title: String, val artist: String, val album: String, val durationMs: Long)

internal fun lyricsMatchScore(expected: LyricsMetadata, candidate: LyricsMetadata): Double? {
    fun normalize(value: String) = value.trim().lowercase().replace(Regex("\\s+"), " ")
    if (normalize(expected.title) != normalize(candidate.title) ||
        normalize(expected.artist) != normalize(candidate.artist)) return null
    if (expected.durationMs > 0L && (candidate.durationMs <= 0L ||
            kotlin.math.abs(candidate.durationMs - expected.durationMs) > 5_000L)) return null
    val albumPenalty = if (normalize(expected.album) == normalize(candidate.album)) 0.0 else 10.0
    val durationPenalty = if (expected.durationMs > 0L)
        kotlin.math.abs(candidate.durationMs - expected.durationMs) / 1_000.0 else 0.0
    return albumPenalty + durationPenalty
}

/** Online-provider responses are only a short-lived cache, not an offline archive. */
internal fun isOnlineLyricsCacheFresh(modifiedAtMs: Long, nowMs: Long): Boolean =
    modifiedAtMs > 0L && nowMs >= modifiedAtMs && nowMs - modifiedAtMs < 24L * 60L * 60L * 1_000L

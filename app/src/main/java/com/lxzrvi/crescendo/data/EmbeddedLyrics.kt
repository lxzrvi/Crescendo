package com.lxzrvi.crescendo.data

import java.nio.charset.Charset

internal const val MAX_ID3_LYRICS_BYTES = 2 * 1024 * 1024

/** Size of a bounded ID3v2.3/2.4 tag, including its 10-byte header. */
internal fun id3TagLength(header: ByteArray): Int? {
    if (header.size < 10 || header[0] != 'I'.code.toByte() || header[1] != 'D'.code.toByte() ||
        header[2] != '3'.code.toByte()) return null
    val version = header[3].toInt() and 0xff
    if (version != 3 && version != 4) return null
    val size = synchsafe(header, 6) ?: return null
    return (size + 10).takeIf { it in 10..MAX_ID3_LYRICS_BYTES }
}

/**
 * Read ID3 USLT and millisecond SYLT frames without scanning or loading audio.
 * Unknown, compressed, encrypted or unsynchronised tags are ignored safely;
 * they can still use a chosen local file or the online fallback.
 */
internal fun parseEmbeddedId3Lyrics(bytes: ByteArray): LyricsDocument? {
    val total = id3TagLength(bytes) ?: return null
    if (bytes.size < total) return null
    val version = bytes[3].toInt() and 0xff
    val headerFlags = bytes[5].toInt() and 0xff
    if (headerFlags and 0x80 != 0) return null // Whole-tag unsynchronisation.
    var cursor = 10
    if (headerFlags and 0x40 != 0) {
        if (cursor + 4 > total) return null
        val extended = if (version == 4) synchsafe(bytes, cursor) else bigEndianInt(bytes, cursor)
        if (extended == null || extended < 4) return null
        cursor += if (version == 4) extended else extended + 4
        if (cursor > total) return null
    }
    var unsynced: LyricsDocument? = null
    while (cursor + 10 <= total) {
        val id = String(bytes, cursor, 4, Charsets.ISO_8859_1)
        if (id.any { it !in 'A'..'Z' && it !in '0'..'9' }) break
        val length = if (version == 4) synchsafe(bytes, cursor + 4) else bigEndianInt(bytes, cursor + 4)
        if (length == null || length < 0 || length > total - cursor - 10) break
        val formatFlags = bytes[cursor + 9].toInt() and 0xff
        // Skip frames using compression, encryption, grouping, data-length or per-frame unsync.
        val unsupported = if (version == 3) formatFlags and 0xe0 != 0 else formatFlags and 0x4f != 0
        val start = cursor + 10
        val end = start + length
        if (!unsupported && (id == "USLT" || id == "SYLT")) {
            val frame = bytes.copyOfRange(start, end)
            if (id == "SYLT") parseSylt(frame)?.let { return it }
            if (id == "USLT" && unsynced == null) unsynced = parseUslt(frame)
        }
        cursor = end
    }
    return unsynced
}

private fun parseUslt(frame: ByteArray): LyricsDocument? {
    if (frame.size < 5) return null
    val encoding = frame[0].toInt() and 0xff
    val afterDescription = afterTerminator(frame, 4, encoding) ?: return null
    val words = decodeId3(frame, afterDescription, frame.size, encoding) ?: return null
    return parseLyricsText(words, "Embedded lyrics")
}

private fun parseSylt(frame: ByteArray): LyricsDocument? {
    if (frame.size < 7) return null
    val encoding = frame[0].toInt() and 0xff
    if ((frame[4].toInt() and 0xff) != 2) return null // Only absolute milliseconds, not MPEG frame numbers.
    var cursor = afterTerminator(frame, 6, encoding) ?: return null
    val lines = ArrayList<LyricLine>()
    while (cursor < frame.size) {
        val next = afterTerminator(frame, cursor, encoding) ?: break
        val terminatorSize = if (encoding == 1 || encoding == 2) 2 else 1
        if (next + 4 > frame.size) break
        val words = decodeId3(frame, cursor, next - terminatorSize, encoding)?.trim().orEmpty()
        val timestamp = bigEndianInt(frame, next) ?: break
        if (timestamp >= 0 && words.isNotEmpty()) lines.add(LyricLine(timestamp.toLong(), words))
        cursor = next + 4
    }
    return lines.takeIf { it.isNotEmpty() }?.let {
        LyricsDocument(synced = it.sortedBy { line -> line.timeMs }, source = "Embedded lyrics")
    }
}

private fun afterTerminator(bytes: ByteArray, start: Int, encoding: Int): Int? {
    if (encoding !in 0..3 || start > bytes.size) return null
    val step = if (encoding == 1 || encoding == 2) 2 else 1
    var i = start
    while (i + step <= bytes.size) {
        if (bytes[i] == 0.toByte() && (step == 1 || bytes[i + 1] == 0.toByte())) return i + step
        i += step
    }
    return null
}

private fun decodeId3(bytes: ByteArray, start: Int, end: Int, encoding: Int): String? {
    if (start < 0 || end < start || end > bytes.size) return null
    val charset: Charset = when (encoding) {
        0 -> Charsets.ISO_8859_1
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> Charsets.UTF_8
        else -> return null
    }
    return String(bytes, start, end - start, charset).trim('\u0000', '\uFEFF', ' ', '\n', '\r')
}

private fun synchsafe(bytes: ByteArray, start: Int): Int? {
    if (start < 0 || start + 4 > bytes.size) return null
    var value = 0
    for (index in start until start + 4) {
        val part = bytes[index].toInt() and 0xff
        if (part and 0x80 != 0) return null
        value = (value shl 7) or part
    }
    return value
}

private fun bigEndianInt(bytes: ByteArray, start: Int): Int? {
    if (start < 0 || start + 4 > bytes.size) return null
    var value = 0
    for (index in start until start + 4) value = (value shl 8) or (bytes[index].toInt() and 0xff)
    return value
}

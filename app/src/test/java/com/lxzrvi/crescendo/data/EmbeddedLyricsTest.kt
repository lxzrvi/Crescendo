package com.lxzrvi.crescendo.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EmbeddedLyricsTest {
    private fun be(value: Int) = byteArrayOf((value ushr 24).toByte(), (value ushr 16).toByte(),
        (value ushr 8).toByte(), value.toByte())
    private fun safe(value: Int) = byteArrayOf(((value ushr 21) and 0x7f).toByte(),
        ((value ushr 14) and 0x7f).toByte(), ((value ushr 7) and 0x7f).toByte(), (value and 0x7f).toByte())
    private fun frame(id: String, payload: ByteArray, version: Int = 3): ByteArray =
        id.toByteArray(Charsets.ISO_8859_1) + (if (version == 4) safe(payload.size) else be(payload.size)) +
            byteArrayOf(0, 0) + payload
    private fun tag(body: ByteArray, version: Int = 3, flags: Byte = 0): ByteArray =
        "ID3".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(version.toByte(), 0, flags) + safe(body.size) + body

    @Test fun readsBoundedUsltTextFromId3v23AndId3v24() {
        val payload = byteArrayOf(3) + "eng".toByteArray() + byteArrayOf(0) + "One\nTwo".toByteArray()
        for (version in listOf(3, 4)) {
            val bytes = tag(frame("USLT", payload, version), version)
            assertEquals(bytes.size, id3TagLength(bytes))
            val result = parseEmbeddedId3Lyrics(bytes)!!
            assertEquals("One\nTwo", result.plain)
            assertEquals("Embedded lyrics", result.source)
        }
    }

    @Test fun prefersMillisecondSyltOverUnsynchronisedLyrics() {
        val plain = byteArrayOf(3) + "eng".toByteArray() + byteArrayOf(0) + "plain".toByteArray()
        val timed = byteArrayOf(3) + "eng".toByteArray() + byteArrayOf(2, 1, 0) +
            "First".toByteArray() + byteArrayOf(0) + be(1_200) +
            "Second".toByteArray() + byteArrayOf(0) + be(2_500)
        val result = parseEmbeddedId3Lyrics(tag(frame("USLT", plain) + frame("SYLT", timed)))!!
        assertEquals(listOf(LyricLine(1_200, "First"), LyricLine(2_500, "Second")), result.synced)
        assertNull(result.plain)
    }

    @Test fun unsupportedOrTruncatedTagsAreIgnoredRatherThanReadingAudio() {
        val payload = byteArrayOf(3) + "eng".toByteArray() + byteArrayOf(0) + "text".toByteArray()
        val valid = tag(frame("USLT", payload))
        assertNull(parseEmbeddedId3Lyrics(valid.copyOf(valid.size - 1)))
        assertNull(parseEmbeddedId3Lyrics(tag(frame("USLT", payload), flags = 0x80.toByte())))
        assertNull(id3TagLength("not an ID3 header".toByteArray()))
        val huge = "ID3".toByteArray() + byteArrayOf(3, 0, 0) + safe(MAX_ID3_LYRICS_BYTES)
        assertNull(id3TagLength(huge))
    }
}

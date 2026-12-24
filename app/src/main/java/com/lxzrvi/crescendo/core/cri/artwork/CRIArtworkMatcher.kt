package com.lxzrvi.crescendo.core.cri.artwork

import com.lxzrvi.crescendo.data.Track

/**
 * Decides whether a search hit really is the track we asked about. Titles/artists are normalised
 * (lower-case, brackets / "feat." / symbols stripped) and the artist must match – a wrong-artist cover is
 * worse than no cover at all.
 */
object CRIArtworkMatcher {
    const val MIN_SCORE = .5f

    private val brackets = Regex("""[\(\[\{][^\)\]\}]*[\)\]\}]""")
    private val feat = Regex("""\b(feat|ft|featuring|with|prod)\b\.?.*$""")
    private val suffix = Regex("""\s[-–|]\s.*$""")
    private val symbols = Regex("""[^\p{L}\p{N}\s]""")
    private val spaces = Regex("""\s+""")
    private val artistSplit = Regex("""\s*(,|&|\+|/| x | and | y | & |;)\s*""", RegexOption.IGNORE_CASE)
    private val noise = setOf("official", "video", "audio", "lyrics", "lyric", "remastered", "remaster", "version", "edit", "mix", "the", "a")

    fun normalize(s: String): String = s.lowercase()
        .replace(brackets, " ")
        .replace(suffix, " ")
        .replace(feat, " ")
        .replace(symbols, " ")
        .replace(spaces, " ")
        .trim()

    fun primaryArtist(artist: String): String = normalize(artist.split(artistSplit).firstOrNull() ?: artist)

    private fun tokens(s: String) = normalize(s).split(' ').filter { it.isNotBlank() && it !in noise }.toSet()

    fun artistMatches(expected: String, candidate: String): Boolean {
        val e = primaryArtist(expected)
        val c = normalize(candidate)
        if (e.isBlank() || c.isBlank()) return false
        if (e == c || c.contains(e) || e.contains(c)) return true
        val et = tokens(e); val ct = tokens(candidate)
        if (et.isEmpty() || ct.isEmpty()) return false
        return (et intersect ct).size.toFloat() / minOf(et.size, ct.size) >= .5f
    }

    fun titleScore(expected: String, candidate: String): Float {
        val e = normalize(expected); val c = normalize(candidate)
        if (e.isBlank() || c.isBlank()) return 0f
        if (e == c) return 1f
        if (c.contains(e) || e.contains(c)) return .85f
        val et = tokens(e); val ct = tokens(c)
        if (et.isEmpty() || ct.isEmpty()) return 0f
        return (et intersect ct).size.toFloat() / (et union ct).size
    }

    /** 0 when the artist does not match, otherwise the title similarity (0..1). */
    fun score(track: Track, candidateTitle: String?, candidateArtist: String?): Float {
        if (candidateTitle.isNullOrBlank() || candidateArtist.isNullOrBlank()) return 0f
        if (!artistMatches(track.artist, candidateArtist)) return 0f
        return titleScore(track.title, candidateTitle)
    }

    fun accepts(track: Track, candidateTitle: String?, candidateArtist: String?) =
        score(track, candidateTitle, candidateArtist) >= MIN_SCORE
}

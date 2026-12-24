package com.lxzrvi.crescendo.core.cri.artwork

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs

/**
 * Generated placeholder: a soft gradient keyed by the track id plus the initials of the title.
 * Used instantly while the resolver works and permanently when every source comes up empty.
 */
object CRIArtworkFallback {
    val palettes: List<List<Color>> = listOf(
        listOf(0xFF1A0B38, 0xFF06B6D4, 0xFFF43F5E, 0xFFF59E0B),
        listOf(0xFF052E3A, 0xFF3B82F6, 0xFF34D399, 0xFFA855F7),
        listOf(0xFF3B0724, 0xFFE11D48, 0xFFFDE047, 0xFFA21CAF),
        listOf(0xFF052E16, 0xFF14B8A6, 0xFFEAB308, 0xFF0EA5E9),
    ).map { set -> set.map { Color(it) } }

    fun colors(id: String): List<Color> = palettes[abs(id.hashCode()) % palettes.size]

    fun initials(title: String, artist: String = ""): String {
        val words = title.split(Regex("""[\s\-–_/]+""")).map { it.trim { c -> !c.isLetterOrDigit() } }.filter { it.isNotBlank() }
        val s = when {
            words.size >= 2 -> "${words[0].first()}${words[1].first()}"
            words.size == 1 -> words[0].take(2)
            artist.isNotBlank() -> artist.take(2)
            else -> "♪"
        }
        return s.uppercase()
    }

    /** Gradient tile (512 px). [text] = initials; empty string draws only the gradient. */
    fun bitmap(c: List<Color>, text: String = "", size: Int = 512): Bitmap {
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b)
        val k = size / 512f
        cv.drawColor(c[0].toArgb())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        listOf(Triple(80f, 440f, c[1]), Triple(430f, 420f, c[2]), Triple(370f, 100f, c[3])).forEach { (x, y, col) ->
            paint.shader = RadialGradient(
                x * k, y * k, 300f * k, intArrayOf(col.toArgb(), col.toArgb(), col.copy(0f).toArgb()),
                floatArrayOf(0f, 10f / 300f, 1f), Shader.TileMode.CLAMP,
            )
            cv.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        }
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * k
        paint.color = 0x30FFFFFF
        cv.drawCircle(256f * k, 215f * k, 170f * k, paint)
        if (text.isNotBlank()) {
            paint.style = Paint.Style.FILL
            paint.color = 0xCCFFFFFF.toInt()
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = (if (text.length > 1) 150f else 190f) * k
            paint.textAlign = Paint.Align.CENTER
            paint.letterSpacing = -.03f
            val y = 215f * k - (paint.descent() + paint.ascent()) / 2
            cv.drawText(text, 256f * k, y, paint)
        }
        return b
    }

    fun bitmap(trackId: String, title: String, artist: String): Bitmap =
        bitmap(colors(trackId), if (CRIArtworkSettings.generatedPlaceholder) initials(title, artist) else "")
}

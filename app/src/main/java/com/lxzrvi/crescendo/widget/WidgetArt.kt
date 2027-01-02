package com.lxzrvi.crescendo.widget

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.max
import kotlin.math.min

/** What is playing, and what it looks like. */
internal class Scene(
    val title: String,
    val artist: String,
    val cover: Bitmap?,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val liked: Boolean,
    val accent: Int,
)

/**
 * Widgets are drawn here as pictures, because a home screen cannot lay out free positions, fades or a
 * record by itself.
 */
internal object WidgetArt {
    private val regular = Typeface.create("sans-serif", Typeface.NORMAL)
    private val strong = Typeface.create("sans-serif-medium", Typeface.BOLD)

    private fun paint(color: Int = Color.WHITE) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.color = color }

    private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

    private fun mix(a: Int, b: Int, t: Float) = Color.rgb(
        mix(Color.red(a).toFloat(), Color.red(b).toFloat(), t).toInt(),
        mix(Color.green(a).toFloat(), Color.green(b).toFloat(), t).toInt(),
        mix(Color.blue(a).toFloat(), Color.blue(b).toFloat(), t).toInt(),
    )

    private fun time(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
    }

    /* the middle of the picture fills [into], with rounded corners */
    private fun picture(canvas: Canvas, art: Bitmap?, into: RectF, radius: Float, plain: Int) {
        if (art == null) {
            canvas.drawRoundRect(into, radius, radius, paint(plain))
            return
        }
        val scale = max(into.width() / art.width, into.height() / art.height)
        val shader = BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        shader.setLocalMatrix(Matrix().apply {
            setScale(scale, scale)
            postTranslate(into.centerX() - art.width * scale / 2, into.centerY() - art.height * scale / 2)
        })
        canvas.drawRoundRect(into, radius, radius, paint().apply { this.shader = shader })
    }

    // ------------------------------------------------------------------ the disc widget

    /**
     * Where the record turns on a widget of this shape: always in the upper part, wholly inside the
     * card, and as large as the shape allows. Returns its middle and its radius.
     */
    fun record(width: Float, height: Float): Triple<Float, Float, Float> {
        val edge = min(width, height) * .07f
        val across = max(2f, min(width - edge * 2, height * .6f))
        return Triple(width / 2, max(edge + across / 2, height * .3f), across / 2)
    }

    /** The record alone, with its hub: this is the picture that turns. */
    fun disc(cover: Bitmap?, accent: Int, size: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val mid = size / 2f
        val r = mid - 1f
        picture(canvas, cover, RectF(mid - r, mid - r, mid + r, mid + r), r, mix(accent, Color.BLACK, .4f))
        fun hub(part: Float, color: Int) = canvas.drawCircle(mid, mid, size * part, paint(color))
        hub(.146f, Color.argb(235, 250, 250, 252))
        hub(.138f, Color.rgb(152, 148, 162))
        hub(.092f, Color.rgb(205, 203, 210))
        hub(.072f, Color.rgb(238, 237, 240))
        return out
    }

    /**
     * The card under the record. [open] 0 is the record turning above the words; 1 is the whole cover,
     * uncut and larger. [record] asks for the record to be painted too (while it is not turning).
     */
    fun card(s: Scene, width: Int, height: Int, corners: Float, dark: Boolean, open: Float, record: Boolean): Bitmap {
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val w = width.toFloat()
        val h = height.toFloat()
        val box = RectF(0f, 0f, w, h)
        val radius = min(w, h) * (.04f + corners * .3f)
        canvas.clipPath(Path().apply { addRoundRect(box, radius, radius, Path.Direction.CW) })
        val ground = if (dark) Color.rgb(34, 33, 36) else Color.rgb(214, 212, 215)
        val ink = if (dark) Color.WHITE else Color.rgb(8, 8, 10)
        val soft = if (dark) Color.rgb(150, 148, 154) else Color.rgb(112, 110, 114)
        canvas.drawRect(box, paint(ground))
        val t = open.coerceIn(0f, 1f)
        val eased = t * t * (3 - 2 * t)
        val unit = min(w, h)
        val edge = unit * .07f
        val (cx, cy, r) = record(w, h)

        /* the whole cover keeps its own shape, whatever that is */
        val art = s.cover
        val ratio = if (art == null) 1f else art.width.toFloat() / art.height
        val side = max(2f, min(w - edge * 2, h * .66f))
        val fw = if (ratio >= 1f) side else side * ratio
        val fh = if (ratio >= 1f) side / ratio else side
        val mid = edge + side / 2

        if (t < 1f) {
            /* the record's shadow lies on the card and does not turn with it */
            canvas.drawCircle(cx, cy + unit * .02f, r * .98f, paint(ground).apply {
                setShadowLayer(unit * .06f, 0f, unit * .02f, Color.argb((110 * (1 - eased)).toInt(), 0, 0, 0))
            })
        }

        /* the words take the room left underneath: as many lines as fit, in the middle of it */
        val top = mix(cy + r, mid + fh / 2, eased)
        val room = max(1f, h - edge * .5f - top)
        val most = min(w * .12f, h * .068f)
        val wanted = if (room >= most * 4.1f) 3 else if (room >= most * 2.7f) 2 else 1
        val count = if (t > .5f) min(wanted, 2) else wanted
        val size = min(most, room / 1.4f)
        val step = size * 1.3f
        var baseline = top + (room - step * count) / 2 + size

        fun line(text: String, color: Int, face: Typeface) {
            val p = paint(color).apply { textSize = size; typeface = face }
            var shown = text
            if (p.measureText(shown) > w * .86f) shown = shown.take(p.breakText(shown, true, w * .82f, null)) + "…"
            canvas.drawText(shown, w / 2 - p.measureText(shown) / 2, baseline, p)
            baseline += step
        }

        if (count >= 2) line(s.artist.ifEmpty { "Crescendo" }, soft, regular)
        line(s.title.ifEmpty { "Nothing playing" }, ink, strong)
        if (count >= 3) line(time(s.positionMs) + " / " + time(s.durationMs), mix(ground, soft, 1 - eased), regular)

        if (record || t > 0f) {
            val into = RectF(
                mix(cx - r, w / 2 - fw / 2, eased), mix(cy - r, mid - fh / 2, eased),
                mix(cx + r, w / 2 + fw / 2, eased), mix(cy + r, mid + fh / 2, eased),
            )
            picture(canvas, art, into, mix(r, min(fw, fh) * .08f, eased), mix(s.accent, Color.BLACK, .4f))
            val gone = 1 - eased
            if (gone > 0f) {
                fun hub(part: Float, color: Int) = canvas.drawCircle(into.centerX(), into.centerY(), 2 * r * part * gone, paint(color))
                hub(.146f, Color.argb((235 * gone).toInt(), 250, 250, 252))
                hub(.138f, Color.argb((255 * gone).toInt(), 152, 148, 162))
                hub(.092f, Color.argb((255 * gone).toInt(), 205, 203, 210))
                hub(.072f, Color.argb((255 * gone).toInt(), 238, 237, 240))
            }
        }
        return out
    }
}

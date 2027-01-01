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

    private fun stroke(color: Int, width: Float) = paint(color).apply {
        style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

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

    /** Where the record hangs on a card of this size: the middle of it and how far it reaches. */
    fun record(width: Float, height: Float): Triple<Float, Float, Float> =
        Triple(width / 2, -height * .043f, min(width, height * 1.1f) * .48f)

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
     * The card under the record. [open] 0 is the record hanging from the top; 1 is the whole cover,
     * uncut, in the middle. [record] asks for the record to be painted too (while it is on the move).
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
        val (cx, cy, r) = record(w, h)

        fun middle(text: String, baseline: Float, size: Float, color: Int, face: Typeface) {
            val p = paint(color).apply { textSize = size; typeface = face }
            var shown = text
            if (p.measureText(shown) > w * .86f) shown = shown.take(p.breakText(shown, true, w * .82f, null)) + "…"
            canvas.drawText(shown, w / 2 - p.measureText(shown) / 2, baseline, p)
        }

        if (t < 1f) {
            /* the record's shadow lies on the card and does not turn with it */
            canvas.drawCircle(cx, cy + unit * .03f, r * .98f, paint(ground).apply {
                setShadowLayer(unit * .09f, 0f, unit * .03f, Color.argb((110 * (1 - eased)).toInt(), 0, 0, 0))
            })
        }
        /* the text slides from under the record to under the cover */
        val by = mix(h * .69f, h * .85f, eased)
        middle(s.artist.ifEmpty { "Crescendo" }, by, unit * .058f, soft, regular)
        middle(s.title.ifEmpty { "Nothing playing" }, by + unit * .075f, unit * .062f, ink, strong)
        if (t < 1f) {
            val all = time(s.positionMs) + " / " + time(s.durationMs)
            middle(all, h * .89f, unit * .054f, mix(ground, soft, 1 - eased), regular)
        }

        if (record || t > 0f) {
            /* the whole cover keeps its own shape, whatever that is */
            val art = s.cover
            val ratio = if (art == null) 1f else art.width.toFloat() / art.height
            val side = min(w * .82f, h * .70f)
            val fw = if (ratio >= 1f) side else side * ratio
            val fh = if (ratio >= 1f) side / ratio else side
            val mid = h * .40f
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

    // ------------------------------------------------------------------ the studio widget

    /** The card inside the widget, and the room inside the card. [dp] is pixels per dp. */
    private fun rooms(c: Studio, w: Float, h: Float, dp: Float): Pair<RectF, RectF> {
        val card = RectF(c.left * dp, c.top * dp, w - c.right * dp, h - c.bottom * dp)
        if (card.width() < 20f) { card.left = 0f; card.right = w }
        if (card.height() < 20f) { card.top = 0f; card.bottom = h }
        val inner = RectF(card.left + c.padX * dp, card.top + c.padY * dp, card.right - c.padX * dp, card.bottom - c.padY * dp)
        if (inner.width() < 10f) { inner.left = card.left; inner.right = card.right }
        if (inner.height() < 10f) { inner.top = card.top; inner.bottom = card.bottom }
        return card to inner
    }

    /* one size for everything to grow from, so a wide thin card and a square one both look right */
    private fun unit(inner: RectF) = min(inner.height(), inner.width() / 4.4f)

    private fun textSize(part: Part, spot: Spot, unit: Float) = unit * spot.size * when (part) {
        Part.Title -> .25f
        Part.Artist -> .19f
        else -> .22f
    }

    private fun words(part: Part, s: Scene) = when (part) {
        Part.Title -> s.title.ifEmpty { "Nothing playing" }
        Part.Artist -> s.artist.ifEmpty { "Crescendo" }
        else -> "-" + time((s.durationMs - s.positionMs).coerceAtLeast(0))
    }

    /** Where each shown part is, in pixels. Used to draw it, to touch it and to drag it. */
    fun places(s: Scene, c: Studio, w: Float, h: Float, dp: Float): Map<Part, RectF> {
        val (_, inner) = rooms(c, w, h, dp)
        val unit = unit(inner)
        val out = LinkedHashMap<Part, RectF>()
        Part.entries.forEach { part ->
            val spot = c.spot(part)
            if (!spot.shown) return@forEach
            val x = inner.left + inner.width() * spot.x
            val y = inner.top + inner.height() * spot.y
            out[part] = when (part) {
                Part.Title, Part.Artist -> {
                    val size = textSize(part, spot, unit)
                    /* a name runs until the next thing on its own line */
                    val stop = Part.entries.filter { it != Part.Title && it != Part.Artist && c.spot(it).shown }
                        .map { inner.left + inner.width() * c.spot(it).x - unit * .3f * c.spot(it).size }
                        .filter { it > x + size }.minOrNull() ?: inner.right
                    val p = paint().apply { textSize = size; typeface = regular }
                    RectF(x, y - size * .6f, x + min(p.measureText(words(part, s)), stop - x), y + size * .6f)
                }
                Part.Cover -> {
                    val half = min(inner.height(), unit) * .5f * spot.size
                    RectF(x - half, y - half, x + half, y + half)
                }
                Part.Time -> {
                    val size = textSize(part, spot, unit)
                    val half = paint().apply { textSize = size; typeface = regular }.measureText(words(part, s)) / 2
                    RectF(x - half, y - size * .6f, x + half, y + size * .6f)
                }
                else -> {
                    val half = unit * .2f * spot.size
                    RectF(x - half, y - half, x + half, y + half)
                }
            }
        }
        return out
    }

    fun studio(s: Scene, c: Studio, width: Int, height: Int, dp: Float, chosen: Part? = null): Bitmap {
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val (card, _) = rooms(c, width.toFloat(), height.toFloat(), dp)
        val radius = min(card.width(), card.height()) * .5f * c.round
        val alpha = (c.cardAlpha * 255).toInt().coerceIn(0, 255)

        /* only the card fades; what stands on it stays solid */
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(card, radius, radius, Path.Direction.CW) })
        val art = s.cover
        if (c.background == 1 && art != null) {
            val blurred = blurred(art, c.blur)
            val scale = max(card.width() / blurred.width, card.height() / blurred.height)
            canvas.drawBitmap(blurred, Matrix().apply {
                setScale(scale, scale)
                postTranslate(card.centerX() - blurred.width * scale / 2, card.centerY() - blurred.height * scale / 2)
            }, paint().apply { this.alpha = alpha })
            /* a wash of the card colour keeps the words readable */
            canvas.drawRect(card, paint((c.card and 0x00FFFFFF) or ((alpha * 2 / 5) shl 24)))
        } else canvas.drawRect(card, paint((c.card and 0x00FFFFFF) or (alpha shl 24)))
        canvas.restore()

        val places = places(s, c, width.toFloat(), height.toFloat(), dp)
        places.forEach { (part, r) ->
            when (part) {
                Part.Cover -> picture(canvas, s.cover, r, r.width() * c.coverRound, mix(s.accent, Color.BLACK, .3f))
                Part.Title, Part.Artist, Part.Time -> {
                    val size = r.height() / 1.2f
                    val color = if (part == Part.Artist) (c.text and 0x00FFFFFF) or (0xBB shl 24) else c.text
                    val p = paint(color).apply { textSize = size; typeface = regular }
                    var shown = words(part, s)
                    if (part != Part.Time && p.measureText(shown) > r.width() + 1f) {
                        shown = shown.take(p.breakText(shown, true, max(0f, r.width() - p.measureText("…")), null)) + "…"
                    }
                    canvas.drawText(shown, r.left, r.centerY() + size * .36f, p)
                }
                else -> icon(canvas, part, r, c.buttons, s)
            }
        }
        chosen?.let { places[it] }?.let {
            val pad = 4 * dp
            canvas.drawRoundRect(RectF(it.left - pad, it.top - pad, it.right + pad, it.bottom + pad), pad * 2, pad * 2, stroke(0xFF3B82F6.toInt(), 1.5f * dp))
        }
        return out
    }

    private fun icon(canvas: Canvas, part: Part, r: RectF, color: Int, s: Scene) {
        val cx = r.centerX()
        val cy = r.centerY()
        val u = r.width() / 20f
        val line = stroke(color, 2.1f * u)
        fun path(build: Path.() -> Unit) = Path().apply(build)
        when (part) {
            Part.Previous, Part.Next -> {
                val way = if (part == Part.Next) 1f else -1f
                canvas.drawPath(path { moveTo(cx - 4 * u * way, cy - 8 * u); lineTo(cx + 4 * u * way, cy); lineTo(cx - 4 * u * way, cy + 8 * u) }, line)
            }
            Part.Like -> {
                val heart = path {
                    moveTo(cx, cy + 8 * u)
                    cubicTo(cx - 15 * u, cy - 1 * u, cx - 7 * u, cy - 12 * u, cx, cy - 4 * u)
                    cubicTo(cx + 7 * u, cy - 12 * u, cx + 15 * u, cy - 1 * u, cx, cy + 8 * u)
                    close()
                }
                canvas.drawPath(heart, if (s.liked) paint(color) else line)
            }
            Part.Add -> {
                canvas.drawRoundRect(RectF(cx - 9 * u, cy - 9 * u, cx + 9 * u, cy + 9 * u), 2.5f * u, 2.5f * u, line)
                canvas.drawLine(cx - 4 * u, cy, cx + 4 * u, cy, line)
                canvas.drawLine(cx, cy - 4 * u, cx, cy + 4 * u, line)
            }
            Part.Play -> if (s.playing) {
                canvas.drawLine(cx - 4 * u, cy - 7 * u, cx - 4 * u, cy + 7 * u, line)
                canvas.drawLine(cx + 4 * u, cy - 7 * u, cx + 4 * u, cy + 7 * u, line)
            } else canvas.drawPath(path { moveTo(cx - 5 * u, cy - 8 * u); lineTo(cx + 8 * u, cy); lineTo(cx - 5 * u, cy + 8 * u); close() }, paint(color))
            else -> Unit
        }
    }

    private var blurredOf: Pair<Bitmap, Float>? = null
    private var blurredAs: Bitmap? = null

    /** A small copy with each pixel averaged with its neighbours, three times over: a true soft blur once stretched. */
    @Synchronized
    private fun blurred(source: Bitmap, strength: Float): Bitmap {
        val known = blurredAs
        if (known != null && blurredOf?.first === source && blurredOf?.second == strength) return known
        val w = 120
        val h = max(1, 120 * source.height / source.width)
        val small = Bitmap.createScaledBitmap(source, w, h, true).copy(Bitmap.Config.ARGB_8888, true)
        val radius = (strength * 14).toInt()
        if (radius > 0) {
            val pixels = IntArray(w * h)
            small.getPixels(pixels, 0, w, 0, 0, w, h)
            val other = IntArray(w * h)
            repeat(3) {
                pass(pixels, other, w, h, radius, true)
                pass(other, pixels, w, h, radius, false)
            }
            small.setPixels(pixels, 0, w, 0, 0, w, h)
        }
        blurredOf = source to strength
        blurredAs = small
        return small
    }

    private fun pass(from: IntArray, to: IntArray, w: Int, h: Int, radius: Int, across: Boolean) {
        val long = if (across) w else h
        val rows = if (across) h else w
        val count = radius * 2 + 1
        for (row in 0 until rows) {
            fun at(i: Int): Int {
                val c = i.coerceIn(0, long - 1)
                return if (across) row * w + c else c * w + row
            }
            var r = 0; var g = 0; var b = 0
            for (i in -radius..radius) { val p = from[at(i)]; r += Color.red(p); g += Color.green(p); b += Color.blue(p) }
            for (i in 0 until long) {
                to[at(i)] = Color.rgb(r / count, g / count, b / count)
                val gone = from[at(i - radius)]
                val come = from[at(i + radius + 1)]
                r += Color.red(come) - Color.red(gone)
                g += Color.green(come) - Color.green(gone)
                b += Color.blue(come) - Color.blue(gone)
            }
        }
    }
}

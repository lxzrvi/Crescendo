package com.lxzrvi.crescendo.widget

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.max
import kotlin.math.min

/** Everything one picture of a widget is made from. */
internal class Scene(
    val style: WidgetStyle,
    val title: String,
    val artist: String,
    val cover: Bitmap?,
    val soft: Bitmap?,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val liked: Boolean,
    val accent: Int,
    val background: Int,
    val dim: Float,
    val corners: Float,
    val darkDisc: Boolean,
    /** Degrees the disc has turned. */
    val angle: Float = 0f,
    /** 0 is the half disc, 1 the whole cover filling the widget. */
    val open: Float = 0f,
)

/**
 * Widgets are drawn here as one picture each, because a home screen cannot lay out arcs, fades or a
 * turning disc by itself. All places are fractions of the widget, the same ones the touch grid uses.
 */
internal object WidgetArt {
    private val regular = Typeface.create("sans-serif", Typeface.NORMAL)
    private val strong = Typeface.create("sans-serif-medium", Typeface.BOLD)

    fun draw(scene: Scene, width: Int, height: Int): Bitmap {
        val out = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val round = scene.style == WidgetStyle.Circle || scene.style == WidgetStyle.Dial
        val square = round || scene.style == WidgetStyle.Disc
        val side = min(width, height).toFloat()
        val box = if (square) RectF((width - side) / 2, (height - side) / 2, (width + side) / 2, (height + side) / 2)
        else RectF(0f, 0f, width.toFloat(), height.toFloat())
        val radius = if (round) side / 2 else min(box.width(), box.height()) * (.04f + scene.corners * .3f)
        canvas.save()
        canvas.clipPath(Path().apply { addRoundRect(box, radius, radius, Path.Direction.CW) })
        if (scene.style == WidgetStyle.Disc) disc(canvas, box, scene) else {
            back(canvas, box, scene)
            front(canvas, box, scene)
        }
        canvas.restore()
        return out
    }

    private fun paint(color: Int = Color.WHITE) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.color = color }

    private fun white(alpha: Float) = Color.argb((alpha * 255).toInt(), 255, 255, 255)

    /* fills [into] with the middle of the picture, keeping its shape */
    private fun cover(canvas: Canvas, bitmap: Bitmap, into: RectF) {
        val scale = max(into.width() / bitmap.width, into.height() / bitmap.height)
        val matrix = Matrix().apply {
            setScale(scale, scale)
            postTranslate(into.centerX() - bitmap.width * scale / 2, into.centerY() - bitmap.height * scale / 2)
        }
        canvas.drawBitmap(bitmap, matrix, paint())
    }

    private fun back(canvas: Canvas, box: RectF, s: Scene) {
        val picture = if (s.background == 1) s.soft else s.cover
        if (s.background == 2 || picture == null) {
            canvas.drawRect(box, paint().apply {
                shader = LinearGradient(box.left, box.top, box.right, box.bottom, s.accent, mix(s.accent, Color.BLACK, .7f), Shader.TileMode.CLAMP)
            })
        } else cover(canvas, picture, box)
        canvas.drawRect(box, paint(Color.argb((s.dim * 200).toInt(), 0, 0, 0)))
        /* a soft shade at the edges so the white marks always read */
        canvas.drawRect(box, paint().apply {
            shader = RadialGradient(
                box.centerX(), box.centerY(), max(box.width(), box.height()) * .72f,
                intArrayOf(Color.TRANSPARENT, Color.argb(130, 0, 0, 0)), floatArrayOf(.45f, 1f), Shader.TileMode.CLAMP,
            )
        })
    }

    private fun front(canvas: Canvas, box: RectF, s: Scene) {
        val w = box.width()
        val h = box.height()
        fun x(f: Float) = box.left + w * f
        fun y(f: Float) = box.top + h * f
        val unit = if (s.style == WidgetStyle.Strip) h / 66f else if (s.style == WidgetStyle.Wide) h / 170f else w / 170f
        val title = 13.5f * unit
        val small = 10f * unit
        val name = s.title.ifEmpty { "Nothing playing" }
        val by = s.artist.uppercase()
        fun words(left: Float, right: Float, top: Float, centred: Boolean = false) {
            line(canvas, name, left, right, top, title, white(.96f), centred)
            line(canvas, by, left, right, top + title * 1.15f, small, white(.62f), centred)
        }
        when (s.style) {
            WidgetStyle.Square -> {
                wave(canvas, x(.14f), y(.14f), unit)
                words(x(.1f), x(.72f), y(.49f))
                button(canvas, x(.83f), y(.50f), 12f * unit, s)
                skip(canvas, x(.16f), y(.84f), unit, false)
                bar(canvas, x(.27f), x(.73f), y(.84f), s, unit)
                skip(canvas, x(.84f), y(.84f), unit, true)
            }
            WidgetStyle.Tall -> {
                wave(canvas, x(.5f), y(.07f), unit)
                words(x(.04f), x(.96f), y(.49f), centred = true)
                button(canvas, x(.5f), y(.765f), 12f * unit, s)
                arc(canvas, x(.2f), x(.8f), y(.855f), 22f * unit, s, unit)
                skip(canvas, x(.14f), y(.845f), unit, false)
                skip(canvas, x(.86f), y(.845f), unit, true)
            }
            WidgetStyle.Strip -> {
                words(x(.04f), x(.6f), y(.46f))
                button(canvas, x(.9f), y(.5f), 20f * unit, s)
            }
            WidgetStyle.Circle -> {
                button(canvas, x(.5f), y(.17f), 12f * unit, s)
                words(x(.08f), x(.92f), y(.47f), centred = true)
                skip(canvas, x(.14f), y(.62f), unit, false)
                skip(canvas, x(.86f), y(.62f), unit, true)
                arc(canvas, x(.2f), x(.8f), y(.70f), 24f * unit, s, unit)
            }
            WidgetStyle.Dial -> {
                wave(canvas, x(.5f), y(.14f), unit)
                words(x(.1f), x(.72f), y(.49f))
                button(canvas, x(.83f), y(.48f), 12f * unit, s)
                arc(canvas, x(.19f), x(.81f), y(.73f), 24f * unit, s, unit)
            }
            WidgetStyle.Wide -> {
                wave(canvas, x(.065f), y(.14f), unit)
                words(x(.045f), x(.62f), y(.47f))
                button(canvas, x(.9f), y(.5f), 18f * unit, s)
                skip(canvas, x(.07f), y(.84f), unit, false)
                bar(canvas, x(.14f), x(.65f), y(.84f), s, unit)
                skip(canvas, x(.73f), y(.84f), unit, true)
                queue(canvas, x(.83f), y(.84f), unit)
                heart(canvas, x(.925f), y(.84f), unit, s.liked)
            }
            WidgetStyle.Disc -> Unit
        }
    }

    /* one line, fading out on the right when it is too long */
    private fun line(canvas: Canvas, text: String, left: Float, right: Float, baseline: Float, size: Float, color: Int, centred: Boolean) {
        val p = paint(color).apply { textSize = size; typeface = regular }
        val room = right - left
        val length = p.measureText(text)
        val start = if (centred && length < room) left + (room - length) / 2 else left
        if (length > room) p.shader = LinearGradient(
            left, 0f, right, 0f, intArrayOf(color, color, color and 0x00FFFFFF), floatArrayOf(0f, .75f, 1f), Shader.TileMode.CLAMP,
        )
        canvas.save()
        canvas.clipRect(left, baseline - size * 1.4f, right, baseline + size * .6f)
        canvas.drawText(text, start, baseline, p)
        canvas.restore()
    }

    private fun wave(canvas: Canvas, cx: Float, cy: Float, unit: Float, color: Int = Color.WHITE) {
        val p = paint(color).apply { strokeWidth = 2.2f * unit; strokeCap = Paint.Cap.ROUND }
        listOf(10f, 16f, 7f, 10f, 2f).forEachIndexed { i, tall ->
            val x = cx + (i - 2) * 4.6f * unit
            canvas.drawLine(x, cy - tall * unit / 2, x, cy + tall * unit / 2, p)
        }
    }

    private fun button(canvas: Canvas, cx: Float, cy: Float, r: Float, s: Scene) {
        canvas.drawCircle(cx, cy, r, paint(white(.9f)))
        val ink = paint(mix(s.accent, Color.BLACK, .5f))
        if (s.playing) {
            canvas.drawRect(cx - r * .34f, cy - r * .38f, cx - r * .12f, cy + r * .38f, ink)
            canvas.drawRect(cx + r * .12f, cy - r * .38f, cx + r * .34f, cy + r * .38f, ink)
        } else canvas.drawPath(Path().apply {
            moveTo(cx - r * .24f, cy - r * .4f); lineTo(cx + r * .42f, cy); lineTo(cx - r * .24f, cy + r * .4f); close()
        }, ink)
    }

    private fun stroke(color: Int, width: Float) = paint(color).apply {
        style = Paint.Style.STROKE; strokeWidth = width; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }

    private fun skip(canvas: Canvas, cx: Float, cy: Float, unit: Float, next: Boolean) {
        val way = if (next) 1f else -1f
        val p = stroke(white(.9f), 1.4f * unit)
        canvas.drawPath(Path().apply {
            moveTo(cx - 5 * unit * way, cy - 5 * unit); lineTo(cx + 3 * unit * way, cy); lineTo(cx - 5 * unit * way, cy + 5 * unit); close()
        }, p)
        canvas.drawLine(cx + 5 * unit * way, cy - 5 * unit, cx + 5 * unit * way, cy + 5 * unit, p)
    }

    private fun done(s: Scene) = if (s.durationMs > 0) (s.positionMs.toFloat() / s.durationMs).coerceIn(0f, 1f) else 0f

    private fun bar(canvas: Canvas, left: Float, right: Float, y: Float, s: Scene, unit: Float) {
        val at = left + (right - left) * done(s)
        canvas.drawLine(left, y, right, y, stroke(white(.4f), 1.2f * unit))
        canvas.drawLine(left, y, at, y, stroke(white(.95f), 1.4f * unit))
        canvas.drawLine(at, y - 4 * unit, at, y + 4 * unit, stroke(Color.WHITE, 1.4f * unit))
    }

    /* the progress line bent into a shallow bowl */
    private fun arc(canvas: Canvas, left: Float, right: Float, ends: Float, depth: Float, s: Scene, unit: Float) {
        val control = ends + depth * 2
        val path = Path().apply { moveTo(left, ends); quadTo((left + right) / 2, control, right, ends) }
        canvas.drawPath(path, stroke(white(.4f), 1.2f * unit))
        val t = done(s)
        val measure = android.graphics.PathMeasure(path, false)
        val part = Path()
        measure.getSegment(0f, measure.length * t, part, true)
        canvas.drawPath(part, stroke(white(.95f), 1.4f * unit))
        val at = FloatArray(2)
        measure.getPosTan(measure.length * t, at, null)
        canvas.drawLine(at[0], at[1] - 4 * unit, at[0], at[1] + 4 * unit, stroke(Color.WHITE, 1.4f * unit))
    }

    private fun queue(canvas: Canvas, cx: Float, cy: Float, unit: Float) {
        val p = stroke(white(.9f), 1.5f * unit)
        canvas.drawLine(cx - 7 * unit, cy - 5 * unit, cx + 3 * unit, cy - 5 * unit, p)
        canvas.drawLine(cx - 7 * unit, cy, cx + 3 * unit, cy, p)
        canvas.drawLine(cx - 7 * unit, cy + 5 * unit, cx - 2 * unit, cy + 5 * unit, p)
        canvas.drawLine(cx + 2 * unit, cy + 5 * unit, cx + 8 * unit, cy + 5 * unit, p)
        canvas.drawLine(cx + 5 * unit, cy + 2 * unit, cx + 5 * unit, cy + 8 * unit, p)
    }

    private fun heart(canvas: Canvas, cx: Float, cy: Float, unit: Float, filled: Boolean) {
        val path = Path().apply {
            moveTo(cx, cy + 6 * unit)
            cubicTo(cx - 12 * unit, cy - 1 * unit, cx - 6 * unit, cy - 10 * unit, cx, cy - 4 * unit)
            cubicTo(cx + 6 * unit, cy - 10 * unit, cx + 12 * unit, cy - 1 * unit, cx, cy + 6 * unit)
            close()
        }
        canvas.drawPath(path, if (filled) paint(Color.WHITE) else stroke(white(.9f), 1.5f * unit))
    }

    /**
     * A pale card with half a record hanging from its top edge. Opening it brings the record down
     * until the cover is the whole card.
     */
    private fun disc(canvas: Canvas, box: RectF, s: Scene) {
        val w = box.width()
        val t = s.open.coerceIn(0f, 1f)
        val eased = t * t * (3 - 2 * t)
        val card = if (s.darkDisc) Color.rgb(34, 33, 36) else Color.rgb(214, 212, 215)
        val ink = if (s.darkDisc) Color.WHITE else Color.rgb(8, 8, 10)
        val soft = if (s.darkDisc) Color.rgb(150, 148, 154) else Color.rgb(138, 136, 140)
        canvas.drawRect(box, paint(card))
        fun y(f: Float) = box.top + box.height() * f

        if (t < 1f) {
            val fade = paint().apply { alpha = ((1 - eased) * 255).toInt() }
            canvas.saveLayer(box, fade)
            wave(canvas, box.centerX(), y(.575f), w / 170f * .9f, soft)
            fun middle(text: String, at: Float, size: Float, color: Int, face: Typeface) {
                val p = paint(color).apply { textSize = w * size; typeface = face }
                var shown = text
                if (p.measureText(shown) > w * .84f) {
                    shown = shown.take(p.breakText(shown, true, w * .8f, null)) + "…"
                }
                canvas.drawText(shown, box.centerX() - p.measureText(shown) / 2, y(at), p)
            }
            middle(s.artist.ifEmpty { "Crescendo" }, .685f, .058f, soft, regular)
            middle(s.title.ifEmpty { "Nothing playing" }, .758f, .060f, ink, strong)
            val half = w * .045f
            canvas.drawLine(box.centerX() - half, y(.803f), box.centerX() + half, y(.803f), stroke(mix(soft, card, .5f), w * .009f))
            canvas.drawLine(box.centerX() - half, y(.803f), box.centerX() - half + half * 2 * done(s), y(.803f), stroke(soft, w * .009f))
            val now = paint(ink).apply { textSize = w * .056f; typeface = regular }
            val all = paint(soft).apply { textSize = w * .056f; typeface = regular }
            val first = time(s.positionMs)
            val second = " / " + time(s.durationMs)
            val left = box.centerX() - (now.measureText(first) + all.measureText(second)) / 2
            canvas.drawText(first, left, y(.877f), now)
            canvas.drawText(second, left + now.measureText(first), y(.877f), all)
            canvas.restore()
        }

        /* from a circle centred just above the top edge to one that covers the whole card */
        val cx = box.centerX()
        val cy = mix(box.top - box.height() * .043f, box.centerY(), eased)
        val r = mix(w * .5f, w * .75f, eased)
        if (t < 1f) canvas.drawCircle(cx, cy + w * .03f, r, paint(card).apply {
            setShadowLayer(w * .09f, 0f, w * .03f, Color.argb((110 * (1 - eased)).toInt(), 0, 0, 0))
        })
        val art = s.cover
        val spun = s.angle % 360f
        /* opening, the record finishes its turn and arrives upright */
        val turn = if (spun > 180f) mix(spun, 360f, eased) else mix(spun, 0f, eased)
        if (art != null) {
            val scale = 2 * r / min(art.width, art.height)
            val shader = BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            shader.setLocalMatrix(Matrix().apply {
                setScale(scale, scale)
                postTranslate(cx - art.width * scale / 2, cy - art.height * scale / 2)
                postRotate(turn, cx, cy)
            })
            canvas.drawCircle(cx, cy, r, paint().apply { this.shader = shader })
        } else canvas.drawCircle(cx, cy, r, paint(mix(s.accent, Color.BLACK, .4f)))

        if (t < 1f) {
            val gone = 1 - eased
            fun hub(size: Float, color: Int) = canvas.drawCircle(cx, cy, w * size * gone, paint(color))
            hub(.146f, Color.argb((235 * gone).toInt(), 250, 250, 252))
            hub(.138f, Color.argb((255 * gone).toInt(), 152, 148, 162))
            hub(.092f, Color.argb((255 * gone).toInt(), 205, 203, 210))
            hub(.072f, Color.argb((255 * gone).toInt(), 238, 237, 240))
        }
    }

    private fun time(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
    }

    private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

    private fun mix(a: Int, b: Int, t: Float) = Color.rgb(
        mix(Color.red(a).toFloat(), Color.red(b).toFloat(), t).toInt(),
        mix(Color.green(a).toFloat(), Color.green(b).toFloat(), t).toInt(),
        mix(Color.blue(a).toFloat(), Color.blue(b).toFloat(), t).toInt(),
    )

    /** A very small copy, which looks blurred when stretched back up. */
    fun blurred(bitmap: Bitmap): Bitmap {
        val tiny = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
        return Bitmap.createScaledBitmap(tiny, 160, 160, true)
    }
}

package com.lxzrvi.crescendo.ui.intro

import com.lxzrvi.crescendo.ui.Marks
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.toPath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val C_PATH = "M190 122C178 93 160 78 131 78C81 78 48 128 48 190C48 246 82 280 133 280"
private val REST = listOf(
    "M133 280C192 280 230 245 247 195C253 178 257 165 260 156C263 170 275 173 297 175C320 177 326 190 322 209C318 228 309 245 309 260C309 274 322 281 342 281C365 281 390 275 412 266",
    "M412 266C445 251 466 223 466 196C466 179 453 169 436 169C413 169 398 194 398 224C398 259 421 282 455 282C493 282 518 260 538 228C552 205 566 180 573 157C580 185 620 207 620 244C620 269 603 282 582 282C570 282 560 279 551 274C568 286 590 291 615 291C660 291 692 265 708 225",
    "M797 184C786 174 773 169 758 169C727 169 708 195 708 227C708 262 732 281 768 281C801 281 832 274 860 263C893 249 914 222 914 196C914 179 902 169 885 169C862 169 846 194 846 224C846 259 871 282 906 282C950 282 993 262 1007 208",
    "M1014 168C1008 205 1000 245 995 282",
    "M1004 225C1011 187 1036 169 1063 169C1086 169 1095 185 1092 206C1090 222 1086 238 1086 253C1086 272 1095 281 1111 281C1145 281 1179 237 1190 206",
    "M1262 180C1254 172 1245 169 1234 169C1205 169 1185 201 1185 236C1185 264 1200 281 1222 281C1246 281 1261 262 1266 235L1302 61",
    "M1266 235C1261 265 1274 281 1299 281C1332 281 1360 236 1374 206",
    "M1427 169C1395 169 1367 201 1367 237C1367 264 1387 281 1414 281C1448 281 1470 249 1470 213C1470 187 1453 169 1427 169C1452 169 1464 181 1484 181C1500 181 1512 174 1521 165",
)

private const val G = 240
private const val SG = G / 300f
private const val H = G / 2f
private const val N = 96
private const val HOLD = .02f
// The morph runs between these two animation times; its outlines are built before playback.
private const val MORPH_START = .3f + .04f * 2.05f
private const val MORPH_END = .3f + .62f * 2.05f
private const val MORPH_STEPS = 150
private const val PI_F = PI.toFloat()
private val Ink = Color.White
private val Bg = Color.Black

private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()

private fun lengthOf(path: Path): Float = PathMeasure().apply { setPath(path, false) }.length

private fun clamp(v: Float) = v.coerceIn(0f, 1f)
private fun smooth(x: Float): Float {
    val v = clamp(x)
    return v * v * v * (v * (v * 6 - 15) + 10)
}
private fun easeInOutSine(v: Float) = -(cos(PI_F * clamp(v)) - 1) / 2
private fun easeInOutCubic(x: Float): Float {
    val v = clamp(x)
    return if (v < .5f) 4 * v * v * v else 1 - (-2 * v + 2).pow(3) / 2
}

/** One animation frame. */
private class Frame(
    val t: Float = 0f,
    val e: Float = 0f,
    val mor: Float = 0f,
    val w: Float = 0f,
    val tip: Offset = Offset.Zero,
    val goo: Path? = null,
)

/** Distance-field "goo" that morphs the logo into the letter C. */
private class GooEngine {
    private val logoField: FloatArray
    private val cq = FloatArray((N + 1) * 2)
    private val field = FloatArray(G * G)
    private val tmp = FloatArray(G * G)
    private val mix = FloatArray(G * G)
    private val next = IntArray(2 * G * G) { -1 }
    private val starts = IntArray(2 * G * G)
    private val dropX = FloatArray(N + 1)
    private val dropY = FloatArray(N + 1)
    private val dropR = FloatArray(N + 1)

    init {
        // The mark has two arcs; each is its own closed outline.
        val rings = Marks.path.split('Z').filter { it.isNotBlank() }.map { outline ->
            val logo = PathMeasure().apply { setPath(parse(outline + "Z"), false) }
            val count = 400
            val ring = FloatArray(count * 2)
            for (i in 0 until count) {
                val p = logo.getPosition(logo.length * i / count)
                ring[i * 2] = (p.x - 966f) * .34f * SG + H
                ring[i * 2 + 1] = (p.y - 1000.5f) * .34f * SG + H
            }
            ring
        }
        logoField = sdf(rings)

        val c = PathMeasure().apply { setPath(parse(C_PATH), false) }
        for (i in 0..N) {
            val p = c.getPosition(c.length * i / N)
            cq[i * 2] = (p.x - 147f) * SG + H
            cq[i * 2 + 1] = (p.y - 179f) * SG + H
        }
    }

    private fun sdf(rings: List<FloatArray>): FloatArray {
        val f = FloatArray(G * G)
        for (y in 0 until G) for (x in 0 until G) {
            var m = 1e9f
            var inside = false
            for (poly in rings) {
                val n = poly.size / 2
                for (i in 0 until n) {
                    val j = (i + 1) % n
                    val ax = poly[i * 2]
                    val ay = poly[i * 2 + 1]
                    val dx = poly[j * 2] - ax
                    val dy = poly[j * 2 + 1] - ay
                    val len = dx * dx + dy * dy
                    val k = clamp(((x - ax) * dx + (y - ay) * dy) / (if (len == 0f) 1f else len))
                    val u = x - ax - k * dx
                    val v = y - ay - k * dy
                    val d = u * u + v * v
                    if (d < m) m = d
                    if ((ay > y) != (poly[j * 2 + 1] > y) && x < ax + dx * (y - ay) / dy) inside = !inside
                }
            }
            f[y * G + x] = if (inside) -sqrt(m) else sqrt(m)
        }
        return f
    }

    private fun at(x: Float, y: Float): Float {
        val u = x.coerceIn(0f, G - 1.001f)
        val v = y.coerceIn(0f, G - 1.001f)
        val i = u.toInt()
        val j = v.toInt()
        val f = u - i
        val g = v - j
        val n = j * G + i
        val a = logoField
        return (a[n] * (1 - f) + a[n + 1] * f) * (1 - g) + (a[n + G] * (1 - f) + a[n + G + 1] * f) * g
    }

    private fun blur(r: Int) {
        val inv = 1f / (2 * r + 1)
        repeat(4) { pass ->
            val step = if (pass % 2 == 0) 1 else G
            val line = if (pass % 2 == 0) G else 1
            for (j in 0 until G) {
                val o = j * line
                var sum = 0f
                for (k in -r..r) sum += field[o + max(0, k) * step]
                for (i in 0 until G) {
                    tmp[o + i * step] = sum * inv
                    sum += field[o + min(G - 1, i + r + 1) * step] - field[o + max(0, i - r) * step]
                }
            }
            tmp.copyInto(field)
        }
    }

    /** Returns the outline and the offset of the C's end point, used by the first tail stroke. */
    fun goo(m: Float, turn: Float): Pair<Path, Offset> {
        val p = smooth(m / .5f)
        val q = easeInOutCubic((m - .22f) / .78f)
        val slim = smooth((m - .28f) / .42f)
        val lock = smooth((m - .78f) / .22f)

        for (i in 0..N) {
            val u = i.toFloat() / N
            val bl = cos(u * 3 * PI_F).pow(2)
            val ang = turn - PI_F / 2 - 1.5f * PI_F * u
            val rs = ((73f + 28.7f * bl) * (1 - p) + 84f * p) * SG
            val w = ((18f + 28f * bl.pow(1.5f)) * (1 - p) + 29f * p) * SG
            val x0 = H + rs * cos(ang)
            val y0 = H + rs * sin(ang)
            val rad = w + (17.5f * SG - w) * q
            val e = clamp((u - .8f) / .2f) * slim
            val rFinal = rad + (17.5f * SG - rad) * e
            val cx = cq[i * 2]
            val cy = cq[i * 2 + 1]
            dropX[i] = (x0 + (cx - x0) * q) * (1 - lock) + cx * lock
            dropY[i] = (y0 + (cy - y0) * q) * (1 - lock) + cy * lock
            dropR[i] = rFinal * (1 - lock) + 17.5f * SG * lock
        }

        val tip = Offset(
            (dropX[N] - cq[N * 2]) / SG * (1 - lock),
            (dropY[N] - cq[N * 2 + 1]) / SG * (1 - lock),
        )
        field.fill(20f * SG)

        for (i in 0 until N) {
            val ax = dropX[i]
            val ay = dropY[i]
            val ar = dropR[i]
            val bx = dropX[i + 1]
            val by = dropY[i + 1]
            val br = dropR[i + 1]
            val dx = bx - ax
            val dy = by - ay
            val len2 = dx * dx + dy * dy + 1e-9f
            val pad = max(ar, br) + 14 * SG
            val y0 = max(0, (min(ay, by) - pad).toInt())
            val y1 = min(G, ceil(max(ay, by) + pad).toInt())
            val x0 = max(0, (min(ax, bx) - pad).toInt())
            val x1 = min(G, ceil(max(ax, bx) + pad).toInt())
            for (y in y0 until y1) for (x in x0 until x1) {
                val k = clamp(((x - ax) * dx + (y - ay) * dy) / len2)
                val ex = x - ax - k * dx
                val ey = y - ay - k * dy
                val v = sqrt(ex * ex + ey * ey) - ar - (br - ar) * k
                val idx = y * G + x
                if (v < field[idx]) field[idx] = v
            }
        }

        if (m < .78f) {
            val rf = 9 * SG * max(0f, sin(PI_F * m / .78f)).pow(.7f) * (1 - lock)
            val r = rf.roundToInt()
            if (r > 0) blur(r)
        }

        val g = smooth(m / .28f)
        val co = cos(turn)
        val sn = sin(turn)
        for (i in 0 until G * G) {
            val dx = (i % G) - H
            val dy = (i / G) - H
            val a = at(co * dx + sn * dy + H, co * dy - sn * dx + H)
            mix[i] = a + (field[i] - a) * g
        }
        return contour() to tip
    }

    /** Marching squares: turns the distance field into a smooth vector outline. */
    private fun contour(): Path {
        var n = 0
        val id = IntArray(4)
        for (y in 0 until G - 1) for (x in 0 until G - 1) {
            val i = y * G + x
            val a = mix[i]
            val b = mix[i + 1]
            val c = mix[i + G + 1]
            val d = mix[i + G]
            val m = (if (a < 0) 1 else 0) or (if (b < 0) 2 else 0) or
                (if (c < 0) 4 else 0) or (if (d < 0) 8 else 0)
            if (m == 0 || m == 15) continue
            val seg = when (m) {
                5 -> if (a + b + c + d < 0) SADDLE_5_IN else SADDLE_5_OUT
                10 -> if (a + b + c + d < 0) SADDLE_10_IN else SADDLE_10_OUT
                else -> CASES[m]
            }
            id[0] = 2 * i
            id[1] = 2 * (i + 1) + 1
            id[2] = 2 * (i + G)
            id[3] = 2 * i + 1
            var k = 0
            while (k < seg.size) {
                next[id[seg[k]]] = id[seg[k + 1]]
                starts[n++] = id[seg[k]]
                k += 2
            }
        }

        val path = Path().apply { fillType = PathFillType.EvenOdd }
        var xs = FloatArray(4096)
        var ys = FloatArray(4096)
        for (s in 0 until n) {
            var e = starts[s]
            var m = 0
            while (next[e] >= 0) {
                val i = e shr 1
                val vertical = e and 1 == 1
                val step = if (vertical) G else 1
                val t = mix[i] / (mix[i] - mix[i + step])
                val gx = i % G + (if (vertical) 0f else t)
                val gy = i / G + (if (vertical) t else 0f)
                if (m == xs.size) {
                    xs = xs.copyOf(m * 2)
                    ys = ys.copyOf(m * 2)
                }
                xs[m] = 147f + (gx - H) / SG
                ys[m] = 179f + (gy - H) / SG
                m++
                val following = next[e]
                next[e] = -1
                e = following
            }
            if (m < 3) continue
            path.moveTo((xs[m - 1] + xs[0]) / 2, (ys[m - 1] + ys[0]) / 2)
            for (k in 0 until m) {
                val j = (k + 1) % m
                path.quadraticTo(xs[k], ys[k], (xs[k] + xs[j]) / 2, (ys[k] + ys[j]) / 2)
            }
            path.close()
        }
        return path
    }

    private companion object {
        // Cell edges: 0 top, 1 right, 2 bottom, 3 left.
        val CASES = arrayOf(
            intArrayOf(), intArrayOf(3, 0), intArrayOf(0, 1), intArrayOf(3, 1),
            intArrayOf(1, 2), intArrayOf(), intArrayOf(0, 2), intArrayOf(3, 2),
            intArrayOf(2, 3), intArrayOf(2, 0), intArrayOf(), intArrayOf(2, 1),
            intArrayOf(1, 3), intArrayOf(1, 0), intArrayOf(0, 3), intArrayOf(),
        )
        val SADDLE_5_IN = intArrayOf(3, 2, 1, 0)
        val SADDLE_5_OUT = intArrayOf(3, 0, 1, 2)
        val SADDLE_10_IN = intArrayOf(0, 3, 2, 1)
        val SADDLE_10_OUT = intArrayOf(0, 1, 2, 3)
    }
}

// All morph outlines, built once per process so playback does no heavy work.
/* built once for each mark */
private val morphs = HashMap<Boolean, List<Pair<Path, Offset>>>()

private fun morphFrames(): List<Pair<Path, Offset>> = synchronized(morphs) { morphs.getOrPut(Marks.classic) { buildMorph() } }

private fun buildMorph(): List<Pair<Path, Offset>> {
    val engine = GooEngine()
    return List(MORPH_STEPS) { i ->
        val t = MORPH_START + (MORPH_END - MORPH_START) * i / (MORPH_STEPS - 1)
        val k = clamp((t - .3f) / 2.05f)
        engine.goo(smooth((k - .04f) / .58f), PI_F / 4 * easeInOutCubic(k / .56f))
    }
}

/**
 * Logo → "Crescendo" wordmark intro (white on pitch black).
 * [onFinished] fires once the animation has played (plus a short hold).
 */
@Composable
fun CrescendoIntro(
    modifier: Modifier = Modifier.fillMaxSize(),
    onFinished: (() -> Unit)? = null,
) {
    // Plays only once; after that (for example after rotation) the finished wordmark is shown.
    var played by rememberSaveable { mutableStateOf(false) }
    var frame by remember {
        mutableStateOf(if (played) Frame(t = 10f, e = 1f, mor = 1f, w = 1f) else Frame())
    }
    val finished by rememberUpdatedState(onFinished)

    val logoPath = remember { parse(Marks.path) }
    val cPath = remember { parse(C_PATH) }
    val restPaths = remember { REST.map(::parse) }
    val lengths = remember { restPaths.map(::lengthOf) }
    val total = remember { lengths.sum() }
    val firstNodes = remember { PathParser().parsePathString(REST[0]).toNodes() }

    LaunchedEffect(Unit) {
        if (played) {
            finished?.invoke()
            return@LaunchedEffect
        }
        // The logo stays on screen while the outlines are prepared.
        val morph = withContext(Dispatchers.Default) { morphFrames() }
        var last = withFrameNanos { it }
        var clock = 0f
        while (true) {
            val now = withFrameNanos { it }
            /* the still mark passes quickly, the writing at an easy pace; a late frame never makes the pen leap */
            val step = ((now - last) / 1e9f).coerceAtMost(.034f)
            last = now
            clock += step * if (clock < MORPH_START) 1.6f else .92f
            val t = max(0f, clock - HOLD)
            val k = clamp((t - .3f) / 2.05f)
            val e = easeInOutCubic((t - .3f) / 2.6f)
            val mor = smooth((k - .04f) / .58f)
            val w = easeInOutSine((t - 1.25f) / 2.15f)

            frame = if (t > 0f && mor < 1f) {
                val position = (t - MORPH_START) / (MORPH_END - MORPH_START)
                val (path, tip) = morph[(clamp(position) * (MORPH_STEPS - 1)).roundToInt()]
                Frame(t, e, mor, w, tip, path)
            } else {
                Frame(t, e, mor, w)
            }
            if (w >= 1f && e >= 1f) break
        }
        played = true
        delay(40)
        finished?.invoke()
    }

    /* three dots blink while the mark waits, then melt away as the writing starts */
    val waiting by animateFloatAsState(if (frame.t == 0f) 1f else 0f, tween(420), label = "dots")
    Box(modifier.background(Bg)) {
    Canvas(Modifier.fillMaxSize()) {
        val f = frame
        val s = min(size.width / 1650f, size.height / 400f)
        val anchorX = 147f + (1568f / 2 - 147f) * f.e
        val anchorY = 179f + (359f / 2 - 179f) * f.e

        fun stroke(effect: PathEffect? = null) =
            Stroke(width = 35f, cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = effect)

        withTransform({
            translate(size.width / 2 - anchorX * s, size.height / 2 - anchorY * s)
            scale(s, s, Offset.Zero)
        }) {
            if (f.t == 0f) {
                withTransform({
                    translate(147f, 179f)
                    scale(.34f, .34f, Offset.Zero)
                    translate(-966f, -1000.5f)
                }) { drawPath(logoPath, Ink) }
            } else {
                val goo = f.goo
                if (goo != null) drawPath(goo, Ink) else drawPath(cPath, Ink, style = stroke())
            }

            var done = f.w * total
            for (i in restPaths.indices) {
                val length = lengths[i]
                val v = min(length, done)
                done -= length
                if (v <= 0f) continue

                var path = restPaths[i]
                if (i == 0 && (abs(f.tip.x) > 0f || abs(f.tip.y) > 0f)) {
                    // Keep the first stroke attached to the moving end of the C.
                    val nodes = firstNodes.toMutableList()
                    nodes[0] = PathNode.MoveTo(133f + f.tip.x, 280f + f.tip.y)
                    nodes[1] = PathNode.CurveTo(
                        192f + f.tip.x, 280f + f.tip.y, 230f, 245f, 247f, 195f,
                    )
                    path = nodes.toPath()
                }
                val dash = PathEffect.dashPathEffect(floatArrayOf(v, length + 400f), 0f)
                drawPath(path, Ink, style = stroke(dash))
            }
        }
    }
        if (waiting > 0f) {
            val blink by rememberInfiniteTransition(label = "blink").animateFloat(
                0f, 3f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "blinkAt",
            )
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 34.dp)
                    .graphicsLayer { alpha = waiting; scaleX = 2f - waiting; scaleY = scaleX }
                    .blur(10.dp * (1f - waiting), BlurredEdgeTreatment.Unbounded),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                repeat(3) { i ->
                    Box(Modifier.size(7.dp).graphicsLayer { alpha = if (blink.toInt() == i) 1f else .25f }.background(Ink, CircleShape))
                }
            }
        }
    }
}

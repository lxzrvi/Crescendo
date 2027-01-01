package com.lxzrvi.crescendo.core.cri.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import com.lxzrvi.crescendo.data.Options
import com.lxzrvi.crescendo.data.PlaybackPrefs
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** The equaliser's bands, one per octave. */
val EqBands = listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
const val EQ_RANGE = 12f

/** Gains saved by the older five-band equaliser are spread over the ten bands by nearness. */
fun eqGains(): List<Float> {
    val saved = PlaybackPrefs.gains
    if (saved.size != 5) return List(EqBands.size) { saved.getOrElse(it) { 0f } }
    val old = listOf(60f, 230f, 910f, 3600f, 14000f)
    return EqBands.map { hz -> saved[old.indices.minBy { abs(log2(hz / old[it])) }] }
}

/**
 * The whole sound chain, worked out on the samples so that it behaves the same on every phone:
 * equaliser, bass and treble shelves, width, spatial placement, balance, and a limiter at the end.
 *
 * The phone's own Equalizer / BassBoost effects are not used: on many devices they overload and the
 * sound drops out. Here level is taken down ahead of any boost and the limiter catches what is left.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class CRIStereo : BaseAudioProcessor() {
    private var rate = 48_000f
    private var clock = 0L

    /** One second-order filter with its own memory for both ears. */
    private class Filter {
        private var b0 = 1f
        private var b1 = 0f
        private var b2 = 0f
        private var a1 = 0f
        private var a2 = 0f
        private val z1 = FloatArray(2)
        private val z2 = FloatArray(2)

        fun peak(hz: Float, db: Float, q: Float, rate: Float) {
            val a = 10f.pow(db / 40f)
            val w = 2f * PI.toFloat() * hz / rate
            val alpha = sin(w) / (2f * q)
            set(1 + alpha * a, -2 * cos(w), 1 - alpha * a, 1 + alpha / a, -2 * cos(w), 1 - alpha / a)
        }

        fun shelf(high: Boolean, hz: Float, db: Float, rate: Float) {
            val a = 10f.pow(db / 40f)
            val w = 2f * PI.toFloat() * hz / rate
            val c = cos(w)
            val beta = 2f * sqrt(a) * (sin(w) / 2f * sqrt(2f))
            val s = if (high) -1f else 1f
            set(
                a * ((a + 1) - s * (a - 1) * c + beta),
                s * 2 * a * ((a - 1) - s * (a + 1) * c),
                a * ((a + 1) - s * (a - 1) * c - beta),
                (a + 1) + s * (a - 1) * c + beta,
                -s * 2 * ((a - 1) + s * (a + 1) * c),
                (a + 1) + s * (a - 1) * c - beta,
            )
        }

        private fun set(n0: Float, n1: Float, n2: Float, d0: Float, d1: Float, d2: Float) {
            b0 = n0 / d0; b1 = n1 / d0; b2 = n2 / d0; a1 = d1 / d0; a2 = d2 / d0
        }

        fun run(x: Float, ear: Int): Float {
            val y = b0 * x + z1[ear]
            z1[ear] = b1 * x - a1 * y + z2[ear]
            z2[ear] = b2 * x - a2 * y
            return y
        }

        fun clear() {
            z1.fill(0f)
            z2.fill(0f)
        }
    }

    /** A short memory, for echoes off imagined walls. */
    private class Delay {
        private val line = FloatArray(8192)
        private var at = 0
        fun push(x: Float, samples: Int): Float {
            line[at] = x
            val out = line[(at - samples) and 8191]
            at = (at + 1) and 8191
            return out
        }
        fun clear() = line.fill(0f)
    }

    /** One sound placed somewhere round the listener. */
    private class Path {
        private val line = FloatArray(128)
        private var at = 0
        private var shadow = 0f
        var left = 0f
        var right = 0f

        /** [angle] 0 = ahead, +/-PI/2 = fully to one side, PI = behind. */
        fun place(x: Float, angle: Float, maxDelay: Int) {
            line[at] = x
            val side = sin(angle)
            val delay = (abs(side) * maxDelay).toInt()
            val late = line[(at - delay) and 127]
            at = (at + 1) and 127
            /* the far ear hears a duller, quieter, later copy; behind the head is duller still */
            shadow += (late - shadow) * (1f - .75f * abs(side))
            val near = x * (1f + .4f * abs(side))
            val far = shadow * (1f - .7f * abs(side))
            val back = 1f - .2f * (1f - cos(angle))
            left = (if (side > 0f) far else near) * back
            right = (if (side > 0f) near else far) * back
        }

        fun clear() {
            line.fill(0f)
            shadow = 0f
        }
    }

    private val bands = List(EqBands.size) { Filter() }
    private val lowShelf = Filter()
    private val highShelf = Filter()
    private val voice = Path()
    private val air = Path()
    private val echoL = Delay()
    private val echoR = Delay()
    private var lowL = 0f
    private var lowR = 0f
    private var topL = 0f
    private var topR = 0f

    private var tuned = ""
    private var headroom = 1f
    private var held = 1f
    private var usedBands = 0

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2) return AudioFormat.NOT_SET
        rate = inputAudioFormat.sampleRate.toFloat()
        tuned = ""
        return inputAudioFormat
    }

    private fun tune(gains: List<Float>, bass: Float, treble: Float, boost: Float) {
        val key = "$rate $gains $bass $treble $boost"
        if (key == tuned) return
        tuned = key
        usedBands = 0
        gains.forEachIndexed { i, db ->
            val hz = EqBands[i]
            bands[i].peak(hz.coerceAtMost(rate * .45f), db, 1.2f, rate)
            if (db != 0f) usedBands = usedBands or (1 shl i)
        }
        lowShelf.shelf(false, 110f, bass * 10f, rate)
        highShelf.shelf(true, 6000f.coerceAtMost(rate * .45f), treble * 8f, rate)
        /* make room for the boosts, but not all of it: songs would sound small */
        val most = max(max(gains.maxOrNull() ?: 0f, 0f) + bass * 4f, treble * 5f)
        headroom = 10f.pow((-most * .55f + boost * 8f) / 20f)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val out = replaceOutputBuffer(inputBuffer.remaining())
        val mono = Options.flag("mono")
        val balance = Options.float("balance")
        val gainL = if (balance > 0f) 1f - balance else 1f
        val gainR = if (balance < 0f) 1f + balance else 1f

        val bass = PlaybackPrefs.bass
        val treble = Options.float("treble")
        val surround = PlaybackPrefs.surround
        tune(if (PlaybackPrefs.eq) eqGains() else List(EqBands.size) { 0f }, bass, treble, PlaybackPrefs.boost)

        /* 0 off, 1 wide, 2 room in front, 3 8D orbit, 4 voices and beats apart */
        val mode = Options.int("spatial")
        val depth = Options.float("spatialDepth", .8f)
        val turn = Options.float("spatialTurn", 10f).coerceAtLeast(3f)
        val width = 1f + Options.float("spatialWidth", .7f) + surround
        val weight = 1f + Options.float("spatialBass", 0f)
        val lowStep = (2f * PI.toFloat() * 170f / rate).coerceAtMost(1f)
        val topStep = (2f * PI.toFloat() * 4000f / rate).coerceAtMost(1f)
        val maxDelay = (rate * .0007f).toInt().coerceAtMost(127)
        val wall1 = (rate * .013f).toInt()
        val wall2 = (rate * .023f).toInt()
        val echo = when (mode) { 0 -> surround * .14f; 1 -> .12f; 2 -> .26f * depth; else -> .18f * depth }
        val release = exp(-1f / (rate * .18f))
        /* eased over about half a millisecond: an instant drop is heard as a click */
        val attack = exp(-1f / (rate * .0005f))

        while (inputBuffer.remaining() >= 4) {
            var l = inputBuffer.short * headroom
            var r = inputBuffer.short * headroom
            var used = usedBands
            var i = 0
            while (used != 0) {
                if (used and 1 != 0) { l = bands[i].run(l, 0); r = bands[i].run(r, 1) }
                used = used shr 1
                i++
            }
            if (bass > 0f) { l = lowShelf.run(l, 0); r = lowShelf.run(r, 1) }
            if (treble > 0f) { l = highShelf.run(l, 0); r = highShelf.run(r, 1) }

            if (mode != 0) {
                lowL += (l - lowL) * lowStep
                lowR += (r - lowR) * lowStep
                topL += (l - topL) * topStep
                topR += (r - topR) * topStep
                val low = (lowL + lowR) / 2f * weight
                var midL = topL - lowL
                var midR = topR - lowR
                var hiL = l - topL
                var hiR = r - topR
                /* wider: push the two sides further from their shared middle */
                val m = (midL + midR) / 2f
                val s = (midL - midR) / 2f * width
                midL = m + s
                midR = m - s
                val hm = (hiL + hiR) / 2f
                val hs = (hiL - hiR) / 2f * width
                hiL = hm + hs
                hiR = hm - hs
                val round = (2.0 * PI * (clock / rate / turn).toDouble()).toFloat()
                when (mode) {
                    2 -> {
                        voice.place(midL + hiL, -.75f * depth, maxDelay)
                        val a = voice.left
                        val b = voice.right
                        air.place(midR + hiR, .75f * depth, maxDelay)
                        midL = (a + air.left) * .75f
                        midR = (b + air.right) * .75f
                        hiL = 0f
                        hiR = 0f
                    }
                    3, 4 -> {
                        /* 8D carries both bands round together; "apart" sends them opposite ways */
                        voice.place((midL + midR) / 2f, round, maxDelay)
                        val other = if (mode == 3) round else -round * 1.5f + PI.toFloat()
                        air.place((hiL + hiR) / 2f, other, maxDelay)
                        val keep = 1f - depth
                        midL = midL * keep + voice.left * depth
                        midR = midR * keep + voice.right * depth
                        hiL = hiL * keep + air.left * depth
                        hiR = hiR * keep + air.right * depth
                    }
                }
                clock++
                l = (low + midL + hiL) * .86f
                r = (low + midR + hiR) * .86f
            } else if (surround > 0f) {
                val m = (l + r) / 2f
                val s = (l - r) / 2f * (1f + surround)
                l = m + s
                r = m - s
            }
            if (echo > 0f) {
                /* reflections arriving from the other side are what puts sound outside the head */
                val fromRight = echoR.push(r, wall1)
                val fromLeft = echoL.push(l, wall2)
                l = (l + fromRight * echo) * (1f - echo * .35f)
                r = (r + fromLeft * echo) * (1f - echo * .35f)
            }
            if (mono) { l = (l + r) / 2f; r = l }
            l *= gainL
            r *= gainR
            /* limiter: down at once on a peak, back up slowly, the same for both ears */
            val peak = max(abs(l), abs(r))
            val need = if (peak > CEILING) CEILING / peak else 1f
            held = need + (held - need) * (if (need < held) attack else release)
            out.putShort(soften(l * held))
            out.putShort(soften(r * held))
        }
        out.flip()
    }

    /* what gets past the limiter is rounded off rather than cut flat */
    private fun soften(x: Float): Short {
        val size = abs(x)
        if (size <= KNEE) return x.toInt().toShort()
        val over = (size - KNEE) / (32767f - KNEE)
        val y = KNEE + (32767f - KNEE) * (over / (1f + over))
        return (if (x < 0f) -y else y).toInt().toShort()
    }

    override fun onFlush() {
        bands.forEach { it.clear() }
        lowShelf.clear()
        highShelf.clear()
        voice.clear()
        air.clear()
        echoL.clear()
        echoR.clear()
        lowL = 0f; lowR = 0f; topL = 0f; topR = 0f
        held = 1f
    }

    override fun onReset() {
        clock = 0L
        tuned = ""
        onFlush()
    }

    private companion object {
        const val CEILING = 31_000f
        const val KNEE = 29_000f
    }
}

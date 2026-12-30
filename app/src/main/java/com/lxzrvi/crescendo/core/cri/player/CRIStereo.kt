package com.lxzrvi.crescendo.core.cri.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import com.lxzrvi.crescendo.data.Options
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Mono, balance and spatial sound, worked out on the samples.
 *
 * Spatial sound splits the song into three bands. Bass stays in the middle, the middle band (mostly
 * voices) and the top band (cymbals, claps) travel on their own paths round the head. Each path changes
 * level, arrival time between the ears and brightness on the far side, which is how ears place a sound.
 * This separates by pitch, not by instrument: a finished stereo song has no separate vocal track.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class CRIStereo : BaseAudioProcessor() {
    private var rate = 48_000f
    private var clock = 0L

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
            /* the far ear hears a duller copy; behind the head is duller still */
            shadow += (late - shadow) * (1f - .65f * abs(side))
            val near = x * (1f + .25f * abs(side))
            val far = shadow * (1f - .55f * abs(side))
            val back = 1f - .12f * (1f - cos(angle))
            left = (if (side > 0f) far else near) * back
            right = (if (side > 0f) near else far) * back
        }
    }

    private val voice = Path()
    private val air = Path()
    private var lowL = 0f
    private var lowR = 0f
    private var topL = 0f
    private var topR = 0f

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2) return AudioFormat.NOT_SET
        rate = inputAudioFormat.sampleRate.toFloat()
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val out = replaceOutputBuffer(inputBuffer.remaining())
        val mono = Options.flag("mono")
        val balance = Options.float("balance")
        val gainL = if (balance > 0f) 1f - balance else 1f
        val gainR = if (balance < 0f) 1f + balance else 1f

        /* 0 off, 1 wide, 2 room in front, 3 8D orbit, 4 voices and beats apart */
        val mode = Options.int("spatial")
        val depth = Options.float("spatialDepth", .7f)
        val turn = Options.float("spatialTurn", 10f).coerceAtLeast(3f)
        val width = 1f + Options.float("spatialWidth", .5f)
        val bass = 1f + Options.float("spatialBass", 0f)
        val lowStep = (2f * PI.toFloat() * 170f / rate).coerceAtMost(1f)
        val topStep = (2f * PI.toFloat() * 4000f / rate).coerceAtMost(1f)
        val maxDelay = (rate * .00065f).toInt().coerceAtMost(127)

        while (inputBuffer.remaining() >= 4) {
            var l = inputBuffer.short.toFloat()
            var r = inputBuffer.short.toFloat()
            if (mode != 0) {
                lowL += (l - lowL) * lowStep
                lowR += (r - lowR) * lowStep
                topL += (l - topL) * topStep
                topR += (r - topR) * topStep
                val low = (lowL + lowR) / 2f * bass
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
                val t = (clock / rate / turn).toDouble()
                val round = (2.0 * PI * t).toFloat()
                when (mode) {
                    2 -> {
                        voice.place(midL, -.6f * depth, maxDelay)
                        val a = voice.left
                        val b = voice.right
                        air.place(midR, .6f * depth, maxDelay)
                        midL = (a + air.left) * .8f
                        midR = (b + air.right) * .8f
                    }
                    3, 4 -> {
                        /* 8D carries both bands round together; "apart" sends them opposite ways */
                        voice.place((midL + midR) / 2f, round * 1f, maxDelay)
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
                /* a little headroom, so nothing cracks when the bands add up */
                l = (low + midL + hiL) * .86f
                r = (low + midR + hiR) * .86f
            }
            if (mono) { l = (l + r) / 2f; r = l }
            out.putShort(limit(l * gainL))
            out.putShort(limit(r * gainR))
        }
        out.flip()
    }

    /* bends the peaks over instead of chopping them off */
    private fun limit(x: Float): Short {
        val knee = 29_000f
        val a = abs(x)
        if (a <= knee) return x.toInt().toShort()
        val over = a - knee
        val bent = knee + 3_700f * over / (over + 3_700f)
        return (if (x < 0f) -bent else bent).toInt().toShort()
    }

    override fun onReset() {
        clock = 0L
    }
}

package com.lxzrvi.crescendo.core.cri.player

import android.os.Build
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.PresetReverb
import androidx.media3.common.AuxEffectInfo
import com.lxzrvi.crescendo.data.Options
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.lxzrvi.crescendo.data.PlaybackPrefs

/** Equaliser, bass, surround and loudness on the player's audio session. Phones differ: each may be missing. */
@UnstableApi
class CRIEffects {
    private var session = 0
    private var eq: Equalizer? = null
    private var bass: BassBoost? = null
    private var surround: Virtualizer? = null
    private var loud: LoudnessEnhancer? = null
    private var even: DynamicsProcessing? = null
    private var reverb: PresetReverb? = null

    fun apply(player: ExoPlayer) {
        room(player)
        val id = player.audioSessionId
        if (id == 0) return
        if (id != session) {
            release()
            session = id
        }
        val p = PlaybackPrefs
        val treble = Options.float("treble")
        runCatching {
            if ((p.eq || treble > 0f) && eq == null) eq = Equalizer(0, id)
            eq?.let { e ->
                val range = e.bandLevelRange
                for (i in 0 until e.numberOfBands.toInt()) {
                    val high = e.getCenterFreq(i.toShort()) >= 3_000_000   // millihertz
                    val own = if (p.eq) p.gains.getOrElse(i) { 0f } else 0f
                    val level = ((own + if (high) treble * 8f else 0f) * 100).toInt().coerceIn(range[0].toInt(), range[1].toInt())
                    e.setBandLevel(i.toShort(), level.toShort())
                }
                e.enabled = p.eq || treble > 0f
            }
        }
        runCatching {
            if (p.bass > 0f && bass == null) bass = BassBoost(0, id)
            bass?.let { it.setStrength((p.bass * 1000).toInt().toShort()); it.enabled = p.bass > 0f }
        }
        runCatching {
            if (p.surround > 0f && surround == null) surround = Virtualizer(0, id)
            surround?.let { it.setStrength((p.surround * 1000).toInt().toShort()); it.enabled = p.surround > 0f }
        }
        runCatching {
            if (p.boost > 0f && loud == null) loud = LoudnessEnhancer(id)
            loud?.let { it.setTargetGain((p.boost * 800).toInt()); it.enabled = p.boost > 0f }
        }
        level(id)
    }

    /** Holds loud songs down and lifts quiet ones: a compressor over the whole mix (Android 9 and later). */
    private fun level(id: Int) {
        if (Build.VERSION.SDK_INT < 28) return
        val on = Options.flag("levelling")
        runCatching {
            if (on && even == null) even = DynamicsProcessing(
                0, id,
                DynamicsProcessing.Config.Builder(DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION, 2, false, 0, true, 1, false, 0, true).build(),
            ).also { d ->
                val band = DynamicsProcessing.MbcBand(true, 20000f, 8f, 250f, 3f, -22f, 8f, -80f, 1f, 0f, 5f)
                val stage = DynamicsProcessing.Mbc(true, true, 1).also { it.setBand(0, band) }
                d.setMbcAllChannelsTo(stage)
                d.setLimiterAllChannelsTo(DynamicsProcessing.Limiter(true, true, 0, 1f, 60f, 10f, -1f, 0f))
            }
            even?.enabled = on
        }
    }

    /** Room, hall or studio. It is a send effect: the player feeds it through [player]. */
    private fun room(player: ExoPlayer) {
        val kind = Options.int("reverb")
        runCatching {
            if (kind == 0) {
                if (reverb != null) {
                    player.clearAuxEffectInfo()
                    reverb?.release()
                    reverb = null
                }
                return
            }
            val r = reverb ?: PresetReverb(0, 0).also { reverb = it }
            r.preset = when (kind) {
                1 -> PresetReverb.PRESET_SMALLROOM
                2 -> PresetReverb.PRESET_LARGEHALL
                else -> PresetReverb.PRESET_PLATE
            }
            r.enabled = true
            player.setAuxEffectInfo(AuxEffectInfo(r.id, Options.float("reverbLevel", .5f)))
        }
    }

    fun release() {
        runCatching { even?.release() }
        runCatching { reverb?.release() }
        even = null
        reverb = null
        runCatching { eq?.release() }
        runCatching { bass?.release() }
        runCatching { surround?.release() }
        runCatching { loud?.release() }
        eq = null; bass = null; surround = null; loud = null
    }
}

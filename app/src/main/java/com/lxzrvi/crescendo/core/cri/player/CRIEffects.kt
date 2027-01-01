package com.lxzrvi.crescendo.core.cri.player

import android.content.Context
import android.content.Intent
import android.os.Build
import android.media.audiofx.AudioEffect
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.PresetReverb
import androidx.media3.common.AuxEffectInfo
import com.lxzrvi.crescendo.data.Options
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer

/** Levelling and reverb on the player's audio session; the rest of the sound is done in [CRIStereo]. */
@UnstableApi
class CRIEffects {
    /** Set by the service, so the phone's own effects can be told where the music is. */
    var context: Context? = null
    private var session = 0
    private var even: DynamicsProcessing? = null
    private var reverb: PresetReverb? = null

    fun apply(player: ExoPlayer) {
        val id = player.audioSessionId
        if (id == 0) return
        if (id != session) {
            release()
            session = id
            current = id
            announce(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION, id)
        }
        level(id)
        room(player)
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

    /* Dolby, Wavelet and phone equalisers attach to players that announce themselves */
    private fun announce(action: String, id: Int) {
        val app = context ?: return
        runCatching {
            app.sendBroadcast(
                Intent(action).putExtra(AudioEffect.EXTRA_AUDIO_SESSION, id)
                    .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, app.packageName)
                    .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC),
            )
        }
    }

    fun release() {
        if (session != 0) announce(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION, session)
        session = 0
        current = 0
        runCatching { even?.release() }
        runCatching { reverb?.release() }
        even = null
        reverb = null
    }

    companion object {
        /** The session music plays on; 0 before anything has played. */
        @Volatile
        var current = 0
            private set
    }
}

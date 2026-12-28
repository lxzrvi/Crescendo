package com.lxzrvi.crescendo.core.cri.player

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

    fun apply(player: ExoPlayer) {
        val id = player.audioSessionId
        if (id == 0) return
        if (id != session) {
            release()
            session = id
        }
        val p = PlaybackPrefs
        runCatching {
            if (p.eq && eq == null) eq = Equalizer(0, id)
            eq?.let { e ->
                val range = e.bandLevelRange
                for (i in 0 until e.numberOfBands.toInt()) {
                    val level = ((p.gains.getOrElse(i) { 0f }) * 100).toInt().coerceIn(range[0].toInt(), range[1].toInt())
                    e.setBandLevel(i.toShort(), level.toShort())
                }
                e.enabled = p.eq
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
    }

    fun release() {
        runCatching { eq?.release() }
        runCatching { bass?.release() }
        runCatching { surround?.release() }
        runCatching { loud?.release() }
        eq = null; bass = null; surround = null; loud = null
    }
}

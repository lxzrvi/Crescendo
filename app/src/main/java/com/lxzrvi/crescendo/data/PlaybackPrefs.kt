package com.lxzrvi.crescendo.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.ln

/** How songs are played. The media service listens and applies every change at once. */
object PlaybackPrefs {
    private var prefs: SharedPreferences? = null
    private val listeners = mutableListOf<() -> Unit>()

    var eq by mutableStateOf(false); private set
    /** Gain of each equaliser band in decibels, lowest band first. */
    var gains by mutableStateOf<List<Float>>(emptyList()); private set
    var bass by mutableStateOf(0f); private set
    var surround by mutableStateOf(0f); private set
    /** Extra loudness, 0..1 of +8 dB. */
    var boost by mutableStateOf(0f); private set
    var crossfade by mutableStateOf(0); private set
    var skipSilence by mutableStateOf(false); private set
    var speed by mutableStateOf(1f); private set
    var pitch by mutableStateOf(1f); private set
    var pauseOnUnplug by mutableStateOf(true); private set
    var pauseForOthers by mutableStateOf(true); private set
    var stopOnClose by mutableStateOf(false); private set
    /** 0 = data saver, 1 = normal, 2 = best. */
    var quality by mutableStateOf(2); private set

    /** True while two songs overlap; the player's volume is then not the user's. */
    var fading by mutableStateOf(false)

    fun init(context: Context) {
        if (prefs != null) return
        val s = context.applicationContext.getSharedPreferences("playback", Context.MODE_PRIVATE)
        prefs = s
        eq = s.getBoolean("eq", false)
        gains = s.getString("gains", "").orEmpty().split(',').mapNotNull { it.toFloatOrNull() }
        bass = s.getFloat("bass", 0f)
        surround = s.getFloat("surround", 0f)
        boost = s.getFloat("boost", 0f)
        crossfade = s.getInt("crossfade", 0)
        skipSilence = s.getBoolean("skipSilence", false)
        speed = s.getFloat("speed", 1f)
        pitch = s.getFloat("pitch", 1f)
        pauseOnUnplug = s.getBoolean("unplug", true)
        pauseForOthers = s.getBoolean("focus", true)
        stopOnClose = s.getBoolean("stop", false)
        quality = s.getInt("quality", 2)
    }

    fun watch(listener: () -> Unit) { listeners += listener }
    fun unwatch(listener: () -> Unit) { listeners -= listener }

    /** A setting kept elsewhere changed; whoever plays should look again. */
    fun changed() { listeners.toList().forEach { it() } }

    private fun put(change: SharedPreferences.Editor.() -> Unit) {
        prefs?.edit()?.apply(change)?.apply()
        listeners.toList().forEach { it() }
    }

    fun eq(on: Boolean) { eq = on; put { putBoolean("eq", on) } }
    fun gains(values: List<Float>) { gains = values; put { putString("gains", values.joinToString(",")) } }
    fun bass(v: Float) { bass = v; put { putFloat("bass", v) } }
    fun surround(v: Float) { surround = v; put { putFloat("surround", v) } }
    fun boost(v: Float) { boost = v; put { putFloat("boost", v) } }
    fun crossfade(seconds: Int) { crossfade = seconds; put { putInt("crossfade", seconds) } }
    fun skipSilence(on: Boolean) { skipSilence = on; put { putBoolean("skipSilence", on) } }
    fun speed(v: Float) { speed = v; put { putFloat("speed", v) } }
    fun pitch(v: Float) { pitch = v; put { putFloat("pitch", v) } }
    fun pauseOnUnplug(on: Boolean) { pauseOnUnplug = on; put { putBoolean("unplug", on) } }
    fun pauseForOthers(on: Boolean) { pauseForOthers = on; put { putBoolean("focus", on) } }
    fun stopOnClose(on: Boolean) { stopOnClose = on; put { putBoolean("stop", on) } }

    fun quality(level: Int) { quality = level; put { putInt("quality", level) } }

    val presets = listOf("Flat", "Bass", "Treble", "Vocal", "Rock", "Pop")

    /** A preset's gain at [hz], for whatever bands this phone has. */
    fun preset(name: String, hz: Float): Float {
        /* -1 at 60 Hz, 0 near 1 kHz, +1 at 14 kHz */
        val x = (ln(hz.coerceIn(30f, 16000f) / 1000f) / ln(14f)).coerceIn(-1f, 1f)
        val mid = 1f - kotlin.math.abs(x)
        return when (name) {
            "Bass" -> if (x < 0) -x * 7f else 0f
            "Treble" -> if (x > 0) x * 7f else 0f
            "Vocal" -> mid * 5f - 2f
            "Rock" -> kotlin.math.abs(x) * 5f - 1.5f
            "Pop" -> mid * 3f - 1f
            else -> 0f
        }
    }
}

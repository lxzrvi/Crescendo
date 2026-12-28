package com.lxzrvi.crescendo.core.cri.artwork

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * User-facing switches for the artwork resolver. Backed by SharedPreferences, exposed as Compose state so the
 * settings screen and the resolver always agree. Safe to read before [init] (defaults apply).
 */
object CRIArtworkSettings {
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        prefs = context.applicationContext.getSharedPreferences("cri_artwork_settings", Context.MODE_PRIVATE)
        automatic = load("automatic", true)
        quality = prefs!!.getInt("quality", HIGH)
        sharpen = load("sharpen", true)
        youtube = load("youtube", true)
        itunes = load("itunes", true)
        musicBrainz = load("musicbrainz", true)
        deezer = load("deezer", true)
        lastFm = load("lastfm", false)
        manualReplacement = load("manual", true)
        cacheLimitMb = prefs!!.getInt("cache_mb", DEFAULT_CACHE_MB)
        lastFmApiKey = prefs!!.getString("lastfm_key", "") ?: ""
    }

    private fun load(key: String, def: Boolean) = prefs?.getBoolean(key, def) ?: def

    private class BoolPref(private val key: String, def: Boolean) : ReadWriteProperty<Any?, Boolean> {
        private var state by mutableStateOf(def)
        override fun getValue(thisRef: Any?, property: KProperty<*>) = state
        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
            state = value
            prefs?.edit()?.putBoolean(key, value)?.apply()
        }
    }

    const val DEFAULT_CACHE_MB = 300
    val cacheLimitChoicesMb = listOf(100, 300, 500, 1000)

    /** Master switch: look up artwork online when the track has none / a poor one. */
    var automatic by BoolPref("automatic", true)
    const val LOW = 0
    const val MEDIUM = 1
    const val HIGH = 2

    private var qualityState by mutableStateOf(HIGH)
    /** Cover quality: [LOW], [MEDIUM] or [HIGH]. */
    var quality: Int
        get() = qualityState
        set(value) {
            qualityState = value.coerceIn(LOW, HIGH)
            prefs?.edit()?.putInt("quality", qualityState)?.apply()
        }
    /** Edge (px) asked from image CDNs. */
    val requestPx: Int get() = when (quality) { LOW -> 360; MEDIUM -> 720; else -> 1200 }
    /** Longest edge (px) of the decoded cover kept in memory. */
    val decodePx: Int get() = when (quality) { LOW -> 360; MEDIUM -> 720; else -> 1200 }
    val preferHiRes: Boolean get() = quality == HIGH

    /** Ask for a larger copy of small pictures everywhere. */
    var sharpen by BoolPref("sharpen", true)
    var youtube by BoolPref("youtube", true)
    var itunes by BoolPref("itunes", true)
    var musicBrainz by BoolPref("musicbrainz", true)
    var deezer by BoolPref("deezer", true)
    /** Off by default – requires an API key. */
    var lastFm by BoolPref("lastfm", false)
    /** Allow the user to pin a custom image URL for a track. */
    var manualReplacement by BoolPref("manual", true)
    private var cacheLimitState by mutableStateOf(DEFAULT_CACHE_MB)
    /** Disk budget for cached artwork in MB. Applies to the image loader at next launch. */
    var cacheLimitMb: Int
        get() = cacheLimitState
        set(value) {
            cacheLimitState = value.coerceIn(50, 4000)
            prefs?.edit()?.putInt("cache_mb", cacheLimitState)?.apply()
        }

    private var lastFmKeyState by mutableStateOf("")
    var lastFmApiKey: String
        get() = lastFmKeyState
        set(value) {
            lastFmKeyState = value.trim()
            prefs?.edit()?.putString("lastfm_key", lastFmKeyState)?.apply()
        }
}

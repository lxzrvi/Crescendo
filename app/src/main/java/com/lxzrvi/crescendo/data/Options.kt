package com.lxzrvi.crescendo.data

import android.os.Handler
import android.os.Looper
import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import androidx.compose.runtime.mutableStateMapOf

/** Every other choice made in Settings, by name. Reading one inside a screen keeps the screen up to date. */
object Options {
    private var prefs: SharedPreferences? = null
    private var app: Context? = null
    private val main by lazy { Handler(Looper.getMainLooper()) }
    private val values = mutableStateMapOf<String, Any>()

    fun init(context: Context) {
        if (prefs != null) return
        app = context.applicationContext
        val store = context.applicationContext.getSharedPreferences("options", Context.MODE_PRIVATE)
        prefs = store
        store.all.forEach { (k, v) -> if (v != null) values[k] = v }
    }

    fun flag(key: String, default: Boolean = false): Boolean = values[key] as? Boolean ?: default
    fun int(key: String, default: Int = 0): Int = values[key] as? Int ?: default
    fun float(key: String, default: Float = 0f): Float = values[key] as? Float ?: default
    fun text(key: String, default: String = ""): String = values[key] as? String ?: default

    fun set(key: String, value: Any) {
        values[key] = value
        prefs?.edit()?.apply {
            when (value) {
                is Boolean -> putBoolean(key, value)
                is Int -> putInt(key, value)
                is Float -> putFloat(key, value)
                else -> putString(key, value.toString())
            }
        }?.apply()
        /* the player applies sound settings at once; it may only be touched from the main thread */
        if (Looper.myLooper() == Looper.getMainLooper()) PlaybackPrefs.changed()
        else main.post { PlaybackPrefs.changed() }
    }

    /** True on mobile data or any connection the phone counts. */
    fun metered(): Boolean =
        app?.getSystemService(ConnectivityManager::class.java)?.isActiveNetworkMetered == true
}

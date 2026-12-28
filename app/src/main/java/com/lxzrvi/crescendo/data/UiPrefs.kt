package com.lxzrvi.crescendo.data

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.view.Display
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** How the app looks and moves, as set in Settings. */
object UiPrefs {
    private var prefs: SharedPreferences? = null

    /** Live blur and bending glass everywhere. */
    var liquid by mutableStateOf(true)
        private set
    var textScale by mutableFloatStateOf(1f)
        private set
    var uiScale by mutableFloatStateOf(1f)
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val store = context.applicationContext.getSharedPreferences("ui", Context.MODE_PRIVATE)
        prefs = store
        liquid = store.getBoolean("liquid", true)
        textScale = store.getFloat("text", 1f)
        uiScale = store.getFloat("scale", 1f)
    }

    fun liquid(on: Boolean) { liquid = on; prefs?.edit()?.putBoolean("liquid", on)?.apply() }
    fun textScale(value: Float) { textScale = value; prefs?.edit()?.putFloat("text", value)?.apply() }
    fun uiScale(value: Float) { uiScale = value; prefs?.edit()?.putFloat("scale", value)?.apply() }

    /** Asks for the fastest refresh rate this screen has, at its present resolution. */
    @Suppress("DEPRECATION")
    fun applyFps(activity: Activity) {
        val screen: Display = (if (Build.VERSION.SDK_INT >= 30) activity.display else activity.windowManager.defaultDisplay) ?: return
        val now = screen.mode
        val mode = screen.supportedModes
            .filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        val window = activity.window
        val attributes = window.attributes
        attributes.preferredDisplayModeId = mode.modeId
        attributes.preferredRefreshRate = mode.refreshRate
        window.attributes = attributes
    }
}

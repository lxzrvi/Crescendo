package com.lxzrvi.crescendo.data

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.view.Display
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.abs

/** How the app looks and moves, as set in Settings. */
object UiPrefs {
    private var prefs: SharedPreferences? = null

    /** Live blur and bending glass everywhere. */
    var liquid by mutableStateOf(true)
        private set
    /** Wanted refresh rate; 0 leaves it to the phone. */
    var fps by mutableIntStateOf(0)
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
        fps = store.getInt("fps", 0)
        textScale = store.getFloat("text", 1f)
        uiScale = store.getFloat("scale", 1f)
    }

    fun liquid(on: Boolean) { liquid = on; prefs?.edit()?.putBoolean("liquid", on)?.apply() }
    fun textScale(value: Float) { textScale = value; prefs?.edit()?.putFloat("text", value)?.apply() }
    fun uiScale(value: Float) { uiScale = value; prefs?.edit()?.putFloat("scale", value)?.apply() }

    fun fps(activity: Activity, value: Int) {
        fps = value
        prefs?.edit()?.putInt("fps", value)?.apply()
        applyFps(activity)
    }

    @Suppress("DEPRECATION")
    private fun display(activity: Activity): Display? =
        if (Build.VERSION.SDK_INT >= 30) activity.display else activity.windowManager.defaultDisplay

    /** The refresh rates this screen can actually run at, at its present resolution. */
    fun rates(activity: Activity): List<Int> {
        val screen = display(activity) ?: return emptyList()
        val now = screen.mode
        return screen.supportedModes
            .filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }
            .map { Math.round(it.refreshRate) }.distinct().sorted()
    }

    /** Asks the system for the display mode nearest to the chosen rate. */
    fun applyFps(activity: Activity) {
        val screen = display(activity) ?: return
        val now = screen.mode
        val mode = if (fps == 0) null else screen.supportedModes
            .filter { it.physicalWidth == now.physicalWidth && it.physicalHeight == now.physicalHeight }
            .minByOrNull { abs(it.refreshRate - fps) }
        val window = activity.window
        val attributes = window.attributes
        attributes.preferredDisplayModeId = mode?.modeId ?: 0
        attributes.preferredRefreshRate = mode?.refreshRate ?: 0f
        window.attributes = attributes
    }
}

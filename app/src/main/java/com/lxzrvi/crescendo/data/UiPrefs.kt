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
    var homeGlow by mutableStateOf(true)
        private set
    var statusBlur by mutableStateOf(true)
        private set
    var miniSwipe by mutableStateOf(true)
        private set
    var miniClose by mutableStateOf(true)
        private set
    var qualityLine by mutableStateOf(true)
        private set
    var keepAwake by mutableStateOf(false)
        private set
    var saveSearches by mutableStateOf(true)
        private set
    var skipIntro by mutableStateOf(false)
        private set
    /** 0 = Home, 1 = Library. */
    var startTab by mutableStateOf(0)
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
        startTab = store.getInt("startTab", 0).coerceIn(0, 1)
        homeGlow = store.getBoolean("homeGlow", true)
        statusBlur = store.getBoolean("statusBlur", true)
        miniSwipe = store.getBoolean("miniSwipe", true)
        miniClose = store.getBoolean("miniClose", true)
        qualityLine = store.getBoolean("qualityLine", true)
        keepAwake = store.getBoolean("keepAwake", false)
        saveSearches = store.getBoolean("saveSearches", true)
        skipIntro = store.getBoolean("skipIntro", false)
    }

    fun homeGlow(on: Boolean) { homeGlow = on; prefs?.edit()?.putBoolean("homeGlow", on)?.apply() }
    fun statusBlur(on: Boolean) { statusBlur = on; prefs?.edit()?.putBoolean("statusBlur", on)?.apply() }
    fun miniSwipe(on: Boolean) { miniSwipe = on; prefs?.edit()?.putBoolean("miniSwipe", on)?.apply() }
    fun miniClose(on: Boolean) { miniClose = on; prefs?.edit()?.putBoolean("miniClose", on)?.apply() }
    fun qualityLine(on: Boolean) { qualityLine = on; prefs?.edit()?.putBoolean("qualityLine", on)?.apply() }
    fun keepAwake(on: Boolean) { keepAwake = on; prefs?.edit()?.putBoolean("keepAwake", on)?.apply() }
    fun saveSearches(on: Boolean) { saveSearches = on; prefs?.edit()?.putBoolean("saveSearches", on)?.apply() }
    fun skipIntro(on: Boolean) { skipIntro = on; prefs?.edit()?.putBoolean("skipIntro", on)?.apply() }
    fun startTab(tab: Int) { startTab = tab; prefs?.edit()?.putInt("startTab", tab)?.apply() }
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

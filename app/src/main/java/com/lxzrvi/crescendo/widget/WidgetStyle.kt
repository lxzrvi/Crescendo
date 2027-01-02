package com.lxzrvi.crescendo.widget

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences

/** The widget. [width] and [height] are its usual size in dp. */
enum class WidgetStyle(val label: String, val provider: Class<out CrescendoWidget>, val width: Int, val height: Int) {
    Disc("Spinning disc", DiscWidget::class.java, 180, 180);

    fun component(context: Context) = ComponentName(context, provider)
}

/** How the widgets look, and what they showed last (so they have something to draw after a restart). */
internal class WidgetStore(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    var corners: Float
        get() = prefs.getFloat("corners", .5f)
        set(v) = prefs.edit().putFloat("corners", v).apply()
    var spin: Boolean
        get() = prefs.getBoolean("spin", true)
        set(v) = prefs.edit().putBoolean("spin", v).apply()
    var darkDisc: Boolean
        get() = prefs.getBoolean("darkDisc", false)
        set(v) = prefs.edit().putBoolean("darkDisc", v).apply()

    var title: String
        get() = prefs.getString("title", "") ?: ""
        set(v) = prefs.edit().putString("title", v).apply()
    var artist: String
        get() = prefs.getString("artist", "") ?: ""
        set(v) = prefs.edit().putString("artist", v).apply()
    var cover: String
        get() = prefs.getString("cover", "") ?: ""
        set(v) = prefs.edit().putString("cover", v).apply()
}

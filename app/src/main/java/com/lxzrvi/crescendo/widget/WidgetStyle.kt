package com.lxzrvi.crescendo.widget

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences

/** The seven shapes a widget comes in. [width] and [height] are the usual size in dp. */
enum class WidgetStyle(val label: String, val provider: Class<out CrescendoWidget>, val width: Int, val height: Int) {
    Disc("Spinning disc", DiscWidget::class.java, 180, 180),
    Square("Square", SquareWidget::class.java, 170, 170),
    Tall("Tall", TallWidget::class.java, 170, 370),
    Strip("Strip", StripWidget::class.java, 340, 66),
    Circle("Circle", CircleWidget::class.java, 170, 170),
    Dial("Circle side", DialWidget::class.java, 170, 170),
    Wide("Wide", WideWidget::class.java, 370, 170);

    fun component(context: Context) = ComponentName(context, provider)
}

/** How the widgets look, and what they showed last (so they have something to draw after a restart). */
internal class WidgetStore(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences("widgets", Context.MODE_PRIVATE)

    /** 0 the cover, 1 the cover blurred, 2 a solid accent colour. */
    var background: Int
        get() = prefs.getInt("background", 0)
        set(v) = prefs.edit().putInt("background", v).apply()
    var dim: Float
        get() = prefs.getFloat("dim", .35f)
        set(v) = prefs.edit().putFloat("dim", v).apply()
    var corners: Float
        get() = prefs.getFloat("corners", .5f)
        set(v) = prefs.edit().putFloat("corners", v).apply()
    var spin: Boolean
        get() = prefs.getBoolean("spin", true)
        set(v) = prefs.edit().putBoolean("spin", v).apply()
    var darkDisc: Boolean
        get() = prefs.getBoolean("darkDisc", false)
        set(v) = prefs.edit().putBoolean("darkDisc", v).apply()

    fun full(id: Int) = prefs.getBoolean("full$id", false)
    fun setFull(id: Int, on: Boolean) = prefs.edit().putBoolean("full$id", on).apply()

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

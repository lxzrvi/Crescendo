package com.lxzrvi.crescendo.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The app's own blue, used until another colour is chosen. */
const val APP_BLUE: Int = -12877066   // 0xFF3B82F6

/** The colour of the selected tab and other highlights. Null: take it from the cover that is playing. */
object Accent {
    private var prefs: SharedPreferences? = null
    var argb by mutableStateOf<Int?>(APP_BLUE)
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val store = context.applicationContext.getSharedPreferences("accent", Context.MODE_PRIVATE)
        prefs = store
        argb = when {
            store.contains("argb") -> store.getInt("argb", APP_BLUE)
            store.getBoolean("cover", false) -> null
            else -> APP_BLUE
        }
    }

    fun set(colour: Int?) {
        argb = colour
        prefs?.edit()?.apply {
            if (colour == null) remove("argb") else putInt("argb", colour)
            putBoolean("cover", colour == null)
        }?.apply()
    }
}

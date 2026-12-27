package com.lxzrvi.crescendo.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The colour of the selected tab and other highlights. Null: take it from the cover that is playing. */
object Accent {
    private var prefs: SharedPreferences? = null
    var argb by mutableStateOf<Int?>(null)
        private set

    fun init(context: Context) {
        if (prefs != null) return
        val store = context.applicationContext.getSharedPreferences("accent", Context.MODE_PRIVATE)
        prefs = store
        argb = if (store.contains("argb")) store.getInt("argb", 0) else null
    }

    fun set(colour: Int?) {
        argb = colour
        prefs?.edit()?.apply { if (colour == null) remove("argb") else putInt("argb", colour) }?.apply()
    }
}

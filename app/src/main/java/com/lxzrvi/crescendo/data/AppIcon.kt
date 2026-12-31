package com.lxzrvi.crescendo.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** The two launcher icons. Each is its own doorway into the app; only one is open at a time. */
object AppIcon {
    private val names = listOf("IconDark", "IconLight")

    fun use(context: Context, which: Int) {
        if (which == Options.int("appIcon")) return
        Options.set("appIcon", which)
        val manager = context.packageManager
        fun set(i: Int, on: Boolean) = manager.setComponentEnabledSetting(
            ComponentName(context.packageName, "com.lxzrvi.crescendo." + names[i]),
            if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
        /* the new one opens before the old one closes, so there is never no icon */
        set(which, true)
        set(1 - which, false)
    }
}

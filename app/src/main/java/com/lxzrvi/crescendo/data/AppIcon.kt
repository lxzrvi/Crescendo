package com.lxzrvi.crescendo.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.lxzrvi.crescendo.R

/** One launcher icon: its entry in the manifest, and what it looks like. */
class AppIcons(val alias: String, val label: String, val from: Long, val to: Long, val mark: Int)

/** The launcher icon the listener picked: one activity alias on, the others off. */
object AppIcon {
    /* the place in this list is what is saved, so new ones go at the end */
    val all = listOf(
        AppIcons("IconDark", "Black", 0xFF000000, 0xFF000000, R.drawable.ic_launcher_foreground),
        AppIcons("IconLight", "White", 0xFFFFFFFF, 0xFFFFFFFF, R.drawable.ic_launcher_foreground_dark),
        AppIcons("IconBlue", "Blue", 0xFF3B82F6, 0xFF1E3A8A, R.drawable.ic_launcher_foreground),
        AppIcons("IconViolet", "Violet", 0xFFA855F7, 0xFF4C1D95, R.drawable.ic_launcher_foreground),
        AppIcons("IconSunset", "Sunset", 0xFFFB923C, 0xFFDB2777, R.drawable.ic_launcher_foreground),
        AppIcons("IconOcean", "Ocean", 0xFF22D3EE, 0xFF1D4ED8, R.drawable.ic_launcher_foreground),
        AppIcons("IconForest", "Forest", 0xFF22C55E, 0xFF064E3B, R.drawable.ic_launcher_foreground),
        AppIcons("IconRose", "Rose", 0xFFFB7185, 0xFF9F1239, R.drawable.ic_launcher_foreground),
        AppIcons("IconAurora", "Aurora", 0xFF34D399, 0xFF7C3AED, R.drawable.ic_launcher_foreground),
        AppIcons("IconMidnight", "Midnight", 0xFF1E293B, 0xFF020617, R.drawable.ic_launcher_foreground),
        AppIcons("IconGold", "Gold", 0xFF1C1917, 0xFF000000, R.drawable.ic_mark_gold),
        AppIcons("IconNeon", "Neon", 0xFF0A0A0A, 0xFF000000, R.drawable.ic_mark_neon),
        AppIcons("IconCream", "Cream", 0xFFFFF7E6, 0xFFF3E3C3, R.drawable.ic_launcher_foreground_dark),
        AppIcons("IconSky", "Sky", 0xFFE0F2FE, 0xFFBAE6FD, R.drawable.ic_mark_sky),
    )

    fun use(context: Context, which: Int) {
        if (which == Options.int("appIcon") || which !in all.indices) return
        Options.set("appIcon", which)
        val manager = context.packageManager
        fun set(i: Int, on: Boolean) = manager.setComponentEnabledSetting(
            ComponentName(context.packageName, "com.lxzrvi.crescendo." + all[i].alias),
            if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
        /* the new one opens before the others close, so there is never no icon */
        set(which, true)
        all.indices.filter { it != which }.forEach { set(it, false) }
    }
}

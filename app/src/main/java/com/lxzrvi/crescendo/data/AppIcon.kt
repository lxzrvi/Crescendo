package com.lxzrvi.crescendo.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.lxzrvi.crescendo.R

/** One launcher icon: its entry in the manifest, and what it looks like. */
class AppIcons(val alias: String, val label: String, val from: Long, val to: Long, val mark: Int, val glow: Boolean = false, val classic: Boolean = false)

/** The launcher icon the listener picked: one activity alias on, the others off. */
object AppIcon {
    /* the place in this list is what is saved, so new ones go at the end */
    val all = listOf(
        AppIcons("IconDark", "Black", 0xFF000000, 0xFF000000, R.drawable.ic_launcher_foreground),
        AppIcons("IconLight", "White", 0xFFFFFFFF, 0xFFFFFFFF, R.drawable.ic_launcher_foreground_dark, glow = true),
        AppIcons("IconBlue", "Blue", 0xFF3B82F6, 0xFF1E3A8A, R.drawable.ic_launcher_foreground),
        AppIcons("IconViolet", "Violet", 0xFFA855F7, 0xFF4C1D95, R.drawable.ic_launcher_foreground),
        AppIcons("IconSunset", "Sunset", 0xFFFB923C, 0xFFDB2777, R.drawable.ic_launcher_foreground),
        AppIcons("IconOcean", "Ocean", 0xFF22D3EE, 0xFF1D4ED8, R.drawable.ic_launcher_foreground),
        AppIcons("IconForest", "Forest", 0xFF22C55E, 0xFF064E3B, R.drawable.ic_launcher_foreground),
        AppIcons("IconRose", "Rose", 0xFFFB7185, 0xFF9F1239, R.drawable.ic_launcher_foreground),
        AppIcons("IconAurora", "Aurora", 0xFF34D399, 0xFF7C3AED, R.drawable.ic_launcher_foreground),
        AppIcons("IconMidnight", "Midnight", 0xFF1E293B, 0xFF020617, R.drawable.ic_mark_midnight, glow = true),
        AppIcons("IconGold", "Gold", 0xFFFBBF24, 0xFF92400E, R.drawable.ic_launcher_foreground),
        AppIcons("IconNeon", "Neon", 0xFF0A0A0A, 0xFF000000, R.drawable.ic_mark_neon, glow = true),
        AppIcons("IconCream", "Cream", 0xFFFFF7E6, 0xFFF3E3C3, R.drawable.ic_launcher_foreground_dark, glow = true),
        AppIcons("IconSky", "Sky", 0xFFE0F2FE, 0xFFBAE6FD, R.drawable.ic_mark_sky),
        AppIcons("IconGlowViolet", "Violet", 0xFF1E1033, 0xFF0B0614, R.drawable.ic_mark_glow_violet, glow = true),
        AppIcons("IconGlowSunset", "Sunset", 0xFF2A0F1B, 0xFF10060B, R.drawable.ic_mark_glow_sunset, glow = true),
        AppIcons("IconGlowOcean", "Ocean", 0xFF06202B, 0xFF030B14, R.drawable.ic_mark_glow_ocean, glow = true),
        AppIcons("IconGlowForest", "Forest", 0xFF06231A, 0xFF020D09, R.drawable.ic_mark_glow_forest, glow = true),
        AppIcons("IconGlowRose", "Rose", 0xFF2B0A12, 0xFF0F0306, R.drawable.ic_mark_glow_rose, glow = true),
        AppIcons("IconGlowGold", "Gold", 0xFF231A08, 0xFF0C0903, R.drawable.ic_mark_glow_gold, glow = true),
        /* the same colours around the first mark */
        AppIcons("IconDarkOld", "Black", 0xFF000000, 0xFF000000, R.drawable.ic_launcher_foreground_old, classic = true),
        AppIcons("IconLightOld", "White", 0xFFFFFFFF, 0xFFFFFFFF, R.drawable.ic_launcher_foreground_dark_old, glow = true, classic = true),
        AppIcons("IconBlueOld", "Blue", 0xFF3B82F6, 0xFF1E3A8A, R.drawable.ic_launcher_foreground_old, classic = true),
        AppIcons("IconVioletOld", "Violet", 0xFFA855F7, 0xFF4C1D95, R.drawable.ic_launcher_foreground_old, classic = true),
        AppIcons("IconSunsetOld", "Sunset", 0xFFFB923C, 0xFFDB2777, R.drawable.ic_launcher_foreground_old, classic = true),
        AppIcons("IconOceanOld", "Ocean", 0xFF22D3EE, 0xFF1D4ED8, R.drawable.ic_launcher_foreground_old, classic = true),
        AppIcons("IconForestOld", "Forest", 0xFF22C55E, 0xFF064E3B, R.drawable.ic_launcher_foreground_old, classic = true),
        AppIcons("IconRoseOld", "Rose", 0xFFFB7185, 0xFF9F1239, R.drawable.ic_launcher_foreground_old, classic = true),
        AppIcons("IconAuroraOld", "Aurora", 0xFF34D399, 0xFF7C3AED, R.drawable.ic_launcher_foreground_old, classic = true),
        AppIcons("IconMidnightOld", "Midnight", 0xFF1E293B, 0xFF020617, R.drawable.ic_mark_midnight_old, glow = true, classic = true),
        AppIcons("IconGoldOld", "Gold", 0xFFFBBF24, 0xFF92400E, R.drawable.ic_launcher_foreground_old, classic = true),
        AppIcons("IconNeonOld", "Neon", 0xFF0A0A0A, 0xFF000000, R.drawable.ic_mark_neon_old, glow = true, classic = true),
        AppIcons("IconCreamOld", "Cream", 0xFFFFF7E6, 0xFFF3E3C3, R.drawable.ic_launcher_foreground_dark_old, glow = true, classic = true),
        AppIcons("IconSkyOld", "Sky", 0xFFE0F2FE, 0xFFBAE6FD, R.drawable.ic_mark_sky_old, classic = true),
        AppIcons("IconGlowVioletOld", "Violet", 0xFF1E1033, 0xFF0B0614, R.drawable.ic_mark_glow_violet_old, glow = true, classic = true),
        AppIcons("IconGlowSunsetOld", "Sunset", 0xFF2A0F1B, 0xFF10060B, R.drawable.ic_mark_glow_sunset_old, glow = true, classic = true),
        AppIcons("IconGlowOceanOld", "Ocean", 0xFF06202B, 0xFF030B14, R.drawable.ic_mark_glow_ocean_old, glow = true, classic = true),
        AppIcons("IconGlowForestOld", "Forest", 0xFF06231A, 0xFF020D09, R.drawable.ic_mark_glow_forest_old, glow = true, classic = true),
        AppIcons("IconGlowRoseOld", "Rose", 0xFF2B0A12, 0xFF0F0306, R.drawable.ic_mark_glow_rose_old, glow = true, classic = true),
        AppIcons("IconGlowGoldOld", "Gold", 0xFF231A08, 0xFF0C0903, R.drawable.ic_mark_glow_gold_old, glow = true, classic = true),
    )

    /** The picked icon wears the first mark; the whole app then does too. */
    val classic: Boolean get() = all.getOrNull(Options.int("appIcon"))?.classic == true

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

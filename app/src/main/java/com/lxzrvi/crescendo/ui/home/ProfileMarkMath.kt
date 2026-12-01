package com.lxzrvi.crescendo.ui.home

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class ProfileLobe { Edit, Settings, Feedback }
internal data class ProfileLobeOffset(val x: Float, val y: Float)
internal data class ProfileMarkMotion(
    val progress: Float, val cosine: Float, val sine: Float, val stretchX: Float, val stretchY: Float,
)

/** The mark grows from its top lobe while rotating from 5 to 45 degrees. */
internal fun profileMarkMotion(progress: Float): ProfileMarkMotion {
    val p = progress.coerceIn(0f, 1.12f)
    val radians = (5f + 40f * p.coerceAtMost(1f)) * (PI.toFloat() / 180f)
    // A temporary water-drop stretch vanishes exactly at either endpoint, so
    // the open silhouette remains the original launcher mark.
    val ripple = sin(PI.toFloat() * p.coerceIn(0f, 1f))
    return ProfileMarkMotion(p, cos(radians), sin(radians), 1f + 0.12f * ripple, 1f - 0.07f * ripple)
}

/** Match icon centers to the same rotating launcher-path lobes, in dp. */
internal fun profileLobeOffset(progress: Float, lobe: ProfileLobe, rtl: Boolean): ProfileLobeOffset {
    val motion = profileMarkMotion(progress)
    val distance = 300f * (25f / 135f) * motion.progress
    val c = motion.cosine
    val s = motion.sine
    val mirror = if (rtl) -1f else 1f
    return when (lobe) {
        ProfileLobe.Edit -> ProfileLobeOffset(-mirror * distance * (c + s) * motion.stretchX, distance * (c - s) * motion.stretchY)
        ProfileLobe.Settings -> ProfileLobeOffset(-mirror * distance * 2f * s * motion.stretchX, distance * 2f * c * motion.stretchY)
        ProfileLobe.Feedback -> ProfileLobeOffset(mirror * distance * (c - s) * motion.stretchX, distance * (c + s) * motion.stretchY)
    }
}

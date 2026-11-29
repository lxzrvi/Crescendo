package com.lxzrvi.crescendo.ui.home

import kotlin.math.PI
import kotlin.math.sin

/** Continuous, uneven alpha field: no strip boundaries and exactly clear at the bottom. */
internal fun heroBackdropAlpha(x: Float, y: Float): Float {
    val horizontal = x.coerceIn(0f, 1f)
    val end = (0.91f + 0.045f * sin(horizontal * 2f * PI.toFloat() + 0.7f) +
        0.022f * sin(horizontal * 4f * PI.toFloat() - 0.3f)).coerceIn(0.80f, 0.98f)
    val start = (end - 0.35f).coerceAtLeast(0.38f)
    val progress = ((y - start) / (end - start)).coerceIn(0f, 1f)
    return 1f - progress * progress * (3f - 2f * progress)
}

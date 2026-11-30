package com.lxzrvi.crescendo.ui.home

/** The same progress is used by mini-player dragging, full-sheet dragging and back preview. */
internal fun sheetProgressAfterDrag(progress: Float, upwardPixels: Float, heightPixels: Int): Float =
    (progress + upwardPixels / heightPixels.coerceAtLeast(1)).coerceIn(0f, 1f)

internal fun sheetBackPreview(startProgress: Float, backProgress: Float): Float =
    startProgress.coerceIn(0f, 1f) * (1f - backProgress.coerceIn(0f, 1f))

internal fun statusScrollStrength(firstItemIndex: Int, firstOffsetPx: Int, fadeDistancePx: Float): Float {
    val t = if (firstItemIndex > 0) 1f else (firstOffsetPx / fadeDistancePx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

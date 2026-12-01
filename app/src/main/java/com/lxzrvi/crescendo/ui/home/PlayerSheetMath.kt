package com.lxzrvi.crescendo.ui.home

import kotlin.math.roundToInt

/** The same sheet position is shared by mini-player and full-sheet dragging. */
internal fun sheetProgressAfterDrag(progress: Float, upwardPixels: Float, heightPixels: Int): Float =
    (progress + upwardPixels / heightPixels.coerceAtLeast(1)).coerceIn(0f, 1f)

internal fun miniSheetDragRange(heightPixels: Int): Int =
    (heightPixels.coerceAtLeast(1) * 0.55f).roundToInt().coerceAtLeast(1)

/** Only forward real travel, discarding overscroll until the finger returns. */
internal fun miniSheetAppliedDelta(previous: Float, current: Float, remainingTravel: Float): Float {
    val limit = remainingTravel.coerceAtLeast(0f)
    return current.coerceIn(0f, limit) - previous.coerceIn(0f, limit)
}

/** Predictive back keeps the sheet present while scaling and rounding the preview. */
internal fun sheetBackScale(backProgress: Float): Float = 1f - 0.12f * backProgress.coerceIn(0f, 1f)
internal fun sheetBackOffsetDp(backProgress: Float): Float = 28f * backProgress.coerceIn(0f, 1f)
internal fun sheetBackCornerDp(backProgress: Float): Float = 40f * backProgress.coerceIn(0f, 1f)

internal const val PLAYER_TITLE_HEIGHT_DP = 56f
internal const val PLAYER_TITLE_GAP_DP = 12f
internal const val PLAYER_DETAIL_TOP_DP = 132f
internal const val PLAYER_DETAIL_GAP_DP = 8f

/** On short screens keep room for the queue/lyrics; the controls can scroll. */
internal fun playerControlsViewportLimitDp(
    screenHeight: Float, statusInset: Float, navInset: Float, bottomPadding: Float, detail: Float,
): Float {
    val normal = (screenHeight - statusInset - 40f).coerceAtLeast(120f)
    val detailLimit = (screenHeight - navInset - bottomPadding - statusInset - PLAYER_DETAIL_TOP_DP -
        96f - PLAYER_DETAIL_GAP_DP).coerceIn(72f, normal)
    return normal + (detailLimit - normal) * detail.coerceIn(0f, 1f)
}

/** Home fades in on scroll; the other pages retain a stable status backdrop. */
internal fun statusScrollStrength(isHome: Boolean, firstItemIndex: Int, firstOffsetPx: Int): Float = when {
    !isHome || firstItemIndex > 0 -> 1f
    else -> (firstOffsetPx / 120f).coerceIn(0f, 1f)
}

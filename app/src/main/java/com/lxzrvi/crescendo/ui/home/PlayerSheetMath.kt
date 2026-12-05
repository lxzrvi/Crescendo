package com.lxzrvi.crescendo.ui.home

import kotlin.math.roundToInt

/** The same sheet position is shared by mini-player and full-sheet dragging. */
internal fun sheetProgressAfterDrag(progress: Float, upwardPixels: Float, heightPixels: Int): Float =
    (progress + upwardPixels / heightPixels.coerceAtLeast(1)).coerceIn(0f, 1f)

internal fun miniSheetDragRange(heightPixels: Int): Int =
    (heightPixels.coerceAtLeast(1) * 0.55f).roundToInt().coerceAtLeast(1)

/** Let the dock lift first; the full player then follows from below without an opacity fade. */
internal fun miniPlayerLiftProgress(progress: Float): Float =
    (progress.coerceIn(0f, 1f) / 0.18f).coerceIn(0f, 1f)

internal fun playerSheetRevealProgress(progress: Float): Float =
    ((progress.coerceIn(0f, 1f) - 0.18f) / 0.82f).coerceIn(0f, 1f)

/** Only forward real travel, discarding overscroll until the finger returns. */
internal fun miniSheetAppliedDelta(previous: Float, current: Float, remainingTravel: Float): Float {
    val limit = remainingTravel.coerceAtLeast(0f)
    return current.coerceIn(0f, limit) - previous.coerceIn(0f, limit)
}

/** Cover displacement and background opacity share exactly the same finger progress. */
internal data class PlayerSwipeFrame(val incomingOffsetPx: Float, val backdropBlend: Float)
internal fun playerSwipeFrame(distancePx: Float, widthPx: Int, hasPreview: Boolean): PlayerSwipeFrame {
    val width = widthPx.coerceAtLeast(1).toFloat()
    val distance = distancePx.coerceIn(-width, width)
    val incoming = if (distance < 0f) width + distance else -width + distance
    val blend = if (hasPreview) (kotlin.math.abs(distance) / width).coerceIn(0f, 1f) else 0f
    return PlayerSwipeFrame(incoming, blend)
}

/** Predictive back keeps the sheet present while scaling and rounding the preview. */
internal fun sheetBackScale(backProgress: Float): Float = 1f - 0.12f * backProgress.coerceIn(0f, 1f)
internal fun sheetBackOffsetDp(backProgress: Float): Float = 28f * backProgress.coerceIn(0f, 1f)
internal fun sheetBackCornerDp(backProgress: Float): Float = 40f * backProgress.coerceIn(0f, 1f)

internal const val PLAYER_TITLE_HEIGHT_DP = 56f
internal const val PLAYER_TITLE_GAP_DP = 12f
internal const val PLAYER_DETAIL_TOP_DP = 132f
internal const val PLAYER_DETAIL_GAP_DP = 8f

/** A mode-independent viewport keeps every transport control in place. */
internal fun playerControlsViewportLimitDp(
    screenHeight: Float, statusInset: Float, navInset: Float, bottomPadding: Float,
): Float {
    val normal = (screenHeight - statusInset - 40f).coerceAtLeast(120f)
    return (screenHeight - navInset - bottomPadding - statusInset - PLAYER_DETAIL_TOP_DP -
        96f - PLAYER_DETAIL_GAP_DP).coerceIn(72f, normal)
}

/** Home fades in on scroll; the other pages retain a stable status backdrop. */
internal fun statusScrollStrength(isHome: Boolean, firstItemIndex: Int, firstOffsetPx: Int): Float = when {
    !isHome || firstItemIndex > 0 -> 1f
    else -> 0.92f + 0.08f * (firstOffsetPx / 64f).coerceIn(0f, 1f)
}

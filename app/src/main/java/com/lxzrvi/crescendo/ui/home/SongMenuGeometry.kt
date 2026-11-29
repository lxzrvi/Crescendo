package com.lxzrvi.crescendo.ui.home

internal data class SongMenuPlacement(val x: Int, val y: Int, val width: Int, val height: Int, val above: Boolean)

/** Place the menu next to, not in place of, its original card or row. */
internal fun placeSongMenu(
    anchorLeft: Int, anchorTop: Int, anchorRight: Int, anchorBottom: Int,
    windowWidth: Int, windowHeight: Int,
    topInset: Int, bottomInset: Int,
    requestedWidth: Int, requestedHeight: Int, gap: Int, margin: Int, minimumHeight: Int,
): SongMenuPlacement {
    val leftEdge = margin.coerceAtLeast(0)
    val rightEdge = (windowWidth - leftEdge).coerceAtLeast(leftEdge)
    val topEdge = (topInset + margin).coerceIn(0, windowHeight.coerceAtLeast(0))
    val bottomEdge = (windowHeight - bottomInset - margin).coerceIn(topEdge, windowHeight.coerceAtLeast(topEdge))
    val width = requestedWidth.coerceAtLeast(1).coerceAtMost((rightEdge - leftEdge).coerceAtLeast(1))
    val availableBelow = (bottomEdge - anchorBottom - gap).coerceAtLeast(0)
    val availableAbove = (anchorTop - topEdge - gap).coerceAtLeast(0)
    val above = availableBelow < requestedHeight && availableAbove > availableBelow
    val available = if (above) availableAbove else availableBelow
    val visibleArea = (bottomEdge - topEdge).coerceAtLeast(1)
    // On an unusually short window, retain a scrollable, usable top row even
    // if that means overlapping part of the item; its layout never moves.
    val height = requestedHeight.coerceAtLeast(1)
        .coerceAtMost(if (available >= minimumHeight) available else visibleArea)
        .coerceAtMost(visibleArea)
    val desiredX = (anchorLeft + anchorRight - width) / 2
    val x = desiredX.coerceIn(leftEdge, (rightEdge - width).coerceAtLeast(leftEdge))
    val desiredY = if (above) anchorTop - gap - height else anchorBottom + gap
    val y = desiredY.coerceIn(topEdge, (bottomEdge - height).coerceAtLeast(topEdge))
    return SongMenuPlacement(x, y, width, height, above)
}

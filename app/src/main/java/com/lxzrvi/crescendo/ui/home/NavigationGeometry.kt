package com.lxzrvi.crescendo.ui.home

/** Geometry in dp, independent of density and layout direction. All starts are logical. */
internal data class NavigationGeometry(
    val edge: Float,
    val barHeight: Float,
    val gap: Float,
    val navStart: Float,
    val navWidth: Float,
    val searchStart: Float,
    val searchWidth: Float,
    val miniStart: Float,
    val miniWidth: Float,
    val dockWidth: Float,
)

/** On very narrow windows keep four usable tabs: the player stays above the bar. */
internal fun navigationCanDock(windowWidth: Float): Boolean {
    val width = windowWidth.coerceAtLeast(1f)
    val edge = minOf(12f, width * 0.04f)
    val available = (width - 2f * edge).coerceAtLeast(1f)
    val bar = minOf(64f, available / 2f)
    val gap = minOf(6f, available / 16f)
    return available >= bar * 2f + gap * 2f + 4f * 36f
}

/** A shallow visible tab bar makes the liquid selection wider than it is tall. */
internal fun navigationPillHeight(navWidth: Float, tabCount: Int = 4): Float {
    val slot = ((navWidth - 8f).coerceAtLeast(0f) / tabCount.coerceAtLeast(1))
    return minOf(40f, (slot - 4f).coerceAtLeast(28f))
}

/** The keyboard row needs room for both a usable search field and the player bubble. */
internal fun navigationCanKeyboardDock(windowWidth: Float): Boolean {
    val width = windowWidth.coerceAtLeast(1f)
    val edge = minOf(12f, width * 0.04f)
    val available = (width - 2f * edge).coerceAtLeast(1f)
    val bar = minOf(64f, available / 2f)
    val gap = minOf(6f, available / 16f)
    return available >= bar + gap + 120f
}

/** Keep tab widths fixed while the dock slides between tabs and Search. */
internal fun navigationGeometry(
    windowWidth: Float,
    compact: Float,
    searchMorph: Float,
    hasMini: Boolean,
    imeSearch: Boolean,
): NavigationGeometry {
    val width = windowWidth.coerceAtLeast(1f)
    val edge = minOf(12f, width * 0.04f)
    val available = (width - 2f * edge).coerceAtLeast(1f)
    val bar = minOf(64f, available / 2f)
    val gap = minOf(6f, available / 16f)
    val morph = searchMorph.coerceIn(0f, 1f)

    if (imeSearch && !navigationCanDock(width)) {
        // The return control remains below the IME, so on narrow windows it
        // need not take space from the search/player row above the keyboard.
        val baseNav = (available - bar - gap).coerceIn(0f, 256f)
        val nav = baseNav * (1f - morph) + minOf(bar, baseNav) * morph
        val normalExpanded = (available - nav - gap).coerceAtLeast(bar)
        val normalSearch = bar + (normalExpanded - bar) * morph
        val groupStart = ((width - nav - gap - normalSearch) / 2f).coerceAtLeast(0f)
        val normalStart = groupStart + nav + gap
        val canKeyboardDock = hasMini && navigationCanKeyboardDock(width)
        val c = if (canKeyboardDock) compact.coerceIn(0f, 1f) else 0f
        val targetSearch = if (canKeyboardDock) available - bar - gap else available
        // The keyboard row is player, then Search (mirrored naturally in RTL).
        val targetStart = edge + bar + gap
        val searchStart = if (canKeyboardDock) normalStart + (targetStart - normalStart) * c else edge
        val searchWidth = if (canKeyboardDock) normalSearch + (targetSearch - normalSearch) * c else available
        val miniStart = edge
        val miniWidth = available + (bar - available) * c
        return NavigationGeometry(edge, bar, gap, groupStart, nav, searchStart, searchWidth,
            miniStart, miniWidth, bar)
    }

    val canDock = hasMini && navigationCanDock(width)
    val c = if (canDock) compact.coerceIn(0f, 1f) else 0f
    val roomForNav = if (canDock) available - 2f * bar - 2f * gap else available - bar - gap
    val baseNav = roomForNav.coerceIn(0f, 256f)
    val dock = if (canDock) (available - baseNav - bar - 2f * gap).coerceIn(bar, maxOf(bar, 104f)) else bar
    val miniSpace = if (canDock) (dock + gap) * c else 0f
    val nav = baseNav * (1f - morph) + minOf(bar, baseNav) * morph
    val expandedSearch = (available - nav - gap - miniSpace).coerceAtLeast(bar)
    val searchWidth = bar + (expandedSearch - bar) * morph
    val groupWidth = nav + gap + searchWidth + miniSpace
    val groupStart = ((width - groupWidth) / 2f).coerceAtLeast(0f)
    val navStart = groupStart
    val dockStart = navStart + nav + gap
    val searchStart = dockStart + miniSpace
    val miniWidth = available + (dock - available) * c
    // A wide, partially docked player must not overshoot the window while
    // Search simultaneously expands or contracts.
    val maxMiniStart = (width - edge - miniWidth).coerceAtLeast(edge)
    val miniStart = (edge + (dockStart - edge) * c).coerceIn(edge, maxMiniStart)
    return NavigationGeometry(edge, bar, gap, navStart, nav, searchStart, searchWidth,
        miniStart, miniWidth, dock)
}

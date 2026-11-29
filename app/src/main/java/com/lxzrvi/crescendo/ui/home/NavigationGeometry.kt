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

/** The separate Search pill always touches the tab group, never the mini-player. */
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
    val c = if (hasMini && (imeSearch || navigationCanDock(width))) compact.coerceIn(0f, 1f) else 0f
    val morph = searchMorph.coerceIn(0f, 1f)
    val minDock = minOf(bar, (available - bar - 2f * gap).coerceAtLeast(0f))
    val maxDock = maxOf(minDock, minOf(104f, available - bar - 2f * gap))
    val dock = (available - bar - 2f * gap - 176f).coerceIn(minDock, maxDock)
    val miniSpace = if (hasMini) (dock + gap) * c else 0f
    val wideNav = (available - bar - gap - miniSpace).coerceIn(0f, 256f)
    val nav = wideNav * (1f - morph) + minOf(bar, wideNav) * morph
    val expandedSearch = (available - nav - gap - miniSpace).coerceAtLeast(bar)
    val normalSearch = bar + (expandedSearch - bar) * morph
    val groupWidth = miniSpace + nav + gap + normalSearch
    val groupStart = ((width - groupWidth) / 2f).coerceAtLeast(0f)
    val navStart = groupStart + miniSpace
    val normalSearchStart = navStart + nav + gap
    val searchWidth = if (imeSearch) {
        val expanded = (available - miniSpace).coerceAtLeast(bar)
        bar + (expanded - bar) * morph
    } else normalSearch
    val dockStart = if (imeSearch) edge else groupStart
    val searchStart = if (imeSearch) edge + miniSpace else normalSearchStart
    val miniStart = edge + (dockStart - edge) * c
    val miniWidth = available + (dock - available) * c
    return NavigationGeometry(edge, bar, gap, navStart, nav, searchStart, searchWidth,
        miniStart, miniWidth, dock)
}

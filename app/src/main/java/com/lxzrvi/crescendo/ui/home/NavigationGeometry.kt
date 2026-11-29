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

/** Keep the navigation, optional dock and separate Search capsule as one centered group. */
internal fun navigationGeometry(
    windowWidth: Float,
    compact: Float,
    searchMorph: Float,
    hasMini: Boolean,
    imeSearch: Boolean,
): NavigationGeometry {
    val width = windowWidth.coerceAtLeast(1f)
    val c = if (hasMini) compact.coerceIn(0f, 1f) else 0f
    val morph = searchMorph.coerceIn(0f, 1f)
    val edge = minOf(12f, width * 0.04f)
    val available = (width - 2f * edge).coerceAtLeast(1f)
    val bar = minOf(56f, available / 2f)
    val gap = minOf(6f, available / 16f)
    // Keep four usable tabs first. Only use spare width for a docked pill;
    // when there is no spare width its 56dp diameter makes it a true circle.
    val minDock = minOf(bar, (available - bar - 2f * gap).coerceAtLeast(0f))
    val maxDock = maxOf(minDock, minOf(104f, available - bar - 2f * gap))
    val dock = (available - bar - 2f * gap - 232f).coerceIn(minDock, maxDock)
    val miniSpace = if (hasMini) (dock + gap) * c else 0f
    val wideNav = (available - bar - gap - miniSpace).coerceIn(0f, 256f)
    val nav = wideNav * (1f - morph) + minOf(bar, wideNav) * morph
    val normalExpandedSearch = (available - nav - gap - miniSpace).coerceAtLeast(bar)
    val normalSearch = bar + (normalExpandedSearch - bar) * morph
    val groupWidth = nav + gap + miniSpace + normalSearch
    val groupStart = ((width - groupWidth) / 2f).coerceAtLeast(0f)
    val normalDockStart = groupStart + nav + gap
    val normalSearchStart = normalDockStart + miniSpace

    // The last-tab button remains at the bottom when the keyboard opens. Only
    // Search and the mini-player move together above the IME.
    val searchWidth = if (imeSearch) {
        val expanded = (available - miniSpace).coerceAtLeast(bar)
        bar + (expanded - bar) * morph
    } else normalSearch
    val dockStart = if (imeSearch) edge else normalDockStart
    val searchStart = if (imeSearch) edge + miniSpace else normalSearchStart
    val miniStart = edge + (dockStart - edge) * c
    val miniWidth = available + (dock - available) * c

    return NavigationGeometry(edge, bar, gap, groupStart, nav, searchStart, searchWidth,
        miniStart, miniWidth, dock)
}

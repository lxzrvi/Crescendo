package com.lxzrvi.crescendo.ui.home

/** Hysteresis keeps tiny high-refresh scroll/bounce deltas from toggling the dock. */
internal class MiniDockScrollState(
    private val downThreshold: Float,
    private val upThreshold: Float,
    private val deepThreshold: Float,
    private val topThreshold: Float,
) {
    private var down = 0f
    private var up = 0f
    var docked = false
        private set

    fun reset() { down = 0f; up = 0f; docked = false }

    fun onScroll(consumedY: Float, firstItem: Boolean, firstOffset: Float): Boolean {
        if (firstItem && firstOffset < topThreshold) {
            reset()
        } else if (consumedY > 0f) {
            down = 0f
            if (docked) {
                up += consumedY
                if (up >= upThreshold) { docked = false; up = 0f }
            }
        } else if (consumedY < 0f) {
            up = 0f
            if (!docked) {
                down = (down - consumedY).coerceAtMost(deepThreshold * 2f)
                if (down >= downThreshold && (!firstItem || firstOffset > deepThreshold)) {
                    docked = true
                    down = 0f
                }
            }
        }
        return docked
    }
}

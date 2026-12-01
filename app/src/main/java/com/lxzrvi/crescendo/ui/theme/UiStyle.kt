package com.lxzrvi.crescendo.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp

/** A design system choice, independent of light/dark mode and user accent. */
enum class UiStyle(val label: String, val description: String) {
    Crescendo("Crescendo", "Expressive color and liquid glass"),
    MaterialYou("Material You", "Dynamic color and rounded surfaces"),
    Ios("iOS", "Clean type and soft grouped surfaces"),
}

internal val LocalUiStyle = staticCompositionLocalOf { UiStyle.Crescendo }
internal val LocalDefaultAccent = staticCompositionLocalOf { Color(0xFFF2293A) }

/** Pick the better WCAG contrast of black and white for an opaque accent. */
internal fun useDarkTextOnAccent(luminance: Float): Boolean = luminance >= 0.17913f

/** Shared radii for the app's custom controls, not just Material components. */
@Composable
internal fun styledCorner(base: Dp): Dp = when (LocalUiStyle.current) {
    UiStyle.Crescendo -> base
    UiStyle.MaterialYou -> base * 1.35f
    UiStyle.Ios -> base * 0.85f
}

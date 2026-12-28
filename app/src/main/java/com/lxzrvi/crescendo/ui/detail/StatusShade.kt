package com.lxzrvi.crescendo.ui.detail

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.lxzrvi.crescendo.data.UiPrefs
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/** Blur under the status bar while something has scrolled beneath it: strong at the top, gone by its foot. */
@Composable
internal fun StatusShade(haze: HazeState, on: Boolean, tone: Color) {
    val shown by animateFloatAsState(if (on) 1f else 0f, tween(220), label = "shade")
    if (shown <= 0f || !UiPrefs.statusBlur) return
    val tall = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 34.dp
    Box(
        Modifier.fillMaxWidth().height(tall).graphicsLayer { alpha = shown }
            .then(
                if (!UiPrefs.liquid) Modifier
                else Modifier.hazeEffect(haze, HazeStyle(backgroundColor = tone, tints = emptyList(), blurRadius = 30.dp, noiseFactor = 0f, fallbackTint = HazeTint(Color.Transparent))) {
                    progressive = HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f)
                }
            )
            .background(Brush.verticalGradient(0f to tone.copy(.72f), .35f to tone.copy(.5f), .65f to tone.copy(.22f), .85f to tone.copy(.07f), 1f to Color.Transparent))
    )
}

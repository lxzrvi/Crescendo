package com.lxzrvi.crescendo.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/** Live status-area blur with a soft, continuous fade into the page. */
@Composable
internal fun StatusBarBackdrop(input: HazeInput.Sources, liveBlur: Boolean, strength: () -> Float) {
    val background = MaterialTheme.colorScheme.background
    val statusHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // Strongest behind the status/header rows; the mask fades just below the pinned tabs.
    val totalHeight = statusHeight + 120.dp
    val statusFraction = (statusHeight / totalHeight).coerceIn(0.2f, 0.9f)
    val fadeMask = remember(statusFraction) {
        Brush.verticalGradient(
            0f to Color.Black,
            statusFraction * 0.55f to Color.Black.copy(alpha = 0.94f),
            statusFraction to Color.Black.copy(alpha = 0.66f),
            statusFraction + (1f - statusFraction) * 0.5f to Color.Black.copy(alpha = 0.24f),
            1f to Color.Transparent,
        )
    }
    val style = remember(fadeMask, background) {
        HazeBlurStyle {
            blurEnabled(true)
            blurRadius(52.dp)
            noiseFactor(0f)
            // Blur the sampled page itself. Devices without blur get a soft tint instead.
            backgroundColor(Color.Transparent)
            colorEffects(emptyList())
            fallbackColorEffect(HazeColorEffect.tint(background.copy(alpha = 0.62f)))
            progressive(HazeProgressive.Brush(fadeMask))
            mask(fadeMask)
        }
    }
    val solidFade = remember(background, statusFraction) {
        Brush.verticalGradient(
            0f to background.copy(alpha = 0.62f),
            statusFraction to background.copy(alpha = 0.38f),
            1f to Color.Transparent,
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(totalHeight)
            .graphicsLayer { alpha = strength().coerceIn(0f, 1f) }
            .then(
                if (liveBlur) Modifier.hazeBlur(
                    input = input,
                    style = style,
                    performanceMode = HazePerformanceMode.Performance,
                ) else Modifier.background(solidFade),
            ),
    )
}

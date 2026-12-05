package com.lxzrvi.crescendo.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.PrismalGlass
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.effects.applyPrismalGlassEffects
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * Live, borderless glass for the top chrome. PrismalAGSL is used where the
 * device supports backdrop shaders; Haze remains the graceful live-blur fallback.
 */
@Composable
internal fun Modifier.prismalLiveSurface(
    backdrop: PrismalBackdrop,
    fallbackInput: HazeInput.Sources,
    liveBlur: Boolean,
    tint: Color,
    cornerRadius: Dp,
    blurRadius: Dp = 7.dp,
    refractionHeight: Dp = 12.dp,
    refractionAmount: Dp = 18.dp,
): Modifier {
    val density = LocalDensity.current
    val prismShape = remember(cornerRadius) { PrismalRoundedRectangle(cornerRadius) }
    val composeShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val legacyStyle = remember(blurRadius) {
        HazeBlurStyle {
            blurEnabled(true)
            blurRadius(blurRadius)
            backgroundColor(Color.Transparent)
            noiseFactor(0f)
            colorEffects(emptyList())
            fallbackColorEffect(HazeColorEffect.tint(Color.Transparent))
        }
    }
    val surface = when {
        liveBlur && PrismalGlass.supportsBackdropBlur -> Modifier.drawPrismalGlass(
            backdrop = backdrop,
            shape = { prismShape },
            specular = null,
            depthShadow = null,
            effects = {
                applyPrismalGlassEffects(
                    density = density,
                    adaptiveLuminance = false,
                    luminance = 0.5f,
                    blurRadiusPx = with(density) { blurRadius.toPx() },
                    refractionHeightPx = with(density) { refractionHeight.toPx() },
                    refractionAmountPx = with(density) { refractionAmount.toPx() },
                )
            },
            onDrawSurface = { drawRect(tint) },
        ).clip(composeShape)
        liveBlur -> Modifier.clip(composeShape)
            .hazeBlur(input = fallbackInput, style = legacyStyle,
                performanceMode = HazePerformanceMode.Performance)
            .background(tint)
        else -> Modifier.clip(composeShape).background(tint)
    }
    return then(surface)
}

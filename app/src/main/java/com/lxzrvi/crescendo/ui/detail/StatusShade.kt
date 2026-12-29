package com.lxzrvi.crescendo.ui.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.lxzrvi.crescendo.data.UiPrefs
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/* radius of each layer, how far it stays solid, and where it has faded out: the header blur reference */
private val Layers = listOf(Triple(36, 0f, .24f), Triple(20, .18f, .45f), Triple(10, .32f, .68f), Triple(4, .50f, .94f))

/** Progressive blur at the top of a scrolled page: four stacked blurs, each weaker and reaching lower. */
@Composable
internal fun StatusShade(haze: HazeState, list: LazyListState, on: Boolean, tone: Color) {
    if (!on || !UiPrefs.statusBlur) return
    val full = with(LocalDensity.current) { 120.dp.toPx() }
    val p by remember(list, full) {
        derivedStateOf { if (list.firstVisibleItemIndex > 0) 1f else (list.firstVisibleItemScrollOffset / full).coerceIn(0f, 1f) }
    }
    if (p <= 0f) return
    Box(Modifier.fillMaxWidth().height(190.dp)) {
        if (UiPrefs.liquid) Layers.forEach { (radius, solid, gone) ->
            val style = HazeStyle(backgroundColor = tone, tints = emptyList(), blurRadius = (radius * p).coerceAtLeast(.5f).dp, noiseFactor = 0f, fallbackTint = HazeTint(Color.Transparent))
            Box(Modifier.fillMaxSize().hazeEffect(haze, style) {
                mask = Brush.verticalGradient(0f to Color.Black, solid to Color.Black, gone to Color.Transparent)
            })
        }
        val dim = if (UiPrefs.liquid) 1f else 4.5f
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(
            0f to tone.copy((.18f * p * dim).coerceAtMost(1f)), .42f to tone.copy(.05f * p * dim), .75f to Color.Transparent,
        )))
    }
}
